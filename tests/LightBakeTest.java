package io.embercrypt.client;

import io.embercrypt.*;
import java.util.*;
import static io.embercrypt.client.ShadeField.*;

/** Exercises real water-city geometry and textures without a client or GL context. */
public final class LightBakeTest {
    private static final int SEED=0x82ed0418,BOTH=(1<<Moon.WEST)|(1<<Moon.EAST);
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static int light(Result r,int x,int z){
        int i=(x+HALF)*LIGHT_SCALE+LIGHT_SCALE/2,j=(z+HALF)*LIGHT_SCALE+LIGHT_SCALE/2;
        return r.lighting().getInt(4*(j*LIGHT_SIZE+i));
    }
    private static int red(int rgba){return rgba>>>24;}
    private static int green(int rgba){return rgba>>>16&255;}
    private static int blue(int rgba){return rgba>>>8&255;}
    private static int shore(Result r,int x,int z){return light(r,x,z)&255;}
    private static void lamps(int tier,Result r){
        var a=Atlas.generate(SEED,tier);
        int x=a.node(Moon.MARKET).x(),z=a.node(Moon.MARKET).z()-a.node(Moon.BOSS).z()-1;
        // The larger lantern radius now mixes the centre colour into the fourth tile.
        // Sample the fifth tile for the warm source, and verify the overlap separately.
        int centre=light(r,x,z),overlap=light(r,x+4,z),side=light(r,x+5,z);
        check(red(overlap)>red(side)&&red(overlap)>green(overlap)&&green(overlap)>blue(overlap),"warm overlap");
        if(tier==5)check(green(overlap)>green(side)&&green(overlap)*2>red(overlap),"verdant spill");
        check(red(side)>2*green(side)&&green(side)>blue(side),"warm shroomlight");
        check(red(side)>red(light(r,x+7,z)),"falloff toward market post");
        switch(tier){
            case 1->check(red(centre)>blue(centre)&&blue(centre)>green(centre),"pearl");
            case 2->check(red(centre)>green(centre)&&green(centre)>blue(centre),"ochre");
            case 5->check(green(centre)>red(centre)&&green(centre)>blue(centre),"verdant");
        }
    }
    private record Block(int x,int y,int z){}
    private record Face(Block block,boolean east){}
    private static void walls(Result r){
        var a=Atlas.generate(SEED,2);
        int cz=a.node(Moon.BOSS).z();
        var cells=new ArrayList<>(MoonCity.build(a));
        cells.addAll(MoonCity.shutters(a,false));
        for(int gate:new int[]{Moon.EAST,Moon.WEST})
            for(int i=0;i<MoonCity.span(a,gate);i++)cells.addAll(MoonCity.segment(a,gate,i));
        Map<Block,String> blocks=new HashMap<>();
        for(var c:cells)blocks.put(new Block(c.x(),c.y()-Arena.Y,c.z()-cz),c.block());
        Set<Face> faces=new HashSet<>();
        int east=0,south=0,wet=0;
        for(Row strip:r.walls()){
            int h=(int)strip.y();
            check(h>=-1&&h<=3&&strip.width()!=0,"wall extent");
            boolean alongZ=strip.width()>0;
            for(int i=0;i<Math.abs(strip.width());i++){
                int x=strip.x()+(alongZ?-1:i),z=strip.z()+(alongZ?i:-1);
                Block b=new Block(x,h,z);
                check(faces.add(new Face(b,alongZ)),"unique wall texel");
                String s=blocks.getOrDefault(b,"air");
                check(!s.equals("air")&&!s.equals("water")&&!s.equals("chain")&&!s.equals("lily_pad")
                    &&!s.equals("chest")&&!s.endsWith("_wall")&&!s.endsWith("_slab")&&!s.endsWith("_glass")
                    &&!s.endsWith("_leaves")&&!s.endsWith("light")&&!s.equals("sea_lantern"),"opaque wall: "+s);
                if(alongZ)east++;else south++;
                if(h==0&&shore(r,x,z)>100)wet++;
            }
        }
        check(east>100&&south>100&&wet>100&&faces.size()>r.walls().size(),"both orientations, merged waterfront");
        check(faces.contains(new Face(new Block(14,0,2),false)),"exposed raised causeway");
        check(!faces.contains(new Face(new Block(14,0,1),false)),"internal causeway face culled");
    }
    public static void main(String[] args){
        var key=new Key(SEED,2,BOTH,-1);
        var r=bake(key);
        check(LIGHT_SIZE==512&&r.lighting().remaining()==LIGHT_SIZE*LIGHT_SIZE*4&&r.lighting().isDirect(),"RGBA8 atlas");
        lamps(2,r);
        lamps(1,bake(new Key(SEED,1,BOTH,-1),true));
        lamps(5,bake(new Key(SEED,5,BOTH,-1),true));
        int moon=light(r,-3,0);
        check(blue(moon)>green(moon)&&green(moon)>3*red(moon),"cyan moon mosaic");
        check(shore(r,14,2)>shore(r,14,1)&&shore(r,14,1)>shore(r,14,0)&&shore(r,0,0)==0,"coast fades inland");
        walls(r);
        var open=bake(new Key(SEED,2,0,-1));
        var sealed=bake(new Key(SEED,2,0,Moon.SOUTH));
        check(shore(open,14,0)==255&&shore(r,14,0)<10,"bridge replaces water");
        check(light(open,14,0)>>>8!=0,"submerged light reaches water");
        check(red(light(open,11,36))>red(light(sealed,11,36))&&red(light(sealed,11,36))>0,"glass filters light");
        check(light(open,-3,0)==light(sealed,-3,0),"locality of gate change");
        var low=bake(key,false);
        check(low.lighting()==null&&low.walls().isEmpty(),"economy skips light atlas and facades");
        check(low.pixels().equals(r.pixels())&&low.rows().equals(r.rows()),"same shadows and traversal cues");
        System.out.println("Pass: lantern palettes, attenuation, gate transmission, shoreline, merged walls and economy bake.");
    }
}
