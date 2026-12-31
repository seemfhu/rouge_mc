package io.embercrypt.client;
import io.embercrypt.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static net.minecraftforge.client.event.RenderLevelStageEvent.Stage.*;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL33C;
import static org.lwjgl.opengl.GL33C.*;

class FloorTide {static VaultNet.Frame f;static boolean paused;static VaultNet.Frame scene(){return f;}static boolean pauseEffects(){return paused;}}
class VaultAir {static boolean decorations(){return true;}}
class VaultView {
 static boolean active(){return true;}
 static int ground(){return Arena.height(FloorTide.f.room())+1;}
 static Navigation.Camera projection(){var at=FloorTide.f.atlas().node(6);return new Navigation.Camera(at.x(),ground(),FloorTide.f.origin()+at.z(),15,1.77);}
}
class QuayRise {static float shift(int x,int z){return 0;}}
class DepthCue {
 enum Quality {LOW,BALANCED,HIGH,OFF;boolean lit(){return this==HIGH||this==BALANCED;}}
 enum Mode { ON,OFF }
 static Quality quality(){return Quality.HIGH;}
 static Mode setting(){return Mode.ON;}
}
class Tides{
 static boolean disabled(String k,String prop){return k.endsWith("Sound")||k.endsWith("thunder");}
 static String paint(String f){return f;}
 static float seconds(String key,float fallback,float b){return fallback;}
}
class PortalSurface{
 static boolean mainTarget(com.mojang.blaze3d.pipeline.RenderTarget rt){return read==rt.f_83920_&&draw==rt.f_83920_;}
 static String resource(String f)throws java.io.IOException{
   try(var in=PortalSurface.class.getResourceAsStream("/assets/embercrypt/shaders/passage/"+f)){return new String(in.readAllBytes());}
 }
 static int link(String v,String f){if(!v.contains("main(")||!f.contains("main("))throw new AssertionError();return 5;}
 static class State {public void close(){}}
}
public class Replay extends RenderLevelStageEvent {
 Stage stage;int tick; Camera camera=new Camera();
 PoseStack pose=new PoseStack(); Matrix4f projection=new Matrix4f();
 public Camera getCamera(){return camera;}
 public int getRenderTick(){return tick;}
 public Stage getStage(){return stage;}
 public Matrix4f getProjectionMatrix(){return projection;}
 public PoseStack getPoseStack(){return pose;}
 void at(Stage s){
   stage=s;projection.v=s==AFTER_LEVEL?9:2;
   pose.m_85850_().m_252922_().v=s==AFTER_LEVEL?13:3;
   TideWindow.render(this);
   StormFront.render(this);
   if(s==AFTER_CUTOUT_BLOCKS)StormFront.active(FloorTide.f);
 }
 int count(String key)throws Exception{return (int)readField(key);}
 Object readField(String key)throws Exception{var f=RenderTrace.class.getDeclaredField(key);f.setAccessible(true);return f.get(null);}
 static void check(boolean x,String msg){if(!x)throw new AssertionError(msg);}
 void scenario(int room,String mode)throws Exception{
    boolean weather=room==14;
    int seed=Moon.EXPEDITION|789;
    FloorTide.f=new VaultNet.Frame(room,Journey.Phase.OPEN.ordinal(),0,weather?5:0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,null,null,0,0,0,0,0,null,seed,6,-1);
    Minecraft.m_91087_().f_91080_=mode.equals("menu")?new Screen():null;
    int gates=count("gateCalls"),r=count("rain"),d=count("drops"),fog=count("front"),ph=count("phases");
    tick++;
    GL33C.matrix=-100;read=draw=7;depth=33;
    at(AFTER_SKY);at(AFTER_CUTOUT_BLOCKS);
    if(weather){check("submitted".equals(readField("fog")),"fog overwritten");check(count("front")==fog+1&&count("phases")==ph+1,"early repeat");}
    if(!mode.equals("none")){
        if(!mode.equals("normal"))read=9;
        if(mode.equals("draw")){read=7;draw=11;}
        at(AFTER_TRIPWIRE_BLOCKS);at(AFTER_TRIPWIRE_BLOCKS);
        if(!mode.equals("normal"))check(count("gateCalls")==gates&&count("rain")==r,"unsafe target consumed");
    }
    read=draw=7;
    if(mode.equals("blocked"))read=8;
    if(mode.equals("switch"))tick++;
    if(mode.equals("pause"))FloorTide.paused=true;
    if(mode.equals("depth"))depth=55;
    if(mode.equals("camera"))camera=new Camera();
    if(mode.equals("reset"))LatePass.resetAll();
    if(mode.equals("world"))Minecraft.m_91087_().f_91073_=new net.minecraft.client.multiplayer.ClientLevel();
    at(AFTER_LEVEL);at(AFTER_LEVEL);FloorTide.paused=false;
    boolean ok="normal read draw none menu".contains(mode);
    int expect=ok?1:0;
    String where=room+" "+mode;
    check(count("gateCalls")==gates+(weather?0:expect),where+" gate "+readField("gate"));
    check(count("rain")==r+(weather?expect:0),where+" storm "+readField("weather"));
    check(count("drops")==d+(weather&&!mode.equals("menu")?expect:0),where+" glass "+readField("lens"));
    if(ok)check(matrix==6,where+" matrix "+matrix);
 }
 public static void main(String[] args)throws Exception{
   var replay=new Replay();int n=0;
   for(int room:new int[]{2,5,8,11,14})for(String mode:"normal read draw none blocked switch pause depth camera reset world menu".split(" ")){replay.scenario(room,mode);n++;}
   System.out.println("PASS actual render subscribers + simulated world, events and GL, "+n+" scenarios "+LatePass.summary());
 }
}
