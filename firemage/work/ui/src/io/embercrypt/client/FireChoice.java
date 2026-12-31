package io.embercrypt.client;

import io.embercrypt.FireRates;
import io.embercrypt.FireView;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.FireCard.*;
import static io.embercrypt.client.FireHud.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/** Selection cards show the next change. The collection shows the full, cumulative effects. */
final class FireChoice {
    private FireChoice(){}

    static boolean converted(FireView v,int id){
        return talent(id)&&id!=13&&FireRates.fused(v.form,v.levels);
    }
    /** Show only a newly satisfied recipe. A station use limit may still postpone the transaction. */
    static String unlock(FireView v,int id){
        if(v.lv(id)>=cap(id))return "";
        int[] next=v.levels.clone();
        next[id]++;
        for(int g:GIFTS)if(v.lv(g)==0&&!ready(v.form,v.levels,g)&&ready(v.form,next,g))
            return "祈愿 · "+name(v.form,g);
        for(int m:MARKS)if(v.lv(m)==0&&!ready(v.form,v.levels,m)&&ready(v.form,next,m))
            return "铭刻 · "+name(v.form,m);
        return "";
    }
    private record Copy(String badge,String headline,String detail){}
    private static Copy body(FireView v,int id,boolean swap){
        if(swap)return new Copy(id==14?"雷法":"火法","当前 "+v.lv(id)+" 级","替换后移除此共鸣");
        if(converted(v,id))return new Copy("转化","聚焰 +1 层","火伤+12 暴击+10% 半径+0.5格");
        if(base(id))return switch(id){
            case 0 -> new Copy("暴击","暴击率 +8%","所有伤害生效");
            case 1 -> new Copy("暴击","暴击伤害 +25%","所有伤害生效");
            case 2 -> new Copy("生存","生命上限 +4","本局持续生效");
            case 3 -> v.lv(3)>=3?new Copy("恢复","立即回满生命","已满级，受伤可再选"):
                        new Copy("恢复","击杀回血 +1","满级后再选回满");
            case 4 -> new Copy("法力","法力上限 +20","每秒回蓝 +2");
            case 6 -> new Copy("法强","通用法强 +10%","提高法术伤害");
            default -> new Copy("时序","咏唱速度 +8%","冷却缩减 +5%");
        };
        // Two short rows per talent also fit the minimum 320 × 180 game canvas.
        return switch(v.form){
            case 1 -> switch(id){
                case 9 -> new Copy("连发","副弹 +1","每发追加 3 火伤");
                case 10 -> new Copy("连发","射速最高 +45%","持续连射 2 秒达峰");
                case 11 -> v.lv(20)>0?new Copy("怒火","散射缩至 ±3°","怒火仍禁用追踪"):
                    new Copy("追踪","目标死亡后转追","寻找 10 格内新目标");
                case 12 -> new Copy("分裂","分裂 3 枚火种","各追击一敌，3 火伤");
                case 13 -> new Copy("定时","追加大火球","每"+value(max(1,round(60*(1-v.cdr)))/20.)+"秒，3格内14火伤");
                default -> new Copy("协同","环绕 2 枚火种","每4发协射2弹，各4伤");
            };
            case 2 -> switch(id){
                case 9 -> new Copy("范围","半径 4 → 7 格","首爆范围扩大");
                case 10 -> new Copy("追击","追加 1 次爆炸","0.5秒后再爆，首爆基础火伤的50%");
                case 11 -> new Copy("牵引","爆心增伤 60%","首爆聚怪，增伤限中心 2 格");
                case 12 -> new Copy("场地","留下 4 秒火场","半径4格，每半秒5伤");
                case 13 -> new Copy("蓄力","首爆伤害 +75%","蓄力时间 +30%");
                default -> new Copy("范围","炸出 6 枚熔核","每枚2格内12火伤");
            };
            case 3 -> switch(id){
                case 9 -> new Copy("范围","吐息角度 +60°","左右两翼同步扩展");
                case 10 -> new Copy("射程","射程 9 → 15 格","吐息火流延长");
                case 11 -> new Copy("烙印","每层增伤 10%","喷吐叠印，最多5层");
                case 12 -> new Copy("熔甲","削甲 30%","持续3秒，与焰涌取高");
                case 13 -> new Copy("场地","火径持续 2 秒","每秒铺设，每半秒5伤");
                default -> new Copy("范围","吐息角度 +30°","每4次追加15伤冲击波");
            };
            default -> switch(id){
                case 9 -> new Copy("连发","每秒基础 16 箭","每秒耗蓝不变");
                case 10 -> new Copy("追踪","锁定率升至 90%","箭雨跟随敌人");
                case 11 -> new Copy("范围","落箭爆炸 +3 伤","主箭落点周围 2 格");
                case 12 -> new Copy("场地","每 10 箭留火场","半径3格，持续3秒，每半秒5伤");
                case 13 -> new Copy("追击","每 4 箭追加 3 箭","另选敌群，每箭5伤");
                default -> new Copy("陨星","每 20 箭坠陨星","4格内造成30火伤");
            };
        };
    }
    private static int chip(GuiGraphics g,int end,int y,String word,int ink){
        int w=width(word)+7,x=end-w;
        box(g,x,y,w,13,0x30000000|(ink&0xffffff));
        center(g,x+w/2,y+3,word,ink);
        return x-3;
    }
    // GUI coordinates stay unscaled for picking. Restore the pose immediately
    // after each larger label so the next card and all later HUDs stay aligned.
    private static void lead(GuiGraphics g,int cx,int y,int max,String text,int ink,float scale){
        if(scale<=1||width(text)*scale>max){center(g,cx,y,fit(text,max),ink);return;}
        var pose=g.m_280168_();
        pose.m_85836_();
        try{
            pose.m_85837_(cx,y,0);
            pose.m_85841_(scale,scale,1);
            center(g,0,0,text,ink);
        }finally{pose.m_85849_();}
    }
    static void draw(GuiGraphics g,FireView v,int id,int slot,int x,int y,int w,int h,boolean hot,boolean swap){
        int cx=x+w/2,tone=converted(v,id)?GOLD:color(id),limit=w-10;
        var text=body(v,id,swap);
        boolean advance=!swap&&v.form==0&&v.progress<5&&spell(id);
        String link=swap?"":unlock(v,id);
        frame(g,x,y,w,h,hot?FOCUS:FireHud.INK,hot?WHITE:tone);
        box(g,x+1,y+1,w-2,h/2,0x0e000000|(tone&0xffffff));
        box(g,cx-w/6,y,w/3,2,tone);
        frame(g,x+5,y+5,13,13,FireHud.INK,hot?tone:EDGE);
        center(g,x+11,y+8,""+(slot+1),WHITE);
        String type=swap?"共鸣":talent(id)?"专属":spell(id)?"法术":"通用";
        chip(g,chip(g,x+w-5,y+5,text.badge,DIM),y+5,type,tone);

        int size=h>=150?36:h>=126?27:18;
        int crestY=y+21+(h>=150?4:0),titleY=crestY+size+5;
        seal(g,cx-size/2,crestY,size,EMBLEMS[id],tone);
        int d=size/2+9;
        for(int side:new int[]{-1,1}){
            gem(g,cx+side*d,crestY+size/2,hot?tone:EDGE);
            box(g,cx+side*d-1,crestY+size/2,3,1,tone);
        }
        String title=name(v.form,id);
        boolean refill=id==3&&v.lv(id)>=3;
        String lv=swap||talent(id)?"":refill?"满级":v.lv(id)+"→"+(v.lv(id)+1);
        if(lv.isEmpty())lead(g,cx,titleY,limit,title,WHITE,h>=126?1.25f:1f);
        else{
            float factor=h>=126?1.25f:1f;
            int span=w-16-width(lv);
            lead(g,x+7+min(span,round(width(title)*factor))/2,titleY,span,title,WHITE,factor);
            label(g,x+w-7-width(lv),titleY,lv,tone);
        }
        box(g,x+7,titleY+12,w-14,1,EDGE);
        int headlineY=titleY+(h>=150?20:17),foot=y+h-17;
        lead(g,cx,headlineY,limit,text.headline,tone,h>=150?1.4f:h>=126?1.2f:1f);
        int start=headlineY+(h>=126?15:11);
        prose(g,cx,start,limit,foot-start,text.detail,id==13&&v.form==2?BLAZE:WHITE);

        String action=swap?"确认替换":converted(v,id)?"原效果暂停":refill?"立即恢复":talent(id)?"获得专属":"获得祝福";
        if(!link.isEmpty())action=link;
        if(advance){
            String progress=v.progress==4?"可晋升":"晋升 +1";
            action=link.isEmpty()?progress+" · "+v.progress+" → "+(v.progress+1)+"/5":progress+" · "+link.substring(link.indexOf("·")+2);
        }
        int accent=advance||!link.isEmpty()?GOLD:converted(v,id)||swap?BLAZE:hot?WHITE:tone;
        box(g,x+1,foot,w-2,16,0x21000000|(accent&0xffffff));
        center(g,cx,foot+4,fit(action,limit),accent);
    }
}
