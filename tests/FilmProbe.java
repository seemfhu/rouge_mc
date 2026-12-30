package dev.skywake;

import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Test-only symbols for the 8-argument API. No tint, mistEnding or voyage controls. */
public final class FilmProbe {
    public static int opens,clears,frames,loading;
    public static boolean fail;
    public static float camera,age,progress;
    public static Vec3 anchor;
    public static void busy(boolean value){SkyClient.active=value;}
}
class SkyClient {
    static boolean active;
    static int hold;
    static double sceneAge;
}
class Deck {}
class Quality {enum Tier { FAST, BALANCED, ULTRA }}
class Projection {
    Projection(){FilmProbe.opens++;}
    void clear(){FilmProbe.clears++;}
    void draw(RenderLevelStageEvent event,float camera,float age,float progress,Vec3 at,
              boolean direct,Deck deck,Quality.Tier quality)throws java.io.IOException{
        if(FilmProbe.fail)throw new java.io.IOException("failed simulation");
        if(direct||deck!=null||quality!=Quality.Tier.BALANCED)throw new IllegalArgumentException("wrong movie");
        if(event==null){
            if(age<2.16f||progress>=0)throw new IllegalArgumentException("missing camera");
            FilmProbe.loading++;
        }
        if(progress>=0&&at==null)throw new IllegalArgumentException("missing landing");
        FilmProbe.progress=progress;FilmProbe.age=age;FilmProbe.camera=camera;
        FilmProbe.anchor=at;FilmProbe.frames++;
    }
}
