package io.embercrypt;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.List;
import static java.lang.Math.*;

/** Unprocessed input for the bloom shader's offline test. Uses MoonCity cells, a
 * procedural dusk palette and a local voxel camera, with no game textures or UI.
 * After the normal build, compile with -cp build/classes -d build/glowplate and run
 * java -cp build/classes:build/glowplate io.embercrypt.GlowPlate build/glowplate */
public final class GlowPlate {
    private static final int W=960,H=540;
    private record Voxel(String id,int rgb,boolean lamp,boolean glass,double height){}
    private final Voxel[][][] volume=new Voxel[128][128][32];

    private static int color(String name){
        return switch(name){
            case "dark_prismarine" -> 0x166075;
            case "prismarine_bricks" -> 0x45b9b6;
            case "prismarine","prismarine_wall" -> 0x268a93;
            case "waxed_oxidized_cut_copper" -> 0x0ec4bd;
            case "waxed_weathered_cut_copper" -> 0x46a790;
            case "waxed_cut_copper" -> 0xed753c;
            case "cut_sandstone" -> 0xc99658;
            case "smooth_sandstone" -> 0xfad497;
            case "andesite","stone_bricks" -> 0x819aac;
            case "mossy_stone_bricks" -> 0x6a9385;
            case "sea_lantern" -> 0x74faff;
            case "deepslate_tiles","chain" -> 0x162442;
            case "dark_oak_planks","stripped_dark_oak_log","cherry_log" -> 0x693644;
            case "red_wool","red_terracotta" -> 0xff4236;
            case "spruce_planks" -> 0xbe6946;
            case "warped_planks","cyan_wool" -> 0x08b5b9;
            case "gold_block" -> 0xffae32;
            case "ochre_froglight" -> 0xffbb43;
            case "shroomlight" -> 0xff813d;
            case "calcite","smooth_stone" -> 0xd4e6ee;
            case "cherry_leaves" -> 0xff75a1;
            case "moss_block","flowering_azalea_leaves","azalea_leaves" -> 0x53b074;
            case "lily_pad" -> 0x41bf88;
            case "purple_glazed_terracotta","magenta_stained_glass" -> 0x914edd;
            case "blue_terracotta","polished_blackstone_slab","chiseled_stone_bricks" -> 0x434472;
            case "light_blue_glazed_terracotta","light_blue_stained_glass","cyan_stained_glass" -> 0x27e3ec;
            case "water" -> 0x0e4e74;
            default -> throw new IllegalArgumentException(name);
        };
    }
    private void load(List<Arena.Cell> list,int origin){
        for(var cell:list){
            String b=cell.block();
            boolean lamp=b.equals("sea_lantern")||b.endsWith("froglight")||b.equals("shroomlight");
            double height=b.equals("lily_pad")?.08:b.endsWith("slab")?.5:1;
            volume[cell.x()+64][cell.z()-origin+64][cell.y()-Arena.Y+4]=b.equals("air")?null:
                new Voxel(b,color(b),lamp,b.endsWith("glass"),height);
        }
    }
    private GlowPlate(){
        var atlas=Atlas.generate(0x82ed0418,2);
        int origin=atlas.node(Moon.BOSS).z();
        load(MoonCity.build(atlas),origin);
        for(int n:new int[]{Moon.WEST,Moon.EAST})
            for(int i=0;i<MoonCity.span(atlas,n);i++)load(MoonCity.segment(atlas,n,i),origin);
    }
    private static int rgb(double r,double g,double b){
        return (int)min(255,max(0,r))<<16|(int)min(255,max(0,g))<<8|(int)min(255,max(0,b));
    }
    private static int tint(int color,double r,double g,double b){
        return rgb((color>>16)*r,(color>>8&255)*g,(color&255)*b);
    }
    private static int blend(int base,int spec,double amt){
        return rgb((base>>16)*(1-amt)+(spec>>16)*amt,(base>>8&255)*(1-amt)+(spec>>8&255)*amt,
            (base&255)*(1-amt)+(spec&255)*amt);
    }
    private static double noise(int x,int z){
        int i=x*109301063+z*16777619;i=(i^i>>>16)*0x45d9f3b;
        return ((i^i>>>16)&255)/255d;
    }
    private Voxel at(int x,int z,int y){
        return x<-64||x>63||z<-64||z>63||y<-4||y>27?null:volume[x+64][z+64][y+4];
    }
    private boolean covered(int x,int z,int h){
        var b=at(x,z,h);
        return b!=null&&!b.glass&&!b.lamp;
    }

    // Face-local shading only. Nothing is painted over the rendered frame.
    private int face(Voxel b,int x,int z,int y,int axis,double u,double v){
        int i=(int)(u*12),j=(int)(v*12);
        double edge=min(min(u,v),min(1-u,1-v));
        double noise=noise(i+x*12+y*67,j+z*12);
        if(b.lamp){
            boolean rim=edge<.068;
            int lamp=blend(b.rgb,0xfffdd2,.12+.23*noise);
            return rim?tint(b.rgb,.72,.66,.71):lamp;
        }
        double shade=axis==0?.73:axis==1?.30:.50;
        if(axis==0){
            for(int h=1;h<=8;h++)if(covered(x-h,z+h/2,y+h)){shade*=.63;break;}
            if(u<.4&&covered(x-1,z,y+1))shade*=.73+u*.67;
            if(v<.4&&covered(x,z-1,y+1))shade*=.73+v*.67;
            if(u>.6&&covered(x+1,z,y+1))shade*=1-(u-.6)*.67;
            if(v>.6&&covered(x,z+1,y+1))shade*=1-(v-.6)*.67;
        }else shade*=.71+.29*v;
        double tex=.91+noise(x*3+y,z)*.14+noise*.105;
        if(edge<.042)tex*=u>.952||v>.952?.75:1.13;
        if(b.id.endsWith("planks")&&j%4==0)tex*=.78;
        if(b.id.endsWith("leaves"))tex*=.67+.58*noise;
        if(b.id.equals("gold_block")||b.id.equals("waxed_cut_copper"))shade*=1.25;
        double t=shade*tex;
        return blend(tint(b.rgb,t*.88,t,t*1.04),0x0d2554,axis==0?.08:.18);
    }
    private static double boundary(double s,int tile,double d){
        return (tile+(d>0?1:0)-s)/d;
    }
    private static double frac(double p){return p-floor(p);}
    // Orthographic voxel traversal. The water plane reflects a second ray and
    // modulates it with quantized ripples to keep the original block silhouette.
    private int cast(double ox,double oz,double oy,double dx,double dz,double dy,int depth){
        final int sky=0x0a1d38;
        if(depth>3)return sky;
        int x=(int)floor(ox),z=(int)floor(oz),y=(int)floor(oy);
        int sx=dx>0?1:-1,sz=dz>0?1:-1,sy=dy>0?1:-1;
        double ix=abs(1/dx),iz=abs(1/dz),iy=abs(1/dy);
        double tx=boundary(ox,x,dx),tz=boundary(oz,z,dz),ty=boundary(oy,y,dy);
        double t=0;
        int axis=0;
        while(y>=-4&&y<=25){
            var b=at(x,z,y);
            if(b!=null){
                double exit=min(ty,min(tx,tz)),entry=t;
                if(b.height<1&&dy<0){
                    double hit=(y+b.height-oy)/dy;
                    if(hit>entry){entry=hit;axis=0;}
                }
                double px=ox+entry*dx,pz=oz+entry*dz,py=oy+entry*dy;
                double u=axis==1?pz-z:px-x,v=axis==0?pz-z:py-y;
                if(entry<=exit&&(!b.id.equals("chain")||abs(u-.5)<.14)){
                    if(b.id.equals("water")&&dy<0){
                        var floor=at(x,z,y-1);
                        int base=floor!=null&&floor.lamp?0x16ccc4:b.rgb;
                        int row=(int)floor((px*dx+pz*dz)*10),col=(int)floor((pz*dx-px*dz)*2);
                        double n=noise(row,col),pulse=sin(.4*row+.7*col)*.055;
                        double wave=.74+.22*n+pulse+.11*sin(x*.7+z*.4);
                        int water=tint(base,wave,wave,wave);
                        double drift=(n-.5)*.64+pulse;
                        int reflected=cast(px+dx*drift,pz+dz*drift,.001,dx,dz,-dy+.12*(n-.5),depth+1);
                        int result=blend(water,reflected,.34+.22*n);
                        return n>.965?blend(result,0x66e3ef,n*7-6.5):result;
                    }
                    if(b.glass){
                        double dt=exit+.0001;
                        int back=cast(ox+dt*dx,oz+dt*dz,oy+dt*dy,dx,dz,dy,depth+1);
                        double rim=min(min(u,v),min(1-u,1-v));
                        return blend(back,b.rgb,rim<.048?.62:.18);
                    }
                    return face(b,x,z,y,axis,u,v);
                }
            }
            if(ty<=tx&&ty<=tz){t=ty;ty+=iy;y+=sy;axis=0;}
            else if(tx<tz){t=tx;tx+=ix;x+=sx;axis=1;}
            else{t=tz;tz+=iz;z+=sz;axis=2;}
        }
        return sky;
    }
    private void render(File file,double x,double z,double h,double angle,double pitch,double unit)throws Exception{
        double c=cos(angle),s=sin(angle),p=sin(pitch),q=cos(pitch);
        BufferedImage image=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        int samples=2;
        for(int row=0;row<H;row++)for(int col=0;col<W;col++){
            int r=0,g=0,b=0;
            for(int a=0;a<samples;a++)for(int m=0;m<samples;m++){
                double u=(col+(a+.5)/samples-W*.5)/unit,v=(row+(m+.5)/samples-H*.5)/unit;
                double d=(21-h+v*q)/p;
                int rgb=cast(x+u*c+s*(v*p+d*q),z-u*s+c*(v*p+d*q),21,-s*q,-c*q,-p,0);
                r+=rgb>>16;g+=rgb>>8&255;b+=rgb&255;
            }
            int n=samples*samples;
            image.setRGB(col,row,rgb(r/n,g/n,b/n));
        }
        ImageIO.write(image,"png",file);
    }
    public static void main(String[] args)throws Exception{
        File dir=new File(args[0]);dir.mkdirs();
        var plate=new GlowPlate();
        plate.render(new File(dir,"city.png"),0,-3.5,4,.46,.62,16.9);
        plate.render(new File(dir,"quay.png"),-32,24,4,.56,.65,19.6);
        plate.render(new File(dir,"gate.png"),30,-11,3,.35,.61,15.3);
    }
}
