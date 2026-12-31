package io.embercrypt.client;

import io.embercrypt.FireCard;
import io.embercrypt.PortWire;
import io.embercrypt.FireView;
import io.embercrypt.FireRates;
import net.minecraft.client.gui.GuiGraphics;
import java.util.StringJoiner;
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
        int span=min(w-12,356),left=(w-span)/2,top=(h-128)/2,buttonY=top+81;
        int half=(span-24)/2;
        boolean keep=in(px,py,left+9,buttonY,half,21),split=in(px,py,left+15+half,buttonY,half,21);
        if(g==null){if(keep)v.act(19);else if(split)v.act(18);return;}
        frame(g,left,top,span,128,FireHud.INK,EDGE);
        box(g,left+4,top+1,span-8,1,GOLD);
        seal(g,w/2-10,top+7,20,47,GOLD);
        center(g,w/2,top+33,"精英领悟  ×"+v.insights,GOLD);
        center(g,w/2,top+49,v.form==0?"晋升后可选择专属祝福":"当前形态的专属祝福已集齐",WHITE);
        center(g,w/2,top+62,v.form==0?"法术或火法  "+v.progress+"/5  ·  分解不影响晋升资格":"保留至重铸后使用，或换取基础祝福",DIM);
        button(g,left+9,buttonY,half,21,"保留领悟 K",MINT,keep,true);
        button(g,left+15+half,buttonY,half,21,"拆为 2 次基础",SKY,split,true);
        center(g,w/2,top+111,"普攻专精 · 敬请期待",DIM);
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
        int pitch=min(138,(w-8)/3),span=pitch*3,x=(w-span)/2,area=min(195,h-23);
        int top=18+(h-18-area)/2,cy=top+20,ch=area-46,foot=top+area-22;
        boolean hold=in(px,py,x+span-91,foot,89,20);
        if(g==null&&hold){v.act(15);return;}
        if(g!=null){
            frame(g,x+2,top,span-4,18,FireHud.INK,EDGE);
            center(g,w/2,top+5,"法术晋升  ·  选择二阶形态",GOLD);
            button(g,x+span-91,foot,89,20,"稍后晋升 K",MINT,hold,true);
            button(g,x+2,foot,span-97,20,"普攻专精 · 敬请期待",DIM,false,false);
        }
        for(int i=0;i<PATHS.length;i++){
            int form=PATHS[i],left=x+i*pitch+2,cw=pitch-4,cx=left+cw/2;
            int tone=i==0?HEAT:i==1?GOLD:BLAZE;
            boolean over=in(px,py,left,cy,cw,ch);
            if(g==null){if(over)v.act(5+form);continue;}
            frame(g,left,cy,cw,ch,over?FOCUS:BASE,over?WHITE:tone);
            box(g,left+4,cy+1,cw-8,1,tone);
            int mid=cy+ch/3;
            center(g,cx,cy+7,(i+1)+"  "+FireCard.form(form,false),tone);
            motion(g,form,left+3,mid-3,cw-6);
            center(g,cx,mid+14,MOTIFS[form],WHITE);
            var r=preview(v,form);
            center(g,cx,mid+27,cadence(form,r),MINT);
            center(g,cx,mid+38,fit(value(r.costPerSecond())+" 蓝/秒",cw-4),SKY);
            if(ch>=122)center(g,cx,mid+50,FireRates.reach(form,v.levels)+" 格",DIM);
            center(g,cx,cy+ch-15,FORGE[form],over?WHITE:DIM);
        }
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
        sync(v);
        int span=min(458,w-10),height=min(224,h-10),x=(w-span)/2,y=(h-height)/2;
        boolean local=fixedTab(desk)>=0;
        int a=x+6,b=y+(local?23:44),foot=y+height-26,bw=span-12,ch=foot-b-4;
        int left=min(158,bw*43/100),rx=a+left+5,right=bw-left-5,cx=rx+right/2;
        int tone=switch(tab){case 0->CardStyle.ECHO;case 1->HEAT;case 2->CardStyle.MARK;default->CardStyle.GIFT;};
        if(g!=null){
            frame(g,x,y,span,height,FireHud.INK,EDGE);
            box(g,x+3,y+1,span-6,1,tone);
            label(g,a+3,y+7,local?MarketMenu.name(desk):"沉月集市",local?tone:GOLD);
            String cash=v.coins+" 金";
            label(g,x+span-9-width(cash),y+7,cash,GOLD);
            center(g,w/2,y+7,fit(FireCard.form(v.form,false)+" · 共鸣 "+v.resonances().length+"/3",span-155),MINT);
        }
        if(!local)for(int i=0;i<REGULAR;i++){
            int u=a+bw*i/REGULAR,ww=a+bw*(i+1)/REGULAR-u-2;
            boolean over=in(px,py,u,y+21,ww,19);
            if(g==null){if(over){tab=i;index=0;return;}}
            else button(g,u,y+21,ww,19,SERVICES[i],i==tab?tone:WHITE,over||i==tab,true);
        }
        if(tab==3){FireShrine.draw(g,px,py,v,a,b,bw,ch,foot);return;}
        int[] items=ITEMS[tab];
        int cols=items.length>5?2:1,pitch=ch/((items.length+cols-1)/cols),slot=left/cols;
        for(int i=0;i<items.length;i++){
            int id=items[i],u=a+slot*(i%cols),top=b+(i/cols)*pitch,mid=top+(pitch-2)/2;
            boolean over=in(px,py,u,top,slot-2,pitch-2);
            if(g==null){if(over){index=i;return;}continue;}
            boolean selected=index==i,owned=tab==1?v.form==id:v.lv(id)>0;
            frame(g,u,top,slot-2,pitch-2,selected?FOCUS:BASE,over?WHITE:selected?tone:EDGE);
            if(tab!=1)box(g,u+1,top+1,2,pitch-4,CardStyle.tone(id));
            int color=owned?MINT:selected?WHITE:DIM;
            String name=tab==1?FireCard.form(id,false):FireCard.name(v.form,id);
            if(cols==1){
                icon(g,tab==1?FORMS[id]:EMBLEMS[id],u+5,mid-8,16);
                label(g,u+25,mid-4,fit((i+1)+"  "+name,slot-31),color);
            }else{
                icon(g,EMBLEMS[id],u+3,mid-7,14);
                label(g,u+19,mid-4,fit(name,slot-22),color);
            }
        }
        int id=items[index],cost=cost(v,id),confirm=106,buyX=x+span-6-confirm;
        boolean over=in(px,py,buyX,foot,confirm,21),exit=in(px,py,a,foot,64,21);
        if(g==null){if(exit)v.act(5);else if(over)buy(v);return;}
        frame(g,rx,b,right,ch,BASE,tone);
        String name=tab==1?FireCard.form(id,false):FireCard.name(v.form,id);
        String note,info,tag;
        if(tab==1){
            var r=preview(v,id);
            tag=MOTIFS[id]+" · "+FireRates.reach(id,v.form==id?v.levels:new int[FireCard.COUNT])+"格";
            info=cadence(id,r)+" · "+value(r.costPerSecond())+" 蓝/秒。";
            int refund=0;
            StringJoiner removed=new StringJoiner("、");
            for(int t:FireCard.TALENTS)if(v.lv(t)>0){refund++;removed.add(FireCard.name(v.form,t));}
            if(id==v.form)info+="当前形态，无需重铸。";
            else if(id==3&&v.form!=1)info+="由烈焰风暴改造获得。";
            else if(v.form==0)info+="先收集 5 张法术或火法卡。";
            else if(refund>0)info+="返还 "+refund+" 次领悟，移除"+removed+"。";
            else info+=FORGE[id]+"。";
            note="保留其他祝福 · 异系女神祝福休眠";
            for(int gift:FireCard.GIFTS)if(v.lv(gift)>0&&v.form!=id){
                if(FireCard.active(v.form,gift))note="保留其他祝福 · "+FireCard.name(v.form,gift)+"休眠";
                if(FireCard.active(id,gift))note+=" · "+FireCard.name(id,gift)+"生效";
            }
        }else{
            tag=FireCard.tags(v.form,id);
            if(v.form==0&&v.progress<5&&FireCard.spell(id)&&cost>=0)tag+=" · 晋升+1";
            int rank=min(FireCard.cap(id),v.lv(id)+1);
            if(tab==0)name+=" · "+rank+" 级";
            info=effect(v,id,rank);
            if(tab==0)note=id==14?"落雷 → 复雷 → 雷暴":"独立冷却 · 无额外耗蓝";
            else note=FireCard.recipe(v.form,v.levels,id);
        }
        center(g,cx,b+6,fit(name,right-10),tone);
        CardStyle.tags(g,cx,b+18,right-10,tag);
        int footH=max(15,11*min(3,wrap(note,right-12).size())+4);
        prose(g,cx,b+30,right-12,ch-31-footH,info,WHITE);
        box(g,rx+8,b+ch-footH-1,right-16,1,EDGE);
        prose(g,cx,b+ch-footH+1,right-12,footH-2,note,MINT);
        button(g,a,foot,64,21,"离开 J",MINT,exit,true);
        String status=switch(tab){
            case 0 -> v.lv(id)>0?"当前 "+v.lv(id)+"/3 级":"共鸣  "+v.resonances().length+"/3";
            case 1 -> v.form==0?"晋升后开放":"返还已选专属";
            default -> v.etched?"本站已用":"本站限铭刻一次";
        };
        center(g,(a+64+buyX)/2,foot+7,fit(status,buyX-a-72),DIM);
        button(g,buyX,foot,confirm,21,action(v,id,cost),GOLD,over,cost>=0&&cost<=v.coins);
    }
}
