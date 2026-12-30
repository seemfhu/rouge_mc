package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static io.embercrypt.client.DepthCue.Quality.*;
import static org.lwjgl.opengl.GL33C.*;

public final class VistaTest {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static void clipping(){
        int dim=MoonVista.cells(15)*MoonVista.cells(15*21./9);
        check(dim<=40,"bounded lattice at max zoom, ultrawide");
        for(int tier=0;tier<8;tier++){
            var map=Atlas.generate(0x82ed0418,tier);
            int deck=Arena.height(3*tier);
            for(int origin:new int[]{0,-28_000_007,28_001_237}){
                int center=origin+map.node(Moon.BOSS).z();
                var inner=new Camera(.5,deck+2.16,center+.5,15.,16./9);
                var outer=new Camera(-46.5,deck+2.16,center+.5,13.5,16./9);
                check(!MoonVista.coastVisible(inner,center,deck),"skip lake");
                check(MoonVista.coastVisible(outer,center,deck),"see west shore");
                check(MoonVista.coastVisible(new Camera(40,deck+2.16,center+37,9.5,16./9),center,deck),"cut corner");
            }
        }
    }
    public static void main(String[] args)throws Exception{
        clipping();
        var mc=Minecraft.m_91087_();
        var level=new LagoonTest.City();
        mc.f_91073_=level;mc.f_91074_=new LocalPlayer();
        var event=new RenderLevelStageEvent(){
            public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}
        };
        int origin=-28_000_007;
        var f=new VaultNet.Frame(6,1,0,0,0,0,0,0,0,0,0,0,origin,0,0).route(0x82ed0418,Moon.WEST,0);
        int center=origin+f.atlas().node(Moon.BOSS).z(),deck=Arena.height(f.room());
        var camera=new Camera(-46.5,deck+2.16,center+.5,13.5,16./9);
        var rt=BloomTest.target(1280,720);
        BloomTest.start();glDepthFunc(513);glDisable(2929);
        var saved=Map.copyOf(state);var flags=Set.copyOf(enabled);
        try(var sky=new MoonVista()){
            check(!sky.draw(event,f,camera,OFF),"quality disabled");
            check(!sky.draw(event,f,null,BALANCED),"no camera");
            check(!sky.draw(event,f,new Camera(.5,deck+2.16,center+.5,15.,16./9),HIGH),"inland");
            glEnable(3089);check(!sky.draw(event,f,camera,BALANCED),"scissor");glDisable(3089);
            glBindFramebuffer(36160,6);
            check(!sky.draw(event,f,camera,HIGH),"custom framebuffer");glBindFramebuffer(36160,17);
            rt.f_83919_=false;check(!sky.draw(event,f,camera,HIGH),"no depth");rt.f_83919_=true;
            check(live.isEmpty()&&draws==0,"early return");
            check(sky.draw(event,f,camera,BALANCED)&&draws==1&&live.size()==2,"one draw, shader and VAO");
            int gen=serial;
            check(sky.draw(event,f,camera,LOW)&&sky.draw(event,f,camera,HIGH)&&draws==3,"reuse for all settings");
            check(gen==serial&&depthCopies==0&&colourCopies==0&&allocations==0,"no additional targets");
            check(saved.equals(state)&&flags.equals(enabled),"GL state restored");
        }
        for(int fault:new int[]{3,4,5}){
            failAt=fault;boolean caught=false;
            try(var sky=new MoonVista()){sky.draw(event,f,camera,HIGH);}
            catch(IOException|IllegalStateException ex){caught=true;}
            check(caught&&live.isEmpty()&&saved.equals(state)&&flags.equals(enabled),"rollback "+fault);
        }
        failAt=draws=0;
        WaterHudTest.set("latest",f);
        VaultView.anchor(camera.x(),camera.y(),camera.z());
        MoonVista.render(new RenderLevelStageEvent());
        check(draws==0,"skip after-level pass");
        FloorTide.receive(new VaultNet.PassageCue(42,VaultNet.PassageCue.FLOOR,9,origin),System.nanoTime());
        MoonVista.render(event);FloorTide.logout(null);
        check(draws==0,"skip during clouds");
        MoonVista.render(event);check(draws==1,"render near edge");
        level.vault=false;MoonVista.render(event);
        check(live.isEmpty(),"release on exit");
        VaultNet.clear();MoonVista.logout(null);
        System.out.println("Pass: eight vista bounds, far coordinates, coastal culling, one draw, zero target copies, GL restoration and exit.");
    }
}
