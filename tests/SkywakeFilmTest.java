package io.embercrypt.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Private test doubles mirror the cinematic API only. No Skywake classes are on the test path. */
public class SkywakeFilmTest {
    private enum Tier { FAST, BALANCED }
    private static class Deck {}
    private static class Client {
        private static boolean active;
        private static boolean mistEnding=true;
        private static int hold;
        private static double sceneAge;
    }
    private static class Projection {
        private static int frames,clears;
        private static boolean fail,isMist;
        private static int palettes;
        private static float age,camera,reveal;
        private static Vec3 landing;
        private void tint(ResourceLocation from,ResourceLocation to,float progress){
            check("embercrypt:vault".equals(from.toString())&&"minecraft:overworld".equals(to.toString())
                   &&progress==1,"return palette");
            palettes++;
        }
        private void draw(RenderLevelStageEvent event,float lens,float elapsed,float progress,
                          Vec3 feet,boolean direct,Deck deck,Tier quality,boolean mist){
            check(!direct&&deck==null&&quality==Tier.BALANCED,"short cinematic");
            isMist=mist;
            camera=lens;age=elapsed;reveal=progress;landing=feet;
            if(fail)throw new IllegalStateException("unavailable shader");
            frames++;
        }
        private void clear(){clears++;}
    }
    private static SkywakeFilm open()throws Exception{
        return new SkywakeFilm(Projection.class,Deck.class,Tier.class,Client.class,false);
    }
    private static SkywakeFilm returnFilm()throws Exception{
        return new SkywakeFilm(Projection.class,Deck.class,Tier.class,Client.class,true);
    }
    private static void check(boolean ok,String test){if(!ok)throw new AssertionError(test);}

    public static void main(String[] args)throws Exception{
        check(SkywakeFilm.open()==null&&SkywakeFilm.openReturn()==null,"absent mod");
        var film=open();
        var event=new RenderLevelStageEvent();
        var feet=new Vec3(.5,97,5.5);
        check(!film.draw(null,1,-1,null)&&film.draw(event,0,-1,null),"start in world");
        check(Projection.camera==8f&&Projection.age==0,"skip long dolly");
        check(film.draw(null,2.16f,-1,null)&&film.draw(null,2.7f,-1,null),"opaque loading bridge");
        check(!film.draw(null,3.24f,0,feet)&&film.draw(event,3.24f,0,feet),"camera required for wave");
        check(Math.abs(Projection.camera-9.08f)<.001f&&Projection.landing==feet,"destination");
        check(film.draw(event,4.94f,1,feet)&&Projection.reveal==1&&Projection.frames==5,"final frame");
        check(!Projection.isMist&&film.revealSeconds()==1.7f&&Projection.palettes==0,"entry stays gold");
        film.close();film.close();
        check(!film.draw(event,0,-1,null)&&Projection.clears==1,"idempotent GL cleanup");
        film=open();
        Client.hold=1;
        check(!film.draw(event,1,-1,null)&&Projection.clears==2,"defer to pending voyage");
        Client.hold=0;
        Client.active=true;
        try{open();throw new AssertionError("double renderer");}catch(IllegalStateException expected){}
        Client.active=false;
        Client.sceneAge=.2;
        try{open();throw new AssertionError("preview still fading");}catch(IllegalStateException expected){}
        Client.sceneAge=0;
        film=open();
        Projection.fail=true;
        check(!film.draw(event,0,-1,null)&&Projection.clears==3,"shader failure cleanup");
        Projection.fail=false;
        film=returnFilm();
        Client.mistEnding=false;
        check(film.draw(event,0,-1,null)&&film.draw(null,2.16f,-1,null),"homeward cover");
        check(film.revealSeconds()==3.88f&&Projection.palettes==1,"snapshot native ending");
        for(float elapsed:new float[]{0,1.72f,1.93f,3.88f})
            check(film.draw(event,3.24f+elapsed,elapsed/film.revealSeconds(),feet)
                &&Projection.isMist&&Projection.landing==feet,"mist arrival");
        film.close();
        film=returnFilm();
        check(film.revealSeconds()==1.70f&&film.draw(event,3.24f,0,feet)&&!Projection.isMist,"gold return");
        Projection.fail=true;
        check(!film.draw(event,3.4f,.1f,feet)&&Projection.clears==5,"homeward failure cleanup");
        System.out.println("Pass (Skywake adapter doubles): optional loading, entry, both homeward endings, concurrent previews and cleanup.");
    }
}
