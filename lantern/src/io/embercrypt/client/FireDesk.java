package io.embercrypt.client;

import io.embercrypt.FireCard;
import io.embercrypt.PortWire;
import io.embercrypt.FireView;
import io.embercrypt.FireRates;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static io.embercrypt.client.FireHud.*;
import static java.lang.Math.*;

/** Client previews. Each transaction checks the server's last hand token.
 * Merely inspecting a new spell, imprint or resonance never spends an offer. */
final class FireDesk {
    private FireDesk(){}
    static final int[] PATHS={1,2,4};
    static final String[] MOTIFS={"瞬发 · 无消耗","持续 · 追踪连射","蓄力 · 范围重击","持续 · 扇形喷吐","持续 · 区域压制"};
    static final String[] FORGE={"基础法术","可改造为吐息","锻造场可重铸","可还原为风暴","锻造场可重铸"};
    private static final String[] SERVICES={"共鸣","重铸","铭刻","女神像"};
    // A normal market has only these three tabs. The altar is a separate world object.
    private static final int REGULAR=3;
    private static final int[][] ITEMS={FireCard.ECHOES,{1,2,4,3},FireCard.MARKS};
    private static int tab,index,origin,desk;
    private static boolean visiting;

    static void away(){visiting=false;FireShrine.reset();}
    static int fixedTab(int site){
        return switch(site){
            case 41 -> 2; // All five inscriptions share one list and one purchase limit.
            case 42 -> 1;
            case 43 -> 0;
            case 44 -> 3;
            default -> -1;
        };
    }
    static void sync(FireView v){
        int site=PortWire.current()[35];
        if(!visiting||origin!=v.origin||desk!=site){
            FireShrine.reset();
            desk=site;tab=Math.max(0,fixedTab(desk));index=0;
            visiting=true;origin=v.origin;
        }
    }

    static void insight(GuiGraphics g,int w,int h,int px,int py,FireView v){
        LanternDeck.insight(g,w,h,px,py,v);
    }

    static FireRates preview(FireView v,int form){
        if(v.form==form)return FireRates.of(form,v.levels,v.speed,v.streak,v.cdr);
        int[] levels=v.levels.clone();
        for(int id:FireCard.TALENTS)levels[id]=0;
        float speed=v.speed;
        if(v.lv(27)>0)speed+=form==2?.15f:v.form==2?-.15f:0;
        return FireRates.of(form,levels,speed,0,v.cdr);
    }
    static String cadence(int f,FireRates rate){
        return f==2?"蓄力 "+value(rate.windupTicks()/20.)+" 秒":
            value(rate.rate())+(f==4?" 支/秒":f==3?" 次/秒":" 发/秒");
    }
    // Small previews illustrate trajectory, without creating world entities or
    // relying on the optional spell renderer while the game canvas is obscured.
    static void motion(GuiGraphics g,int f,int x,int y,int span){
        double t=(System.nanoTime()%2_000_000_000L)/2e9;
        int cx=x+span/2;
        if(f==2){
            double p=t<.75?t/.75:1-(t-.75)*4;
            int r=2+(int)(7*p);
            box(g,cx-r-2,y-r,r*2+4,2*r,0x3bff571e);
            box(g,cx-r,y-r+1,r*2,r*2-2,BLAZE);
            box(g,cx-r+1,y-r+3,r*2-2,max(2,r*2-6),GOLD);
            gem(g,cx,y,WHITE);
            if(t>.75)for(int i=0;i<10;i++){
                double angle=i*PI*.2;
                gem(g,cx+(int)((1-p)*cos(angle)*span*.4),y+(int)((1-p)*sin(angle)*11),HEAT);
            }
        }else if(f==1){
            for(int i=0;i<6;i++){
                double a=(t*2+i/6.)%1;
                int xx=x+8+(int)(a*(span-16)),yy=y+(int)(sin(a*PI*2+i)*8*(1-a));
                box(g,xx-7,yy-1,7,3,0x80ec4d24);gem(g,xx,yy,i%2==0?HEAT:GOLD);
            }
        }else{
            for(int i=0;i<9;i++){
                double p=(t*2+i*.37)%1;
                int xx=x+7+(span-14)*i/8,yy=y-7+(int)(p*17);
                box(g,xx-2,yy-6,1,3,BLAZE);box(g,xx-1,yy-3,1,3,HEAT);
                box(g,xx-1,yy,3,2,GOLD);
            }
        }
    }
    static void promote(GuiGraphics g,int w,int h,int px,int py,FireView v){
        LanternDeck.promote(g,w,h,px,py,v);
    }

    private static int cost(FireView v,int id){
        if(tab==1)return v.form==0||id==v.form?-1:FireCard.forgePrice(v.form,id);
        if(v.lv(id)>=FireCard.cap(id)||tab==2&&v.etched)return -1;
        if(tab>=2&&!FireCard.ready(v.form,v.levels,id))return -1;
        return FireCard.price(id);
    }
    private static void buy(FireView v){
        int id=ITEMS[tab][index],gold=cost(v,id);
        if(gold>=0&&gold<=v.coins)v.act(tab==1?id+5:20+id);
    }
    static void key(FireView v,int k){
        sync(v);
        if(k==SHOP||k==259)v.act(5);
        else if(k==262||k==263){
            if(fixedTab(desk)<0){tab=floorMod(tab+(k==262?1:-1),REGULAR);index=0;}
        }
        else if(tab==3)FireShrine.key(v,k);
        else if(k>=49&&k-49<ITEMS[tab].length)index=k-49;
        else if(k==257||k==335)buy(v);
    }
    static String action(FireView v,int id,int price){
        if(tab==1){
            if(v.form==0)return "请先晋升";
            if(v.form==id)return "当前形态";
            if(price<0)return "需要烈焰风暴";
        }else{
            if(v.lv(id)>=FireCard.cap(id))return tab==0?"已满级":"已获得";
            if(tab==2&&v.etched)return "本站已铭刻";
            if(price<0)return "条件未满足";
        }
        if(price>v.coins)return "还差 "+(price-v.coins)+" 金";
        String verb=switch(tab){
            case 1 -> id==3?"改造":id==1&&v.form==3?"还原":"重铸";
            case 2 -> "铭刻";
            default -> v.lv(id)>0?"升级":v.resonances().length==3?"选替换":"购买";
        };
        return verb+(price==0?"":"  "+price+" 金");
    }

    static void market(GuiGraphics g,int w,int h,int px,int py,FireView v){
        MarketScale.market(g,w,h,px,py,v);
    }

    static void marketBase(GuiGraphics g,int w,int h,int px,int py,FireView v){
        sync(v);
        boolean local=fixedTab(desk)>=0;
        int x=13,b=local?40:63,bw=w-2*x,foot=h-33,ch=foot-b-6;
        if(g!=null){
            String art=switch(tab){case 0->"shop";case 1,3->"shrine";default->"lake";};
            String title=local?MarketMenu.name(desk):"沉月集市";
            LanternCounter.head(g,w,h,art,title,tab==3?"风暴之眼":local?"沉月北市":"行旅补给",v.coins);
        }
        if(!local)for(int i=0;i<REGULAR;i++){
            int u=x+bw*i/REGULAR,ww=x+bw*(i+1)/REGULAR-u-3;
            if(LanternCounter.button(g,u,35,ww,20,SERVICES[i],i==tab?LanternUI.JADE:LanternUI.WOOD,px,py,true)){
                tab=i;index=0;return;
            }
        }
        if(tab==3){FireShrine.draw(g,px,py,v,x,b,bw,ch,foot);return;}
        int[] items=ITEMS[tab];
        int left=tab==2?bw*51/100:bw*31/100,rx=x+left+9,right=bw-left-9;
        if(tab==2){
            if(marks(g,px,py,v,x,b,left,ch,items))return;
        }else{
            int grid=ch-max(59,ch*41/100)-6;
            if(g!=null){
                if(tab==0){
                    int banner=min(43,ch/3);
                    LanternUI.panel(g,x,b,left,banner);
                    center(g,x+left/2,b+6,"船铺 · 共鸣",LanternUI.AMBER);
                    center(g,x+left/2,b+19,fit("主击命中后触发",left-8),LanternUI.IVORY);
                    if(banner>=40)center(g,x+left/2,b+30,fit("同名共鸣可升级",left-8),LanternUI.MUTED);
                }else{
                    int side=min(ch-9,left);
                    LanternCounter.portrait(g,"smith",FireCard.form(v.form,false),x+(left-side)/2,b+(ch-side-8)/2,side,side);
                }
            }
            if(slots(g,px,py,v,rx,b,right,grid,items))return;
            b+=grid+6;ch-=grid+6;
        }
        int id=items[index],price=cost(v,id),confirm=110,buyX=w-x-confirm;
        if(LanternCounter.button(g,x,foot,72,21,"离开 J",LanternUI.WOOD,px,py,true)){v.act(5);return;}
        if(LanternCounter.button(g,buyX,foot,confirm,21,action(v,id,price),LanternUI.RED,px,py,price>=0&&price<=v.coins)){
            buy(v);return;
        }
        if(g==null)return;
        String status=switch(tab){
            case 0 -> v.lv(id)>0?"当前 "+v.lv(id)+"/"+FireCard.cap(id)+" 级":"共鸣  "+v.resonances().length+"/3";
            case 1 -> v.form==0?"晋升后开放":"返还已选专属";
            default -> v.etched?"本站已用":"本站限铭刻一次";
        };
        int sx=x+78,sw=buyX-sx-6;
        LanternUI.panel(g,sx,foot,sw,21);
        center(g,sx+sw/2,foot+6,fit(status,sw-8),LanternUI.IVORY);
        details(g,v,id,rx,b,right,ch);
    }

    private static boolean slots(GuiGraphics g,int px,int py,FireView v,int x,int y,int w,int h,int[] items){
        int cols=tab==0?4:2;
        int slot=w/cols,pitch=h/2;
        for(int i=0;i<items.length;i++){
            int id=items[i],u=x+i%cols*slot,top=y+i/cols*pitch,ww=slot-3,hh=pitch-3;
            boolean over=in(px,py,u,top,ww,hh);
            if(g==null){if(over){index=i;return true;}continue;}
            boolean chosen=index==i,lit=over||chosen;
            if(lit)LanternCounter.paper(g,u,top,ww,hh);
            else LanternUI.panel(g,u,top,ww,hh);
            int ink=lit?LanternCounter.INK:LanternUI.IVORY;
            int minor=lit?LanternCounter.RUBY:LanternUI.AMBER;
            int art=tab==0?EMBLEMS[id]:FORMS[id];
            String name=tab==0?FireCard.name(v.form,id):FireCard.form(id,false);
            int cx=u+ww/2,cy=top+hh/2;
            g.m_280262_();
            if(tab==0){
                int scale=min(26,max(11,hh-25));
                if(hh<38)scale=min(16,hh-14);
                icon(g,art,cx-scale/2,top+2,scale);
                center(g,cx,top+scale+3,fit(name,ww-6),ink);
                if(hh>=38)center(g,cx,top+scale+13,fit((v.lv(id)>=FireCard.cap(id)?"满级":FireCard.price(id)+" 金")+" · "+v.lv(id)+"/"+FireCard.cap(id),ww-5),minor);
                box(g,u+5,top+hh-3,ww-10,1,CardStyle.ECHO);
            }else{
                int side=min(24,hh-10),lx=u+side+10;
                icon(g,art,u+6,cy-side/2,side);
                label(g,lx,cy-10,fit(name,u+ww-lx-5),ink);
                label(g,lx,cy+2,fit(v.form==id?"当前形态":MOTIFS[id],u+ww-lx-5),minor);
            }
        }
        return false;
    }

    // Five independent hit targets share the one server-side station allowance.
    private static boolean marks(GuiGraphics g,int px,int py,FireView v,int x,int y,int w,int h,int[] items){
        int ww=min(66,w/3-1),hh=min(42,h/3-2),cx=x+w/2,cy=y+h/2;
        int[] xs={cx,x+w-ww/2-1,cx+w/5,cx-w/5,x+ww/2+1};
        int[] ys={y+hh/2,cy-h/12,y+h-hh/2,y+h-hh/2,cy-h/12};
        if(g!=null){
            for(int i=0;i<5;i++)line(g,xs[i],ys[i],xs[(i+2)%5],ys[(i+2)%5],0xffc79146);
            for(int i=0;i<5;i++)line(g,cx,cy,xs[i],ys[i],index==i?0xff9bffe3:0xffbf9054);
            LanternUI.panel(g,cx-22,cy-11,44,22);
            center(g,cx,cy-4,v.etched?"已铭刻":"铭",CardStyle.MARK);
        }
        for(int i=0;i<5;i++){
            int id=items[i],u=xs[i]-ww/2,t=ys[i]-hh/2;
            boolean over=in(px,py,u,t,ww,hh);
            if(g==null){if(over){index=i;return true;}continue;}
            boolean active=over||index==i;
            if(active)LanternCounter.paper(g,u,t,ww,hh);
            else LanternUI.panel(g,u,t,ww,hh);
            int scale=hh-17;
            g.m_280262_();
            icon(g,EMBLEMS[id],xs[i]-scale/2,t+3,scale);
            center(g,xs[i],t+hh-12,fit((i+1)+"  "+FireCard.name(v.form,id),ww-5),
                active?LanternCounter.INK:cost(v,id)>=0?CardStyle.MARK:LanternUI.MUTED);
        }
        return false;
    }
    private static void line(GuiGraphics g,int x,int y,int x2,int y2,int c){
        for(int i=0;i<=20;i++)box(g,x+(x2-x)*i/20,y+(y2-y)*i/20,2,2,c);
    }
    private static void details(GuiGraphics g,FireView v,int id,int x,int y,int w,int h){
        LanternCounter.paper(g,x,y,w,h);
        int rank=tab==1?0:min(FireCard.cap(id),v.lv(id)+1);
        String title=tab==1?FireCard.form(v.form,false)+" → "+FireCard.form(id,false):
            FireCard.name(v.form,id)+(tab==0?" · "+rank+" 级":"");
        String info,tail;
        String category;
        if(tab==1){
            var r=preview(v,id);
            category=cadence(id,r)+" · "+value(r.costPerSecond())+" 蓝/秒";
            int refund=0;
            for(int t:FireCard.TALENTS)if(v.lv(t)>0)refund++;
            if(v.form==0)info="先收集 5 张法术或火法卡。";
            else if(id==v.form)info="当前形态，无需重铸。";
            else if(id==3&&v.form!=1)info="由烈焰风暴改造获得。";
            else info="移除专属祝福，返还 "+refund+" 次精英领悟。";
            tail="保留其他祝福 · 异系女神祝福休眠";
            for(int gift:FireCard.GIFTS)if(v.lv(gift)>0&&v.form!=id){
                if(FireCard.active(v.form,gift))tail="保留其他祝福 · "+FireCard.name(v.form,gift)+"休眠";
                if(FireCard.active(id,gift))tail+=" · "+FireCard.name(id,gift)+"生效";
            }
        }else{
            category=FireCard.tags(v.form,id);
            if(v.form==0&&v.progress<5&&FireCard.spell(id)&&cost(v,id)>=0)category+=" · 晋升+1";
            info=effect(v,id,rank);
            tail=tab==0?(id==14?"落雷 → 复雷 → 雷暴":"独立冷却 · 无额外耗蓝"):
                FireCard.recipe(v.form,v.levels,id);
        }
        int cx=x+w/2;
        label(g,x+9,y+7,fit(title,w-18),LanternCounter.RUBY);
        int tagX=tab==2?x+9:x+min(w-32,width(title)+18);
        int tagY=tab==2?y+20:y+7;
        if(tab==1||tab==2)label(g,tagX,tagY,fit(category,x+w-tagX-8),LanternCounter.PINE);
        else{
            int room=x+w-tagX-5;
            box(g,tagX,tagY-2,room,12,LanternUI.WOOD);
            CardStyle.tags(g,tagX+room/2,tagY,room-6,category);
        }
        int here=tagY+14;
        if(tab==2){
            LanternCounter.divider(g,x+10,here,w-20);here+=7;
            LanternCounter.prose(g,x+9,here,w-18,32,info,LanternCounter.INK);
            String missing=FireCard.missing(v.form,v.levels,id);
            int next=here+37;
            label(g,x+9,next,"所需祝福",LanternCounter.RUBY);
            LanternCounter.prose(g,x+9,next+12,w-18,y+h-23-next-12,tail,LanternCounter.INK);
            String state=v.lv(id)>0?"已获得":missing.isEmpty()?"前置已达成":"缺 "+missing;
            center(g,cx,y+h-15,fit(state,w-12),missing.isEmpty()?LanternCounter.PINE:LanternCounter.RUBY);
        }else{
            LanternCounter.prose(g,x+9,here,w-18,y+h-here-19,info,LanternCounter.INK);
            center(g,cx,y+h-15,fit(tail,w-16),LanternCounter.PINE);
        }
    }
}
