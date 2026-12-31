package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static io.embercrypt.FireCard.*;
import static java.lang.Math.*;

/**
 * Client-only projection of a server draft. Decisions are submitted against
 * the painted token; no inventory or player attributes are written here.
 */
final class FireHud {
    private FireHud(){}
    static final int INK=0xff0b1828, BASE=0xff122538, FOCUS=0xff1b3b50, EDGE=0xff39566d,
        HEAT=0xffffa36b, VIOLET=0xffcfb0ff, SKY=0xff88d7ff, BLAZE=0xffff7660;
    static final int SHOP=74, DRAFT=75; // J and K
    static final int[] EMBLEMS={12,6,1,26,4,11,34,8,2,23,7,15,36,5,3,38,23,36,40,5,45,47};
    static final int[] FORMS={23,44,40,38,42};
    static int color(int id){
        if(id<=3)return MINT;
        if(id<=8)return SKY;
        if(id<=13)return HEAT;
        if(id<=19)return VIOLET;
        return id==20?BLAZE:GOLD;
    }
    static boolean in(int px,int py,int x,int y,int w,int h){
        return px>=x&&px<x+w&&py>=y&&py<y+h;
    }
    static FireView match(Frame f){
        var v=FireView.current();
        return f!=null&&v!=null&&v.origin==f.origin()&&v.offer==f.offer()?v:null;
    }
    static String result(int level,int legacy){
        var v=match(VaultNet.frame());
        return "等级 "+level+"   ·   "+(v==null?"":form(v.form,v.awake)+"   ·   ");
    }
    static String mana(FireView v){return max(0,(int)v.mana)+"/"+round(v.max);}
    static String pct(float value){return round(100*value)+"%";}
    static String decimal(float value){
        int tenth=round(value*10);
        return tenth%10==0?""+tenth/10:""+(tenth/10f);
    }
    static String value(double value){
        long cents=round(value*100);
        return cents%100==0?Long.toString(cents/100):Double.toString(cents/100.);
    }
    static String time(FireView v,int id){
        int t=v.timers[id-14];
        return t>0?value(t/20.)+" 秒":"就绪";
    }
    static String rank(FireView v,int id){
        return v.lv(id)+"/"+cap(id);
    }
    // Text wraps at full unicode code points. Prefer a punctuation boundary;
    // never split the numeric token at the end of a line if avoidable.
    static List<String> wrap(String s,int limit){
        List<String> out=new ArrayList<>();
        while(!s.isEmpty()){
            int n=0,last=0;
            while(n<s.length()){
                int end=s.offsetByCodePoints(n,1);
                if(n>0&&width(s.substring(0,end))>limit)break;
                n=end;
                if("，。；、 ·".indexOf(s.charAt(n-1))>=0)last=n;
            }
            if(n<s.length()){
                if(last>0&&last*3>=n*2)n=last;
                else if(Character.isDigit(s.charAt(n))){
                    int k=n;
                    while(k>0&&Character.isDigit(s.charAt(k-1)))k--;
                    if(k>0)n=k;
                }
            }
            out.add(s.substring(0,n).trim());
            s=s.substring(n).stripLeading();
        }
        return out;
    }
    static void prose(GuiGraphics g,int cx,int y,int w,int h,String text,int ink){
        List<String> lines=wrap(text,w);
        int dy=lines.size()*12<=h?12:lines.size()*11<=h?11:10;
        int count=min(max(1,h/dy),lines.size());
        y+=max(0,(h-count*dy)/2);
        for(int i=0;i<count;i++){
            String line=lines.get(i);
            if(i==count-1&&lines.size()>count)line=fit(line+"…",w);
            center(g,cx,y+i*dy,line,ink);
        }
    }
    static void button(GuiGraphics g,int x,int y,int w,int h,String s,int tone,boolean hot,boolean enabled){
        frame(g,x,y,w,h,enabled?hot?FOCUS:BASE:INK,enabled?hot?WHITE:tone:EDGE);
        center(g,x+w/2,y+(h-8)/2,fit(s,w-6),!enabled?DIM:hot?WHITE:tone);
    }
    static void seal(GuiGraphics g,int x,int y,int size,int index,int ink){
        int color=ink&0xffffff;
        for(int i=1;i<=3;i++)box(g,x+i*2,y-i,size-i*4,size+2*i,0x0e000000|color);
        icon(g,index,x,y,size);
    }

    // The original strip retains its route status at y=37. Mana and current
    // spell live immediately below. The market never covers the route options.
    static int pickupMargin(int y){return y<75?155:3;}
    static void strip(GuiGraphics g,int w,int px,int py,FireView v){
        frame(g,7,49,146,23,INK,EDGE);
        int fill=round(136*max(0,min(1,v.mana/max(1,v.max))));
        box(g,12,65,136,3,0xff21384b);
        if(fill>0){
            box(g,12,65,fill,3,v.recovering?0xff4265a4:0xff297fd0);
            box(g,12,65,fill,1,SKY);
        }
        if(v.recovering){
            float threshold=v.form==2?25/max(1,v.max):.3f;
            box(g,12+round(135*min(1,threshold)),64,1,5,WHITE);
        }
        if(v.charge>0)box(g,12,69,max(1,136*min(100,v.charge)/100),1,HEAT);
        String numeric=fit(mana(v),64);
        String state=v.recovering?"火焰箭 · 回蓝":v.charge>0?"吟唱 "+v.charge+"%":form(v.form,v.awake);
        label(g,12,54,fit(state,131-width(numeric)),v.awake?GOLD:HEAT);
        label(g,148-width(numeric),54,numeric,SKY);
        int x=7;
        for(int id=14;id<=19;id++)if(v.lv(id)>0){
            int t=v.timers[id-14];
            frame(g,x,74,18,18,INK,t>0?EDGE:VIOLET);
            icon(g,EMBLEMS[id],x+1,75,16);
            if(t>0){
                box(g,x+1,75,16,16,0xba061523);
                center(g,x+9,79,""+((t+19)/20),WHITE);
            }
            if(in(px,py,x,74,18,18)){
                String tip=fit(name(v.form,id)+" · "+time(v,id),124);
                frame(g,7,95,width(tip)+12,17,INK,EDGE);
                label(g,13,100,tip,VIOLET);
            }
            x+=20;
        }
        if(v.near&&!(w<350&&in(px,py,w-74,7,67,21))){
            button(g,156,31,46,18,v.canOpen?"集市 J":"集市",GOLD,in(px,py,156,31,46,18),v.canOpen);
        }
    }

    static boolean onLevel(int x,int y){return in(x,y,7,23,146,13);}
    static boolean onResume(int x,int y){return in(x,y,69,74,84,18);}
    static boolean canReview(Frame f,FireView v){
        return v!=null&&v.waiting>0&&v.offer==0&&f.endless()==0&&f.phase()!=Journey.Phase.COMPLETE.ordinal()
                &&(v.deferred||v.queued||!v.autoDraft||f.phase()!=Journey.Phase.COMBAT.ordinal());
    }
    static String policy(FireView v){return v.autoDraft?"自动弹出 开":"自动弹出 关";}
    static void resume(GuiGraphics g,Frame f,FireView v,int x,int y){
        if(v.waiting<=0||f.endless()>0)return;
        boolean combat=f.phase()==Journey.Phase.COMBAT.ordinal();
        boolean over=onLevel(x,y)||onResume(x,y),manual=canReview(f,v);
        int tone=v.queued?MINT:GOLD;
        if(over){
            box(g,10,24,140,1,tone);
            box(g,10,35,140,1,tone);
        }else box(g,8,25,2,9,tone);
        String state=v.queued?"已预约":combat?"战后选":"待选";
        button(g,69,74,84,18,state+" ×"+v.waiting+(manual?"  K":""),tone,over,true);
        if(over){
            String hint=!manual?"战后自动弹出，按 E 可设置":v.queued?"再按 K 取消战后选牌":combat?"按 K 预约，战后自动打开":"点击等级或按 K 继续选牌";
            frame(g,7,95,146,17,INK,EDGE);
            center(g,80,100,fit(hint,136),WHITE);
        }
    }
    static int viewport;
    static String badge(Atlas atlas,int seen,int node){
        String base=VoyageBar.prior$badge(atlas,seen,node);
        if(node==6||"精英".equals(base)||!FireCard.market(atlas.tier(),node))return base;
        return "集市";
    }
    static String tip(Atlas atlas,int seen,int node){
        String base=VoyageBar.prior$tip(atlas,seen,node);
        if(FireCard.market(atlas.tier(),node)){
            boolean cleared=Moon.cleared(seen,node);
            String market=node==6?cleared?"传送门 · 集市":"清场开门与集市":
                cleared?"回访集市 · J":"清场开集市 · J";
            base=node==6||cleared?market:market+"  "+base;
        }
        return fit(base,viewport<285?136:min(136,viewport-243));
    }
    static void render(GuiGraphics g,int w,int h,Frame f){
        viewport=w;
        // The battlefield choice owns the completed run. Don't draw the legacy
        // "waiting for settlement" panel under its buttons.
        if(f.phase()==Journey.Phase.COMPLETE.ordinal()&&f.endless()==0)return;
        FireView v=match(f);
        if(f.offer()>0){
            box(g,0,0,w,h,0xa0050e1a);
            if(v==null){center(g,w/2,h/2-4,"同步构筑中",SKY);return;}
            int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
            if(v.shopping)market(g,w,h,x,y,v);
            else{draft(g,w,h,x,y,v);Harvest.deal(g);}
            return;
        }
        prior$render(g,w,h,f);
        if(v!=null&&f.offer()==0&&f.phase()!=Journey.Phase.COMPLETE.ordinal()){
            int px=sx(w,VaultView.u),py=sy(h,VaultView.v);
            strip(g,w,px,py,v);resume(g,f,v,px,py);
        }
    }
    static boolean click(int w,int h,Frame f){
        FireView v=match(f);
        int px=sx(w,VaultView.u),py=sy(h,VaultView.v);
        if(f!=null&&f.offer()>0){
            if(v!=null){
                if(v.shopping)market(null,w,h,px,py,v);
                else draft(null,w,h,px,py,v);
            }
            return true;
        }
        if(v!=null&&v.offer==0){
            if(v.waiting>0&&(onLevel(px,py)||onResume(px,py))){if(canReview(f,v))v.act(16);return true;}
            if(v.near&&in(px,py,156,31,46,18)){if(v.canOpen)v.act(4);return true;}
            if(in(px,py,7,49,146,23)||in(px,py,7,74,v.resonances().length*20,18))return true;
        }
        return prior$click(w,h,f);
    }
    static void key(int key,Frame f){
        FireView v=match(f);
        if(f!=null&&f.offer()>0){
            if(v==null)return;
            if(v.shopping){
                sync(v);
                if(key==SHOP||key==259)v.act(5);
                else if(key>=49&&key<=52)preview=key-48;
                else if(key==257||key==335)buy(v);
                return;
            }
            if(key==DRAFT&&v.hand.length>0){v.act(15);return;}
            if(v.pending>=0){
                if(key>=49&&key<=51)v.act(key-49+11);
                else if(key==259)v.act(14);
                return;
            }
            if(key>=49&&key<=51&&key-49<v.hand.length)v.act(key-49);
            else if(key==VaultKeys.REROLL&&v.price>0&&v.coins>=v.price)v.act(3);
            return;
        }
        if(canReview(f,v)&&key==DRAFT){v.act(16);return;}
        if(v!=null&&v.canOpen&&key==SHOP){v.act(4);return;}
        prior$key(key,f);
    }

    static String compact(String s,int space){return width(s)>space?s.replace(" · ","·"):s;}
    static void draft(GuiGraphics g,int w,int h,int px,int py,FireView v){
        boolean swap=v.pending>=0;
        int[] ids=swap?v.resonances():v.hand;
        int n=min(3,ids.length);
        if(n==0){if(g!=null)center(g,w/2,h/2-4,"等待队友选择",SKY);return;}
        int pitch=min(140,(w-8)/n),span=max(min(308,w-8),n*pitch),left=(w-span)/2;
        int area=min(188,h-24),y=19+(h-20-area)/2,top=y+21,bottom=y+area-23;
        int ch=bottom-top-3,cw=pitch-4,rx=left+span-100;
        if(g!=null){
            frame(g,left+2,y,span-4,18,INK,EDGE);
            String title=swap?"将获得「"+name(v.form,v.pending)+"」  ·  选择替换的共鸣":
                    v.premium?"精英祝福  ·  最多升两级":"选择祝福  ·  "+form(v.form,v.awake);
            String res=(v.waiting>1?"待选 "+v.waiting+"   ·   ":"")+"共鸣  "+v.resonances().length+"/3";
            label(g,left+9,y+5,fit(title,span-24-width(res)),swap?VIOLET:v.premium?GOLD:WHITE);
            label(g,left+span-9-width(res),y+5,res,VIOLET);
        }
        for(int i=0;i<n;i++){
            int id=ids[i],x=(w-n*pitch)/2+i*pitch+2,cx=x+cw/2,tone=color(id);
            boolean hot=in(px,py,x,top,cw,ch);
            if(g==null){if(hot){v.act((swap?11:0)+i);return;}continue;}
            int now=v.lv(id),max=cap(id),after=swap?now:min(max,now+(v.premium?2:1));
            boolean refill=id==3&&now>=3;
            boolean replace=!swap&&resonance(id)&&now==0&&v.resonances().length>=3;
            frame(g,x,top,cw,ch,hot?FOCUS:BASE,hot?WHITE:tone);
            box(g,x+5,top+1,cw-10,1,tone);
            int size=ch>=124?24:16;
            seal(g,cx-size/2,top+6,size,EMBLEMS[id],tone);
            frame(g,x+5,top+5,13,13,INK,hot?tone:EDGE);
            center(g,x+11,top+8,""+(i+1),WHITE);
            int textY=top+size+10,limit=cw-8;
            center(g,cx,textY,fit(name(v.form,id),limit),tone);
            String group=tags(v.form,id);
            center(g,cx,textY+11,fit(compact(group,limit),limit),DIM);
            box(g,x+8,textY+22,cw-16,1,EDGE);
            int base=textY+26;
            prose(g,cx,base,limit,top+ch-base-14,effect(v,id,refill?4:after),WHITE);
            String tail=swap?"替换  Lv."+now:refill?"立即回满":replace?"替换已有共鸣":
                    max==1?"解锁联动":"Lv."+now+"  →  "+after;
            center(g,cx,top+ch-12,fit(tail,limit),swap||replace?GOLD:hot?WHITE:tone);
        }
        boolean hot=in(px,py,rx,bottom,98,21);
        boolean enabled=swap||v.price>0&&v.coins>=v.price;
        int defer=rx-63,pref=defer-78;
        boolean later=in(px,py,defer,bottom,59,21),toggle=in(px,py,pref,bottom,74,21);
        if(g==null){
            if(hot&&enabled)v.act(swap?14:3);
            else if(later)v.act(15);
            else if(toggle)v.act(17);
            return;
        }
        frame(g,left+2,bottom,pref-left-6,21,INK,EDGE);
        PickupHud.coin(g,left+13,bottom+10,.21,255);
        label(g,left+22,bottom+7,fit(""+v.coins,pref-left-30),GOLD);
        button(g,pref,bottom,74,21,policy(v),v.autoDraft?MINT:WHITE,toggle,true);
        button(g,defer,bottom,59,21,"稍后 K",SKY,later,true);
        String action=swap?"返回选牌":v.price<=0?"暂无新牌":VaultKeys.REROLL_NAME+"  刷新 "+v.price+" 金";
        if(!swap&&hot&&v.price>v.coins)action="还差 "+(v.price-v.coins)+" 金";
        button(g,rx,bottom,98,21,action,swap?MINT:GOLD,hot,enabled);
    }

    // Preview lives only on the client. One click selects, a separate button
    // confirms purchase, so comparing branches never consumes any gold.
    static int seenToken,seenOrigin,lastForm,preview;
    static void sync(FireView v){
        if(preview<1||seenToken!=v.token||seenOrigin!=v.origin||lastForm!=v.form){
            seenToken=v.token;seenOrigin=v.origin;lastForm=v.form;preview=max(1,v.form);
        }
    }
    static int cost(FireView v){
        return preview==v.form?v.awake?0:60:v.form==0?30:20;
    }
    static void buy(FireView v){
        int amount=cost(v);
        if(amount>0&&v.coins>=amount)v.act(preview==v.form?10:preview+5);
    }
    static void market(GuiGraphics g,int w,int h,int px,int py,FireView v){
        sync(v);
        int span=min(428,w-10),height=min(208,h-10),x=(w-span)/2,y=(h-height)/2;
        int a=x+6,b=y+25,foot=y+height-27,bw=span-12;
        int left=min(135,bw*36/100),right=bw-left-5,rx=a+left+5,cx=rx+right/2;
        int pitch=(foot-b-2)/4;
        if(g!=null){
            frame(g,x,y,span,height,INK,EDGE);
            box(g,x+3,y+1,span-6,1,HEAT);
            label(g,a+4,y+9,"火焰集市",HEAT);
            center(g,w/2,y+9,fit("当前  "+form(v.form,v.awake),span-156),WHITE);
            String cash=v.coins+" 金";label(g,x+span-10-width(cash),y+9,cash,GOLD);
        }
        for(int i=1;i<=4;i++){
            int top=b+(i-1)*pitch;
            boolean hot=in(px,py,a,top,left,pitch-2),picked=i==preview;
            if(g==null){if(hot){preview=i;return;}continue;}
            int tone=i==v.form?MINT:picked?HEAT:WHITE;
            frame(g,a,top,left,pitch-2,picked?FOCUS:BASE,hot?WHITE:picked?tone:EDGE);
            int middle=top+(pitch-2)/2;
            seal(g,a+5,middle-8,16,FORMS[i],tone);
            label(g,a+25,middle-10,fit(i+"  "+form(i,false),left-29),tone);
            label(g,a+25,middle+1,fit(i==v.form?v.awake?"已觉醒":"已装备":switch(i){
                case 1->"追踪连射";case 2->"蓄力爆破";case 3->"近身群攻";default->"远程压制";
            },left-29),DIM);
        }
        int price=cost(v),confirm=116,back=67,buyX=x+span-6-confirm;
        boolean hot=in(px,py,buyX,foot,confirm,21),exit=in(px,py,a,foot,back,21);
        if(g==null){if(exit)v.act(5);else if(hot)buy(v);return;}
        int tone=preview==v.form?MINT:HEAT;
        frame(g,rx,b,right,foot-b-4,BASE,EDGE);
        int mid=b+(foot-b-5)/2;
        center(g,cx,b+6,fit(form(preview,false)+"  ·  进阶",right-8),tone);
        prose(g,cx,b+19,right-12,mid-b-21,basic(preview),WHITE);
        box(g,rx+9,mid,right-18,1,EDGE);
        center(g,cx,mid+5,fit(form(preview,true)+"  ·  觉醒",right-8),GOLD);
        prose(g,cx,mid+18,right-12,foot-mid-24,desc(preview,21,1),WHITE);
        button(g,a,foot,back,21,"离开 J",MINT,exit,true);
        String verb=preview==v.form?v.awake?"已觉醒":"觉醒":v.form==0?"进阶":"重铸";
        String note=v.form==0?"选形态再确认":preview!=v.form?"保留觉醒与天赋等级":"选其他形态重铸";
        if(v.coins<price)note="还差 "+(price-v.coins)+" 金";
        center(g,(a+back+buyX)/2,foot+7,fit(note,buyX-a-back-8),DIM);
        String action=price==0?verb:verb+"  "+price+" 金";
        button(g,buyX,foot,confirm,21,action,GOLD,hot,price>0&&v.coins>=price);
    }

    static void stats(TacticalScreen s,GuiGraphics g,int x,int y,int w,int h){
        frame(g,x,y,w,h,BASE,EDGE);
        if(s.groups.isEmpty()||s.index(s.selected)>=s.data.stats().size()){
            center(g,x+w/2,y+h/2-4,"暂无属性",DIM);return;
        }
        var gear=s.data.stats().get(s.index(s.selected));
        FireView v=s.book?match(VaultNet.frame()):null;
        String[] names=v==null?new String[]{"生命","护甲","暴击","爆伤"}:
            new String[]{"生命","护甲","暴击","爆伤","法强","回蓝","冷缩","咏速"};
        String[] values=v==null?new String[]{TacticalScreen.number(gear.life()),TacticalScreen.number(gear.armor()),
            TacticalScreen.number(gear.crit())+"%",TacticalScreen.number(gear.multiplier())+"%"}:
            new String[]{TacticalScreen.number(gear.life()),TacticalScreen.number(gear.armor()),pct(v.crit),pct(v.critDmg),
            pct(v.power),decimal(v.regen)+"/s",pct(v.cdr),pct(v.speed)};
        int top=h>=names.length*11+19?18:3;
        if(top>3)center(g,x+w/2,y+6,v==null?"装备预览":"本局属性",MINT);
        for(int i=0;i<names.length;i++){
            int line=y+top+(h-top-2)*(2*i+1)/(2*names.length)-4;
            if((i&1)==0)box(g,x+2,line-1,w-4,10,0xff152f46);
            String val=fit(values[i],w-26);
            label(g,x+4,line,names[i],DIM);
            label(g,x+w-4-width(val),line,val,i<4?WHITE:SKY);
        }
    }
    static void gear(TacticalScreen s,GuiGraphics g,int x,int y,int w,int h){
        if(!s.book){s.prior$gear(g,x,y,w,h);return;}
        int left=max(56,w*22/100),right=max(78,w*25/100),a=x+left+4,mid=w-left-right-8;
        s.avatar(g,x,y,left,h);
        s.trinkets(g,x,y+h+4,w);
        stats(s,g,x+w-right,y,right,h);
        int header=max(27,h/3);
        if(!s.groups.isEmpty())s.option(g,a,y,mid,header,0);
        int cy=y+header+3,cx=a+mid/2,ch=h-header-3;
        frame(g,a,cy,mid,ch,BASE,EDGE);
        var v=match(VaultNet.frame());
        if(v==null){center(g,cx,cy+ch/2-4,"同步构筑中",SKY);return;}
        int active=v.recovering?0:v.form;
        var live=FireRates.of(active,v.levels,v.speed,v.streak);
        String title=v.recovering?"火焰箭 · 回蓝":form(active,v.awake);
        String summary=active==2?"蓄力 "+value(live.windupTicks()/20.)+"秒":value(live.rate())+" 次/秒";
        center(g,cx,cy+5,fit(title+"  "+mana(v),mid-6),v.awake?GOLD:HEAT);
        center(g,cx,cy+16,fit(summary+"  "+(active==0?"免费":value(live.costPerSecond())+" 蓝/秒"),mid-6),SKY);
        if(ch>=57)center(g,cx,cy+27,fit("攻速 "+(active==2?"蓄力独立":pct((float)live.attack()))+"  ·  形态页详情",mid-6),MINT);
        if(ch>=68)center(g,cx,cy+38,fit((v.nativeMana?"铁魔法":"本局法力")+"  ·  共鸣 "+v.resonances().length+"/3",mid-6),WHITE);
        if(VaultNet.frame().endless()==0)
            s.button(g,a+4,cy+ch-19,mid-8,16,"祝福 · "+policy(v),v.autoDraft?MINT:WHITE,false,()->{
                var current=match(VaultNet.frame());
                if(current!=null&&current.offer==0&&current.origin==v.origin)current.act(17);
            });
        else center(g,cx,cy+ch-13,"无尽 · 构筑锁定",DIM);
    }
    // IDs 27–31 are glossary entries. The server still owns precisely 21 cards.
    static String[] tabs(String[] old){
        String[] pages=Arrays.copyOf(old,old.length+1);
        pages[old.length]="异常";return pages;
    }
    static final String[] TERMS={"灼烧","焚地","熔甲","引燃","高温"};
    static final int[] INDEX={18,17,15,16,19};
    static final String[] NOTES={
        "每次主击叠加 1 层，最多 10 层。每层每秒造成 1 点基础火伤。再次叠加后持续 4 秒。",
        "在地面留下火区，每半秒造成一次火伤。同一敌人处于多个火区时，只承受其中最强的一次。",
        "降低敌人护甲。焰涌降低 20%，持续 5 秒。吐息天赋每级降低 10%，持续 3 秒。两者取高。",
        "消耗目标全部灼烧，在 3 格内爆炸。每层额外造成 3 点基础火伤。爆炸不会再次触发共鸣。",
        "敌人承受你的火焰伤害提高 15% / 25% / 35%，持续 4 秒。引雷的雷伤不受影响。"
    };
    static final String[] SOURCES={"所有主击、灼烧共鸣","焚地共鸣、部分形态天赋","焰涌共鸣、吐息天赋","引燃共鸣","高温共鸣"};
    static String effect(FireView v,int id,int rank){
        if(v.form==1&&id==20&&v.lv(11)>0)return desc(v.form,id,rank).replace("±12°","±"+(12-3*v.lv(11))+"°");
        if(v.form==1&&v.lv(20)>0){
            if(id==11)return "怒火中烧生效时不追踪，转为收束弹道。偏移降至±"+(12-3*rank)+"°";
            if(id==21)return "背后环绕两枚火种，每4发协同射出两枚4伤散射弹";
        }
        String text=desc(v.form,id,rank);
        if(!resonance(id))return text;
        int base=FireText.seconds(id);
        int ticks=FireRates.cooldownTicks(id,v.cdr);
        String seconds=ticks%20==0?Integer.toString(ticks/20):Float.toString(ticks/20f);
        return text.replace("冷却"+base+"秒","冷却"+seconds+"秒");
    }
    static int level(FireView v,int id){
        if(id>=27)return 0;
        if(id==21)return v.awake?1:0;
        if(id>=22)return v.form==id-22?1:0;
        return v.lv(id);
    }
    static String title(FireView v,int id){return id>=27?TERMS[id-27]:id>=22?form(id-22,false):name(v.form,id);}
    static int emblem(int id){return id>=27?EMBLEMS[INDEX[id-27]]:id>=22?FORMS[id-22]:EMBLEMS[id];}
    static List<Integer> rows(FireView v,int tab){
        var list=new ArrayList<Integer>();
        if(tab==4)return List.of(27,28,29,30,31);
        if(tab==2){
            list.add(v.form+22);
            if(v.form>0){
                list.add(21);
                for(int i=9;i<=13;i++)list.add(i);
            }
            list.add(20);
            for(int i=0;i<=4;i++)if(i!=v.form)list.add(i+22);
        }else if(tab==3){
            for(int i=14;i<=19;i++)list.add(i);
        }else{
            for(int i=0;i<=8;i++)list.add(i);
            for(int i=9;i<=13;i++)if(v.lv(i)>0)list.add(i);
            if(v.lv(20)>0)list.add(20);
        }
        if(tab!=2)list.sort(Comparator.comparingInt(n->level(v,n)>0?0:1));
        return list;
    }
    static String hint(FireView v,int id){
        if(id>=27)return SOURCES[id-27];
        if(id>=22){
            if(id==22)return "缺蓝时自动使用  ·  无消耗";
            if(level(v,id)>0)return "当前形态  ·  缺蓝时使用火焰箭";
            return v.form==0?"集市进阶  ·  30 金":"集市重铸  ·  20 金";
        }
        if(id==21)return v.awake?"已觉醒":"集市觉醒  ·  60 金";
        if(id==20)return v.lv(id)>0?"已激活":v.awake&&v.lv(0)>=5?"可在选牌时出现":"需要形态觉醒与月瞳 5 级";
        if(resonance(id)){
            if(v.lv(id)==0)return "共鸣槽  "+v.resonances().length+"/3  ·  独立冷却";
            return time(v,id)+"  ·  共鸣冷却缩减 "+pct(v.cdr);
        }
        return v.lv(id)==0?"预览  ·  尚未获得":"本局生效  ·  "+rank(v,id);
    }
    // The active form gets a live ledger instead of the shop's base-value text.
    // Always list primary shots only: bonus missiles, splits and crit refunds
    // depend on the next target and are never part of the advertised cost.
    static String[][] liveRows(FireView v){
        var r=FireRates.of(v.form,v.levels,v.speed,v.streak);
        String cost=value(r.costPerSecond())+" /秒";
        if(r.costPerCast()>0)cost=value(r.costPerCast())+" /发  ·  "+cost;
        double duration=r.sustain(v.mana,v.regen);
        String estimate=Double.isInfinite(duration)?"可持续":"约 "+value(duration)+" 秒";
        String unit=switch(v.form){case 3 -> " 次";case 4 -> " 支";default -> " 发";};
        List<String[]> rows=new ArrayList<>();
        rows.add(new String[]{"主击频率",value(r.rate())+unit+"/秒"});
        if(v.form==2){
            rows.add(new String[]{"实际蓄力",value(r.windupTicks()/20.)+" 秒"});
            rows.add(new String[]{"咏速",pct((float)r.cast())+" · 攻速不加成"});
        }else{
            rows.add(new String[]{"攻速倍率",pct((float)r.attack())});
            if(v.form>0)rows.add(new String[]{"咏速",pct((float)r.cast())+" · 降低耗蓝"});
        }
        rows.add(new String[]{"施法耗蓝",v.form==0?"免费":cost});
        rows.add(new String[]{"法力回复",value(v.regen)+" /秒"});
        if(v.form>0)rows.add(new String[]{"当前续航",v.recovering?"回蓝中":estimate});
        rows.add(new String[]{"主击火伤",value(FireRates.primary(v.form,v.levels)*v.power)+"  ·  "+FireRates.reach(v.form,v.levels)+"格"});
        rows.add(new String[]{"共鸣冷缩",pct(v.cdr)});
        return rows.toArray(String[][]::new);
    }
    static void ledger(GuiGraphics g,FireView v,int x,int y,int w,int h){
        String[][] rows=liveRows(v);
        int cx=x+w/2;
        center(g,cx,y+6,fit(form(v.form,v.awake)+"  ·  "+(v.recovering?"待恢复":"实战属性"),w-10),HEAT);
        int pitch=min(17,(h-33)/rows.length);
        int top=y+17+max(0,(h-33-rows.length*pitch)/2);
        for(int i=0;i<rows.length;i++){
            int line=top+pitch*i+(pitch-8)/2;
            if((i&1)==0)box(g,x+3,line-1,w-6,10,0xff152f46);
            label(g,x+7,line,rows[i][0],DIM);
            String val=fit(rows[i][1],w-width(rows[i][0])-18);
            label(g,x+w-7-width(val),line,val,i==0?HEAT:i==5?MINT:WHITE);
        }
        String note=v.recovering?"火焰箭  "+value(FireRates.of(0,v.levels,v.speed,0).rate())+" 发/秒 · 免费":
            v.form==0?"每击叠1层灼烧 · 不计暴击":"不计暴击、易伤和触发回蓝";
        center(g,cx,y+h-13,fit(note,w-8),MINT);
    }
    static void cards(TacticalScreen s,GuiGraphics g,int x,int y,int w,int h){
        var v=match(VaultNet.frame());
        if(v==null){center(g,x+w/2,y+h/2-4,"同步构筑中",SKY);return;}
        var list=rows(v,s.tab);
        s.total=list.size();s.visible=max(1,(h-19)/22);
        s.row=max(0,min(s.row,s.total-1));s.offset=s.row/s.visible*s.visible;
        int left=min(164,max(108,w*39/100)),a=x+left+5,right=w-left-5,cx=a+right/2;
        for(int i=s.offset;i<min(s.total,s.offset+s.visible);i++){
            int id=list.get(i),slot=i,top=y+22*(i-s.offset),tone=color(id);
            boolean hot=s.hit(x,top,left,20,()->s.row=slot),active=level(v,id)>0;
            frame(g,x,top,left,20,i==s.row?FOCUS:BASE,hot?WHITE:i==s.row?tone:EDGE);
            icon(g,emblem(id),x+4,top+2,16);
            String state=id>=27?"图鉴":id>=22?active?"当前":"预览":id>=20?active?"激活":"未有":rank(v,id);
            label(g,x+23,top+6,fit(title(v,id),left-31-width(state)),active?tone:DIM);
            label(g,x+left-5-width(state),top+6,state,active?WHITE:DIM);
        }
        int footer=y+h-18;
        if(s.total>s.visible){
            s.button(g,x,footer,21,18,"←",MINT,false,()->s.browse(s.offset-1-s.row));
            s.button(g,x+left-21,footer,21,18,"→",MINT,false,()->s.browse(s.offset+s.visible>=s.total?-s.row:s.offset+s.visible-s.row));
            center(g,x+left/2,footer+5,(1+s.offset/s.visible)+"/"+(1+(s.total-1)/s.visible),DIM);
        }
        int id=list.get(s.row),tone=color(id),size=h>=142?27:18;
        frame(g,a,y,right,h,BASE,EDGE);
        box(g,a+3,y+1,right-6,1,tone);
        if(id==22+v.form){ledger(g,v,a,y,right,h);return;}
        seal(g,cx-size/2,y+6,size,emblem(id),tone);
        String tag=id>=27?"火法 · 异常":id>=22?id==22?"火法 · 基础":"火法 · 进阶":tags(v.form,id);
        String detail=id>=27?NOTES[id-27]:id>=22?basic(id-22):effect(v,id,max(1,level(v,id)));
        center(g,cx,y+size+10,fit(title(v,id),right-10),tone);
        center(g,cx,y+size+22,fit(compact(tag,right-10),right-10),DIM);
        prose(g,cx,y+size+37,right-14,h-size-56,detail,WHITE);
        center(g,cx,y+h-14,fit(hint(v,id),right-10),MINT);
    }
}
