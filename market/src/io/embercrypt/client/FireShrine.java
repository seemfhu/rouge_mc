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
    private static void title(GuiGraphics g,int cx,int y,int w,String text){
        int badge=width("火法")+6;
        int group=width(text)+badge+7;
        if(group>w-8){center(g,cx,y,fit(text,w-8),CardStyle.GIFT);return;}
        label(g,cx-group/2,y,text,CardStyle.GIFT);
        CardStyle.tags(g,cx+(group-badge)/2,y,badge,"火法");
    }
    private static void fusion(GuiGraphics g,FireView v,int cx,int y,int w,int h){
        int count=FireRates.layers(v.levels);
        boolean enough=ready(v.form,v.levels,32)||v.lv(32)>0;
        int[] preview=v.levels.clone();preview[32]=1;
        String[] rows={
            "蓄力时锁定落点，无伤聚怪",
            "保留过度蓄能，其余专属转化",
            "每层基础火伤 +12，暴击 +10%",
            "溢出暴击 1% 转为暴伤 1.5%",
            "首层半径 7 格，每层再加 0.5",
            enough?"火球双暴 "+critical(v,count):"需要过度蓄能与另一项专属"
        };
        int pitch=min(14,(h-33)/rows.length);
        title(g,cx,y+5,w,"聚聚爆 · "+count+" 层");
        for(int i=0;i<rows.length;i++)center(g,cx,y+16+i*pitch,fit(rows[i],w-8),i==1?HEAT:i==5?MINT:WHITE);
        if(h>=126&&enough)
            center(g,cx,y+16+rows.length*pitch,fit("首爆 "+value(FireRates.primary(2,preview)*v.power)+" · 半径 "+value(FireRates.radius(preview))+" 格",w-10),SKY);
        box(g,cx-w/2+5,y+h-17,w-10,1,EDGE);
        center(g,cx,y+h-12,"与二重日蚀互斥",BLAZE);
    }
    static void draw(GuiGraphics g,int px,int py,FireView v,int x,int y,int w,int h,int foot){
        int[] ids=list(v);
        int left=min(166,w*44/100),rx=x+left+5,right=w-left-5,cx=rx+right/2;
        int bx=x+w-106,fx=x+70,fw=w-182;
        boolean exit=in(px,py,x,foot,64,21),over=in(px,py,bx,foot,106,21),filter=in(px,py,fx,foot,fw,21);
        if(g==null){
            if(exit){v.act(5);return;}
            if(filter){only=!only;chosen=-1;return;}
            if(over){buy(v,ids);return;}
        }
        if(g!=null&&Arrays.stream(ids).noneMatch(id->id==chosen)){
            chosen=Arrays.stream(ids).filter(id->available(v,id)).findFirst().orElse(ids.length==0?-1:ids[0]);
        }
        if(ids.length==0){
            if(g==null)return;
            frame(g,x,y,w,h,FireHud.BASE,EDGE);
            String title=v.form==0?"晋升后二阶形态开放祈愿":v.prayed?"本局已祈愿":"没有可祈愿的女神祝福";
            String sub=v.form==0?"法术或火法  "+v.progress+" / 5  ·  E 图鉴可查全部配方":"关闭「只看可选」查看所缺前置与互斥关系";
            center(g,x+w/2,y+h/2-13,title,CardStyle.GIFT);
            center(g,x+w/2,y+h/2+3,fit(sub,w-12),DIM);
        }else{
            int pitch=min(72,h/ids.length);
            for(int i=0;i<ids.length;i++){
                int id=ids[i],top=y+i*pitch;
                boolean hovered=in(px,py,x,top,left,pitch-3);
                if(g==null){if(hovered){chosen=id;return;}continue;}
                boolean current=chosen==id;
                int tone=v.lv(id)>0?MINT:blocked(v,id)?BLAZE:available(v,id)?CardStyle.GIFT:DIM;
                String title=(i+1)+"  "+name(v.form,id),status=state(v,id);
                frame(g,x,top,left,pitch-3,current?FOCUS:FireHud.BASE,hovered?WHITE:current?CardStyle.GIFT:EDGE);
                box(g,x+1,top+1,2,pitch-5,CardStyle.GIFT);
                int cy=top+(pitch-3)/2;
                icon(g,EMBLEMS[id],x+6,cy-14,14);
                int edge=x+left-6-width(status);
                box(g,edge-3,cy-14,width(status)+6,13,0x2c000000|(tone&0xffffff));
                label(g,x+22,cy-11,fit(title,edge-x-26),current?WHITE:CardStyle.GIFT);
                label(g,edge,cy-11,status,tone);
                label(g,x+7,cy+4,fit(need(v,id),left-13),available(v,id)?MINT:WHITE);
            }
            if(g==null)return;
            if(h-ids.length*pitch>=20)
                center(g,x+left/2,y+ids.length*pitch+5,v.prayed?"本局已祈愿":"本局限祈愿一次",DIM);
            frame(g,rx,y,right,h,FireHud.BASE,CardStyle.GIFT);
            if(chosen==32)fusion(g,v,cx,y,right,h);
            else{
                title(g,cx,y+6,right,name(v.form,chosen));
                String note=recipe(v.form,v.levels,chosen).replace(form(v.form,false)+" · ","");
                if(blocked(v,chosen))note=need(v,chosen);
                int lines=wrap(note,right-8).size();
                prose(g,cx,y+18,right-8,lines*10,note,MINT);
                prose(g,cx,y+20+lines*10,right-12,h-39-lines*10,effect(v,chosen,1),WHITE);
                box(g,rx+6,y+h-17,right-12,1,EDGE);
                center(g,cx,y+h-12,chosen==29?"与聚聚爆互斥":"无需金币 · 前置保留",chosen==29?BLAZE:DIM);
            }
        }
        button(g,x,foot,64,21,"离开 J",MINT,exit,true);
        button(g,fx,foot,fw,21,"只看可选 "+(only?"开":"关")+" F",only?MINT:SKY,filter,true);
        String action=ids.length==0?"暂无可选":v.lv(chosen)>0?"已激活":blocked(v,chosen)?"祝福互斥":
            v.prayed?"本局已祈愿":available(v,chosen)?"祈愿":"条件未满足";
        button(g,bx,foot,106,21,action,GOLD,over,ids.length>0&&available(v,chosen));
    }
}
