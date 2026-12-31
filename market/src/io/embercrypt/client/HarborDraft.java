package io.embercrypt.client;

import io.embercrypt.FireView;
import io.embercrypt.VaultKeys;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static io.embercrypt.client.FireHud.*;
import static java.lang.Math.*;

/** A fourth choice is a real card. Action 3 still means reroll, so card four uses 10. */
final class HarborDraft {
    private HarborDraft(){}
    static int action(int slot){return slot==3?10:slot;}
    static boolean special(FireView v){
        return v!=null&&v.pending<0&&!v.shopping&&v.hand!=null&&v.hand.length>0&&
            (v.mode<=2&&v.price<0||v.mode<=1&&v.hand.length==4);
    }
    static int shortcut(FireView v,int key){
        if(!special(v))return -1;
        if(key==VaultKeys.REROLL&&v.price<0)return 3;
        if(v.mode==2&&key==DRAFT)return 19;
        if(key==52&&v.mode<=1&&v.hand.length==4)return action(3);
        return -1;
    }
    static void key(int key,Frame f){
        if(f!=null&&f.offer()>0){
            var v=match(f);
            int code=shortcut(v,key);
            if(code>=0){v.act(code);return;}
        }
        FireHud.key(key,f);
    }
    // The elite hand keeps its own dismantle/store controls. Only a live
    // free refresh enters here; ordinary paid or exhausted hands use FireHud.
    static int eliteFooter(GuiGraphics g,int px,int py,int left,int rx,int y,FireView v){
        int split=left+2,defer=rx-63;
        boolean dismantle=in(px,py,split,y,91,21),store=in(px,py,defer,y,59,21),refresh=in(px,py,rx,y,98,21);
        if(g==null)return dismantle?18:store?19:refresh&&v.price<0?3:-1;
        button(g,split,y,91,21,"拆为 2 次基础",SKY,dismantle,true);
        center(g,(split+91+defer)/2,y+7,fit(v.coins+" 金",defer-split-96),GOLD);
        button(g,defer,y,59,21,"保留 K",MINT,store,true);
        button(g,rx,y,98,21,VaultKeys.REROLL_NAME+"  免费刷新",GOLD,refresh,true);
        return -1;
    }

    /** Use the same layout for drawing, hover and click. Narrow windows get a compact
     * two by two grid so the last card never compresses the progression or effect. */
    static void draft(GuiGraphics g,int w,int h,int px,int py,FireView v){
        if(!special(v)||v.hand.length==0){
            FireHud.draft(g,w,h,px,py,v);
            return;
        }
        int n=v.hand.length;
        boolean grid=n==4&&w<442;
        int cols=grid?2:n;
        int span=min(max(cols*156,308),w-8),pitch=span/cols;
        int left=(w-span)/2,area=min(216,h-24),y=19+(h-20-area)/2;
        int top=y+21,bottom=y+area-23,ch=(bottom-top)/(grid?2:1)-3,cw=pitch-4;
        if(g!=null){
            frame(g,left+2,y,span-4,18,FireHud.INK,EDGE);
            String title=v.mode==2?"精英领悟 · "+io.embercrypt.FireCard.form(v.form,false):
                    (n==4?"吉签":"基础祝福")+" · "+n+" 选 1";
            String res=v.mode==2?"领悟 ×"+v.insights:v.form==0?"法术或火法  "+v.progress+"/5":"待选 ×"+v.waiting;
            label(g,left+9,y+5,fit(title,span-24-width(res)),GOLD);
            label(g,left+span-9-width(res),y+5,res,VIOLET);
        }
        for(int i=0;i<n;i++){
            int x=(w-cols*pitch)/2+i%cols*pitch+2,cy=top+(i/cols)*(ch+3);
            boolean hot=in(px,py,x,cy,cw,ch);
            if(g==null){if(hot){v.act(action(i));return;}continue;}
            if(!grid)FireChoice.draw(g,v,v.hand[i],i,x,cy,cw,ch,hot,false);
            else compactCard(g,v,v.hand[i],i,x,cy,cw,ch,hot);
        }
        int rx=left+span-100,defer=rx-63,pref=defer-78;
        if(v.mode==2){
            int code=eliteFooter(g,px,py,left,rx,bottom,v);
            if(code>=0)v.act(code);
            return;
        }
        boolean hot=in(px,py,rx,bottom,98,21),later=in(px,py,defer,bottom,59,21),toggle=in(px,py,pref,bottom,74,21);
        boolean enabled=v.price!=0&&v.coins>=v.price;
        if(g==null){
            if(hot&&enabled)v.act(3);
            else if(later)v.act(15);
            else if(toggle)v.act(17);
            return;
        }
        frame(g,left+2,bottom,pref-left-6,21,FireHud.INK,EDGE);
        PickupHud.coin(g,left+13,bottom+10,.21,255);
        label(g,left+22,bottom+7,fit(""+v.coins,pref-left-30),GOLD);
        button(g,pref,bottom,74,21,policy(v),v.autoDraft?MINT:WHITE,toggle,true);
        button(g,defer,bottom,59,21,"稍后 K",SKY,later,true);
        String action=v.price==0?"暂无新牌":VaultKeys.REROLL_NAME+(v.price<0?"  免费刷新":"  刷新 "+v.price+" 金");
        if(hot&&v.price>v.coins)action="还差 "+(v.price-v.coins)+" 金";
        button(g,rx,bottom,98,21,action,GOLD,hot,enabled);
    }

    private static void compactCard(GuiGraphics g,FireView v,int id,int slot,int x,int y,int w,int h,boolean hot){
        int ink=CardStyle.tone(id),cx=x+w/2;
        frame(g,x,y,w,h,hot?FOCUS:FireHud.INK,ink);
        icon(g,EMBLEMS[id],x+5,y+4,14);
        String rank=id==3&&v.lv(3)>=3?"满级":v.lv(id)+"→"+(v.lv(id)+1);
        String name=(slot+1)+"  "+io.embercrypt.FireCard.name(v.form,id);
        label(g,x+22,y+7,fit(name,w-31-width(rank)),WHITE);
        label(g,x+w-6-width(rank),y+7,rank,ink);
        String effect=switch(id){
            case 0 -> "所有伤害暴击率 +8%";
            case 1 -> "暴击伤害 +25%";
            case 2 -> "生命上限 +4";
            case 3 -> v.lv(3)>=3?"立即回满生命":"击杀回复 +1";
            case 4 -> "法力 +20 · 每秒回蓝 +2";
            case 6 -> "通用法强 +10%";
            default -> "咏速 +8% · 冷缩 +5%";
        };
        center(g,cx,y+h/2-3,fit(effect,w-8),ink);
        String link=FireChoice.unlock(v,id);
        String tags=CardStyle.words(v.form,id);
        if(!link.isEmpty())tags+=" · "+link;
        else if(v.form==0&&v.progress<5&&io.embercrypt.FireCard.spell(id))tags+=" · 晋升 +1";
        CardStyle.tags(g,cx,y+h-13,w-8,tags);
    }
}
