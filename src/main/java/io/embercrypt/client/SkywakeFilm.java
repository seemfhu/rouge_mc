package io.embercrypt.client;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.fml.ModList;

/** Optional Skywake 0.10.0 short voyage. Render thread only. We own a separate
 * Projection, never SkyClient's voyage, movement controller or network channel. */
final class SkywakeFilm {
    private static final float COVER=2.16f;
    private final Object projection,tier;
    private final Method render,clear;
    private final Field active,hold,sceneAge;
    private final boolean mistEnding;
    private boolean closed;

    static SkywakeFilm open(){return open(false);}
    static SkywakeFilm openReturn(){return open(true);}
    private static SkywakeFilm open(boolean home){
        try{
            if(!ModList.get().isLoaded("skywake"))return null;
            return new SkywakeFilm(type("Projection"),type("Deck"),type("Quality$Tier"),type("SkyClient"),home);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){
            return null;
        }
    }
    private static Class<?> type(String name)throws ClassNotFoundException{
        return Class.forName("dev.skywake."+name,false,SkywakeFilm.class.getClassLoader());
    }
    private static <T extends AccessibleObject> T access(T member)throws IllegalAccessException{
        if(!member.trySetAccessible())throw new IllegalAccessException();
        return member;
    }
    SkywakeFilm(Class<?> renderer,Class<?> deck,Class<?> quality,Class<?> client,boolean home)
            throws ReflectiveOperationException {
        active=access(client.getDeclaredField("active"));
        hold=access(client.getDeclaredField("hold"));
        sceneAge=access(client.getDeclaredField("sceneAge"));
        if(busy())throw new IllegalStateException("Skywake voyage in progress");
        // Take one snapshot so changing Skywake's ending key mid-crossing cannot
        // change the normalized reveal clock or switch the depth source early.
        mistEnding=home&&access(client.getDeclaredField("mistEnding")).getBoolean(null);
        tier=access(quality.getDeclaredField("BALANCED")).get(null);
        render=access(renderer.getDeclaredMethod("draw",RenderLevelStageEvent.class,
            float.class,float.class,float.class,Vec3.class,boolean.class,deck,quality,boolean.class));
        clear=access(renderer.getDeclaredMethod("clear"));
        projection=access(renderer.getDeclaredConstructor()).newInstance();
        if(home){
            // Only Nether/End have animated tints in Skywake 0.10.0. Both
            // endpoints here are neutral, so the palette is constant.
            var tint=access(renderer.getDeclaredMethod("tint",ResourceLocation.class,ResourceLocation.class,float.class));
            tint.invoke(projection,new ResourceLocation("embercrypt","vault"),new ResourceLocation("minecraft","overworld"),1f);
        }
    }
    float revealSeconds(){return mistEnding?3.88f:1.70f;}
    private boolean busy()throws IllegalAccessException{
        return active.getBoolean(null)||hold.getInt(null)>0||sceneAge.getDouble(null)>0;
    }

    boolean draw(RenderLevelStageEvent event,float age,float reveal,Vec3 feet){
        // No camera or usable world depth on the loading screen.
        if(closed||event==null&&(age<COVER||reveal>=0))return false;
        try{
            if(busy()){close();return false;}
            float cameraAge=8f+Math.max(0f,age-COVER);
            render.invoke(projection,event,cameraAge,age,reveal,feet,false,null,tier,mistEnding);
            return true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException failed){
            close();
            return false;
        }
    }
    void close(){
        if(closed)return;
        closed=true;
        try{clear.invoke(projection);}
        catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
    }
}
