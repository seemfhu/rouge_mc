package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.PassageCue;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/**
 * The battlefield offers a route. Only a server-issued exit shows the manifest.
 * Keep one real FloorTide clip through boarding, waiting, loading and landfall.
 */
final class VoyageScreen extends Screen {
    static final int FIRST=1, SECOND=2;
    static final float MENU_AT=3.25f;
    private static VoyageScreen active;
    private static int receiptOrigin,receiptChoice;
    private static long receiptUntil;
    private final PassageCue ticket; // null while deciding whether to enter endless
    private final int origin,cleared;
    private final boolean endless;
    private final String details;
    private boolean buttonPainted,closed;
    private int heartbeat,voteCooldown,width,height;
    private long requested;
    private LanternSail.Grid grid;
    private String feedback="";

    private VoyageScreen(Frame frame,PassageCue ticket){
        super(Component.m_237113_(ticket==null?"沉月水城 · 航向选择":"沉月水城 · 通关结算"));
        this.ticket=ticket;
        if(ticket!=null)FireReport.start();
        origin=ticket==null?frame.origin():ticket.origin();
        cleared=ticket==null?0:max(0,ticket.x());
        endless=ticket!=null&&ticket.z()==1;
        String line="";
        var b=FireView.current();
        if(b!=null&&b.origin==origin)line=FireCard.form(b.form,b.awake)+"  ·  ";
        var stats=VaultNet.water();
        if(stats!=null&&stats.origin()==origin)line+="等级 "+stats.level()+"  ·  ";
        details=line+(frame!=null?"击败 "+frame.kills():"五层通关");
    }
    static void victory(Frame f){
        if(active!=null||FloorTide.active())return;
        active=new VoyageScreen(f,null);
        VaultView.beginPassage();
        Minecraft.m_91087_().m_91152_(active);
    }
    static void logout(){
        if(active!=null)active.release(false);
        receiptChoice=0;
    }
    private void release(boolean closeScreen){
        if(closed)return;
        closed=true;
        if(active==this)active=null;
        var mc=Minecraft.m_91087_();
        if(closeScreen&&mc.f_91080_==this)mc.m_91152_(null);
    }
    private boolean owns(FloorTide.Clip c){
        return ticket!=null&&c!=null&&c.mode==PassageCue.VICTORY&&ticket.token()==c.token&&origin==c.origin;
    }
    static boolean canSkip(){return FloorTide.active()&&(active==null||!active.owns(FloorTide.clip));}
    static void cover(FloorTide.Clip c){
        if(active==null||!active.owns(c))c.cover();
    }
    static void watch(Frame f,boolean inside){
        VoyageScreen s=active;
        if(s==null)return;
        var mc=Minecraft.m_91087_();
        if(!inside||mc.f_91074_==null||mc.f_91073_==null){s.release(true);return;}
        if(s.ticket==null){
            if(FloorTide.active()||f!=null&&(f.origin()!=s.origin||f.phase()!=Journey.Phase.COMPLETE.ordinal()||f.endless()!=0)){
                s.release(true);return;
            }
            if(s.voteCooldown>0)s.voteCooldown--;
            if(s.requested!=0&&System.nanoTime()-s.requested>8_000_000_000L){
                s.requested=0;s.feedback="未收到返航确认，请重试";
            }
        }else{
            var c=FloorTide.clip;
            if(!s.owns(c)||c.sent||c.arrived){s.release(true);return;}
            c.expiry=System.nanoTime()+12_000_000_000L;
            if(--s.heartbeat<=0){
                VaultNet.decide(Tactics.AGAIN,s.ticket.token(),-3003);
                s.heartbeat=40;
            }
        }
        if(mc.f_91080_==null||mc.f_91080_ instanceof TacticalScreen)mc.m_91152_(s);
    }
    static void receive(PassageCue cue,long now){
        var s=active;
        if(cue.mode()==PassageCue.VICTORY){
            if(FloorTide.clip!=null&&FloorTide.clip.token==cue.token())return;
            Frame f=VaultNet.frame();
            if(f==null||f.origin()!=cue.origin())f=null;
            if(s!=null)s.release(true);
            FloorTide.voyage$receive(cue,now);
            if(cue.riseHalf()==-3003&&FloorTide.clip!=null&&FloorTide.clip.token==cue.token()){
                active=new VoyageScreen(f,cue);
                // Stop automatic departure immediately, even before the next GUI tick.
                FloorTide.clip.expiry=now+12_000_000_000L;
            }
            return;
        }
        if(s!=null&&s.ticket!=null&&cue.token()==s.ticket.token()&&
                (cue.mode()==PassageCue.CANCEL||cue.mode()==PassageCue.ARRIVE))s.release(true);
        if(cue.mode()==PassageCue.CANCEL&&cue.origin()==receiptOrigin)receiptChoice=0;
        FloorTide.voyage$receive(cue,now);
    }
    static int renderMode(FloorTide.Clip c){
        return c.mode==PassageCue.VICTORY?PassageCue.FLOOR:c.mode;
    }
    static void paint(FloorTide.Clip c,RenderLevelStageEvent world,Vec3 feet)throws IOException{
        if(c.mode!=PassageCue.VICTORY){c.surface.draw(world,c.age,c.reveal,feet);return;}
        if(!c.probed){
            // No preview from Screen.render. Projection needs the camera, world depth
            // and a valid render event on the first frame of the crossing.
            if(world==null)return;
            c.probed=true;
            c.surface=new PortalSurface(PassageCue.FLOOR);
            c.film=SkywakeFilm.openReturn();
        }
        if(c.film!=null){
            if(c.film.draw(world,c.age,c.reveal,feet))return;
            c.film.close();c.film=null;
        }
        // Never invoke the old miniature ship or its shader on low-end clients.
        c.surface.draw(world,c.age*(.82f/2.16f),c.reveal,feet);
    }
    static void open(Tactics.Sheet sheet){
        if(sheet.mode()==Tactics.REPLAY||sheet.mode()==Tactics.WAIT){
            var f=VaultNet.frame();
            if(f!=null&&f.origin()==sheet.origin()&&f.phase()==Journey.Phase.COMPLETE.ordinal()&&f.endless()==0){
                victory(f);return;
            }
        }
        if((sheet.mode()==Tactics.WON||sheet.mode()==Tactics.END_WIN)&&sheet.origin()==receiptOrigin&&
                receiptChoice!=0&&System.nanoTime()<receiptUntil){
            int choice=receiptChoice;receiptChoice=0;
            var p=Minecraft.m_91087_().f_91074_;
            if(p!=null)p.m_5661_(Component.m_237113_(sheet.flags()>0
                    ?"水城宝匣待补发 "+sheet.flags()+" 个，腾出背包空位后自动领取"
                    :"已领取水城宝匣 × "+sheet.token()),true);
            if(choice==FIRST)VaultNet.decide(Tactics.REENTER,sheet.origin(),0);
            return;
        }
        TacticalScreen.open(sheet);
    }

    @Override public boolean m_7043_(){return false;}
    @Override public void m_7379_(){}
    @Override public boolean m_7933_(int key,int scan,int mods){
        if(key==49||key==50)choose(key-48);
        return true;
    }
    @Override public boolean m_6375_(double x,double y,int button){
        if(button!=0||!buttonPainted||closed)return true;
        int mx=grid.mx(x),my=grid.my(y);
        if(ticket==null){
            if(LanternReport.live(null,grid.w,grid.h,VaultNet.frame(),mx,my))return true;
        }else if(FireReport.summary(null,origin,grid.w,grid.h,mx,my))return true;
        choose(LanternSail.layout(grid.w,grid.h,ticket!=null).button(mx,my));
        return true;
    }
    private void choose(int id){
        if(!buttonPainted||closed||requested!=0||id<FIRST||id>SECOND)return;
        if(ticket==null){
            if(id==FIRST){
                if(voteCooldown>0)return;
                voteCooldown=40;feedback="已选择无尽，等待队友";
                VaultNet.decide(Tactics.ENDLESS,origin,0);
            }else{
                requested=System.nanoTime();feedback="正在准备返航";
                VaultNet.decide(Tactics.LEAVE,origin,0);
            }
            return;
        }
        var c=FloorTide.clip;
        if(!owns(c)||c.sent||c.arrived||c.age<MENU_AT)return;
        receiptOrigin=origin;receiptChoice=id;receiptUntil=System.nanoTime()+90_000_000_000L;
        release(true);
        // The ship now covers the whole framebuffer. Only the actual arrival
        // and ready terrain will begin Skywake's closing/opening mist.
        c.cover();
    }
    static int line(int h){return h-Math.max(30,Math.min(46,h/7));}
    @Override public void m_88315_(GuiGraphics g,int px,int py,float partial){
        if(closed)return;
        int sw=g.m_280182_(),sh=g.m_280206_();
        buttonPainted=false;
        if(ticket!=null){
            var c=FloorTide.clip;
            if(!owns(c)||c.age<MENU_AT||c.sent||c.arrived)return;
        }
        if(grid==null||width!=sw||height!=sh){
            width=sw;height=sh;grid=new LanternSail.Grid(width,height);
        }
        grid.enter(g,sw,sh,ticket==null?"storm":"ship");
        try{
            if(ticket==null)LanternSail.decision(g,grid.w,grid.h,grid.mx(px),grid.my(py),VaultNet.frame(),feedback,requested!=0,voteCooldown>0);
            else LanternSail.returnHome(g,grid.w,grid.h,grid.mx(px),grid.my(py),origin,cleared,endless,details);
            buttonPainted=true;
        }finally{grid.exit(g);}
    }
}
