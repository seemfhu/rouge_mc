package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Ground;
import io.embercrypt.Journey;
import io.embercrypt.Navigation;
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

/** Server-cued local transitions. Only the pre-entity pass can capture the outgoing terrain. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class FloorTide {
    private FloorTide(){}
    private static final System.Logger LOG=System.getLogger("embercrypt.passage");
    private static final long LIMIT=12_000_000_000L;
    private static Clip clip;
    // Keep this pending even when F7 skips the visual before the teleport.
    private static int pendingToken,pendingMode;
    private static PassageCue delayedFloor;

    static final class Clip {
        final int token,mode;
        final PortalSurface surface;
        SkywakeFilm film;
        int room,origin,readyFrames,missedStages,riseHalf;
        boolean arrived,sent,shown,probed,compat,terrainFrame,advanced;
        Vec3 landing;
        long last,expiry;
        float age,landAge,reveal=-1,health=Float.NaN;

        Clip(PassageCue cue,long now){
            token=cue.token();room=cue.room();origin=cue.origin();mode=cue.mode();
            surface=new PortalSurface(mode);
            last=now;expiry=now+LIMIT;
        }
        float coverSeconds(){return mode==VICTORY?2.16f:mode==FLOOR?0f:.82f;}
        float revealSeconds(){
            if(mode==VICTORY)return film==null?1.70f:film.revealSeconds();
            return mode==FLOOR?1.20f:.92f;
        }
        boolean accept(PassageCue cue){
            if(cue.token()!=token)return true;
            if(cue.mode()==CANCEL)return false;
            if(cue.mode()!=ARRIVE||arrived)return true;
            if(mode!=FAILURE&&(cue.room()<0||cue.room()>=Arena.COUNT))return false;
            // Both packets may be dequeued in one frame. We can no longer capture
            // the source, but the new floor still gets its full arrival wave.
            if(mode==FLOOR){
                if(cue.room()!=room||cue.origin()!=origin)return false;
                if(!shown)compat=true;
            }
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
            if(mode==FLOOR){
                // Give new chunks time to mesh. A renderer which never reports its
                // mesh can still show a complete wave before the safety timeout.
                if(readyFrames>=1||landAge>=1.5f)reveal=0;
            }else if(mode==VICTORY){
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
                LOG.log(System.Logger.Level.INFO,film!=null?"Skywake return voyage":"EmberCrypt return sea");
            }
            if(film!=null){
                if(film.draw(e,age,reveal,feet))return;
                film.close();film=null;
                LOG.log(System.Logger.Level.WARNING,"Skywake renderer unavailable, using local sea");
            }
            surface.draw(e,age,mode==FLOOR&&arrived?Math.max(0,reveal):reveal,feet,room);
        }
        void clear(){
            if(film!=null)film.close();
            surface.close();
        }
    }

    static boolean active(){return clip!=null;}
    static boolean blocking(){return clip!=null&&(clip.mode==ENTRY||clip.mode==FLOOR||clip.mode==VICTORY);}
    static void receive(PassageCue cue,long now){
        int mode=cue.mode();
        if(mode==ENTRY||mode==FLOOR||mode==VICTORY||mode==FAILURE){
            if(clip!=null&&cue.token()==clip.token)return;
            finish(false);
            clip=new Clip(cue,now);
            pendingToken=mode==FLOOR||mode==ENTRY?cue.token():0;
            pendingMode=mode;delayedFloor=null;
            if(blocking())VaultView.beginPassage();
            return;
        }
        boolean arrival=false;
        if(pendingToken!=0&&cue.token()==pendingToken&&(mode==CANCEL||mode==ARRIVE)){
            pendingToken=0;
            arrival=mode==ARRIVE;
            if(arrival&&delayedFloor!=null&&clip==null&&delayedFloor.token()==cue.token()){
                // The server may spend longer generating the next floor than the
                // source capture timeout. Rebuild just the arrival wave in this case.
                clip=new Clip(delayedFloor,now);VaultView.beginPassage();
            }
            delayedFloor=null;
            if(arrival&&pendingMode==FLOOR&&cue.room()>=0&&cue.room()<Arena.COUNT)VaultView.floorArrived(cue);
        }
        if(clip!=null&&!clip.accept(cue))finish(false);
        if(arrival&&clip!=null&&clip.arrived){
            clip.expiry=now+LIMIT;
            clip.last=now;
        }
        // A skipped or unsupported visual is already clear. Never release the
        // second gate before ARRIVE, even when the first frame was skipped.
        if(arrival&&clip==null)VaultNet.covered(-cue.token());
    }
    private static void poll(long now){
        for(PassageCue cue;(cue=VaultNet.pollCue())!=null;)receive(cue,now);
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
            if(acknowledge&&current.arrived&&(current.mode==FLOOR||current.mode==ENTRY))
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
        // A moving player may have left the pad by the time its mesh arrives.
        if(c.mode==ENTRY&&(Math.abs(at.f_82479_-x-.5)>3||Math.abs(at.f_82481_-z-.5)>3||
            Math.abs(at.f_82480_-anchor.f_82480_)>1.5))return false;
        BlockPos pad=new BlockPos(x,y,z);
        if(!world.m_46805_(pad)||Ground.read(world,x,deck,z).steps!=c.riseHalf||
                !mc.f_91060_.m_202430_(pad))return false;
        if(c.mode==ENTRY&&c.landAge<.7f){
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
        if(c.mode==FLOOR){
            c.advanced=true;
            if(!VaultView.active())c.compat=true;
        }
        Vec3 at=feet();
        boolean ready=c.reveal<0&&terrain(c,mc,at);
        c.step(now,ready,mc.m_91104_()&&c.mode!=FAILURE||c.mode==FLOOR&&loading(mc));
        if(c.reveal>=1){finish(true);return false;}
        if(c.reveal>=0&&c.landing==null)c.landing=at;
        return true;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent e){
        boolean terrainStage=e.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS;
        if(!terrainStage&&e.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        long now=System.nanoTime();poll(now);
        Clip c=clip;
        if(c==null)return;
        if(c.mode==FLOOR){
            if(terrainStage){
                c.terrainFrame=true;c.missedStages=0;
            }else{
                // Never sample a post-entity frame as the previous world. If the
                // terrain hook is missing, retain the clock and use the water veil.
                if(c.terrainFrame){c.terrainFrame=false;return;}
                if(!c.compat&&++c.missedStages<2)return;
                c.compat=true;
            }
        }else if(terrainStage)return;
        if(!advance(c,now))return;
        if(c.compat){c.cover();return;}
        try{
            c.paint(e,c.landing==null?feet():c.landing);
            c.shown=true;
            if(c.age>=c.coverSeconds())c.cover();
        }catch(IOException|RuntimeException|LinkageError ex){
            if(c.mode==FLOOR){
                LOG.log(System.Logger.Level.WARNING,"Using water veil instead of terrain capture",ex);
                c.compat=true;c.cover();
            }else{
                LOG.log(System.Logger.Level.WARNING,"Passage disabled for this transfer",ex);
                finish(true);
            }
        }
    }
    @SubscribeEvent
    public static void bridge(ScreenEvent.Render.Pre e){
        Clip c=clip;
        if(c==null||c.mode==FLOOR||!c.sent||c.age<c.coverSeconds()||c.reveal>=0)return;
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
            finish(true);
        }
    }
    @SubscribeEvent public static void skip(InputEvent.Key e){
        if(e.getKey()==296&&e.getAction()==1&&active())finish(true); // F7
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        TacticalFlow.reset();
        VaultNet.clearCues();pendingToken=0;delayedFloor=null;finish(false);
    }
    @SubscribeEvent public static void hand(RenderHandEvent e){if(blocking())e.setCanceled(true);}
    /** Project a circle in the landing plane, so zoom, aspect ratio, and floor
     * elevation agree in both passes. The shader and the vanilla rim share the
     * very same expanding radius, measured in blocks rather than pixels. */
    record Wake(float x,float y,float span,float reach){
        static final float SQUASH=(float)sin(toRadians(Navigation.PITCH));
        static Wake at(Vec3 pad,float aspect){
            float x=.5f,y=.55f,span=2*VaultView.halfHeight();
            var view=VaultView.projection();
            if(pad!=null&&view!=null){
                var point=view.project(pad.f_82479_,pad.f_82480_,pad.f_82481_);
                // The teleport may arrive one render before a fresh camera anchor.
                if(abs(point.x())<=1&&abs(point.z())<=1){
                    x=(float)(point.x()+1)*.5f;y=(float)(point.z()+1)*.5f;
                }
            }
            float reach=span*(float)hypot(max(x,1-x)*aspect,max(y,1-y)/SQUASH);
            return new Wake(x,y,span,reach);
        }
        float radius(float progress){
            float t=max(0,min(1,progress));
            return -.86f+(reach+2.31f)*t*(.66f+.34f*t);
        }
        // Cross-section of an ellipse. Merging each half into a single span
        // keeps work bounded even at high resolutions and maximum zoom.
        private static int extent(float radius,float dy){
            return radius<=abs(dy)?0:round((float)sqrt(radius*radius-dy*dy));
        }
        private static void band(GuiGraphics g,int w,int cx,int y,int end,int from,int to,int color){
            if(to<=from)return;
            if(from==0){
                if(cx+to>0&&cx-to<w)g.m_280509_(max(0,cx-to),y,min(w,cx+to),end,color);
                return;
            }
            if(cx-from>0&&cx-to<w)g.m_280509_(max(0,cx-to),y,min(w,cx-from),end,color);
            if(cx+to>0&&cx+from<w)g.m_280509_(max(0,cx+from),y,min(w,cx+to),end,color);
        }
        void paint(GuiGraphics g,int w,int h,float progress,boolean veil){
            if(progress<0){
                if(veil)g.m_280509_(0,0,w,h,0xd00b263c);
                return;
            }
            if(progress>=1)return;
            int cx=round(x*w),cy=round(y*h);
            float scale=h/span,r=radius(progress)*scale;
            int step=max(1,(h+239)/240);
            float core=max(step*.95f,scale*.13f),glow=core*3.8f,trail=max(6*core,scale*1.15f);
            int fade=round(255*min(1,(1-progress)*10));
            g.m_286007_(() -> {
                for(int row=0;row<h;row+=step){
                    int end=min(h,row+step);
                    float dy=((row+end)*.5f-cy)/SQUASH;
                    int outer=extent(r+glow,dy);
                    if(veil)band(g,w,cx,row,end,outer,w,0x09223c|(fade*216/255<<24));
                    if(outer==0)continue;
                    int a=extent(r+core,dy),b=extent(r-core,dy),inside=extent(r-glow,dy);
                    band(g,w,cx,row,end,a,outer,0x0785b3|(fade*145/255<<24));
                    band(g,w,cx,row,end,b,a,0xe1fffa|(fade<<24));
                    band(g,w,cx,row,end,inside,b,0x4ef6ef|(fade*141/255<<24));
                    band(g,w,cx,row,end,extent(r-trail-core*.74f,dy),
                            extent(r-trail+core*.74f,dy),0x95efff|(fade*165/255<<24));
                }
            });
        }
    }

    // This is the last pass, after shader packs and translucent water. The rim
    // always uses the standard game renderer, even when a terrain capture worked.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hud(RenderGuiEvent.Pre e){
        if(!blocking())return;
        Clip c=clip;
        var g=e.getGuiGraphics();
        if(c.mode==FLOOR&&g!=null){
            if(!c.advanced){
                // A replacement renderer can omit both level events. Advance at
                // most once per GUI frame and never acknowledge the reveal early.
                c.compat=true;
                if(!advance(c,System.nanoTime()))return;
                c.cover();
            }
            c.advanced=false;
            if(!loading(Minecraft.m_91087_())&&(c.compat||c.arrived)){
                int w=g.m_280182_(),h=g.m_280206_();
                if(w>0&&h>0)Wake.at(c.landing,w/(float)h).paint(g,w,h,c.reveal,c.compat);
            }
        }
        e.setCanceled(true);
    }
}
