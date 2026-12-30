package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import io.embercrypt.VaultNet.*;
import java.nio.file.*;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.InputEvent;
import static io.embercrypt.VaultNet.ImpactKind.*;
import static io.embercrypt.client.ShakeSettings.Strength.*;
import static java.lang.Math.*;

public final class ImpactShakeTest {
    private static final Frame fight=WaterHudTest.frame(0,1,0);
    private static final Camera base=new Camera(.5,98.16,.5,9.5,16d/9);
    private static final ShakeSettings defaults=ShakeSettings.DEFAULT;
    private static ArrayDeque<ImpactCue> inbox;
    private static void check(boolean condition,String text){if(!condition)throw new AssertionError(text);}
    private static void near(double a,double b){check(abs(a-b)<1e-7,"expected "+b+" got "+a);}
    private static void add(ImpactKind kind,int angle){
        inbox.add(new ImpactCue(fight.origin(),fight.seed(),fight.room(),fight.node(),kind,angle));
    }
    private static double px(Camera view,Camera anchor){
        var projected=view.project(anchor.x(),anchor.y(),anchor.z());
        return hypot(projected.x()*anchor.aspect(),projected.z())*540;
    }
    private static void curves(){
        for(double height:new double[]{4.5,9.5,15})for(double aspect:new double[]{.75,16d/9,3}){
            var ref=new Camera(2,100,-29000000,height,aspect);
            double prev=0;
            for(var kind:ImpactKind.values()){
                for(int angle=0;angle<256;angle+=7){
                    var shake=new ImpactShake();
                    add(kind,angle);
                    var view=shake.frame(ref,fight,defaults,0);
                    check(view.halfHeight()==height&&view.aspect()==aspect,"zoom unchanged");
                    var projected=view.project(3.4,96.5,ref.z()+2.3);
                    var picked=view.ray(projected.x(),projected.z(),96.5);
                    near(picked.x(),3.4);near(picked.z(),ref.z()+2.3);
                    double peak=px(view,ref);
                    if(angle==0){check(peak>prev,"preset strength order");prev=peak;}
                    var recoil=shake.frame(ref,fight,defaults,45_000_000L);
                    check(px(recoil,ref)<peak&&px(recoil,ref)>0,"recoil is damped");
                    for(int ms=0;ms<230;ms+=3)
                        check(px(shake.frame(ref,fight,defaults,ms*1_000_000L),ref)<=peak+.00001,"no drift");
                    check(shake.frame(ref,fight,defaults,230_000_000L)==ref,"return to stable anchor");
                }
            }
        }
        var s=new ImpactShake();
        add(STRIKE,0);var out=s.frame(base,fight,defaults,0);
        add(HURT,0);var in=s.frame(base,fight,defaults,1);
        check(out.x()>base.x()&&in.x()<base.x(),"attack and hit kick in opposing directions");
        add(BOSS,0);add(STRIKE,12);
        near(px(s.frame(base,fight,defaults,2),base),7.2);
        check(inbox.isEmpty(),"one render drains the burst");
    }
    private static void repeats(){
        check(defaults.continuous()&&defaults.minIntervalMs()==0&&defaults.strength()==NORMAL,"defaults");
        var s=new ImpactShake();
        for(int i=0;i<500;i++){
            add(CRIT,i&255);
            var view=s.frame(base,fight,defaults,i*50_000_000L);
            near(px(view,base),5.4);
        }
        check(s.frame(base,fight,defaults,26_000_000_000L)==base,"no delayed backlog");
        var limited=new ShakeSettings(NORMAL,true,150);
        for(int i=0;i<=9;i++){
            add(LIGHT,0);
            var view=s.frame(base,fight,limited,27_000_000_000L+i*50_000_000L);
            check((px(view,base)>1.6)==(i%3==0),"exact 150ms interval");
        }
        var single=new ShakeSettings(NORMAL,false,0);
        for(int i=0;i<=9;i++){
            add(LIGHT,0);
            var view=s.frame(base,fight,single,28_000_000_000L+i*50_000_000L);
            if(i>=2)check(view==base,"first hit only, no delayed repeats");
        }
        add(BOSS,0);
        near(px(s.frame(base,fight,new ShakeSettings(STRONG,false,0),28_670_000_000L),base),10);
        add(HEAVY,0);
        check(s.frame(base,fight,new ShakeSettings(OFF,true,0),28_680_000_000L)==base&&inbox.isEmpty(),"disable");
        add(CRIT,0);
        near(px(s.frame(base,fight,new ShakeSettings(SOFT,true,0),28_690_000_000L),base),2.7);
        var other=fight.route(fight.seed(),Moon.EAST,0);
        add(BOSS,0);
        check(s.frame(base,other,defaults,28_700_000_000L)==base,"other gate, same template");
        check(s.frame(base,fight,defaults,28_710_000_000L)==base,"no return replay");
    }
    private static void key(int modifiers){
        VaultView.key(new InputEvent.Key(){
            public int getAction(){return 1;}
            public int getKey(){return 299;}
            public int getModifiers(){return modifiers;}
        });
    }
    private static void client()throws Exception{
        RuntimeTest.main(new String[0]);
        var mc=Minecraft.m_91087_();
        var player=mc.f_91074_;
        mc.f_91073_=new ClientLevel(){
            public ResourceKey<Level> m_46472_(){
                return ResourceKey.m_135785_(null,new ResourceLocation("embercrypt","vault"));
            }
            public BlockState m_8055_(BlockPos pos){
                return new BlockState(){public boolean m_60795_(){return pos.m_123342_()!=VaultView.ground()-1;}};
            }
        };
        WaterHudTest.set("latest",fight);
        Path file=ShakeSettings.file();
        Files.deleteIfExists(file);
        ImpactShake.load();
        check(Files.exists(file)&&defaults.equals(ShakeSettings.load(file)),"config created");
        key(1);
        check(new ShakeSettings(NORMAL,false,0).equals(ShakeSettings.load(file)),"Shift+F10 persists separately");
        key(0);check(new ShakeSettings(SOFT,false,0).equals(ShakeSettings.load(file)),"F10 only changes intensity");
        key(0);add(BOSS,0);
        check(ImpactShake.apply(base,player,10)==base,"off resets");
        Files.writeString(file,"strength=bad\ncontinuous=true\nminIntervalMs=7000\n");
        check(ShakeSettings.load(file).equals(new ShakeSettings(NORMAL,true,5000)),"config range");
        defaults.save(file);ImpactShake.load();
        add(BOSS,0);
        var visible=VaultView.follow(player,base.x(),base.y(),base.z());
        check(visible==VaultView.projection()&&px(visible,base)>7,"shared world and label projection");
        VaultView.u=.12;VaultView.v=.05;
        var field=VaultView.class.getDeclaredField("steady");field.setAccessible(true);
        check(base.equals(field.get(null))||px((Camera)field.get(null),base)==0,"stable drag anchor");
        var hit=VaultView.class.getDeclaredMethod("hit",Camera.class);hit.setAccessible(true);
        var click=(Navigation.Point)hit.invoke(null,visible);
        var hold=(Navigation.Point)hit.invoke(null,field.get(null));
        near(hold.distance(((Camera)field.get(null)).ray(.12,.05,VaultView.ground())),0);
        check(hold.distance(click)>.01,"click follows visible tile, drag does not chase kick");
        mc.f_91080_=new PauseScreen();add(CRIT,64);
        check(ImpactShake.apply(base,player,100)==base&&inbox.isEmpty(),"menu clears");
        mc.f_91080_=null;
        add(CRIT,64);WaterHudTest.set("latest",WaterHudTest.frame(19,1,0));
        check(ImpactShake.apply(base,player,101)==base,"draft hides");
        WaterHudTest.set("latest",fight);
        add(CRIT,0);VaultView.beginPassage();
        check(ImpactShake.apply(base,player,102)==base,"passage clears");
        add(CRIT,0);VaultNet.clear();check(inbox.isEmpty(),"disconnect clears");
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        var field=VaultNet.class.getDeclaredField("impacts");field.setAccessible(true);
        inbox=(ArrayDeque<ImpactCue>)field.get(null);
        curves();repeats();client();
        System.out.println("Pass: camera impulse direction, zoom, depth-plane inverse, grouped bursts, continuous hits, optional interval, hotkeys, config, cursor alignment, transitions and cleanup.");
    }
}
