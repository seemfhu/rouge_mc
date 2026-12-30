package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.VaultHud.*;

/** A small, optional editing surface. Previewing a recipe sends nothing. */
final class ForgePanel {
    private static final int EDGE=0xff374960,PLATE=0xff192638,BACK=0xff101827;
    private static int slot,preview;
    private static Skill primary,secondary;
    private static int source,hand;
    private ForgePanel(){}
    static void open(VaultNet.Frame f){
        slot=-1;preview=-1;
        if(f==null)return;
        var s=f.skills();
        primary=s.skill();secondary=s.reserve();source=f.origin();hand=s.forge();
    }
    private static boolean safe(VaultNet.Frame f){
        return f.offer()==0&&f.skills().path()!=Discipline.NONE&&
                (f.phase()==Journey.Phase.OPEN.ordinal()||f.phase()==Journey.Phase.READY.ordinal());
    }
    private static boolean same(VaultNet.Frame f){
        return primary==f.skills().skill()&&secondary==f.skills().reserve()&&source==f.origin()&&hand==f.skills().forge();
    }
    private static int hit(int w,int h){
        int x=sx(w,VaultView.u)-(w/2-148),y=sy(h,VaultView.v)-(h/2-94);
        if(x>=245&&x<292&&y>=3&&y<23)return 9;
        if(x>=9&&x<287&&y>=26&&y<55&&(x-9)%141<137)return (x-9)/141;
        if(x>=9&&x<287&&(x-9)%94<90){
            if(y>=62&&y<100)return 2+(x-9)/94;
            if(y>=157&&y<178)return 6+(x-9)/94;
        }
        return x>=203&&x<287&&y>=129&&y<149?5:-1;
    }
    static boolean click(int w,int h,VaultNet.Frame f){
        int i=hit(w,h);
        if(f==null||i==9)return false;
        if(!same(f)){open(f);return true;}
        if(!safe(f)||i<0)return true;
        if(i>=6){
            if(f.stats().style().ordinal()!=i-5)VaultNet.act(VaultNet.STANCE,i-5);
            return true;
        }
        if(hand<=0)return true;
        if(i<2){
            if(i==0||secondary!=null){slot=i;preview=-1;}
        }else if(i<5){
            if(slot>=0&&Reforge.card(hand,i-2)!=null)preview=i-2;
        }else if(slot>=0&&preview>=0){
            Skill next=Reforge.card(hand,preview);
            if(next==null)return true;
            VaultNet.act(VaultNet.REFORGE,Reforge.request(primary,secondary,slot==1,next));
            return false;
        }
        return true;
    }
    static void draw(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(!same(f))open(f);
        var s=f.skills();
        int x=w/2-148,y=h/2-94,hot=hit(w,h);
        boolean edit=safe(f),ready=edit&&hand>0;
        box(g,0,0,w,h,0xa3050b16);
        frame(g,x,y,296,188,BACK,0xff937547);
        box(g,x+7,y+1,282,1,GOLD);
        icon(g,27,x+10,y+5,16);
        label(g,x+30,y+10,"双槽重铸",GOLD);
        label(g,x+89,y+10,hand<0?"本局已用完":hand==0?"待双槽成型":"本局剩余 1 次",hand>0?MINT:DIM);
        label(g,x+250,y+10,"O 关闭",hot==9?WHITE:DIM);
        for(int i=0;i<2;i++){
            int a=x+9+i*141;
            Skill held=i==0?s.skill():s.reserve();
            frame(g,a,y+26,137,29,slot==i?0xff253e4c:PLATE,ready&&hot==i?WHITE:slot==i?GOLD:EDGE);
            if(held!=null)icon(g,spell(held),a+5,y+30,20);
            label(g,a+29,y+31,i==0?"主槽":"副槽",DIM);
            label(g,a+57,y+31,held==null?"空":held.title,held==null?DIM:held.color);
            label(g,a+29,y+43,slot==i?"将舍弃此法术":ready?"点击选为重铸目标":held==null?"等待成长或专精":"已装备",slot==i?GOLD:DIM);
        }
        Skill partner=slot==0?s.reserve():s.skill();
        int hover=hot>=2&&hot<=4?hot-2:-1;
        Skill choice=Reforge.card(hand,hover<0?preview:hover);
        if(hand>0){
            for(int i=0;i<3;i++){
                int a=x+9+94*i;
                Skill next=Reforge.card(hand,i);
                if(next==null)continue;
                boolean current=slot>=0&&preview==i;
                String link=slot<0?"":Discipline.link(next,partner);
                frame(g,a,y+62,90,38,current?0xff213b42:PLATE,hover==i?WHITE:current?MINT:EDGE);
                icon(g,spell(next),a+5,y+66,16);
                label(g,a+24,y+70,next.title,next.color);
                label(g,a+6,y+86,link.isEmpty()?(next.exclusive()?"专精配方":"候选法术"):link.substring(0,link.indexOf(' '))+"联动",link.isEmpty()?DIM:MINT);
            }
        }else{
            label(g,x+13,y+71,hand<0?"重铸已经完成，接下来强化当前组合":"首战可选副法术，也可以等专精补槽",WHITE);
            label(g,x+13,y+87,"流派与专精被动持续生效",MINT);
        }
        String link=choice!=null&&slot>=0?Discipline.link(choice,partner):Discipline.link(s.skill(),s.reserve());
        if(hot>=6&&hot<=8){
            var d=Doctrine.values()[hot-5];
            label(g,x+10,y+110,d.title+"   "+d.detail+"   "+d.extra,d.color);
        }else if(choice!=null){
            label(g,x+10,y+110,choice.summary()+"  ·  "+(slot<0?"先选主槽或副槽":link.isEmpty()?"无双槽联动":link),WHITE);
        }else label(g,x+10,y+110,link.isEmpty()?"当前无双槽联动":"当前  "+link+"  /  "+s.linkSeconds()+" 秒",DIM);
        boolean commit=ready&&slot>=0&&preview>=0;
        String text=!edit?"战斗中仅供查看":hand<=0?"战法可在战斗外切换":slot<0?"先选要舍弃的槽位":preview<0?"再选择一项候选法术":
              (slot==0?primary:secondary).title+" → "+Reforge.card(hand,preview).title;
        label(g,x+10,y+135,text,commit?GOLD:DIM);
        frame(g,x+203,y+129,84,20,commit?0xff573921:PLATE,commit?(hot==5?WHITE:GOLD):EDGE);
        label(g,x+226,y+135,"确认重铸",commit?GOLD:DIM);
        for(int i=0;i<3;i++){
            int a=x+9+i*94;
            var d=Doctrine.values()[i+1];
            boolean on=f.stats().style()==d;
            frame(g,a,y+157,90,21,on?0xff243947:PLATE,hot==i+6&&edit?WHITE:on?d.color:EDGE);
            label(g,a+13,y+163,(on?"当前":"战法")+"  "+d.title,on?d.color:DIM);
        }
    }
}
