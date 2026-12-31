package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.PassageCue;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/**
 * The ship is the middle of one passage. A preview clip never acknowledges
 * travel; only its fully opaque closing curtain can release the real ticket.
 * This screen stays non-pausing so votes and other divers continue normally.
 */
final class VoyageScreen extends Screen {
    static final int ENDLESS=1, AGAIN=2, HOME=3;
    static final float MENU_AT=2.86f, CLOSE=.82f;
    private static VoyageScreen active;
    private static FloorTide.Clip tail;
    private static int receiptOrigin;
    private static int receiptChoice;
    private static long receiptUntil;
    private final PassageCue frozen;
    private final int origin,cleared;
    private final FloorTide.Clip sea;
    private final PortalSurface mist=new PortalSurface(PassageCue.FLOOR);
    private final long opened;
    private Frame result;
    private boolean fallback,buttonPainted,closed,committed;
    private int heartbeat,voteCooldown,action,width,height;
    private long leaving;
    private String feedback="";

    VoyageScreen(Frame frame,PassageCue frozen,long now){
        super(Component.m_237113_("沉月水城 · 凯旋归航"));
        this.frozen=frozen;result=frame;opened=now;
        origin=frozen==null?frame.origin():frozen.origin();
        cleared=frozen==null?0:max(0,frozen.x());
        PassageCue preview=frozen!=null?frozen:new PassageCue(0,PassageCue.VICTORY,frame.room(),origin);
        sea=new FloorTide.Clip(preview,now);
    }
    static void victory(Frame f){
        if(active!=null||FloorTide.active())return;
        active=new VoyageScreen(f,null,System.nanoTime());
        VaultView.beginPassage();
        Minecraft.m_91087_().m_91152_(active);
    }
    static void logout(){
        if(active!=null)active.release(false);
        receiptChoice=0;tail=null;
    }
    private void release(boolean closeScreen){
        if(closed)return;
        closed=true;
        if(active==this)active=null;
        var mc=Minecraft.m_91087_();
        if(closeScreen&&mc.f_91080_==this)mc.m_91152_(null);
        try{sea.clear();}catch(RuntimeException|LinkageError ignored){}
        try{mist.close();}catch(RuntimeException|LinkageError ignored){}
    }

    /** Called by the existing client tick, also while an overlay temporarily
     * hides the result. Endurance uses only the server's frozen score. */
    static void watch(Frame f,boolean inside){
        if(tail!=null&&FloorTide.clip!=tail)tail=null;
        VoyageScreen s=active;
        if(s==null)return;
        var mc=Minecraft.m_91087_();
        if(!inside||mc.f_91074_==null||mc.f_91073_==null){
            s.release(true);return;
        }
        if(s.frozen==null){
            if(f!=null&&(f.origin()!=s.origin||f.phase()!=Journey.Phase.COMPLETE.ordinal()||f.endless()!=0)){
                s.release(true);return;
            }
            if(s.voteCooldown>0)s.voteCooldown--;
            if(s.committed&&System.nanoTime()-s.leaving>8_000_000_000L){
                // A server rejected the leave while equipment/a menu changed.
                s.action=0;s.committed=false;s.buttonPainted=false;
                s.feedback="未收到返航确认，请重试";receiptChoice=0;
            }
        }else{
            if(s.result==null&&f!=null&&f.origin()==s.origin)s.result=f;
            if(--s.heartbeat<=0){
                VaultNet.decide(Tactics.AGAIN,s.frozen.token(),-3001);
                s.heartbeat=40;
            }
        }
        if(mc.f_91080_==null||mc.f_91080_ instanceof TacticalScreen)mc.m_91152_(s);
        if(s.action>0&&!s.committed&&s.covered())s.depart(System.nanoTime());
    }

    /** Existing trip cue. No progression, loot quantity or layer count is
     * accepted from the client. A duplicate cue must not restart the boat. */
    static void receive(PassageCue cue,long now){
        var s=active;
        if(cue.mode()==PassageCue.VICTORY&&cue.riseHalf()==-3001){
            if(s!=null&&s.frozen!=null&&s.frozen.token()==cue.token())return;
            if(tail!=null&&tail.token==cue.token())return;
            if(s!=null)s.release(true);
            Frame f=VaultNet.frame();
            active=new VoyageScreen(f!=null&&f.origin()==cue.origin()?f:null,cue,now);
            VaultView.beginPassage();
            return;
        }
        if(s!=null&&s.frozen!=null&&cue.token()==s.frozen.token()&&
                (cue.mode()==PassageCue.CANCEL||cue.mode()==PassageCue.ARRIVE)){
            s.release(true); // disconnected or stalled past the server's recovery lease
        }else if(s!=null&&s.frozen==null&&s.committed&&cue.mode()==PassageCue.VICTORY&&cue.origin()==s.origin){
            s.continueHome(cue,now);return;
        }
        FloorTide.voyage$receive(cue,now);
    }
    static int renderMode(FloorTide.Clip c){return c==tail?PassageCue.FLOOR:c.mode;}

    private void continueHome(PassageCue cue,long now){
        release(true);
        FloorTide.voyage$receive(cue,now);
        var clip=FloorTide.clip;
        if(clip==null||clip.token!=cue.token()||clip.mode!=PassageCue.VICTORY)return;
        // Keep token, mode, ready-frame, dimension and reward checks intact.
        // Only swap the unallocated renderer to avoid replaying the ship.
        tail=clip;
        clip.probed=true;
        clip.surface=new PortalSurface(PassageCue.FLOOR);
        clip.age=3.24f;
        clip.cover();
    }
    private boolean curtainDrawn;
    private boolean covered(){return curtainDrawn&&System.nanoTime()-leaving>=820_000_000L;}
    private void depart(long now){
        if(committed||action==0)return;
        committed=true;
        receiptOrigin=origin;receiptChoice=action;receiptUntil=now+90_000_000_000L;
        if(frozen==null)VaultNet.decide(Tactics.LEAVE,origin,0);
        else continueHome(frozen,now);
    }

    /** The old home receipt remains the sole authority for reward delivery.
     * A matching receipt becomes a short notification, not a second chooser. */
    static void open(Tactics.Sheet sheet){
        if((sheet.mode()==Tactics.WON||sheet.mode()==Tactics.END_WIN)&&sheet.origin()==receiptOrigin&&
                receiptChoice!=0&&System.nanoTime()<receiptUntil){
            int choice=receiptChoice;receiptChoice=0;
            var p=Minecraft.m_91087_().f_91074_;
            if(p!=null)p.m_5661_(Component.m_237113_(sheet.flags()>0
                    ?"水城宝匣待补发 "+sheet.flags()+" 个，腾出背包空位后自动领取"
                    :"已领取水城宝匣 × "+sheet.token()),true);
            if(choice==AGAIN)VaultNet.decide(Tactics.REENTER,sheet.origin(),0);
            return;
        }
        TacticalScreen.open(sheet);
    }

    @Override public boolean m_7043_(){return false;}
    @Override public void m_7379_(){} // Esc must never silently cash out.
    @Override public boolean m_7933_(int key,int scan,int mods){
        if(key>=49&&key<=51)choose(key-48);
        return true;
    }
    @Override public boolean m_6375_(double x,double y,int button){
        if(button==0)choose(buttonAt(width,height,frozen!=null,(int)x,(int)y));
        return true;
    }
    private void choose(int id){
        if(!buttonPainted||action!=0||closed||id<1||id>3)return;
        if(id==ENDLESS){
            if(frozen!=null||voteCooldown>0)return;
            voteCooldown=40;feedback="已就绪，等待队友";
            VaultNet.decide(Tactics.ENDLESS,origin,0);
            return;
        }
        action=id;leaving=System.nanoTime();curtainDrawn=false;
    }
    static int pitch(int w,boolean extra){return min(100,max(1,(w-12)/(extra?2:3)));}
    static int line(int h){return h-max(32,min(46,h/6));}
    static int buttonAt(int w,int h,boolean extra,int x,int y){
        int pitch=pitch(w,extra),count=extra?2:3,left=(w-pitch*count)/2,dy=y-line(h);
        if(dy<0||dy>=21||x<left||x>=left+count*pitch)return 0;
        int dx=x-left;
        if(dx%pitch<2||dx%pitch>=pitch-2)return 0;
        return dx/pitch+(extra?2:1);
    }

    private void menu(GuiGraphics g,int w,int h,int px,int py,float t){
        boolean extra=frozen!=null;
        int cx=w/2,cy=max(7,min(22,h/15)),span=min(286,w-14);
        int x=(w-span)/2;
        String title=extra?"无尽 · 守住 "+cleared+" 层":"沉月水城 · 挑战成功";
        String details="";
        if(result!=null){
            var b=FireView.current();
            if(b!=null&&b.origin==origin)details=FireCard.form(b.form,b.awake)+"  ·  ";
            var stats=VaultNet.water();
            if(stats!=null&&stats.origin()==origin)details+="等级 "+stats.level()+"  ·  ";
            details+="击败 "+result.kills();
        }
        int strip=h>=180?45:32;
        CollectionBook.frame(g,x,cy,span,strip,0xde08192a,0xff69717b);
        box(g,x+9,cy,span-18,1,GOLD);
        center(g,cx,cy+7,fit(title+"   水城宝匣 × "+Endless.reward(cleared),span-9),GOLD);
        center(g,cx,cy+20,fit(details,span-8),WHITE);
        if(strip>32)center(g,cx,cy+33,fit(extra?"无尽倒下仍算通关，返航后领取奖励":"无尽锁定构筑，每层新增宝匣递增 15%",span-8),MINT);
        int count=extra?2:3,pitch=pitch(w,extra),left=(w-pitch*count)/2,y=line(h);
        int hover=buttonAt(w,h,extra,px,py);
        String hint=!feedback.isEmpty()?feedback:hover==AGAIN?"领取奖励后重新准备出征":
                hover==ENDLESS?"继续使用当前构筑，无尽中不再升级":"云雾合拢后返回主世界";
        int bw=min(w-10,width(hint)+12);
        box(g,cx-bw/2,y-16,bw,13,0xcf08192a);
        center(g,cx,y-14,fit(hint,bw-4),WHITE);
        for(int i=0;i<count;i++){
            int id=i+(extra?2:1),bx=left+pitch*i+2;
            boolean hot=id==hover;
            int color=id==ENDLESS?MINT:id==AGAIN?WHITE:GOLD;
            String text=id==ENDLESS?"1  无尽挑战":id==AGAIN?"2  再战一局":"3  结束返航";
            CollectionBook.frame(g,bx,y,pitch-4,21,hot?0xff214761:0xf0102538,hot?WHITE:color);
            if(hot)box(g,bx+3,y+18,pitch-10,1,color);
            center(g,bx+(pitch-4)/2,y+6,fit(text,pitch-10),hot?WHITE:color);
        }
        buttonPainted=true;
    }
    // No GL program is required for the low-end fallback.
    private void fallback(GuiGraphics g,int w,int h,float t){
        if(t<2.16f){FloorTide.clouds(g,w,h,min(1,t/2.16f),t);return;}
        int horizon=h*55/100,m=w/2-24,y=h*66/100+(int)(sin(t*1.9)*2);
        box(g,0,0,w,h,0xff102343);
        box(g,0,horizon,w,h-horizon,0xff1a4963);
        for(int i=0;i<60;i++){
            int x=(i*67+12)%max(1,w),v=(i*43+7)%max(1,horizon);
            box(g,x,v,1,1,i%5==0?GOLD:0xff75a2bd);
            int col=0x762f8399;
            box(g,(x+(int)(i+t*9))%max(1,w),horizon+v*2/3,7+i%7,1,col);
        }
        for(int i=0;i<9;i++)box(g,m-38+2*i,y+i,76-4*i,1,i==2?GOLD:0xff201939);
        box(g,m-4,y-35,2,35,0xff291d38);box(g,m+13,y-25,2,25,0xff291d38);
        for(int i=0;i<21;i++){
            box(g,m-6-i,y-30+i,i+1,1,0xffe9e4ba);
            box(g,m-1,y-30+i,i/2+1,1,0xffc08961);
        }
        for(int i=0;i<16;i++)box(g,m+16,y-22+i,i+1,1,0xfffaf0c2);
        box(g,m-2,y-35,10,4,0xffd64843);
        if(t<MENU_AT)FloorTide.clouds(g,w,h,(MENU_AT-t)/.7f,t);
    }
    @Override public void m_88315_(GuiGraphics g,int px,int py,float partial){
        if(closed)return;
        int w=width=g.m_280182_(),h=height=g.m_280206_();
        long now=System.nanoTime();
        float t=max(0,(now-opened)*1e-9f);
        // Keep the ship in the composition while the player considers a vote.
        sea.age=t<=5?t:5+1.55f*(float)sin((t-5)/1.55);
        g.m_280262_();
        if(!fallback){
            try{sea.paint(null,null);}
            catch(IOException|RuntimeException|LinkageError bad){fallback=true;}
        }
        if(fallback)fallback(g,w,h,t);
        if(action==0&&t>=MENU_AT)menu(g,w,h,px,py,t);
        if(action!=0){
            float age=max(0,(now-leaving)*1e-9f);
            g.m_280262_();
            boolean done=false;
            if(!fallback)try{
                mist.draw(null,age,-1f,null);done=true;
            }catch(IOException|RuntimeException|LinkageError bad){fallback=true;}
            if(!done)FloorTide.clouds(g,w,h,min(1,age/CLOSE),age);
            if(age>=CLOSE)curtainDrawn=true;
        }
    }
}
