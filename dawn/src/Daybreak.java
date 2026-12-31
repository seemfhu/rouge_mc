package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static org.lwjgl.opengl.GL33C.*;

/** One coherent weather snapshot for both normal and TideFix deferred draws. */
final class Daybreak {
    static final TideCycle sky=new TideCycle();
    private static final float DURATION=Tides.seconds("sky.clearSeconds",4.8f,16f);
    private static final float SHADE=Tides.seconds("sky.darkness",.96f,1f);
    private static final float RANGE=Tides.seconds("sky.range",1f,1.6f);
    private static final float EXPOSURE=Tides.seconds("sky.brightness",1f,1.6f);
    private static final int STYLE=Tides.disabled("sky.blockBolt","softChannel")?2:
            Tides.disabled("sky.halo","plainChannel")?1:0;
    private static final int[][] locations=new int[6][4];
    private static float flash;
    private static boolean covered;
    private Daybreak(){}
    static void reset(){
        sky.reset();
        covered=false;flash=0;
    }
    static boolean court(VaultNet.Frame f){
        return f!=null && f.room()>=0 && f.room()<24 && Moon.storm(f.seed(),f.room()/3);
    }
    static void frame(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS)return;
        VaultNet.Frame f=FloorTide.scene();
        if(!court(f)){if(sky.active)reset();return;}
        var level=Minecraft.m_91087_().f_91073_;
        if(level==null){reset();return;}
        boolean blocked=FloorTide.pauseEffects();
        Battle leader=f.endless()>0?null:ThreatHud.current(f);
        update(f,leader,(level.m_46467_()+(double)event.getPartialTick())*.05,blocked,
                VaultAir.decorations()&&DepthCue.quality()!=DepthCue.Quality.OFF);
    }
    static void update(VaultNet.Frame f,Battle leader,double time,boolean blocked,boolean effects){
        if(!court(f)){reset();return;}
        float damage=f.phase()==Journey.Phase.COMPLETE.ordinal()?1:0;
        if(leader!=null && leader.leader()>=0 && leader.maxHp()>0)
            damage=1-leader.hp()/(float)leader.maxHp();
        boolean firstClear=!sky.endless&&f.endless()>0;
        sky.sample(f.seed(),f.origin(),f.endless(),time,blocked,damage,DURATION,SHADE);
        if(firstClear)Squall.silence();
        covered=blocked||!effects;
        flash=effects&&!covered&&!sky.endless?Squall.flash(sky.clock):0;
    }
    static boolean precipitate(boolean allowed,VaultNet.Frame f){
        return allowed&&f!=null&&f.endless()==0;
    }
    // Keep the ocean beyond the mesh, without re-enabling storm audio or the rain passes.
    static boolean coast(VaultNet.Frame f){
        return StormFront.active(f)||(f!=null&&f.endless()>0&&court(f)&&sky.active&&!covered&&!FloorTide.pauseEffects());
    }
    static float strikeTime(float original){return sky.active?sky.clock:original;}
    static float illuminate(float factor){
        return sky.active?(sky.endless||covered?0:factor*(.67f+.33f*sky.wet)):factor;
    }
    static int fog(int original,int tier){
        if(tier!=4||!sky.active||covered)return original;
        int dusk=blend(original,0x030819,sky.curtain*.82f);
        return blend(blend(dusk,0x9dd6ff,flash*.61f),0xd9e6de,sky.dawn*.88f);
    }
    private static int blend(int a,int b,float f){
        int color=0;
        for(int k=0;k<=16;k+=8)color|=Math.round((a>>k&255)*(1-f)+(b>>k&255)*f)<<k;
        return color;
    }
    // On every fresh link, including resource reloads and re-used program IDs.
    static int linked(int program,int slot){
        int[] loc=locations[slot];
        loc[0]=glGetUniformLocation(program,"Tempest");
        loc[1]=glGetUniformLocation(program,"SkyBreak");
        loc[2]=glGetUniformLocation(program,"Court");
        loc[3]=glGetUniformLocation(program,"StrikeClock");
        return program;
    }
    static void upload(int slot){
        int[] loc=locations[slot];
        boolean on=sky.active&&!covered;
        if(loc[0]>=0)glUniform4f(loc[0],on?sky.rain:0,on?sky.wet:0,on?sky.dawn:0,STYLE);
        if(loc[1]>=0)glUniform4f(loc[1],on?1:0,on?flash:0,on?sky.curtain:0,EXPOSURE);
        if(loc[2]>=0)glUniform4f(loc[2],Math.max(.68f,RANGE),sky.progress,0,0);
        if(loc[3]>=0)glUniform1f(loc[3],on?sky.clock:0);
    }
}
