package io.embercrypt.client;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.fml.ModList;

/** A private fixed-camera projection for the journey home. Skywake retains its
 * own settings, voyage state, item handling and network channel. Render thread only. */
final class SkywakeFilm {
    private static final System.Logger LOG=System.getLogger("embercrypt.passage");
    static final float COVER=2.16f;
    private final Object projection,tier;
    private final Method render,clear;
    private final Field active,hold,sceneAge;
    private final boolean classic,mistEnding;
    private boolean closed,started,muted,guided;
    private float nextWaves=2.64f;
    private SimpleSoundInstance playing;

    static SkywakeFilm openReturn(){
        try{
            if(!ModList.get().isLoaded("skywake"))return null;
            return new SkywakeFilm(type("Projection"),type("Deck"),type("Quality$Tier"),type("SkyClient"));
        }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){
            LOG.log(System.Logger.Level.WARNING,"Skywake return projection unavailable",unavailable);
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
    private static Method movie(Class<?> renderer,Class<?> deck,Class<?> quality)throws ReflectiveOperationException{
        // Probe draw first. The 0.7 API has neither a tint method nor a mistEnding field.
        try{
            return access(renderer.getDeclaredMethod("draw",RenderLevelStageEvent.class,
                float.class,float.class,float.class,Vec3.class,boolean.class,deck,quality,boolean.class));
        }catch(NoSuchMethodException older){
            return access(renderer.getDeclaredMethod("draw",RenderLevelStageEvent.class,
                float.class,float.class,float.class,Vec3.class,boolean.class,deck,quality));
        }
    }
    SkywakeFilm(Class<?> renderer,Class<?> deck,Class<?> quality,Class<?> client)
            throws ReflectiveOperationException {
        render=movie(renderer,deck,quality);
        classic=render.getParameterCount()==8;
        active=access(client.getDeclaredField("active"));
        hold=access(client.getDeclaredField("hold"));
        sceneAge=access(client.getDeclaredField("sceneAge"));
        if(busy())throw new IllegalStateException("Skywake voyage in progress");
        // Snapshot once so an ending key change cannot switch the reveal clock mid-flight.
        mistEnding=!classic&&access(client.getDeclaredField("mistEnding")).getBoolean(null);
        tier=access(quality.getDeclaredField("BALANCED")).get(null);
        clear=access(renderer.getDeclaredMethod("clear"));
        projection=access(renderer.getDeclaredConstructor()).newInstance();
        if(!classic){
            try{
                var tint=access(renderer.getDeclaredMethod("tint",ResourceLocation.class,ResourceLocation.class,float.class));
                tint.invoke(projection,new ResourceLocation("embercrypt","vault"),new ResourceLocation("minecraft","overworld"),1f);
            }catch(ReflectiveOperationException|LinkageError|RuntimeException failure){
                close();throw failure;
            }
        }
    }
    float revealSeconds(){return mistEnding?3.88f:1.70f;}
    private boolean busy()throws IllegalAccessException{
        return active.getBoolean(null)||hold.getInt(null)>0||sceneAge.getDouble(null)>0;
    }
    // Projection draws only the film. Own just the three short sound cues from
    // the installed 0.7 pack, so F7 can stop them without stopping a real voyage.
    private void stopSound(){
        var previous=playing;playing=null;
        if(previous==null)return;
        try{Minecraft.m_91087_().m_91106_().m_120399_(previous);}
        catch(RuntimeException|LinkageError ignored){muted=true;}
    }
    private void sound(String id,float volume){
        stopSound();
        if(muted)return;
        try{
            var effect=SoundEvent.m_262824_(new ResourceLocation("skywake",id));
            playing=SimpleSoundInstance.m_119755_(effect,1f,volume);
            Minecraft.m_91087_().m_91106_().m_120367_(playing);
        }catch(RuntimeException|LinkageError unavailable){
            muted=true;stopSound();
        }
    }
    private void audio(float age,float reveal){
        if(guided||muted)return;
        if(reveal>=0){
            guided=true;sound("guide",.78f);
        }else if(age>=nextWaves){
            nextWaves=age+6.55f;sound("waves",.58f);
        }else if(!started&&age<COVER)sound("sail",.85f);
    }
    boolean draw(RenderLevelStageEvent event,float age,float reveal,Vec3 feet){
        // Only a fully opaque film can run without a world camera.
        if(closed||event==null&&(age<COVER||reveal>=0))return false;
        try{
            if(busy()){close();return false;}
            float cameraAge=8f+Math.max(0f,age-COVER);
            if(classic){
                render.invoke(projection,event,cameraAge,age,reveal,feet,false,null,tier);
                audio(age,reveal);
            }else render.invoke(projection,event,cameraAge,age,reveal,feet,false,null,tier,mistEnding);
            if(!started){
                LOG.log(System.Logger.Level.INFO,"Skywake return voyage · "+(classic?"0.7 fixed camera":"0.10 "+(mistEnding?"mist":"gold")));
                started=true;
            }
            return true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException failed){
            LOG.log(System.Logger.Level.WARNING,"Skywake return frame failed",failed);
            close();return false;
        }
    }
    void close(){
        if(closed)return;
        closed=true;stopSound();
        try{clear.invoke(projection);}
        catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
    }
}
