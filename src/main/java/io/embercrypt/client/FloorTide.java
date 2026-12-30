package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Ground;
import io.embercrypt.Journey;
import io.embercrypt.Navigation.Surface;
import net.minecraft.client.gui.GuiGraphics;
import io.embercrypt.VaultNet;
import io.embercrypt.VaultNet.PassageCue;
import static io.embercrypt.VaultNet.PassageCue.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.IOException;
import static java.lang.Math.*;

/** Server-cued cloud curtain shared by entry, lifts and same-dimension replays. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class FloorTide {
    private FloorTide(){}
    private static final System.Logger LOG=System.getLogger("embercrypt.passage");
    private static final long LIMIT=12_000_000_000L;
    private static Clip clip;
    // Keep this pending even when F7 skips the visual before the teleport.
    private static int pendingToken,pendingMode;
    private static long pendingUntil;
    private static float bloomProgress=1;
    private static long lastBloom;
    private static boolean firstWorldFrame;
    private static PassageCue delayedFloor;

    static final class Clip {
        final int token,mode;
        final PortalSurface surface;
        SkywakeFilm film;
        int room,origin,readyFrames,riseHalf;
        boolean arrived,sent,probed,compat,advanced;
        Vec3 landing;
        long last,expiry;
        float age,landAge,reveal=-1,health=Float.NaN;

        Clip(PassageCue cue,long now){
            token=cue.token();room=cue.room();origin=cue.origin();mode=cue.mode();
            surface=new PortalSurface(mode);
            last=now;expiry=now+LIMIT;
        }
        float coverSeconds(){return mode==VICTORY?SkywakeFilm.COVER:.82f;}
        float revealSeconds(){
            if(mode==VICTORY)return film==null?1.70f:film.revealSeconds();
            return .92f;
        }
        boolean accept(PassageCue cue){
            if(cue.token()!=token)return true;
            if(cue.mode()==CANCEL)return false;
            if(cue.mode()!=ARRIVE||arrived)return true;
            if(mode!=FAILURE&&(cue.room()<0||cue.room()>=Arena.COUNT))return false;
            if((mode==FLOOR||mode==VICTORY)&&(cue.room()!=room||cue.origin()!=origin))return false;
            if(mode==FLOOR||mode==ENTRY){
                // A template id has no spatial meaning on a seeded map. The server
                // supplied the absolute pad it used, including any rescued terrace.
                riseHalf=cue.riseHalf();
                if(riseHalf<0||riseHalf>Surface.SUMMIT.steps)return false;
                landing=new Vec3(cue.x()+.5,Arena.height(cue.room())+1.08+riseHalf*.5,cue.z()+.5);
            }
            room=cue.room();origin=cue.origin();arrived=sent=true;
            age=Math.max(age,coverSeconds());
            return true;
        }
        boolean timedOut(long now){return now-expiry>0;}
        void step(long now,boolean ready,boolean paused){
            float dt=paused?0:Math.max(0,Math.min(.1f,(now-last)*1e-9f));
            last=now;
            age+=dt;
            if(reveal>=0){
                reveal=Math.min(1,reveal+dt/revealSeconds());
                return;
            }
            if(!arrived||paused)return;
            landAge+=dt;
            readyFrames=ready?readyFrames+1:0;
            if(mode==VICTORY){
                if(readyFrames>=5&&age>=3.24f)reveal=0;
            }else if(readyFrames>=2&&age>=.90f)reveal=0;
        }
        void cover(){
            if(sent)return;
            sent=true;
            if(mode!=FAILURE)VaultNet.covered(token);
        }
        void paint(RenderLevelStageEvent e,Vec3 feet)throws IOException{
            if(mode==VICTORY&&!probed){
                probed=true;
                film=SkywakeFilm.openReturn();
                if(film==null)LOG.log(System.Logger.Level.INFO,"EmberCrypt return sea");
            }
            if(film!=null){
                if(film.draw(e,age,reveal,feet))return;
                film.close();film=null;
                LOG.log(System.Logger.Level.WARNING,"Skywake renderer unavailable, using local sea");
            }
            surface.draw(e,age,reveal,feet);
        }
        void clear(){
            if(film!=null)film.close();
            surface.close();
        }
    }

    static boolean active(){return clip!=null;}
    // F7 may drop the curtain well before the server teleports us. Keep the
    // outgoing floor out of post-processing until ARRIVE, even on that path.
    // Bound this separately: a lost packet must not disable lighting forever.
    private static boolean veiled(long now){
        return active()||pendingToken!=0&&now-pendingUntil<=0||loading(Minecraft.m_91087_());
    }
    static boolean pauseEffects(){return veiled(System.nanoTime());}
    static boolean prefilterAllowed(){return !firstWorldFrame&&!pauseEffects();}
    private static void suspendBloom(){
        firstWorldFrame=true;
        bloomProgress=0;
    }
    static float bloomScale(long now){
        if(veiled(now)){suspendBloom();return 0;}
        if(bloomProgress>=1)return 1;
        // Start on a clean scene frame. The cap also avoids a full-strength
        // flash after a cold shader compile or a slow dimension load.
        if(firstWorldFrame)firstWorldFrame=false;
        else bloomProgress=min(1,bloomProgress+max(0,min(50_000_000L,now-lastBloom))/250_000_000f);
        lastBloom=now;
        return bloomProgress*bloomProgress*(3-2*bloomProgress);
    }
    static boolean blocking(){return clip!=null&&(clip.mode==ENTRY||clip.mode==FLOOR||clip.mode==VICTORY);}
    static void receive(PassageCue cue,long now){
        int mode=cue.mode();
        if(mode==ENTRY||mode==FLOOR||mode==VICTORY||mode==FAILURE){
            if(clip!=null&&cue.token()==clip.token)return;
            finish(false);
            clip=new Clip(cue,now);
            pendingUntil=clip.expiry;
            suspendBloom();
            SpellLights.clear();
            pendingToken=mode==FLOOR||mode==ENTRY||mode==VICTORY?cue.token():0;
            pendingMode=mode;delayedFloor=null;
            if(blocking())VaultView.beginPassage();
            return;
        }
        boolean arrival=false;
        if(pendingToken!=0&&cue.token()==pendingToken&&(mode==CANCEL||mode==ARRIVE)){
            pendingToken=0;
            arrival=mode==ARRIVE;
            if(arrival)suspendBloom();
            if(arrival&&delayedFloor!=null&&clip==null&&delayedFloor.token()==cue.token()){
                // The server may spend longer generating the next floor than the
                // source timeout. Resume covered on the destination in this case.
                clip=new Clip(delayedFloor,now);VaultView.beginPassage();
            }
            delayedFloor=null;
            if(arrival&&pendingMode==FLOOR&&cue.room()>=0&&cue.room()<Arena.COUNT){
                // A replay has no dimension swap to retire the old victory
                // frame. The server sends the new HUD only after all reveals.
                if(cue.room()==0){VaultNet.clear();TacticalFlow.reset();}
                VaultView.floorArrived(cue);
            }
        }
        boolean home=clip!=null&&clip.mode==VICTORY&&!clip.arrived&&cue.token()==clip.token&&mode==ARRIVE;
        if(clip!=null&&!clip.accept(cue))finish(false);
        // Slow cross-dimension loads get a full destination budget. Repeated
        // or stale arrival notifications cannot extend the return indefinitely.
        if((arrival||home)&&clip!=null&&clip.arrived){
            clip.expiry=now+LIMIT;
            clip.last=now;
        }
        // A skipped or unsupported visual is already clear. Never release the
        // second gate before ARRIVE, even when the first frame was skipped.
        if(arrival&&clip==null)VaultNet.covered(-cue.token());
    }
    private static void poll(long now){
        for(PassageCue cue;(cue=VaultNet.pollCue())!=null;)receive(cue,now);
        expire(now);
    }
    private static void expire(long now){
        if(clip!=null&&clip.timedOut(now)){
            if(clip.mode==FLOOR&&!clip.arrived&&pendingToken==clip.token)
                delayedFloor=new PassageCue(clip.token,FLOOR,clip.room,clip.origin);
            finish(true);
        }
    }
    private static void finish(boolean acknowledge){
        Clip current=clip;clip=null;
        if(current==null)return;
        try{
            if(acknowledge)current.cover();
        }finally{
            try{current.clear();}
            catch(RuntimeException|LinkageError ex){
                LOG.log(System.Logger.Level.WARNING,"Could not release portal surface",ex);
            }
            if(acknowledge&&current.arrived&&(current.mode==FLOOR||current.mode==ENTRY||current.mode==VICTORY))
                VaultNet.covered(-current.token);
        }
    }
    private static boolean loading(Minecraft mc){
        return mc.f_91080_ instanceof ProgressScreen||mc.f_91080_ instanceof ReceivingLevelScreen;
    }
    private static Vec3 feet(){
        var player=Minecraft.m_91087_().f_91074_;
        return player==null?null:new Vec3(player.m_20185_(),player.m_20186_(),player.m_20189_());
    }
    static boolean terrain(Clip c,Minecraft mc,Vec3 at){
        var world=mc.f_91073_;
        if(!c.arrived||at==null||world==null||loading(mc))return false;
        if(c.mode==VICTORY||c.mode==FAILURE){
            if(mc.f_91074_==null||!mc.f_91074_.m_6084_())return false;
            if(c.mode==VICTORY&&!"minecraft:overworld".equals(world.m_46472_().m_135782_().toString()))return false;
            // Respawn is vanilla's decision, including beds and other dimensions.
            BlockPos pos=new BlockPos((int)Math.floor(at.f_82479_),(int)Math.floor(at.f_82480_)-1,
                    (int)Math.floor(at.f_82481_));
            return world.m_46805_(pos)&&(mc.f_91060_.m_202430_(pos)||c.landAge>1.2f);
        }
        if(!VaultView.inside())return false;
        // The server is holding encounter and HUD ticks until the reveal
        // completes. Use its ARRIVE pad, never a possibly stale frame.
        Vec3 anchor=c.landing;
        if(anchor==null)return false;
        int deck=Arena.height(c.room),y=deck+(c.riseHalf+1)/2;
        int x=(int)Math.floor(anchor.f_82479_),z=(int)Math.floor(anchor.f_82481_);
        // Never open the curtain over the outgoing camera or an unloaded city.
        // A renderer that omits mesh notifications may fall back to solid blocks.
        if(c.landAge<.7f&&(Math.abs(at.f_82479_-x-.5)>3||Math.abs(at.f_82481_-z-.5)>3||
            Math.abs(at.f_82480_-anchor.f_82480_)>1.5))return false;
        BlockPos pad=new BlockPos(x,y,z);
        if(!world.m_46805_(pad)||Ground.read(world,x,deck,z).steps!=c.riseHalf||
                c.landAge<1.5f&&!mc.f_91060_.m_202430_(pad))return false;
        if(c.landAge<.7f){
            for(int dx:new int[]{-4,4})for(int dz:new int[]{-4,4}){
                BlockPos close=new BlockPos(x+dx,y,z+dz);
                if(!world.m_46805_(close)||!mc.f_91060_.m_202430_(close))return false;
            }
        }
        return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        long now=System.nanoTime();
        var mc=Minecraft.m_91087_();
        boolean dead=mc.f_91074_!=null&&!mc.f_91074_.m_6084_();
        if(clip!=null&&clip.mode==FAILURE&&!clip.arrived&&dead)clip.expiry=now+LIMIT;
        poll(now);
        if(!active())return;
        if(dead&&clip.mode!=FAILURE){finish(false);return;}
        // A return point or respawn can be unsafe. Drop the cover immediately
        // if the player starts taking damage, even during the long mist ending.
        if(mc.f_91074_!=null&&clip.mode!=FLOOR&&(!dead||clip.mode!=FAILURE)){
            float hp=mc.f_91074_.m_21223_();
            if(clip.arrived&&hp<clip.health){finish(true);return;}
            clip.health=hp;
        }
        if(!clip.arrived||loading(mc))return;
        if(clip.mode==FLOOR&&!VaultView.inside()){finish(true);return;}
        if(clip.mode!=ENTRY)return;
        var f=VaultNet.frame();
        // Do not blind a player joining an already-active encounter.
        if(!VaultView.inside()||f!=null&&f.origin()==clip.origin&&f.room()==clip.room&&
                f.phase()==Journey.Phase.COMBAT.ordinal())finish(true);
    }
    private static boolean advance(Clip c,long now){
        var mc=Minecraft.m_91087_();
        Vec3 at=feet();
        boolean ready=c.reveal<0&&terrain(c,mc,at);
        c.step(now,ready,mc.m_91104_()&&c.mode!=FAILURE||c.mode==FLOOR&&loading(mc));
        if(c.reveal>=1){finish(true);return false;}
        if(c.reveal>=0&&c.landing==null)c.landing=at;
        return true;
    }
    // Network work can run between a client tick and this frame. Take the
    // curtain before lighting, water and bloom choose whether to draw. Keep
    // the actual film at LOWEST, so no world filter samples a painted film.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beforeWorldEffects(RenderLevelStageEvent e){
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS||
                e.getStage()==RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS||
                e.getStage()==RenderLevelStageEvent.Stage.AFTER_LEVEL)poll(System.nanoTime());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        long now=System.nanoTime();expire(now);
        Clip c=clip;
        if(c==null||!advance(c,now))return;
        c.advanced=true;
        if(c.compat)return;
        try{
            c.paint(e,c.landing==null?feet():c.landing);
            if(c.age>=c.coverSeconds())c.cover();
        }catch(IOException|RuntimeException|LinkageError ex){
            if(c.mode==ENTRY||c.mode==FLOOR){
                LOG.log(System.Logger.Level.WARNING,"Using HUD clouds for this transfer",ex);
                c.compat=true;
            }else{
                LOG.log(System.Logger.Level.WARNING,"Passage disabled for this transfer",ex);
                finish(true);
            }
        }
    }
    @SubscribeEvent
    public static void bridge(ScreenEvent.Render.Pre e){
        Clip c=clip;
        if(c==null||c.compat||!c.sent||c.age<c.coverSeconds()||c.reveal>=0)return;
        // Specifically leave the death screen, respawn buttons and pause GUI alone.
        if(!(e.getScreen() instanceof ReceivingLevelScreen||e.getScreen() instanceof ProgressScreen))return;
        long now=System.nanoTime();
        if(c.timedOut(now)){finish(true);return;}
        try{
            c.step(now,false,false);
            c.paint(null,null);
            e.setCanceled(true);
        }catch(IOException|RuntimeException|LinkageError ex){
            LOG.log(System.Logger.Level.WARNING,"Keeping standard loading screen",ex);
            if(c.mode==ENTRY||c.mode==FLOOR)c.compat=true;
            else finish(true);
        }
    }
    @SubscribeEvent public static void skip(InputEvent.Key e){
        if(e.getKey()==296&&e.getAction()==1&&active())finish(true); // F7
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        TacticalFlow.reset();
        VaultNet.clearCues();pendingToken=0;delayedFloor=null;finish(false);
        bloomProgress=1;firstWorldFrame=false;
    }
    @SubscribeEvent public static void hand(RenderHandEvent e){if(blocking())e.setCanceled(true);}
    // Some renderers omit the world hook or reject custom shaders. Build a
    // small pair of pixel cloud banks with ordinary GUI fills on those frames.
    // The measured coverage and both server acknowledgements stay identical.
    static void clouds(GuiGraphics g,int w,int h,float cover,float age){
        if(cover<=0||w<=0||h<=0)return;
        float k=min(1,cover/.94f);
        float lip=k*k*(3-2*k)*.76f-.10f;
        int step=max(1,(w+239)/240);
        g.m_286007_(() -> {
            for(int x=0;x<w;x+=step){
                int end=min(w,x+step);
                double t=x*132d/h;
                for(int side=0;side<2;side++){
                    double q=t+(side==0?4:-7)*age+side*17;
                    float edge=lip+(float)(sin(q*.11)*.03+sin(q*.24)*.025+cos(q*.43)*.012);
                    int n=min(h,max(0,round(h*edge)));
                    if(n<=0)continue;
                    int rim=max(1,h/95),mid=max(0,n-rim),base=max(0,mid-h/16);
                    if(side==0){
                        if(base>0)g.m_280509_(x,0,end,base,0xff27376e);
                        if(mid>base)g.m_280509_(x,base,end,mid,0xff416eba);
                        g.m_280509_(x,mid,end,n,0xff8ac1ed);
                    }else{
                        if(base>0)g.m_280509_(x,h-base,end,h,0xff385295);
                        if(mid>base)g.m_280509_(x,h-mid,end,h-base,0xff619ad7);
                        g.m_280509_(x,h-n,end,h-mid,0xffd7f7ff);
                    }
                }
            }
        });
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hud(RenderGuiEvent.Pre e){
        if(!blocking())return;
        Clip c=clip;
        var g=e.getGuiGraphics();
        if((c.mode==FLOOR||c.mode==ENTRY)&&g!=null){
            if(!c.advanced&&!advance(c,System.nanoTime()))return;
            if(c.compat||!c.advanced){
                float cover=c.reveal<0?min(1,c.age/c.coverSeconds()):1-c.reveal;
                clouds(g,g.m_280182_(),g.m_280206_(),cover,c.age);
                if(c.age>=c.coverSeconds())c.cover();
            }
            c.advanced=false;
        }
        e.setCanceled(true);
    }
}
