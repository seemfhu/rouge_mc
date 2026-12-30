package io.embercrypt.client;

import dev.skywake.FilmProbe;
import io.embercrypt.VaultNet;
import io.embercrypt.VaultNet.PassageCue;
import static io.embercrypt.VaultNet.PassageCue.*;
import static io.embercrypt.client.TideTest.check;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.*;
import net.minecraftforge.network.simple.SimpleChannel;

public class HomecomingTest {
    private static final Minecraft mc=Minecraft.m_91087_();
    private static final RenderLevelStageEvent event=new RenderLevelStageEvent();
    private static final int node=23,origin=-8192;
    private static boolean loaded;
    private static double x=12.5;
    static void sound(int index,String name,float gain){
        var audio=mc.m_91106_();
        var played=(SimpleSoundInstance)audio.started.get(index);
        check(played.id.equals("skywake:"+name)&&played.volume==gain&&played.pitch==1,"wrong cue "+name);
        check(audio.started.size()==index+1&&audio.stopped.size()==index,"no sound overlap");
        if(index>0)check(audio.stopped.get(index-1)==audio.started.get(index-1),"stop only our own sound");
    }
    static FloorTide.Clip clip()throws Exception{
        var field=FloorTide.class.getDeclaredField("clip");field.setAccessible(true);
        return (FloorTide.Clip)field.get(null);
    }
    static void frame(FloorTide.Clip c){
        c.last=System.nanoTime()-100000000L;
        FloorTide.render(event);
    }
    static void start(int token,int mode){
        FloorTide.receive(new PassageCue(token,mode,node,origin),System.nanoTime());
    }
    public static void main(String[] args)throws Exception{
        System.setProperty("test.skywake","true");
        var channel=VaultNet.class.getDeclaredField("channel");channel.setAccessible(true);
        channel.set(null,new SimpleChannel());
        mc.f_91074_=new LocalPlayer(){
            public double m_20185_(){return x;}
            public double m_20186_(){return 74;}
            public double m_20189_(){return -63.5;}
        };
        mc.f_91073_=new ClientLevel(){
            public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(Registries.f_256858_,new ResourceLocation("embercrypt","vault"));}
        };
        for(int mode:new int[]{ENTRY,FLOOR,FAILURE}){
            start(mode,mode);frame(clip());start(mode,CANCEL);
            check(!FloorTide.active()&&FilmProbe.opens==0,"reserved for completed exits");
        }
        int token=91;SimpleChannel.last=null;
        start(token,VICTORY);
        var c=clip();
        for(int i=0;i<21;i++)frame(c);
        check(FilmProbe.opens==1&&FilmProbe.frames==21&&FilmProbe.camera==8&&SimpleChannel.last==null,"no early ACK");
        sound(0,"sail",.85f);
        frame(c);
        check(c.sent&&TideTest.lastAck()==token&&FilmProbe.age>=2.16f,"covered ACK");
        var loading=new ScreenEvent.Render.Pre(){
            public ReceivingLevelScreen getScreen(){return new ReceivingLevelScreen();}
        };
        c.last=System.nanoTime()-100000000L;
        FloorTide.bridge(loading);
        check(loading.isCanceled()&&FilmProbe.loading==1&&FilmProbe.progress<0,"movie survives the dimension loading screen");
        long deadline=c.expiry;
        start(token,ARRIVE);
        check(c.expiry>deadline,"renew destination timeout");
        deadline=c.expiry;start(token,ARRIVE);
        check(c.expiry==deadline,"duplicate packet doesn't extend timeout");
        for(int i=0;i<14;i++)frame(c);
        check(FilmProbe.progress<0&&c.readyFrames==0,"do not reveal outgoing world");
        sound(1,"waves",.58f);
        mc.f_91073_=new ClientLevel(){
            public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(Registries.f_256858_,new ResourceLocation("minecraft","overworld"));}
            public boolean m_46805_(BlockPos b){return loaded;}
        };
        loaded=true;for(int i=0;i<4;i++)frame(c);
        check(c.readyFrames==4&&FilmProbe.progress<0,"wait for five frames");
        loaded=false;frame(c);check(c.readyFrames==0,"chunk lost");
        loaded=true;for(int i=0;i<5;i++)frame(c);
        check(FilmProbe.progress==0&&FilmProbe.anchor.f_82479_==12.5,"actual destination coordinates");
        check(Math.abs(FilmProbe.camera-8-FilmProbe.age+2.16)<.001,"short camera path");
        sound(2,"guide",.78f);
        x+=1;frame(c);
        check(FilmProbe.anchor.f_82479_==12.5&&FilmProbe.progress>0,"impact remains world-locked");
        for(int i=0;i<18&&FloorTide.active();i++)frame(c);
        var audio=mc.m_91106_();
        check(!FloorTide.active()&&FilmProbe.clears==1&&audio.started.equals(audio.stopped),"cleanup");
        start(++token,VICTORY);frame(clip());
        FloorTide.skip(new InputEvent.Key(){
            public int getKey(){return 296;}public int getAction(){return 1;}
        });
        check(!FloorTide.active()&&TideTest.lastAck()==token&&audio.started.equals(audio.stopped),"skip stops film and cues");
        start(++token,VICTORY);frame(clip());
        FilmProbe.fail=true;frame(clip());
        check(clip().film==null&&clip().probed&&audio.started.equals(audio.stopped),"fallback after render failure");
        FilmProbe.fail=false;start(token,CANCEL);
        start(++token,VICTORY);
        audio.fail=true;frame(clip());check(clip().film!=null,"sound failure is independent of image");
        audio.fail=false;
        FilmProbe.busy(true);frame(clip());
        check(clip().film==null&&FilmProbe.opens==FilmProbe.clears,"do not take over a real voyage");
        start(token,CANCEL);
        System.out.println("Pass (Skywake 0.7 API doubles): victory only, short voyage, audio, level swap, stable landing, depth anchor, skip, conflict and fallback.");
    }
}
