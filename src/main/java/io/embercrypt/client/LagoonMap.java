package io.embercrypt.client;

import io.embercrypt.*;
import java.nio.ByteBuffer;
import java.util.List;
import static java.lang.Math.*;

/**
 * The orthographic camera only translates. A reflection ray leaving any point
 * in the basin therefore sees the same static skyline throughout a run.
 * Trace those rays once per layout on a worker, without touching the level.
 */
final class LagoonMap {
    static final int HALF=64, SIDE=2*HALF, SCALE=4, SIZE=SIDE*SCALE;
    static final double SURFACE=-1./9.;
    private static final int HEIGHT=20, PLANE=SIDE*SIDE;
    private final int[] voxels=new int[HEIGHT*PLANE];
    private final boolean[] water=new boolean[PLANE];
    private final int center;
    private LagoonMap(Atlas atlas,int gates){
        center=atlas.node(Moon.BOSS).z();
        load(MoonCity.build(atlas));
        load(MoonCity.shutters(atlas,gates==0));
        for(int gate:new int[]{Moon.WEST,Moon.EAST})
            if((gates&(1<<gate))!=0)
                for(int i=0;i<MoonCity.span(atlas,gate);i++)load(MoonCity.segment(atlas,gate,i));
    }

    // High byte controls the reflection strength. Zero is reserved for dry land.
    private static int colour(String block){
        return switch(block){
            case "air" -> 0;
            case "sea_lantern" -> 0xff93ffff;
            case "ochre_froglight" -> 0xffffb543;
            case "pearlescent_froglight" -> 0xffffbbdf;
            case "verdant_froglight" -> 0xffafffc0;
            case "shroomlight" -> 0xffff8332;
            case "gold_block" -> 0xb8f39a3a;
            case "waxed_cut_copper","orange_wool" -> 0x9ebb592b;
            case "waxed_oxidized_cut_copper","prismarine_bricks","warped_planks" -> 0x9a148892;
            case "waxed_weathered_cut_copper","prismarine","prismarine_wall" -> 0x982c6976;
            case "dark_prismarine" -> 0xa10a3549;
            case "calcite","smooth_sandstone","birch_planks","white_stained_glass" -> 0x98b9cad6;
            case "deepslate_tiles","polished_blackstone_bricks","chain" -> 0x9e05132a;
            case "spruce_planks","dark_oak_planks","stripped_dark_oak_log","cherry_log" -> 0xa0442630;
            case "mangrove_planks","red_wool","crimson_planks" -> 0x9a982e39;
            case "cherry_planks","pink_wool","cherry_leaves","pink_stained_glass" -> 0xa2c95b87;
            case "azalea_leaves","flowering_azalea_leaves","moss_block","lime_wool" -> 0x9016574b;
            case "light_blue_stained_glass","cyan_stained_glass","light_blue_wool" -> 0x7a52c5da;
            case "purple_wool","magenta_wool","purple_stained_glass","magenta_stained_glass" -> 0x809763bf;
            default -> 0x8444576a;
        };
    }
    private void load(List<Arena.Cell> cells){
        for(var b:cells){
            int x=b.x()+HALF,z=b.z()-center+HALF,h=b.y()-Arena.Y;
            if(x<0||x>=SIDE||z<0||z>=SIDE||h>=HEIGHT)continue;
            int p=z*SIDE+x;
            if(h==-1)water[p]=b.block().equals("water");
            if(h>=0)voxels[h*PLANE+p]=colour(b.block());
        }
    }

    // DDA in units of vertical rise. Look up and north-west from the water.
    // The nearest solid cell occludes the lamps and roofs behind it.
    private static final double STEP=sqrt(2)*tan(toRadians(Navigation.PITCH));
    private int cast(int x,int z,double u,double v){
        double tx=u*STEP,tz=v*STEP;
        int h=-1;
        while(h<HEIGHT){
            double ty=h+1-SURFACE;
            if(ty<=tx&&ty<=tz){
                if(++h==HEIGHT)break;
            }else{
                // At a corner step both axes. A lamp touched only at its
                // corner must not cast a false diagonal stripe.
                double next=min(tx,tz);
                if(tx==next){if(--x<0)break;tx+=STEP;}
                if(tz==next){if(--z<0)break;tz+=STEP;}
            }
            if(h<0)continue;
            int c=voxels[h*PLANE+z*SIDE+x];
            if(c!=0){
                int a=(c>>>24)-min(h,16)*3;
                return (a<<24)|(c&0xffffff);
            }
        }
        return 0x3a10345a;
    }
    // The reflected skyline uses the camera ray, while the shadow on the
    // water uses the same moon ray as the stone. Store that independent
    // binary mask in the low bit of blue so the ripple UV never moves it.
    private boolean shaded(int x,int z,double u,double v){
        double tx=u/ShadeField.MOON_X,tz=(1-v)/ShadeField.MOON_Z;
        int h=-1;
        while(h<HEIGHT){
            double ty=h+1-SURFACE;
            if(ty<=tx&&ty<=tz){if(++h==HEIGHT)break;}
            else if(tx<tz){if(--x<0)break;tx+=1./ShadeField.MOON_X;}
            else{if(++z==SIDE)break;tz+=1./ShadeField.MOON_Z;}
            if(h<0)continue;
            int colour=voxels[h*PLANE+z*SIDE+x];
            // Ignore transparent glass and open sky.
            if(colour!=0&&(colour>>>24)>128)return true;
        }
        return false;
    }
    static int gates(int visited){
        return (Moon.cleared(visited,Moon.WEST)?1<<Moon.WEST:0)|
               (Moon.cleared(visited,Moon.EAST)?1<<Moon.EAST:0);
    }
    static ByteBuffer bake(Atlas atlas,int gates){
        if(!Moon.city(atlas))throw new IllegalArgumentException("Not a water district");
        var basin=new LagoonMap(atlas,gates);
        // Direct buffers are big endian by default. RGBA byte order is explicit.
        var data=ByteBuffer.allocateDirect(SIZE*SIZE*4);
        for(int z=0;z<SIDE;z++)for(int x=0;x<SIDE;x++){
            int p=z*SIDE+x;
            if(!basin.water[p]||basin.voxels[p]!=0)continue; // incl. lily pads, piers and pilings
            for(int j=0;j<SCALE;j++)for(int i=0;i<SCALE;i++){
                double u=(i+.5)/SCALE,v=(j+.5)/SCALE;
                int c=basin.cast(x,z,u,v)&~1;
                if(basin.shaded(x,z,u,v))c|=1;
                data.putInt(4*((z*SCALE+j)*SIZE+x*SCALE+i),Integer.rotateLeft(c,8));
            }
        }
        return data;
    }
}
