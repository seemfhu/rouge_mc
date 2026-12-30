package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** Reward hands use server order. The read-only book reuses the cards and never sends a pick. */
final class SpecPanel {
    private static final int PANEL=0xff101625,EDGE=0xff42546a,EMPTY=0xff8b9aae;
    private static int pinned,shown;
    private static double keyboardU,keyboardV;
    private record Layout(int x,int y,int width,int height,int columns,boolean small){
        static Layout of(int w,int h,int columns){
            boolean small=w<310||h<202;
            int width=min(w-8,304),height=small?160:194;
            return new Layout((w-width)/2,(h-height)/2,width,height,columns,small);
        }
        int left(int i){return x+6+(width-10)*i/columns;}
        int top(){return y+(small?23:29);}
        int tileHeight(){return small?101:126;}
        int hover(int w,int h){
            int px=sx(w,VaultView.u),py=sy(h,VaultView.v);
            if(py<top()||py>=top()+tileHeight())return -1;
            for(int i=0;i<columns;i++)if(px>=left(i)&&px<left(i+1)-3)return i;
            return -1;
        }
    }
    private static Layout hand(int w,int h,int offer){
        return Layout.of(w,h,Spec.card(offer,2)==Spec.NONE?2:3);
    }
    static int hover(int w,int h,int offer){return hand(w,h,offer).hover(w,h);}
    static void open(){pinned=shown=0;keyboardU=Double.NaN;}
    static void turn(int direction){
        pinned=shown=Math.floorMod(shown+direction,2);
        keyboardU=VaultView.u;keyboardV=VaultView.v;
    }
    static boolean backHit(int w,int h){
        var l=Layout.of(w,h,2);
        int x=sx(w,VaultView.u)-l.x,y=sy(h,VaultView.v)-l.y;
        return x>=6&&x<70&&y>=4&&y<21;
    }
    static boolean click(int w,int h){
        var l=Layout.of(w,h,2);
        int x=sx(w,VaultView.u)-l.x,y=sy(h,VaultView.v)-l.y;
        if(x<0||x>=l.width||y<0||y>=l.height||x>=l.width-48&&y<23)return false;
        int hot=l.hover(w,h);
        if(hot>=0){pinned=hot;keyboardU=Double.NaN;}
        return true;
    }
    private static void center(GuiGraphics g,int x,int y,String text,int color){
        int length=0;
        for(int i=0;i<text.length();i++)length+=text.charAt(i)==' '?4:text.charAt(i)<128?6:9;
        label(g,x-length/2,y,text,color);
    }
    private static void backdrop(GuiGraphics g,int w,int h,Layout l){
        box(g,0,0,w,h,0xb9090c17);
        frame(g,l.x,l.y,l.width,l.height,PANEL,0xffad8150);
        box(g,l.x+5,l.y+1,l.width-10,1,0xffffdc9a);
    }
    static void choices(GuiGraphics g,int w,int h,VaultNet.Frame f){
        var l=hand(w,h,f.offer());
        backdrop(g,w,h,l);
        int focus=max(0,l.hover(w,h)),row=l.y+(l.small?9:11);
        boolean first=l.columns==2;
        icon(g,f.skills().path().icon,l.x+8,row-4,16);
        label(g,l.x+28,row,first?"选择主专精":"觉醒或兼修",GOLD);
        String floor="第 "+(1+Spec.room(f.offer())/3)+" 层前厅";
        label(g,l.x+(l.small?87:110),row,floor,DIM);
        label(g,l.x+l.width-(l.small?73:99),row,(l.small?"按 ":"点击或按 ")+(first?"1 / 2":"1 / 2 / 3"),WHITE);
        for(int i=0;i<l.columns;i++){
            Spec s=Spec.card(f.offer(),i);
            boolean awaken=s==f.skills().major();
            String role=first?s.path.title+"主修":awaken?"主系觉醒":s.path.title+"兼修";
            tile(g,l,i,s,f,role,awaken,false,i==focus);
        }
        Spec s=Spec.card(f.offer(),focus);
        boolean equip=f.skills().reserve()==null&&f.skills().skill()!=Skill.HEAL;
        String hint=s==f.skills().major()?"觉醒保留原被动，无法再兼修":equip?"专属法术装入副槽":f.skills().forge()<0?"保留当前双槽":"可在 O 页重铸";
        footer(g,l,s,f,hint);
    }

    // Only the same-school options are deterministic. Cross-school rolls stay on the server.
    static void details(GuiGraphics g,int w,int h,VaultNet.Frame f){
        var l=Layout.of(w,h,2);
        var slot=f.skills();
        backdrop(g,w,h,l);
        if(keyboardU!=VaultView.u||keyboardV!=VaultView.v)keyboardU=Double.NaN;
        int hot=l.hover(w,h),row=l.y+(l.small?9:11);
        shown=hot<0||!Double.isNaN(keyboardU)?pinned:hot;
        frame(g,l.x+6,l.y+4,64,17,0xff302c2c,backHit(w,h)?WHITE:GOLD);
        label(g,l.x+13,l.y+8,"‹ 返回技能",GOLD);
        center(g,l.x+l.width/2,row,slot.path().title+"  ·  专精",slot.path().color);
        label(g,l.x+l.width-43,row,"I 收起",DIM);
        boolean first=slot.major()==Spec.NONE,dual=slot.minor()!=Spec.NONE;
        String next=first?"第 2 层前厅选主专精":dual?"双专精已成型":slot.awakened()?"主专精已觉醒":"第 5 层觉醒或跨系兼修";
        Spec selected=Spec.NONE;
        for(int i=0;i<2;i++){
            boolean awaken=!first&&!dual&&i==1;
            Spec s=first?Spec.read(slot.path().ordinal()*2-1+i):i==0||awaken?slot.major():slot.minor();
            String role=first?"主修预览":i==0?"主专精":dual?s.path.title+"兼修":slot.awakened()?"已觉醒":"觉醒预览";
            tile(g,l,i,s,f,role,awaken,true,i==shown);
            if(i==shown)selected=s;
        }
        footer(g,l,selected,f,next);
    }

    private static void tile(GuiGraphics g,Layout l,int i,Spec s,VaultNet.Frame f,String role,
                             boolean awaken,boolean book,boolean focus){
        if(s==Spec.NONE)return;
        int x=l.left(i),y=l.top(),w=l.left(i+1)-x-3,h=l.tileHeight(),cx=x+w/2;
        var slot=f.skills();
        boolean owned=book&&!awaken&&(slot.major()==s||slot.minor()==s);
        boolean aligned=s.aligned(f.formations(),f.relics());
        int tint=awaken?GOLD:s.spell.color;
        frame(g,x,y,w,h,focus?0xff243248:0xff182336,focus?tint:EDGE);
        box(g,x+2,y+1,w-4,2,tint);
        box(g,x+1,y+3,w-2,h-4,(tint&0xffffff)|(focus?0x17000000:0x08000000));
        label(g,x+6,y+7,role,tint);
        if(!book){
            frame(g,x+w-18,y+5,13,13,PANEL,focus?WHITE:tint);
            label(g,x+w-14,y+8,""+(i+1),focus?WHITE:tint);
        }else if(owned&&s==Spec.ORBIT){
            label(g,x+w-46,y+7,"联动触发",WHITE);
        }else if(owned){
            int charge=min(s.goal,slot.charge(s));
            label(g,x+w-50,y+7,"充能 "+charge+"/"+s.goal,WHITE);
            int stride=(w-14)/s.goal;
            for(int j=0;j<s.goal;j++)box(g,x+7+j*stride,y+17,stride-1,2,j<charge?tint:EDGE);
        }
        int size=l.small?18:25,v=y+(l.small?40:47);
        Crests.draw(g,s,cx-size/2,y+20,size);
        center(g,cx,v,s.title,WHITE);
        center(g,cx,v+12,s.trigger+" ×"+s.goal,DIM);
        String effect=awaken?s.upgrade:s.effect;
        if(l.small&&effect.length()*9>w-4){
            center(g,cx,v+23,effect.substring(0,5),WHITE);
            center(g,cx,v+33,effect.substring(5),WHITE);
        }else center(g,cx,v+24,effect,WHITE);
        boolean passiveOnly=!book&&!awaken&&slot.reserve()!=null;
        String gift=passiveOnly?"专精被动":awaken?(book&&slot.awakened()?"觉醒已生效":slot.talent()==3?"天赋已满级":"天赋 +1 级"):
                (book?"专属 ":slot.reserve()==null?"副槽 ":"配方 ")+s.spell.title;
        if(l.small){
            center(g,cx,y+86,gift,tint);
            if(aligned)box(g,x+4,y+h-4,w-8,2,MINT);
            return;
        }
        box(g,x+6,y+84,w-12,1,EDGE);
        center(g,cx,y+89,gift,tint);
        String sub=passiveOnly?s.partner.title+" 契合":awaken?slot.path().talent+"  "+min(3,slot.talent()+(slot.awakened()?0:1))+" 级":s.spell.summary();
        center(g,cx,y+101,sub,WHITE);
        box(g,x+3,y+112,w-6,12,aligned?0xff163b38:0xff132031);
        center(g,cx,y+114,aligned?"已契合":"待契合",aligned?MINT:EMPTY);
    }

    // Show the selected route's actual ledger. Both ways of activating the bonus are visible.
    private static void footer(GuiGraphics g,Layout l,Spec s,VaultNet.Frame f,String hint){
        if(s==Spec.NONE)return;
        int y=l.y+l.height-(l.small?30:33),x=l.x+9;
        boolean aligned=s.aligned(f.formations(),f.relics());
        int count=s.set.count(f.relics());
        String set=s.set.title+" "+count+"/3";
        if(l.small){
            label(g,x,y,s.partner.title+" 或 "+set,count>=2||s.partner.rank(f.formations())>0?MINT:DIM);
            label(g,x+132,y,aligned?"已契合":"待契合",aligned?MINT:EMPTY);
            label(g,x,y+14,s.bonus,aligned?MINT:DIM);
            boolean choice=Spec.draft(f.offer())&&s!=f.skills().major();
            label(g,x+104,y+14,choice&&f.skills().reserve()==null?s.spell.summary():hint,GOLD);
            return;
        }
        icon(g,s.partner.icon,x,y-2,13);
        label(g,x+16,y,s.partner.title,s.partner.rank(f.formations())>0?MINT:DIM);
        boolean known=s.partner.rank(f.formations())>0;
        label(g,x+57,y,known?"已学":"未学",known?MINT:EMPTY);
        label(g,x+84,y,"或",EMPTY);
        icon(g,s.set.pieces.get(0).ordinal(),x+101,y-2,13);
        label(g,x+117,y,set,count>=2?MINT:DIM);
        label(g,x+184,y,"集齐 2 件即可",DIM);
        label(g,x,y+15,(aligned?"已契合  ":"契合后  ")+s.bonus,aligned?MINT:DIM);
        label(g,x+145,y+15,hint,GOLD);
    }
}
