package io.embercrypt;

import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import static java.lang.Math.*;

public class ClientTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static class Hero extends RuntimeTest.Local {
        double x=.5,z=5.5,vx,vz,acceleration=.098;
        public double m_20185_(){return x;}
        public double m_20189_(){return z;}
        public double m_20186_(){return 97;}
        public void step(){
            Input i=new Input();
            VaultView.movement(new MovementInputUpdateEvent(){public Input getInput(){return i;}});
            double a=toRadians(yaw);
            vx+=acceleration*(-sin(a)*i.f_108567_+cos(a)*i.f_108566_);
            vz+=acceleration*(cos(a)*i.f_108567_+sin(a)*i.f_108566_);
            x+=vx;z+=vz;vx*=.546;vz*=.546;
        }
    }
    static class Terrain extends ClientLevel {
        public ResourceKey<Level> m_46472_(){return RuntimeTest.vault.id;}
        public BlockState m_8055_(BlockPos pos){
            int x=pos.m_123341_(),y=pos.m_123342_(),z=pos.m_123343_();
            boolean ground=y==96&&abs(x)<=8&&abs(z)<=8;
            boolean pillar=x==0&&z==1&&y>=97&&y<=99;
            return new BlockState(){public boolean m_60795_(){return !ground&&!pillar;}};
        }
    }
    static double u=.18,v=.14;
    static void press(Hero p,double x,double z,boolean expected){
        VaultView.anchor(p.x,98.16,p.z);
        var cam=new Navigation.Camera(p.x,98.16,p.z,VaultView.halfHeight(),VaultView.aspect());
        var target=cam.project(x,97,z);
        check(abs(target.x())<1&&abs(target.z())<1);
        check(VaultView.pointer((target.x()-u)*800,(target.z()-v)*450)==expected);
        if(expected){u=target.x();v=target.z();}
        var e=new InputEvent.MouseButton.Pre(){public int getAction(){return 1;}};
        VaultView.mouse(e);check(e.isCanceled()==expected);
    }
    static class Canvas extends GuiGraphics{
        int boxes,labels,icons;
        public void m_280411_(net.minecraft.resources.ResourceLocation key,int x,int y,int w,int h,float u,float v,int rw,int rh,int tw,int th){
            check(u>=0&&v>=0&&u+rw<=tw&&v+rh<=th&&w>0&&h>0);icons++;
        }
        public void m_280509_(int x,int y,int r,int b,int c){check(x<r&&y<b);boxes++;}
        public int m_280488_(net.minecraft.client.gui.Font f,String s,int x,int y,int c){labels++;return 0;}
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(new String[0]);
        var mc=Minecraft.m_91087_();var p=new Hero();mc.f_91074_=p;
        mc.f_91073_=new Terrain();
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        VaultView.tick(tick);
        press(p,.5,-4.5,true);
        for(int i=0;i<120;i++){
            p.step();
            check(!(p.x>-.30&&p.x<1.30&&p.z>.70&&p.z<2.30));
        }
        check(hypot(p.x-.5,p.z+4.5)<.23);
        double x=p.x,z=p.z;
        press(p,10.5,-4.5,true);
        for(int i=0;i<30;i++)p.step();
        check(hypot(p.x-x,p.z-z)<.01);
        mc.f_91080_=new Screen();press(p,2.5,-4,false);mc.f_91080_=null;
        var field=VaultNet.class.getDeclaredField("latest");field.setAccessible(true);
        field.set(null,new VaultNet.Frame(2,2,18,3,0,0x321,0,0,0,0,0,6,0,0,0));
        var g=new Canvas();VaultView.draw(new RenderGuiEvent.Post(){public GuiGraphics getGuiGraphics(){return g;}});
        check(g.icons==3&&g.labels>=14&&g.boxes>=10);
        VaultNet.clear();
        Class.forName("io.embercrypt.mixin.VaultMouse");
        var pier=new Hero();pier.z=MoonCity.ENTRY_Z+.5;pier.acceleration=.245;
        mc.f_91074_=pier;
        mc.f_91073_=new Terrain(){
            @Override public BlockState m_8055_(BlockPos pos){
                return new BlockState(){public boolean m_60795_(){return pos.m_123342_()!=96;}};
            }
        };
        var first=new VaultNet.Frame(0,Journey.Phase.READY.ordinal(),0,0,0,0,0,0,0,0,0,0,0,
                0,0,0,0,0,CombatStats.EMPTY,Skill.Panel.EMPTY,0,0,0).route(0x82ed6210,Moon.SOUTH,1);
        field.set(null,first);u=.18;v=.14;
        for(int i=0;i<80;i++){VaultView.tick(tick);pier.step();}
        check(first.atEntry()&&first.hunt()==0&&pier.z==14.5);
        press(pier,.5,5.5,true);
        VaultView.mouse(new InputEvent.MouseButton.Pre(){public int getAction(){return 0;}});
        for(int i=0;i<44;i++){VaultView.tick(tick);pier.step();}
        check(pier.z<7.9&&pier.z>4&&Math.abs(pier.x-.5)<.3);
        VaultNet.clear();
        System.out.println("Pass (test doubles): pointer to floor, walk around pillar with inertia, reject void, menu pass-through and relic HUD draw calls.");
    }
}
