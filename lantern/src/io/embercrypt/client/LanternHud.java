package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.LanternUI.*;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.FireHud.in;
import static io.embercrypt.client.WaterHud.width;
import static java.lang.Math.*;

/** The regular play overlay, in logical GUI coordinates. No local replica of the player's build. */
final class LanternHud {
    private static final String[] FLOORS={"壹","贰","叁","肆","伍"};
    static final int[] SCALES={100,115,85};
    static int zoom,inspectCooldown;
    static boolean inbox;
    private static int chestOrigin, chestTicks, wave;
    private static String hpRate,attackRate;
    private static boolean tracking, opened;
    private static boolean settings;
    private static int owner;
    private LanternHud(){}

    static boolean active(Frame f){
        if(f==null||f.offer()!=0||f.phase()==Journey.Phase.COMPLETE.ordinal()||
            !Moon.series(f.seed())||FloorTide.active())return false;
        var v=FireHud.match(f);
        return v!=null&&v.mode!=5&&!v.shopping;
    }
    static void tick(Frame f,boolean inside){
        LanternDeparture.arrive(f,inside);
        if(inspectCooldown>0)inspectCooldown--;
        int[] ss=PortWire.current();
        if(!inside||f==null||ss[0]!=1){
            tracking=false;chestTicks=0;
        }else{
            boolean seen=ss[28]==1;
            if(!tracking||f.origin()!=chestOrigin||f.room()>=3){
                chestOrigin=f.origin();tracking=f.room()<3;chestTicks=0;
            }else if(!opened&&seen)chestTicks=80;
            else if(chestTicks>0)chestTicks--;
            opened=seen;
        }
        if(!inside||f==null){close();inspectCooldown=0;return;}
        if(settings&&(f.origin()!=owner||!active(f)||Minecraft.m_91087_().f_91080_!=null))close();
    }
    static void close(){settings=false;inbox=false;}
    static boolean key(int key){
        if(!settings)return false;
        if(key==256||key==259){if(inbox)inbox=false;else close();return true;}
        if(key==FireHud.DRAFT||key==FireHud.SHOP||key==69)close();
        return false;
    }
    record Layout(int w,int h,int mx,int my){}
    static Layout layout(int w,int h){
        double preferred=max(1,min(w/576.,h/324.))*SCALES[zoom]/100.;
        double scale=min(preferred,min(w/320.,h/180.));
        int cols=max(320,(int)round(w/scale)),rows=max(180,(int)round(h/scale));
        return new Layout(cols,rows,VaultHud.sx(cols,VaultView.u),VaultHud.sy(rows,VaultView.v));
    }
    static boolean show(GuiGraphics g,int width,int height,Frame f,int[] s){
        if(width<=0||height<=0)return false;
        var v=FireHud.match(f);
        if(v==null)return false;
        var l=layout(width,height);
        if(g==null)return layer(null,l,f,v,s);
        FireDesk.away();
        FireHud.viewport=l.w;
        var pose=g.m_280168_();
        pose.m_85836_();
        try{
            pose.m_85841_(width/(float)l.w,height/(float)l.h,1);
            // Batch the clipped frames and meters, restoring the pose before
            // the native cursor, world and any modal use the actual GUI size.
            g.m_286007_(() -> layer(g,l,f,v,s));
        }finally{pose.m_85849_();}
        return false;
    }

    private static boolean layer(GuiGraphics g,Layout l,Frame f,FireView v,int[] s){
        boolean click=g==null;
        if(settings&&owner!=f.origin())close();
        if(FireGateMenu.chart(g,l.w(),l.h(),f,l.mx(),l.my(),!settings&&!HarborUI.modal()))return true;
        if(settings&&click)return preferences(null,l,v);
        int w=l.w,h=l.h,p=pad(w,h),right=w-p,bottom=h-p;
        boolean blocked=settings||HarborUI.modal();
        int mx=blocked?-1:l.mx,my=blocked?-1:l.my;
        boolean act=HarborUI.canAct(f,s),available=HarborUI.available(f,s);
        boolean vote=available&&s[5]!=0;
        int npc=act&&!vote?HarborMenu.nearby(s):0;
        boolean shop=!vote&&npc==0&&HarborUI.market(v.near)&&f.endless()==0;
        int barW=max(116,min(168,w*28/100)),barH=h<225?52:57;
        int barY=bottom-barH;
        int headW=max(115,min(151,w/4)),headH=31;
        int buttonW=max(67,min(88,w*146/1000)),buttonH=h<225?19:23;
        int ex=right-buttonW,ey=bottom-buttonH, jy=ey-buttonH-4;
        if(!click){
            location(g,p,headW,headH,f,s);
            vitals(g,p,barY,barW,barH,v);
        }
        if(in(mx,my,p,p,headW,headH)&&click)return true;
        boolean on=f.hunt()>=0;
        if(button(g,right-111,p,70,20,on?"自动 · 开":"自动 · 关",on?JADE:WOOD,mx,my,true)&&click){
            VaultView.toggle();return true;
        }
        if(button(g,right-37,p,37,20,"设置",WOOD,mx,my,true)&&click){
            settings=true;owner=f.origin();return true;
        }
        if(LanternReport.live(g,w,h,f,mx,my)&&click)return true;

        boolean gaze=available&&!vote&&(s[31]==1||s[31]==2);
        int infoY=p+headH+4;
        if(gaze){
            if(button(g,p,infoY,75,19,s[31]==2?"女神注视":"注视 · 潜伏",JADE,mx,my,act)&&click){
                if(act)HarborUI.select(HarborMenu.GAZE);
                return true;
            }
            infoY+=22;
        }
        if(!click&&available&&f.room()<3)quest(g,w,h,p,infoY,headW,s);
        if(!click&&f.endless()>0){
            int size=Math.min(66,barY-infoY-24);
            int current=f.endless();
            if(wave!=current){
                wave=current;
                hpRate="生命 ×"+LanternWave.life(current);
                attackRate="攻击 ×"+LanternWave.attack(current);
            }
            if(size>=21){
                panel(g,p,infoY,headW,size);
                LanternArt.wash(g,"storm",p+3,infoY+3,headW-6,size-6,0xba160f1f);
                mid(g,"已守住 "+(f.endless()-1)+" 波",p+headW/2,infoY+(size>=33?6:(size-8)/2),headW-12,AMBER);
                if(size>=60){
                    mid(g,"本波出战 "+LanternWave.size(current)+" 只",p+headW/2,infoY+17,headW-12,IVORY);
                    mid(g,hpRate,p+headW/2,infoY+28,headW-12,IVORY);
                    mid(g,attackRate,p+headW/2,infoY+39,headW-12,IVORY);
                }
                if(size>=33)mid(g,"构筑冻结 · 落败仍通关",p+headW/2,infoY+size-13,headW-12,AMBER);
            }
        }
        if(button(g,ex,ey,buttonW,buttonH,"E  构筑",WOOD,mx,my,true)&&click){
            if(inspectCooldown==0&&!FloorTide.blocking()){
                inspectCooldown=8;
                VaultNet.decide(Tactics.INSPECT,f.origin(),0);
            }
            return true;
        }
        boolean second=vote||npc!=0||shop;
        if(second){
            String caption=vote?(s[5]==1?"登船":"返港")+" "+s[6]+"/"+s[7]+" "+s[13]+"秒":
                npc==0?"集市":HarborMenu.name(s,npc);
            int jw=vote?max(110,buttonW):buttonW;
            boolean enabled=shop?v.canOpen:act;
            if(button(g,right-jw,jy,jw,buttonH,"J  "+caption,JADE,mx,my,enabled)&&click){
                if(enabled)HarborUI.key(FireHud.SHOP,f);
                return true;
            }
        }
        if(in(mx,my,p,barY,barW,barH)&&click){
            if(!vote&&FireHud.canReview(f,v))HarborUI.key(FireHud.DRAFT,f);
            return true;
        }
        if(f.endless()==0&&v.waiting>0&&!vote){
            boolean manual=FireHud.canReview(f,v);
            String state=v.queued?"已预约":!manual?"战后自动":v.form==0&&v.progress>=5?"晋升":
                v.insights>0&&v.insights==v.waiting?"领悟":"选祝福";
            String caption=(manual?"K  ":"")+state+(v.waiting>1?" ×"+v.waiting:"");
            int kx=p+barW+6,kw=min(ex-kx-4,max(61,width(caption)+15));
            boolean hot=button(g,kx,ey,kw,buttonH,caption,v.queued?JADE:RED,mx,my,manual);
            if(hot&&click){if(manual)HarborUI.key(FireHud.DRAFT,f);return true;}
            if(hot&&!click){
                String hint=!manual?"战后自动选牌":v.queued?"再按 K 取消预约":
                    f.phase()==Journey.Phase.COMBAT.ordinal()?"预约战后选牌":"继续选牌";
                int tw=min(width(hint)+12,ex-kx-3);
                panel(g,kx,ey-19,tw,16);mid(g,hint,kx+tw/2,ey-15,tw-6,IVORY);
            }
        }
        if(echoes(g,p,barY,barW,mx,my,v)&&click)return true;
        if(FireGateMenu.lantern(g,w,h,f,mx,my,right,(second?jy:ey)-3,LanternReport.boundary(w,h,f)))return true;
        if(!click&&chestTicks>0&&!blocked&&!vote)treasure(g,w,p,chestTicks);
        if(settings)return preferences(g,l,v);
        return false;
    }

    private static void location(GuiGraphics g,int p,int span,int height,Frame f,int[] s){
        int tier=max(0,min(4,f.room()/3));
        String district=Moon.district(f.seed(),tier),line;
        var a=f.atlas();
        if(f.endless()>0){
            district="无尽挑战";
            line="已获 "+Endless.reward(f.endless()-1)+" · 本波 "+Endless.reward(f.endless());
        }else if(HarborUI.island()){
            district="海盗老巢";
            line=s[4]==2?"迎战黑帆船长":s[4]==3?"返回码头":"登岛探索";
        }else if(f.atEntry()){
            var player=Minecraft.m_91087_().f_91074_;
            boolean arrived=player!=null&&a!=null&&player.m_20189_()-f.origin()-a.node(0).z()-.5<=7.9;
            line=arrived?"等队友走进码头":"沿箭头走进码头开战";
        }else if(Moon.storm(f.seed(),f.room())){
            line=f.node()==0?"候战厅 · 沿堤前进":"风暴之眼 · 首领战";
        }else if(f.node()==6&&Moon.cleared(f.visited(),6)){
            line=a!=null&&Moon.explore(a)?Expedition.exit(a)+" · 已开":"北侧传送门已开启";
        }else{
            String site=a==null?Moon.name(f.node()):Expedition.site(a,f.node());
            String goal=f.phase()==Journey.Phase.COMBAT.ordinal()?
                f.node()==6?"终点守卫":"清剿守卫":tier==3?"水闸 "+Moon.gates(f.visited())+"/2":"探索";
            line=site+" · "+goal;
        }
        panel(g,p,p,span,height);
        draw(g,FLOORS[tier],p+14,p+11,19,1.48f,AMBER,true);
        box(g,p+26,p+5,1,height-10,0xff986239);
        int left=p+32,free=span-38;
        String coins=f.endless()>0?"第"+f.endless()+"波":f.coins()+"金";
        int money=min(width(coins),free-42);
        draw(g,district,left,p+5,free-money-4,1.12f,IVORY,false);
        text(g,coins,p+span-6-money,p+5,money,AMBER);
        text(g,line,left,p+17,free,AMBER);
    }

    private static void vitals(GuiGraphics g,int x,int y,int w,int h,FireView v){
        var player=Minecraft.m_91087_().f_91074_;
        int hp=player==null?0:max(0,(int)ceil(player.m_21223_()));
        int cap=player==null?0:max(1,(int)ceil(player.m_21233_()));
        int mp=max(0,(int)v.mana),maxMp=max(0,round(v.max));
        int goal=Blessings.GOAL,xp=max(0,v.xp)%goal;
        panel(g,x,y,w,h);
        String rank="等级 "+v.level;
        int rankW=min(width(rank),w/2-4);
        text(g,"火焰法师",x+7,y+5,w-rankW-17,IVORY);
        text(g,rank,x+w-7-rankW,y+5,rankW,AMBER);
        int row=(h-15)/3,top=y+15;
        meter(g,x+7,top,w-14,"生命",hp,cap,0xffd84625,0xfffa754c);
        meter(g,x+7,top+row,w-14,"法力",mp,maxMp,0xff307e9e,0xff70bdd1);
        meter(g,x+7,top+row*2,w-14,"经验",xp,goal,0xff987337,0xffdbb45f);
        if(v.recovering&&maxMp>0){
            float reserve=v.form==2?25f/maxMp:.3f;
            box(g,x+30+round((w-38)*min(1,reserve)),top+row,1,10,IVORY);
        }
    }
    private static void meter(GuiGraphics g,int x,int y,int span,String name,int n,int max,int ink,int shine){
        text(g,name,x,y+1,20,IVORY);
        int start=x+23,w=span-23,fill=max>0?round(w*min(1,n/(float)max)):0;
        box(g,start,y,w,10,0xff211117);
        if(fill>0){box(g,start,y,fill,10,ink);box(g,start,y,fill,1,shine);}
        mid(g,max>0?n+" / "+max:"—",start+w/2,y+1,w-4,IVORY);
    }
    private static boolean echoes(GuiGraphics g,int p,int by,int span,int mx,int my,FireView v){
        int y=by-20,count=0;
        String detail=null;
        for(int id:FireCard.ECHOES)if(v.lv(id)>0&&count<3){
            int x=p+span-16-count++*18,t=v.timers[FireCard.timer(id)];
            if(in(mx,my,x,y,16,16)){
                if(g==null)return true;
                detail=FireCard.name(v.form,id)+" · "+FireHud.time(v,id);
            }
            if(g!=null){
                panel(g,x,y,16,16);
                g.m_280262_();
                int icon=FireHud.EMBLEMS[id];
                CollectionBook.icon(g,icon==36?7:icon,x+2,y+2,12);
                if(t>0){
                    box(g,x+1,y+1,14,14,0xb1090505);
                    mid(g,""+((t+19)/20),x+8,y+4,14,IVORY);
                }
            }
        }
        if(g==null)return in(mx,my,p,y,span-count*18,16);
        int sw=span-count*18;
        panel(g,p,y,sw,16);
        String spell=v.recovering?"火焰箭 · 回蓝":v.charge>0?"吟唱 "+v.charge+"%":
            FireCard.form(v.form,false)+(v.form==0?" "+v.progress+"/5":"");
        mid(g,spell,p+sw/2,y+4,sw-9,v.recovering?0xffa2deef:AMBER);
        if(v.charge>0)box(g,p+4,y+14,round((sw-8)*min(100,v.charge)/100f),1,AMBER);
        if(detail!=null){
            int size=min(140,width(detail)+12);
            panel(g,p,y-18,size,16);mid(g,detail,p+size/2,y-14,size-8,IVORY);
        }
        return false;
    }
    private static void quest(GuiGraphics g,int w,int h,int p,int y,int span,int[] s){
        String task=HarborMenu.quest(s);
        if(task.isEmpty())return;
        var cam=VaultView.projection();
        panel(g,p,y,span,18);
        if(cam!=null&&(s[4]==1||s[4]==3)&&s[5]==0){
            var guide=HarborUI.direction(cam,w,h,s);
            HarborUI.arrow(g,p+span-11,y+8,guide.angle(),AMBER);
            task=(s[4]==1?"前往岛心":"返港码头")+"  "+guide.steps()+"格";
            text(g,task,p+6,y+5,span-24,IVORY);
        }else text(g,(s[12]==1?"藏宝图 · ":"")+task,p+6,y+5,span-12,IVORY);
    }

    // The actual payout belongs to the server. Show the notice only on a
    // live false-to-true transition, never on initial sync or reconnection.
    static void treasure(GuiGraphics g,int w,int p,int ticks){
        int sz=Math.min(160,w/2),x=(w-sz)/2,y=p+36-Math.max(0,ticks-72);
        panel(g,x,y,sz,46);
        LanternArt.draw(g,"box",x+4,y+4,38,38);
        text(g,"荷塘尽头",x+48,y+6,sz-52,AMBER);
        text(g,"隐藏宝箱已开启",x+48,y+19,sz-52,IVORY);
        text(g,"获得 6 金",x+48,y+31,sz-52,MUTED);
        box(g,x+3,y+44,Math.max(1,(sz-6)*ticks/80),1,AMBER);
    }
    private static boolean preferences(GuiGraphics g,Layout l,FireView v){
        if(inbox){
            if(LanternInbox.show(g,l.w,l.h,l.mx,l.my))inbox=false;
        }else if(LanternSettings.show(g,l.w,l.h,l.mx,l.my,v))close();
        return true;
    }
}
