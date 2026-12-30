package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.VaultHud.*;

/** Opening choice and level rewards share a frame. Tiles, numbers and input all use server order. */
final class PathPanel {
    private static final int EDGE=0xff394963,DEEP=0xff101625;
    private static final int LEFT=8,TOP=31,PATH_W=146,PATH_H=69,STUDY_W=97,STUDY_H=112,GAP=5;

    static int hover(int w,int h,boolean opening){
        int x=sx(w,VaultView.u)-w/2+151-LEFT,y=sy(h,VaultView.v)-h/2+97-TOP;
        int width=opening?PATH_W:STUDY_W,height=opening?PATH_H:STUDY_H;
        int columns=opening?2:3,rows=opening?2:1;
        if(x<0||y<0||x>=width*columns||y>=height*rows||x%width>=width-GAP||y%height>=height-GAP)return -1;
        return y/height*columns+x/width;
    }
    static void choices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        boolean opening=f.offer()==VaultNet.PATH;
        int x=w/2-151,y=h/2-97,hot=hover(w,h,opening);
        box(g,0,0,w,h,0xb4090c17);
        frame(g,x,y,302,194,DEEP,0xffad8150);
        box(g,x+6,y+1,290,1,0xffffdc9a);
        icon(g,27,x+9,y+6,17);
        label(g,x+31,y+11,opening?"选择流派":"本局成长",GOLD);
        label(g,x+113,y+11,opening?"起始法术与天赋  ·  按 1–4 或点击":"补副槽或升级天赋  ·  按 1–3 或点击",DIM);
        box(g,x+9,y+25,284,1,EDGE);
        if(opening)paths(g,x,y,hot);
        else study(g,x,y,hot,f);
    }
    private static void tile(GuiGraphics g,int x,int y,int w,int h,int color,boolean hot,int index){
        frame(g,x,y,w,h,hot?0xff2e4058:0xff1a2639,hot?WHITE:EDGE);
        box(g,x+3,y+1,w-6,1,color);
        box(g,x+1,y+2,w-2,h-3,(color&0xffffff)|(hot?0x23000000:0x0c000000));
        frame(g,x+w-20,y+6,14,14,DEEP,hot?WHITE:color);
        label(g,x+w-16,y+9,""+(index+1),hot?WHITE:color);
    }
    private static void paths(GuiGraphics g,int x,int y,int hot){
        for(int i=0;i<4;i++){
            Discipline path=Discipline.at(i);
            int a=x+LEFT+i%2*PATH_W,b=y+TOP+i/2*PATH_H;
            tile(g,a,b,PATH_W-GAP,PATH_H-GAP,path.color,i==hot,i);
            icon(g,path.icon,a+6,b+7,28);
            label(g,a+39,b+9,path.title,path.color);
            label(g,a+39,b+23,"主动   "+path.starter.title,WHITE);
            box(g,a+8,b+34,124,1,EDGE);
            label(g,a+8,b+39,"天赋   "+path.talent,path.color);
            label(g,a+8,b+51,path.detail,WHITE);
        }
        if(hot<0)label(g,x+11,y+175,"选流派后自动出战  ·  首战选副槽或强化天赋",DIM);
        else{
            var path=Discipline.at(hot);
            label(g,x+11,y+175,path.talent+"  1 级",path.color);
            label(g,x+100,y+175,path.rankText(1),WHITE);
            label(g,x+221,y+175,"战法  "+path.doctrine().title,GOLD);
        }
    }
    private static void study(GuiGraphics g,int x,int y,int hot,VaultNet.Frame f){
        var slot=f.skills();
        var path=slot.path();
        boolean equip=slot.reserve()==null&&slot.skill()!=Skill.HEAL;
        int rank=Math.min(3,slot.talent()+1);
        for(int i=0;i<3;i++){
            var card=Study.card(f.offer(),i);
            if(card==null)continue;
            Skill s=card.skill;
            int a=x+LEFT+i*STUDY_W,b=y+TOP,c=s==null?path.color:s.color;
            tile(g,a,b,STUDY_W-GAP,STUDY_H-GAP,c,i==hot,i);
            label(g,a+7,b+9,s==null?"天赋升级":"新主动",c);
            icon(g,s==null?path.icon:spell(s),a+31,b+19,30);
            String title=s==null?path.talent:s.title;
            label(g,a+46-4*title.length(),b+49,title,WHITE);
            String text=s==null?path.rankText(rank):s.summary();
            int cut=Math.max(text.indexOf('，'),text.indexOf('·'));
            int split=text.length()<=8?text.length():cut>0&&cut<=8?cut:8;
            label(g,a+8,b+63,text.substring(0,split).trim(),DIM);
            if(text.length()>split)label(g,a+8,b+74,text.substring(split==cut?cut+1:split).trim(),DIM);
            box(g,a+8,b+88,76,1,EDGE);
            label(g,a+8,b+93,s==null?slot.talent()+" 级 → "+rank+" 级":equip&&s!=Skill.HEAL?"装入副槽":"存入法术库",c);
        }
        var card=hot<0?null:Study.card(f.offer(),hot);
        if(card!=null&&card.skill==null){
            label(g,x+12,y+150,path.talent+"   ·   "+path.detail,path.color);
            label(g,x+12,y+168,"当前   "+path.rankText(slot.talent()),DIM);
        }else{
            label(g,x+12,y+150,"主    "+slot.skill().title,slot.skill().color);
            label(g,x+108,y+150,"副    "+(slot.reserve()==null?"空":slot.reserve().title),GOLD);
            label(g,x+210,y+150,"O  双槽重铸",DIM);
            Skill partner=slot.skill();
            String link=card==null?"":Discipline.link(partner,card.skill);
            if(card!=null&&link.isEmpty()&&slot.reserve()!=null){
                partner=slot.reserve();
                link=Discipline.link(partner,card.skill);
            }
            if(!link.isEmpty())label(g,x+12,y+168,"搭配"+partner.title+"   ·   "+link+"   / "+slot.linkSeconds()+" 秒",MINT);
            else label(g,x+12,y+168,equip&&(card==null||card.skill!=Skill.HEAL)?"选主动立即装入副槽，选天赋可等专精补槽":"已有双槽保持不变",DIM);
        }
    }

    /** Detail pane on the existing skills tab. */
    static void talent(GuiGraphics g,int x,int y,Skill.Panel slot){
        var path=slot.path();
        icon(g,path.icon,x,y,23);
        label(g,x+27,y+2,path.talent,path.color);
        label(g,x+94,y+2,slot.talent()+" / 3 级",GOLD);
        for(int i=0;i<3;i++)box(g,x+28+i*37,y+16,34,2,i<slot.talent()?path.color:EDGE);
        label(g,x,y+26,path.detail,WHITE);
        label(g,x,y+39,"当前  "+path.rankText(slot.talent()),MINT);
        label(g,x,y+52,slot.talent()==3?"天赋已满级":"下级  "+path.rankText(slot.talent()+1),GOLD);
        box(g,x,y+66,142,1,EDGE);
        label(g,x,y+73,"主 "+slot.skill().title,slot.skill().color);
        label(g,x+74,y+73,"副 "+(slot.reserve()==null?"空":slot.reserve().title),GOLD);
        String link=Discipline.link(slot.skill(),slot.reserve());
        label(g,x,y+88,link.isEmpty()?"双槽联动":"双槽联动   ·   每 "+slot.linkSeconds()+" 秒",DIM);
        String empty=slot.skill()==Skill.HEAL?"治疗仅限主槽":slot.reserve()==null?"等待首战或专精":"当前组合无联动";
        label(g,x,y+101,link.isEmpty()?empty:link,link.isEmpty()?DIM:MINT);
    }
}
