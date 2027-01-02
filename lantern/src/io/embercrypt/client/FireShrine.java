package io.embercrypt.client;

import io.embercrypt.FireRates;
import io.embercrypt.FireView;
import net.minecraft.client.gui.GuiGraphics;
import java.util.Arrays;
import static io.embercrypt.FireCard.*;
import static io.embercrypt.client.FireHud.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/** The list and confirmation both use the filtered id. A missing row can never buy a hidden gift. */
final class FireShrine {
    private FireShrine(){}
    private static int chosen=-1;
    private static boolean only;
    static void reset(){chosen=-1;only=false;}
    static boolean blocked(FireView v,int id){
        return id==32&&v.lv(29)>0||id==29&&v.lv(32)>0;
    }
    private static boolean available(FireView v,int id){
        return v.form==requiredForm(id)&&!v.prayed&&v.lv(id)==0&&ready(v.form,v.levels,id);
    }
    static int[] list(FireView v){
        return Arrays.stream(GIFTS).filter(id->requiredForm(id)==v.form&&(!only||available(v,id))).toArray();
    }
    static void key(FireView v,int key){
        if(key==70){only=!only;chosen=-1;return;}
        int[] ids=list(v);
        if(key>=49&&key-49<ids.length)chosen=ids[key-49];
        if(key==257||key==335)buy(v,ids);
    }
    private static void buy(FireView v,int[] ids){
        for(int id:ids)if(id==chosen&&available(v,id)){v.act(id+20);return;}
    }
    private static String state(FireView v,int id){
        if(v.lv(id)>0)return "已激活";
        if(blocked(v,id))return "互斥";
        if(v.prayed)return "本局已用";
        return available(v,id)?"可祈愿":"未满足";
    }
    static String need(FireView v,int id){
        if(v.lv(id)>0)return "当前生效";
        if(blocked(v,id))return "已选"+name(2,id==32?29:32);
        String miss=missing(v.form,v.levels,id);
        if(!miss.isEmpty())return "缺 "+miss;
        return v.prayed?"本局已祈愿":"前置已集齐";
    }
    static String critical(FireView v,int layers){
        float chance=v.crit+.10f*layers;
        return pct(min(1,chance))+" / "+pct(v.critDmg+1.5f*max(0,chance-1));
    }
    static void draw(GuiGraphics g,int px,int py,FireView v,int x,int y,int w,int h,int foot){
        int[] ids=list(v);
        int left=w*36/100,rx=x+left+8,right=w-left-8;
        if(LanternCounter.button(g,x,foot,left,21,"离开 J",LanternUI.WOOD,px,py,true)){v.act(5);return;}
        if(LanternCounter.button(g,rx,foot,right-110,21,"只看可选 "+(only?"开":"关")+" F",LanternUI.JADE,px,py,true)){
            only=!only;chosen=-1;return;
        }
        if(g!=null&&Arrays.stream(ids).noneMatch(id->id==chosen)){
            chosen=Arrays.stream(ids).filter(id->available(v,id)).findFirst().orElse(ids.length==0?-1:ids[0]);
        }
        String action=ids.length==0||chosen<0?"暂无可选":v.lv(chosen)>0?"已激活":blocked(v,chosen)?"祝福互斥":
            v.prayed?"本局已祈愿":available(v,chosen)?"祈愿":"条件未满足";
        if(LanternCounter.button(g,x+w-105,foot,105,21,action,LanternUI.RED,px,py,chosen>=0&&ids.length>0&&available(v,chosen))){
            buy(v,ids);return;
        }
        if(g!=null){
            int side=min(h-14,left);
            LanternCounter.portrait(g,"goddess",v.prayed?"本局已祈愿":"免费祈愿一次",x+(left-side)/2,y+(h-side)/2-2,side,side);
            LanternUI.panel(g,rx,y,right,h);
            label(g,rx+10,y+8,form(v.form,false)+" · 女神祝福",CardStyle.GIFT);
            label(g,rx+right-49,y+8,"神像机会",LanternUI.MUTED);
        }
        if(ids.length==0){
            if(g==null)return;
            String title=v.form==0?"晋升后二阶形态开放祈愿":v.prayed?"本局已祈愿":"没有可祈愿的女神祝福";
            String sub=v.form==0?"法术或火法  "+v.progress+" / 5  ·  E 图鉴可查全部配方":"关闭「只看可选」查看所缺前置与互斥关系";
            center(g,rx+right/2,y+h/2-11,title,CardStyle.GIFT);
            center(g,rx+right/2,y+h/2+5,fit(sub,right-14),LanternUI.IVORY);
            return;
        }
        int pitch=min(55,(h-70)/ids.length);
        for(int i=0;i<ids.length;i++){
            int id=ids[i],top=y+22+i*pitch;
            boolean hovered=in(px,py,rx+7,top,right-14,pitch-4);
            if(g==null){if(hovered){chosen=id;return;}continue;}
            boolean current=chosen==id;
            int tone=v.lv(id)>0?MINT:blocked(v,id)?BLAZE:available(v,id)?CardStyle.GIFT:DIM;
            String title=(i+1)+"  "+name(v.form,id),status=state(v,id);
            if(current)LanternCounter.paper(g,rx+7,top,right-14,pitch-4);
            else LanternUI.panel(g,rx+7,top,right-14,pitch-4);
            if(hovered)LanternCounter.edge(g,rx+8,top+1,right-16,pitch-6,LanternCounter.LIGHT);
            int cy=top+(pitch-4)/2;
            g.m_280262_();
            icon(g,EMBLEMS[id],rx+14,cy-9,18);
            int edge=rx+right-16-width(status);
            label(g,rx+37,cy-10,fit(title,edge-rx-42),current?LanternCounter.RUBY:CardStyle.GIFT);
            label(g,edge,cy-10,status,current?LanternCounter.PINE:tone);
            label(g,rx+37,cy+2,fit(need(v,id),right-53),current?LanternCounter.INK:LanternUI.IVORY);
        }
        if(g==null)return;
        int start=y+22+ids.length*pitch;
        String desc=effect(v,chosen,1);
        if(chosen==32){
            int count=FireRates.layers(v.levels);
            desc="聚聚爆 · "+count+" 层，每层火伤 +12、暴击 +10%。保留过度蓄能，其余专属转化。";
            if(h>=189)desc+=" 预计双暴 "+critical(v,count)+"。";
        }
        String note=chosen==29?"与聚聚爆互斥":chosen==32?"与二重日蚀互斥":"无需金币 · 前置保留";
        LanternCounter.prose(g,rx+10,start+1,right-20,y+h-20-start,desc,LanternUI.IVORY);
        center(g,rx+right/2,y+h-16,note,LanternUI.AMBER);
    }
}
