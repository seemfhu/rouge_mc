package io.embercrypt.client;

import io.embercrypt.FireView;
import io.embercrypt.Journey;
import io.embercrypt.PortWire;
import io.embercrypt.StormCourt;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.HarborMenu.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static io.embercrypt.client.FireHud.*;
import static java.lang.Math.*;

/** Interaction layer below the existing cursor. World position and all purchases
 * are validated by the server. No extra inventory, screen or font is required. */
final class HarborUI {
    private HarborUI(){}
    private static int open,spot,choice,foot,manualTicks,screenIndex,paintedSeq,paintedMenu,pendingTicks,pendingSeq;
    private static boolean painted,paused;
    private static float zoom;

    static boolean island(){int[] s=PortWire.current();return s[0]==1&&s[4]!=0;}
    static boolean modal(){return open!=0;}
    static boolean pauseRoutes(){
        int[] s=PortWire.current();
        return s[0]==1&&(s[3]==1||s[4]!=0||s[5]!=0||s[11]!=0);
    }
    static boolean pauseAdvance(){
        return pauseRoutes()&&PortWire.current()[10]==0;
    }
    static int battleX(int previous,Frame f){
        int[] s=PortWire.current();
        if(s[0]!=1)return previous;
        return s[4]!=0?s[14]:s[3]==1?f.atlas().node(5).x():previous;
    }
    static int battleZ(int previous,Frame f){
        int[] s=PortWire.current();
        if(s[0]!=1)return previous;
        return s[4]!=0?s[15]:s[3]==1?f.origin()+f.atlas().node(5).z():previous;
    }
    static boolean large(boolean value){return value||island();}
    static boolean arena(boolean large,double x,double z){
        return island()?x*x+z*z<=18.8*18.8:StormCourt.fightingSpace(large,x,z);
    }
    static boolean inside(double x,double z){
        return island()?x*x+z*z<=18.8*18.8:StormCourt.inside(x,z);
    }
    static int routes(GuiGraphics g,int w,int h,Frame f,int x,int y){
        return pauseRoutes()?-1:VoyageBar.show(g,w,h,f,x,y);
    }
    static int centerZ(int home){return island()?PortWire.current()[15]:home;}
    static int navTop(){return island()?PortWire.current()[15]+56:16;}
    static int navBottom(){return island()?PortWire.current()[15]-56:-29002048;}
    static boolean market(boolean show){return show&&!pauseRoutes()&&nearby(PortWire.current())==0;}
    static void statusLabel(GuiGraphics g,int x,int y,String text,int ink){
        if(y!=37||!island()){label(g,x,y,text,ink);return;}
        if(x==13)label(g,x,y,"海盗老巢 · "+switch(PortWire.current()[4]){
            case 2 -> "首领战";
            case 3 -> "返港";
            default -> "登岛";
        },GOLD);
    }
    static void statusCenter(GuiGraphics g,int x,int y,String text,int ink){
        if(y!=37||!island())center(g,x,y,text,ink);
    }
    static boolean available(Frame f,int[] s){
        return s[0]==1&&s[11]==0&&f!=null&&f.offer()==0&&f.endless()==0&&
            f.phase()!=Journey.Phase.COMPLETE.ordinal();
    }
    static boolean canAct(Frame f,int[] s){
        return available(f,s)&&s[10]==0&&f.phase()==Journey.Phase.OPEN.ordinal();
    }
    private static boolean valid(int[] s){
        return switch(open){
            case GAZE -> s[31]==1||s[31]==2;
            case VOTE -> s[5]!=0;
            default -> open>0&&open==nearby(s)&&(!MarketMenu.site(open)||spot==s[39]);
        };
    }
    private static void select(int id){
        open=id;spot=PortWire.current()[39];choice=0;painted=false;
        if(open!=0)VaultView.stop();
    }

    private static boolean requestDesk(Frame f,int[] s){
        FireView v=match(f);
        if(!canAct(f,s)||!MarketMenu.desk(s[9])||s[35]!=s[9]||v==null||!v.canOpen)return false;
        VaultView.stop();
        select(0);
        v.act(4);
        return true;
    }
    private static void interact(int id,Frame f,int[] s){
        // Until the owner snapshot arrives the menu remains a safe preview.
        if(MarketMenu.direct(id,s)&&requestDesk(f,s))return;
        select(id);
    }

    /** Called once at END, after vanilla controls and the existing travel system.
     * A click-to-move or movement key sets override. A routed walk does not. */
    static void tick(Frame f,boolean inside,int override){
        int[] s=PortWire.current();
        if(!inside||f==null||s[0]==0){
            select(0);foot=0;manualTicks=0;pendingTicks=0;zoom=0;screenIndex=0;paused=false;return;
        }
        // Preserve the chosen zoom. Interpolate the boss camera independently,
        // then restore the ordinary projection immediately on return to port.
        if(s[4]==0)zoom=0;
        else zoom=max(0,min(1,zoom+(s[4]==2?.075f:-.075f)));
        boolean lock=pauseRoutes();
        if(lock&&!paused)VaultView.beginPassage();
        paused=lock;
        if(screenIndex!=s[4]){
            int before=screenIndex;
            screenIndex=s[4];
            if(before==0||screenIndex==0)QuayRise.reset();
            VaultView.stop();
        }
        if(pendingTicks>0&&(s[1]!=pendingSeq||--pendingTicks==0))pendingTicks=0;
        int cell=s[19]==1?nearby(s):0;
        boolean entered=cell>0&&cell!=foot;
        foot=cell;
        if(!VaultView.ready()||!canAct(f,s)){
            select(0);manualTicks=0;return;
        }
        if(open!=0&&(!valid(s)||s[5]>0&&open!=VOTE))select(0);
        // The vanilla override counter is cleared when automatic combat is
        // turned off. Follow the manual click path through arrival as well.
        if(VaultView.walking()||s[5]!=0)manualTicks=0;
        else if(override>0||VaultView.moveGoal()!=null)manualTicks=6;
        else if(manualTicks>0)manualTicks--;
        if(entered&&open==0&&manualTicks>0)interact(cell,f,s);
    }
    static float camera(float half){
        float smooth=zoom*zoom*(3-2*zoom);
        return half+max(0,12.75f-half)*smooth;
    }

    /** Keep old route, HUD and report handling intact when there is no interaction. */
    static void render(GuiGraphics g,int w,int h,Frame f){
        int[] s=PortWire.current();
        FireReport.render(g,w,h,f);
        if(!available(f,s))return;
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        if(canAct(f,s)&&valid(s)){
            var m=model(f,s);
            dialog(g,w,h,x,y,s,m);
            painted=true;paintedSeq=s[1];paintedMenu=open;
        }else overlay(g,w,h,x,y,f,s);
    }
    static boolean click(int w,int h,Frame f){
        int[] s=PortWire.current();
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        if(open!=0){
            if(!canAct(f,s)||!valid(s))select(0);
            else dialog(null,w,h,x,y,s,model(f,s));
            return true;
        }
        if(available(f,s)&&overlay(null,w,h,x,y,f,s))return true;
        if(s[0]==1&&s[5]>0&&f!=null&&f.offer()==0&&(onResume(x,y)||onLevel(x,y)))return true;
        return FireReport.click(w,h,f);
    }
    static void key(int key,Frame f){
        int[] s=PortWire.current();
        if(canAct(f,s)){
            if(open!=0&&valid(s)){
                if(key==74||key==256||key==259)select(0);
                else if(key>=49&&key<=52)submit(model(f,s),key-49,s);
                return;
            }
            if(key==74){
                int target=s[5]>0?VOTE:nearby(s);
                if(target>0){interact(target,f,s);return;}
            }
        }
        if(s[0]==1&&s[5]>0&&f!=null&&f.offer()==0&&key==DRAFT)return;
        HarborDraft.key(key,f);
    }
    private static HarborMenu model(Frame f,int[] s){
        FireView v=match(f);
        return build(s,open,v==null?f.coins():v.coins,v==null?0:v.form,choice);
    }
    private static void submit(HarborMenu m,int index,int[] s){
        if(index<0||index>=m.options.size())return;
        var option=m.options.get(index);
        if(!option.available())return;
        int action=option.action();
        if(action==0){select(0);return;}
        // Never reinterpret a click against an as-yet-unpainted price, changed
        // vote or newly eligible blessing. The server checks the same token.
        if(!painted||paintedSeq!=s[1]||paintedMenu!=open||pendingTicks>0)return;
        painted=false;
        if(action==MarketMenu.DESK){requestDesk(io.embercrypt.VaultNet.frame(),s);return;}
        if(action<0){choice=-action;return;}
        pendingSeq=s[1];pendingTicks=12;
        PortWire.send(action,s[1]);
        if(action<=7||action==26||action==27||action==49)select(0);
    }
    private static boolean pill(GuiGraphics g,int x,int y,int w,String text,int tone,int mx,int my,boolean enabled){
        boolean over=in(mx,my,x,y,w,18);
        if(g!=null){
            int color=enabled?over?WHITE:tone:DIM;
            frame(g,x,y,w,18,over&&enabled?FOCUS:0xd3071726,over&&enabled?color:EDGE);
            box(g,x+1,y+3,2,12,color);
            center(g,x+w/2+1,y+5,fit(text,w-7),color);
        }
        return over;
    }

    private static boolean overlay(GuiGraphics g,int w,int h,int mx,int my,Frame f,int[] s){
        boolean act=canAct(f,s);
        if(s[5]==0&&(s[31]==1||s[31]==2)){
            if(pill(g,156,51,74,s[31]==2?"注视 · 可使用":"注视 · 潜伏",s[31]==2?CardStyle.GIFT:VIOLET,mx,my,act)&&g==null){
                if(act)select(GAZE);
                return true;
            }
        }
        int bottom=h-24;
        if(s[5]>0){
            String tally=(s[5]==1?"登船":"返港")+" "+s[6]+"/"+s[7]+" · "+s[13]+"秒  J";
            if(pill(g,7,bottom,121,tally,GOLD,mx,my,act)&&g==null){
                if(act)select(VOTE);
                return true;
            }
            bottom-=20;
        }else if(act){
            int id=nearby(s);
            if(id!=0){
                int size=min(108,max(90,w-219)),x=max(7,min((w-size)/2,w-145-size));
                if(pill(g,x,max(96,bottom-32),size,"J  "+name(s,id),MarketMenu.tone(id),mx,my,true)&&g==null){
                    interact(id,f,s);
                    return true;
                }
                if(tile(g,w,h,s)&&g==null){
                    interact(id,f,s);
                    return true;
                }
            }
        }
        if(g!=null&&f.room()<3){
            String task=quest(s);
            if(!task.isEmpty()){
                int limit=min(145,(w-100)/2-11);
                int tone=s[2]==2?MINT:GOLD;
                frame(g,7,bottom-12,limit,30,0xbb071625,0xff36546a);
                label(g,13,bottom-7,fit("海岛奇兵"+(s[12]==1?" · 藏宝图":""),limit-10),tone);
                var cam=VaultView.projection();
                if(cam!=null&&(s[4]==1||s[4]==3)&&s[5]==0){
                    var guide=direction(cam,w,h,s);
                    arrow(g,limit-2,bottom+8,guide.angle,tone);
                    task=(s[4]==1?"前往岛心":"返港码头")+"  "+guide.steps+"格";
                    label(g,13,bottom+5,fit(task,limit-25),WHITE);
                }else label(g,13,bottom+5,fit(task,limit-10),WHITE);
            }
        }
        return false;
    }

    record Bearing(double angle,int steps){}
    /** Read-only compass. Project two points on the same plane so a jump or
     * a different aspect ratio never rotates the arrow away from the pier. */
    static Bearing direction(io.embercrypt.Navigation.Camera cam,int w,int h,int[] s){
        double x=s[14]+(s[4]==3?5.5:2.5),z=s[15]+(s[4]==3?42.5:19.5);
        var feet=cam.project(cam.x(),97,cam.z());
        var mark=cam.project(x,97,z);
        double direction=atan2(h*(mark.z()-feet.z()),w*(mark.x()-feet.x()));
        return new Bearing(direction,(int)round(hypot(x-cam.x(),z-cam.z())));
    }
    private static void arrow(GuiGraphics g,int x,int y,double a,int color){
        double dx=cos(a),dy=sin(a);
        for(int t=-4;t<=4;t++)
            box(g,x+(int)round(t*dx),y+(int)round(t*dy),2,2,color);
        for(int i=1;i<=3;i++)for(int side=-1;side<=1;side+=2)
            box(g,x+(int)round((4-i)*dx-side*i*dy),y+(int)round((4-i)*dy+side*i*dx),2,2,color);
    }

    /** Ground projections use the current gameplay camera, including zoom and
     * impact shake. Pick by the inverse ray, never by the enclosing rectangle. */
    static boolean hit(io.embercrypt.Navigation.Camera cam,double u,double v,int[] s){
        var p=cam.ray(u,v,s[17]+.03);
        return p.x()>=s[16]&&p.x()<s[16]+1&&p.z()>=s[18]&&p.z()<s[18]+1;
    }
    private static boolean tile(GuiGraphics g,int w,int h,int[] s){
        var cam=VaultView.projection();
        if(cam==null)return false;
        double x=s[16],y=s[17]+.03,z=s[18];
        boolean over=hit(cam,VaultView.u,VaultView.v,s);
        if(g==null)return over;
        int ink=over?WHITE:MarketMenu.site(s[9])?MINT:GOLD;
        var last=cam.project(x,y,z);
        for(int i=0;i<4;i++){
            var end=cam.project(i<=1?x+1:x,y,i==1||i==2?z+1:z);
            int ax=sx(w,last.x()),ay=sy(h,last.z()),dx=sx(w,end.x())-ax,dy=sy(h,end.z())-ay;
            int n=max(1,max(abs(dx),abs(dy)));
            if(n>w||n>h)return false;
            for(int t=0;t<n;t++)if(over||t<2||t>=n-2||t%4==0)
                box(g,ax+dx*t/n,ay+dy*t/n,1,1,ink);
            last=end;
        }
        return over;
    }

    private static void dialog(GuiGraphics g,int w,int h,int mx,int my,int[] s,HarborMenu m){
        int span=min(320,w-16),area=min(158,h-12);
        int x=(w-span)/2,y=(h-area)/2,bottom=y+area-31;
        int tone=MarketMenu.site(open)?MarketMenu.tone(open):open==GAZE?CardStyle.GIFT:open==10||open==8&&s[3]!=2?HEAT:GOLD;
        if(g!=null){
            box(g,0,0,w,h,0x71020a15);
            frame(g,x,y,span,area,FireHud.INK,EDGE);
            box(g,x+2,y+2,span-4,28,BASE);
            box(g,x+1,y,span-2,1,tone);
            icon(g,m.symbol,x+9,y+7,17);
            label(g,x+32,y+11,m.title,tone);
            String hint="J  关闭";
            label(g,x+span-11-width(hint),y+11,hint,DIM);
            center(g,w/2,y+39,fit(m.lead,span-20),WHITE);
            prose(g,w/2,y+52,span-26,bottom-y-59,m.detail,DIM);
            box(g,x+9,bottom-6,span-18,1,EDGE);
        }
        int count=m.options.size(),pitch=(span-16)/count;
        for(int i=0;i<count;i++){
            var item=m.options.get(i);
            int left=x+9+i*pitch;
            boolean over=in(mx,my,left,bottom,pitch-3,22);
            if(g==null){
                if(over){submit(m,i,s);return;}
            }else{
                int accent=item.action()==0?SKY:item.action()==6?BLAZE:tone;
                boolean enabled=item.available()&&(item.action()==0||pendingTicks==0);
                button(g,left,bottom,pitch-3,22,(i+1)+"  "+item.title(),accent,over,enabled);
            }
        }
    }
}
