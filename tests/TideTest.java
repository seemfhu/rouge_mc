package io.embercrypt.client;

import java.util.*;
import java.io.IOException;
import io.embercrypt.Arena;
import io.embercrypt.Atlas;
import io.embercrypt.VaultNet;
import io.embercrypt.VaultNet.PassageCue;
import static io.embercrypt.VaultNet.PassageCue.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.player.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.*;
import net.minecraftforge.network.simple.SimpleChannel;
import static org.lwjgl.opengl.GL33C.*;

/** Renderer state transactions and client ordering using compile-only GL fixtures. */
public final class TideTest {
    static void check(boolean test,String desc){if(!test)throw new AssertionError(desc);}
    static float health=20;
    static final Vec3 pad=new Vec3(.5,109.08,-90.5);
    static final RenderLevelStageEvent event=new RenderLevelStageEvent();
    static final PassageCue departure=new PassageCue(7,FLOOR,3,0);
    static final PassageCue arrival=new PassageCue(7,ARRIVE,3,0);
    static void clips(){
        var late=new FloorTide.Clip(departure,0);
        check(late.accept(arrival)&&late.age==.82f&&late.reveal<0,"late floor begins under closed clouds");
        check(!new FloorTide.Clip(departure,0).accept(new PassageCue(7,ARRIVE,6,0)),"wrong destination refused");
        var c=new FloorTide.Clip(departure,0);
        c.cover();
        check(c.accept(new PassageCue(8,CANCEL,0,0))&&!c.arrived,"stale cancellation");
        check(c.accept(arrival),"floor arrival");
        c.step(50000000L,true,false);
        check(c.reveal<0,"one live terrain frame is insufficient");
        c.step(100000000L,true,false);
        check(c.reveal==0,"two stable live frames");
        c.step(1000000000L,true,true);
        check(c.reveal==0,"pause");
        c.step(2000000000L,true,false);
        check(c.reveal>0&&c.reveal<.11,"hitch clamp");
        for(int i=1;i<=9;i++)c.step(2000000000L+i*100000000L,true,false);
        check(c.reveal==1,"0.92s cloud reveal");
        for(int i=1;i<=60;i++)late.step(i*100000000L,false,false);
        check(late.reveal<0,"keep unmeshed chunks covered");
        for(int mode:new int[]{ENTRY,FLOOR,FAILURE}){
            var e=new FloorTide.Clip(new PassageCue(7,mode,3,0),0);
            for(int i=1;i<=9;i++)e.step(i*100000000L,true,false);
            e.cover();
            check(e.sent&&e.reveal<0&&e.accept(arrival),"covered destination wait");
            e.step(1000000000L,true,false);e.step(1100000000L,false,false);
            check(e.readyFrames==0&&e.reveal<0,"transient chunk loss");
            for(int i=12;i<=23;i++)e.step(i*100000000L,true,false);
            check(e.reveal==1&&e.film==null&&!e.probed&&e.coverSeconds()==.82f&&e.revealSeconds()==.92f,"short pixel curtain");
            check(!e.timedOut(11000000000L)&&e.timedOut(13000000000L),"deadline");
        }
        var v=new FloorTide.Clip(new PassageCue(7,VICTORY,3,0),0);
        for(int i=1;i<=22;i++)v.step(i*100000000L,true,false);
        v.cover();
        check(v.sent&&v.reveal<0&&v.accept(arrival),"return holds");
        for(int i=23;i<=32;i++)v.step(i*100000000L,true,false);
        check(v.reveal<0,"minimum voyage age");
        for(int i=33;i<=51;i++)v.step(i*100000000L,true,false);
        check(v.reveal==1,"fallback voyage end");
    }
    static int lastAck()throws Exception{
        var packet=SimpleChannel.last;
        var method=packet.getClass().getDeclaredMethod("token");method.setAccessible(true);
        return (Integer)method.invoke(packet);
    }
    static void terrain()throws Exception{
        var channel=VaultNet.class.getDeclaredField("channel");channel.setAccessible(true);
        channel.set(null,new SimpleChannel());
        var mc=Minecraft.m_91087_();
        Map<String,Block> blocks=new HashMap<>();
        BuiltInRegistries.f_256975_=id->blocks.computeIfAbsent(id.toString(),k->new Block());
        var world=new ClientLevel(){
            boolean loaded,air;
            int x,z=-91,rise;
            public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(net.minecraft.core.registries.Registries.f_256858_,new ResourceLocation("embercrypt","vault"));}
            public boolean m_46805_(BlockPos b){return loaded;}
            public BlockState m_8055_(BlockPos pos){
                check(loaded,"never inspect unloaded terrain");
                int dy=pos.m_123342_()-Arena.height(3);
                String name=air||x!=pos.m_123341_()||z!=pos.m_123343_()?"air":
                    dy<rise/2?"chiseled_stone_bricks":dy==rise/2?"stone":
                    dy==rise/2+1&&rise%2!=0?"dark_prismarine_slab":"air";
                Block block=blocks.computeIfAbsent("minecraft:"+name,k->new Block());
                return new BlockState(){
                    public boolean m_60795_(){return name.equals("air");}
                    public boolean m_60713_(Block other){return other==block;}
                };
            }
        };
        mc.f_91073_=world;
        var f=new VaultNet.Frame(3,0,0,0,0,0,0,0,0,0,0,0,0,0,0);
        var field=VaultNet.class.getDeclaredField("latest");field.setAccessible(true);field.set(null,f);
        var c=new FloorTide.Clip(departure,0);c.accept(arrival);
        check(!FloorTide.terrain(c,mc,pad),"unloaded");
        world.loaded=true;world.air=true;
        check(!FloorTide.terrain(c,mc,pad),"absent floor");
        world.air=false;
        mc.f_91060_=new LevelRenderer(){public boolean m_202430_(BlockPos p){return false;}};
        check(!FloorTide.terrain(c,mc,pad),"uncompiled");
        c.landAge=1.6f;
        check(FloorTide.terrain(c,mc,pad),"loaded pad fallback without mesh notification");
        world.loaded=false;check(!FloorTide.terrain(c,mc,pad),"never release absent chunks");
        world.loaded=true;
        mc.f_91060_=new LevelRenderer();
        check(FloorTide.terrain(c,mc,pad),"solid loaded landing");
        check(FloorTide.terrain(c,mc,new Vec3(.5,Arena.height(3)+1,-96.5)),"walked away from pad");
        // A replay has a shifted world origin, and a seeded hall drifts away
        // from the old central lane. Read its real pad rather than template Z.
        int seed=1,origin=-Atlas.EXPEDITION;
        while(seed<128&&Atlas.generate(seed,1).node(0).x()==0)seed++;
        var plan=Atlas.generate(seed,1);
        var hall=plan.node(0);
        world.x=hall.x();world.z=origin+hall.z()+5;
        var mapped=new VaultNet.Frame(3,0,0,0,0,0,0,0,0,0,0,0,origin,0,0).route(seed,0,1);
        field.set(null,null); // No new HUD data arrives until the transition is complete.
        for(int rise=0;rise<=4;rise++){
            var arrived=new PassageCue(65,ARRIVE,3,origin,world.x,world.z,rise);
            var floor=new FloorTide.Clip(new PassageCue(65,FLOOR,3,origin),0);
            var entry=new FloorTide.Clip(new PassageCue(65,ENTRY,-1,0),0);
            check(floor.accept(arrived)&&entry.accept(arrived),"mapped arrival");
            var landing=floor.landing;
            check(landing.f_82479_==world.x+.5&&landing.f_82481_==world.z+.5&&
                landing.f_82480_==Arena.height(3)+1.08+.5*rise,"absolute raised anchor");
            world.rise=(rise+1)%5;
            check(!FloorTide.terrain(floor,mc,landing),"stale terrace rejected");
            world.rise=rise;
            check(!FloorTide.terrain(floor,mc,pad)&&FloorTide.terrain(floor,mc,landing),"lift awaits real pad");
            check(!FloorTide.terrain(entry,mc,pad)&&FloorTide.terrain(entry,mc,landing),"entry awaits real pad");
        }
        var invalid=new FloorTide.Clip(new PassageCue(65,ENTRY,-1,0),0);
        check(!invalid.accept(new PassageCue(65,ARRIVE,3,origin,world.x,world.z,5)),"invalid rise");
        field.set(null,f);world.x=world.rise=0;world.z=-91;
        mc.f_91074_=new net.minecraft.client.player.LocalPlayer(){
            public float m_21223_(){return health;}
            public double m_20185_(){return .5;}
            public double m_20186_(){return 109;}
            public double m_20189_(){return -90.5;}
        };
        var endTick=new net.minecraftforge.event.TickEvent.ClientTickEvent();
        endTick.phase=net.minecraftforge.event.TickEvent.Phase.END;
        VaultView.tick(endTick);
        var oldFrame=new VaultNet.Frame(2,io.embercrypt.Journey.Phase.OPEN.ordinal(),0,0,0,0,0,0,0,0,0,0,0,0,0);
        field.set(null,oldFrame);
        FloorTide.receive(departure,System.nanoTime());
        check(FloorTide.blocking()&&!VaultView.ready(),"lift must freeze controls");
        var hud=new RenderGuiEvent.Pre();FloorTide.hud(hud);check(hud.isCanceled(),"no old HUD during lift");
        var hand=new RenderHandEvent();FloorTide.hand(hand);check(hand.isCanceled(),"hand hidden");
        var preEntities=new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}};
        var active=FloorTide.class.getDeclaredField("clip");active.setAccessible(true);
        var playing=(FloorTide.Clip)active.get(null);
        colourCopies=depthCopies=draws=0;SimpleChannel.last=null;
        FloorTide.render(preEntities);
        check(draws==0&&SimpleChannel.last==null,"no capture or ACK during terrain rendering");
        for(int i=0;i<9;i++){
            playing.last=System.nanoTime()-100_000_000L;
            FloorTide.render(event);
            if(i<8)check(SimpleChannel.last==null,"no ACK before the clouds close");
        }
        check(colourCopies==0&&depthCopies==0&&draws==9&&lastAck()==7,"cloud cover acknowledged without texture capture");
        var loading=new ScreenEvent.Render.Pre(){
            public net.minecraft.client.gui.screens.Screen getScreen(){
                return new net.minecraft.client.gui.screens.ReceivingLevelScreen();
            }
        };
        FloorTide.bridge(loading);
        check(loading.isCanceled()&&draws==10&&lastAck()==7,"reuse cloud layer on loading screen");
        FloorTide.receive(arrival,System.nanoTime());
        VaultView.tick(endTick);
        FloorTide.render(event);
        check(draws==11&&colourCopies==0&&lastAck()==7,"drawing over destination still holds server");
        field.set(null,f);VaultView.tick(endTick);
        Input keys=new Input();keys.f_108567_=1;keys.f_108572_=true;
        VaultView.movement(new MovementInputUpdateEvent(){public Input getInput(){return keys;}});
        check(keys.f_108567_==0&&!keys.f_108572_,"movement locked until reveal");
        for(int i=0;i<16&&FloorTide.active();i++){
            playing.last=System.nanoTime()-100_000_000L;
            FloorTide.render(event);
            if(i<10)check(FloorTide.blocking()&&lastAck()==7,"no early reveal ACK");
        }
        check(!FloorTide.active()&&lastAck()==-7&&live.isEmpty(),"reveal ACK only after last frame");
        var skip=new InputEvent.Key(){public int getAction(){return 1;}public int getKey(){return 296;}};
        FloorTide.receive(new PassageCue(72,FLOOR,3,0),System.nanoTime());
        FloorTide.skip(skip);
        check(!FloorTide.active()&&lastAck()==72,"early F7 only confirms coverage");
        FloorTide.receive(arrival,System.nanoTime());
        check(lastAck()==72,"foreign arrival ignored");
        FloorTide.receive(new PassageCue(72,ARRIVE,3,0),System.nanoTime());
        check(lastAck()==-72,"early F7 releases only on matching ARRIVE");
        FloorTide.receive(departure,System.nanoTime());
        FloorTide.receive(new PassageCue(7,CANCEL,3,0),System.nanoTime());
        check(!FloorTide.active()&&lastAck()==-72,"server cancellation without ACK");
        FloorTide.receive(new PassageCue(8,ENTRY,-1,0),System.nanoTime());
        check(FloorTide.blocking()&&!VaultView.ready(),"entry cover");
        keys.f_108567_=1;keys.f_108572_=true;
        VaultView.movement(new MovementInputUpdateEvent(){public Input getInput(){return keys;}});
        check(keys.f_108567_==0&&!keys.f_108572_,"blocking cinematic");
        FloorTide.receive(new PassageCue(8,ARRIVE,3,0),System.nanoTime());
        FloorTide.skip(skip);
        check(lastAck()==-8&&!FloorTide.active(),"F7 after arrival releases entry");
        FloorTide.receive(new PassageCue(9,FAILURE,-1,0),System.nanoTime());
        check(!FloorTide.blocking(),"death UI remains accessible");
        var menu=new ScreenEvent.Render.Pre();
        FloorTide.bridge(menu);check(!menu.isCanceled(),"never cover respawn buttons");
        FloorTide.receive(new PassageCue(9,ARRIVE,-1,0),System.nanoTime());
        check(FloorTide.active(),"instant respawn without room data");
        FloorTide.receive(new PassageCue(10,VICTORY,23,0),System.nanoTime());
        check(FloorTide.blocking(),"victory scene");
        var tick=new net.minecraftforge.event.TickEvent.ClientTickEvent();
        tick.phase=net.minecraftforge.event.TickEvent.Phase.START;
        FloorTide.tick(tick);
        FloorTide.receive(new PassageCue(10,ARRIVE,23,0),System.nanoTime());
        health=18;
        FloorTide.tick(tick);
        check(!FloorTide.active(),"unsafe landing skips return");
        transitions(active);
        // A skipped same-dimension replay cannot reopen the previous victory.
        var won=new VaultNet.Frame(23,io.embercrypt.Journey.Phase.COMPLETE.ordinal(),0,0,0,0,0,0,0,0,0,0,0,0,0);
        field.set(null,won);
        FloorTide.receive(new PassageCue(600,FLOOR,0,-Atlas.EXPEDITION),System.nanoTime());
        FloorTide.skip(skip);check(VaultNet.frame()==won&&lastAck()==600,"wait for replay commit");
        FloorTide.receive(new PassageCue(600,ARRIVE,0,-Atlas.EXPEDITION),System.nanoTime());
        check(VaultNet.frame()==null&&lastAck()==-600&&VaultView.ground()==Arena.height(0)+1,"retire old victory");
        FloorTide.receive(departure,System.nanoTime());
        FloorTide.logout(new ClientPlayerNetworkEvent.LoggingOut());
        check(!FloorTide.active(),"disconnect");
    }
    static class Canvas extends GuiGraphics {
        int draws,batch;
        final int[] top=new int[m_280182_()],bottom=new int[m_280182_()];
        public void m_286007_(Runnable lines){batch++;lines.run();}
        public void m_280509_(int x,int y,int right,int end,int rgba){
            check(x>=0&&y>=0&&right<=m_280182_()&&end<=m_280206_()&&right>x&&end>y,"clamped strips");
            draws++;
            for(int i=x;i<right;i++){
                if(y<=top[i])top[i]=Math.max(top[i],end);
                if(end>=m_280206_()-bottom[i])bottom[i]=Math.max(bottom[i],m_280206_()-y);
            }
        }
        boolean opaque(){
            for(int x=0;x<top.length;x++)if(top[x]+bottom[x]<m_280206_())return false;
            return true;
        }
    }
    static void transitions(java.lang.reflect.Field active)throws Exception{
        var closed=new Canvas();FloorTide.clouds(closed,400,240,1,.82f);
        var open=new Canvas();FloorTide.clouds(open,400,240,0,1.82f);
        check(closed.opaque()&&closed.draws<=1440&&closed.batch==1&&open.draws==0,"bounded cloud fallback");
        for(int path=-4;path<=5;path++){
            // -4 late generator, -3 no world events, -2 same-frame arrival,
            // -1 entry, 0 lift, 1-2 unused texture failures, 3-5 GL faults.
            failAt=Math.max(path,0);colourCopies=depthCopies=draws=0;
            int token=200+path;
            var outgoing=new PassageCue(token,path==-1?ENTRY:FLOOR,3,0);
            var incoming=new PassageCue(token,ARRIVE,3,0);
            SimpleChannel.last=null;
            FloorTide.receive(outgoing,System.nanoTime()-(path==-4?13_000_000_000L:0L));
            if(path==-4){
                FloorTide.render(event);
                check(lastAck()==token&&!FloorTide.active(),"late generator releases only the source");
            }else if(path!=-2){
                var first=(FloorTide.Clip)active.get(null);
                for(int i=0;i<9;i++){
                    check(FloorTide.bloomScale(System.nanoTime())==0,"no bloom during cover "+path);
                    first.last=System.nanoTime()-100_000_000L;
                    if(path!=-3)FloorTide.render(event);
                    var canvas=new Canvas();
                    FloorTide.hud(new RenderGuiEvent.Pre(){public GuiGraphics getGuiGraphics(){return canvas;}});
                    if(i<8)check(SimpleChannel.last==null,"no early cover "+path);
                    if(i==8)check(canvas.opaque()==(path==-3||path>=3),"only compatibility paths draw HUD clouds");
                }
                check(lastAck()==token&&FloorTide.active(),"first ACK only "+path);
            }
            FloorTide.receive(incoming,System.nanoTime());
            var playing=(FloorTide.Clip)active.get(null);
            check(playing!=null&&playing.arrived,"arrival retained "+path);
            int frames=0;
            while(FloorTide.active()&&frames<20){
                check(FloorTide.bloomScale(System.nanoTime())==0,"no bloom during reveal "+path);
                playing.last=System.nanoTime()-100_000_000L;
                if(path!=-3)FloorTide.render(event);
                var canvas=new Canvas();
                var gui=new RenderGuiEvent.Pre(){public GuiGraphics getGuiGraphics(){return canvas;}};
                FloorTide.hud(gui);
                if(FloorTide.active()){
                    check(gui.isCanceled()&&canvas.batch<=1,"veil hidden HUD once per frame");
                    check(SimpleChannel.last==null||lastAck()==token,"no early ACK on path "+path);
                }
                frames++;
            }
            check(FloorTide.bloomScale(System.nanoTime())==0,"clean handoff before lighting "+path);
            check(frames==12&&lastAck()==-token,"full clouds before ACK "+path);
            check(live.isEmpty()&&colourCopies==0&&depthCopies==0,"no leaks or captures "+path);
        }
        failAt=0;
    }
    static void surface()throws Exception{
        glUseProgram(3);glBindVertexArray(12);glDepthMask(true);
        glEnable(2884);glEnable(2929);
        glBlendFuncSeparate(770,771,1,0);glBlendEquationSeparate(32774,32774);
        for(int i=0;i<3;i++){glActiveTexture(33984+i);glBindTexture(3553,80+i);}
        glActiveTexture(33988);
        var before=Map.copyOf(state);var flags=Set.copyOf(enabled);
        for(int failure=0;failure<=5;failure++){
            colourCopies=depthCopies=draws=0;failAt=failure;
            boolean failed=false;
            try(var surface=new PortalSurface(FLOOR)){
                surface.draw(event,0,-1,pad);
                surface.draw(event,1,-1,pad);
                for(int i=0;i<6;i++)surface.draw(event,1+i*.1f,i*.19f,pad);
                check(colourCopies==0&&depthCopies==0&&draws==8,"all mist frames use no capture");
            }catch(IOException|IllegalStateException ex){failed=true;}
            check(failed==(failure>=3),"texture copy failures do not affect clouds");
            check(before.equals(state)&&flags.equals(enabled)&&live.isEmpty(),"restore GL on path "+failure);
        }
        failAt=0;colourCopies=depthCopies=0;
        try(var local=new PortalSurface(VICTORY)){
            local.draw(event,1,-1,pad);local.draw(null,2.5f,-1,null);
            local.draw(event,4,.51f,pad);
            check(colourCopies==0&&depthCopies==1,"built-in movie");
        }
        for(int mode:new int[]{ENTRY,FLOOR,FAILURE}){
            colourCopies=depthCopies=draws=0;
            try(var local=new PortalSurface(mode)){
                local.draw(event,.4f,-1,pad);local.draw(null,1,-1,null);
                local.draw(event,1.3f,.51f,pad);
                check(colourCopies==0&&depthCopies==0&&draws==3,"pure pixel mist needs no captures");
            }
        }
        check(before.equals(state)&&flags.equals(enabled)&&live.isEmpty(),"free GL after scenes");
    }
    public static void main(String[] args)throws Exception{
        clips();terrain();surface();
        System.out.println("Pass: seeded and legacy lifts, five terrace levels, stale HUD, replay reset, skipped render hooks, two-stage ACK, input lock, identical lift and entry clouds, victory, respawn, F7, GL rollback.");
    }
}
