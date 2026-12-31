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
    static final int[] EMBLEMS={12,6,1,26,4,11,34,8,2,23,7,15,36,5,3,38,23,36,40,35,45,47,29,44,39,11,40,2,26,37,38,42};
    static final int[] FORMS={23,44,40,38,42};
    static int color(int id){
        if(id<=3)return MINT;
        if(id<=8)return SKY;
        if(talent(id))return HEAT;
        if(resonance(id))return VIOLET;
        return gift(id)?BLAZE:GOLD;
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
        return "等级 "+level+"   ·   "+(v==null?"":form(v.form,false)+"   ·   ");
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
        int t=v.timers[timer(id)];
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
        String state=v.recovering?"火焰箭 · 回蓝":v.charge>0?"吟唱 "+v.charge+"%":form(v.form,false);
        if(v.form==0){
            icon(g,FORMS[0],10,50,12);
            for(int i=0;i<5;i++)gem(g,66+i*7,57,i<v.progress?GOLD:EDGE);
            label(g,24,54,fit(state,39),HEAT);
        }else label(g,12,54,fit(state,131-width(numeric)),GOLD);
        if(v.form==0)numeric=fit(numeric,47);
        label(g,148-width(numeric),54,numeric,SKY);
        int x=7;
        for(int id:ECHOES)if(v.lv(id)>0){
            int t=v.timers[timer(id)];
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

    static void gem(GuiGraphics g,int x,int y,int tone){
        box(g,x-2,y,5,1,tone);box(g,x-1,y-1,3,3,tone);box(g,x,y-2,1,5,tone);
        box(g,x,y-1,1,1,0x99ffffff);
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
        String state=v.queued?"已预约":combat?"战后选":v.form==0&&v.progress>=5?"晋升":v.insights>0&&v.insights==v.waiting?"领悟":"待选";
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
        if(f.offer()==0)FireDesk.away();
        viewport=w;
        // The battlefield choice owns the completed run. Don't draw the legacy
        // "waiting for settlement" panel under its buttons.
        if(f.phase()==Journey.Phase.COMPLETE.ordinal()&&f.endless()==0)return;
        FireView v=match(f);
        if(v!=null&&v.mode==5){
            center(g,w/2,h/5,"晋升  ·  "+form(v.form,false),GOLD);
            return;
        }
        if(f.offer()>0){
            box(g,0,0,w,h,0xa0050e1a);
            if(v==null){center(g,w/2,h/2-4,"同步构筑中",SKY);return;}
            int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
            panel(g,w,h,x,y,v);
            if(v.mode<=3)Harvest.deal(g);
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
            if(v!=null)panel(null,w,h,px,py,v);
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
            if(v.mode==5)return;
            if(v.pending>=0){
                if(key>=49&&key<=51)v.act(key-49+11);
                else if(key==259||key==SHOP)v.act(14);
                return;
            }
            if(v.shopping){FireDesk.key(v,key);return;}
            if(key==DRAFT){v.act(v.mode==2?19:15);return;}
            if(v.mode==3){
                if(key>=49&&key<=51)v.act(5+FireDesk.PATHS[key-49]);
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
    static void panel(GuiGraphics g,int w,int h,int px,int py,FireView v){
        if(v.mode==5)return;
        if(v.pending>=0)draft(g,w,h,px,py,v);
        else if(v.mode==4)FireDesk.market(g,w,h,px,py,v);
        else if(v.mode==3)FireDesk.promote(g,w,h,px,py,v);
        else if(v.mode==2&&v.hand.length==0)FireDesk.insight(g,w,h,px,py,v);
        else draft(g,w,h,px,py,v);
    }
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
                    v.mode==2?"精英领悟 · "+form(v.form,false):"基础祝福 · "+n+" 选 1";
            String res=swap?price(v.pending)+" 金":v.mode==2?"领悟 ×"+v.insights:
                v.form==0?"法术或火法  "+v.progress+"/5":"待选 ×"+v.waiting;
            label(g,left+9,y+5,fit(title,span-24-width(res)),swap?VIOLET:v.premium?GOLD:WHITE);
            label(g,left+span-9-width(res),y+5,res,VIOLET);
        }
        for(int i=0;i<n;i++){
            int id=ids[i],x=(w-n*pitch)/2+i*pitch+2,cx=x+cw/2,tone=color(id);
            boolean hot=in(px,py,x,top,cw,ch);
            if(g==null){if(hot){v.act((swap?11:0)+i);return;}continue;}
            int now=v.lv(id),max=cap(id),after=swap?now:min(max,now+1);
            boolean refill=id==3&&now>=3;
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
            boolean advances=!swap&&v.form==0&&v.progress<5&&spell(id);
            String tail=swap?"移除 Lv."+now:refill?"立即回满":max==1?"获得专属":
                "Lv."+now+" → "+after+(advances?" · 晋升+1":"");
            center(g,cx,top+ch-12,fit(tail,limit),swap||advances?GOLD:hot?WHITE:tone);
        }
        boolean hot=in(px,py,rx,bottom,98,21);
        boolean enabled=swap||v.price>0&&v.coins>=v.price;
        int defer=rx-63,pref=defer-78;
        boolean later=in(px,py,defer,bottom,59,21),toggle=in(px,py,pref,bottom,74,21);
        if(swap){
            if(g==null){if(hot)v.act(14);return;}
            button(g,rx,bottom,98,21,"返回游商",MINT,hot,true);
            label(g,left+9,bottom+7,"替换后扣款 · 原共鸣移除",DIM);
            return;
        }
        if(v.mode==2){
            int splitX=left+2;
            boolean split=in(px,py,splitX,bottom,91,21);
            if(g==null){
                if(split)v.act(18);
                else if(later)v.act(19);
                else if(hot&&enabled)v.act(3);
                return;
            }
            button(g,splitX,bottom,91,21,"拆为 2 次基础",SKY,split,true);
            center(g,(splitX+91+defer)/2,bottom+7,fit(v.coins+" 金",defer-splitX-96),GOLD);
            button(g,defer,bottom,59,21,"保留 K",MINT,later,true);
            button(g,rx,bottom,98,21,v.price>0?"刷新 "+v.price+" 金":"暂无新牌",GOLD,hot,enabled);
            return;
        }
        if(g==null){
            if(hot&&enabled)v.act(3);
            else if(later)v.act(15);
            else if(toggle)v.act(17);
            return;
        }
        frame(g,left+2,bottom,pref-left-6,21,INK,EDGE);
        PickupHud.coin(g,left+13,bottom+10,.21,255);
        label(g,left+22,bottom+7,fit(""+v.coins,pref-left-30),GOLD);
        button(g,pref,bottom,74,21,policy(v),v.autoDraft?MINT:WHITE,toggle,true);
        button(g,defer,bottom,59,21,"稍后 K",SKY,later,true);
        String action=v.price<=0?"暂无新牌":VaultKeys.REROLL_NAME+"  刷新 "+v.price+" 金";
        if(hot&&v.price>v.coins)action="还差 "+(v.price-v.coins)+" 金";
        button(g,rx,bottom,98,21,action,GOLD,hot,enabled);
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
        var live=FireRates.active(v.form,v.levels,v.speed,v.streak,v.cdr,v.recovering);
        String title=v.recovering?"火焰箭 · 回蓝":form(active,false);
        String summary=active==2?"蓄力 "+value(live.windupTicks()/20.)+"秒":value(live.rate())+" 次/秒";
        center(g,cx,cy+5,fit(title+"  "+mana(v),mid-6),v.form>0?GOLD:HEAT);
        center(g,cx,cy+16,fit(summary+"  "+(active==0?"免费":value(live.costPerSecond())+" 蓝/秒"),mid-6),SKY);
        if(ch>=57)center(g,cx,cy+27,fit("攻速 "+(active==2?"蓄力独立":pct((float)live.attack()))+"  ·  法术页详情",mid-6),MINT);
        if(ch>=68)center(g,cx,cy+38,fit((v.nativeMana?"铁魔法":"本局法力")+"  ·  共鸣 "+v.resonances().length+"/3",mid-6),WHITE);
        if(VaultNet.frame().endless()==0)
            s.button(g,a+4,cy+ch-19,mid-8,16,"祝福 · "+policy(v),v.autoDraft?MINT:WHITE,false,()->{
                var current=match(VaultNet.frame());
                if(current!=null&&current.offer==0&&current.origin==v.origin)current.act(17);
            });
        else center(g,cx,cy+ch-13,"无尽 · 构筑锁定",DIM);
    }
    static String[] tabs(String[] old){return new String[]{"角色","法术","祝福","图鉴"};}
    static String effect(FireView v,int id,int rank){
        String text=desc(v.form,id,rank);
        if(id==13&&v.form==1)return text.replace("每3秒","每"+value(max(1,round(60*(1-v.cdr)))/20.)+"秒").replace("，享受冷缩","");
        if(!resonance(id))return text;
        return text.replace("冷却"+FireText.seconds(id)+"秒","冷却"+value(FireRates.cooldownTicks(id,v.cdr)/20.)+"秒");
    }
    // The active form gets a live ledger instead of the shop's base-value text.
    // Always list primary shots only: bonus missiles, splits and crit refunds
    // depend on the next target and are never part of the advertised cost.
    static String[][] liveRows(FireView v){
        var r=FireRates.of(v.form,v.levels,v.speed,v.streak,v.cdr);
        String cost=value(r.costPerSecond())+" /秒";
        if(r.costPerCast()>0)cost=value(r.costPerCast())+" /发  ·  "+cost;
        double duration=r.sustain(v.mana,v.regen);
        String estimate=Double.isInfinite(duration)?"可持续":"约 "+value(duration)+" 秒";
        String unit=switch(v.form){case 3 -> " 次";case 4 -> " 支";default -> " 发";};
        List<String[]> rows=new ArrayList<>();
        rows.add(new String[]{"主击频率",value(r.rate())+unit+"/秒"});
        if(v.form==2){
            rows.add(new String[]{"实际蓄力",value(r.windupTicks()/20.)+" 秒"});
            rows.add(new String[]{"咏速",pct((float)r.cast())+" · 后摇 "+value(r.cooldownTicks()/20.)+"秒"});
        }else{
            rows.add(v.form==0?new String[]{"施法间隔",value(1./r.rate())+" 秒"}:
                new String[]{"攻速倍率",pct((float)r.attack())});
            if(v.form>0)rows.add(new String[]{"咏速",pct((float)r.cast())+" · 降低耗蓝"});
        }
        rows.add(new String[]{"施法耗蓝",v.form==0?"免费":cost});
        rows.add(new String[]{"法力回复",value(v.regen)+" /秒"});
        if(v.form>0)rows.add(new String[]{"当前续航",v.recovering?"回蓝中":estimate});
        rows.add(new String[]{"主击火伤",value(FireRates.primary(v.form,v.levels)*v.power)+"  ·  "+FireRates.reach(v.form,v.levels)+"格"});
        rows.add(new String[]{"冷却缩减",pct(v.cdr)});
        return rows.toArray(String[][]::new);
    }
    static void ledger(GuiGraphics g,FireView v,int x,int y,int w,int h){
        String[][] rows=liveRows(v);
        int cx=x+w/2;
        center(g,cx,y+6,fit(form(v.form,false)+"  ·  "+(v.recovering?"待恢复":"实战属性"),w-10),HEAT);
        int pitch=min(17,(h-33)/rows.length);
        int top=y+17+max(0,(h-33-rows.length*pitch)/2);
        for(int i=0;i<rows.length;i++){
            int line=top+pitch*i+(pitch-8)/2;
            if((i&1)==0)box(g,x+3,line-1,w-6,10,0xff152f46);
            label(g,x+7,line,rows[i][0],DIM);
            String val=fit(rows[i][1],w-width(rows[i][0])-18);
            label(g,x+w-7-width(val),line,val,i==0?HEAT:i==5?MINT:WHITE);
        }
        String note=v.recovering?"火焰箭  "+value(FireRates.active(v.form,v.levels,v.speed,0,v.cdr,true).rate())+" 发/秒 · 免费":
            v.form==0?"每击叠1层灼烧 · 不计暴击":"不计暴击、易伤和触发回蓝";
        center(g,cx,y+h-13,fit(note,w-8),MINT);
    }
    static void cards(TacticalScreen s,GuiGraphics g,int x,int y,int w,int h){
        var v=match(VaultNet.frame());
        if(v==null){center(g,x+w/2,y+h/2-4,"同步构筑中",SKY);return;}
        FireIndex.draw(s,g,x,y,w,h,v);
    }
}
