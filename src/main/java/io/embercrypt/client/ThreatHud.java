package io.embercrypt.client;

import io.embercrypt.Battle;
import io.embercrypt.Battle.Cast;
import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.frame;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** Legacy cast text, charge and punish windows. All spatial cues belong to GroundSight. */
final class ThreatHud {
    private ThreatHud(){}
    private static final int HOT=0xffff7160, WARM=0xffffc16e, DARK=0xf50e1422;
    static Battle current(VaultNet.Frame f){
        Battle b=VaultNet.battle();
        if(b==null||f==null||f.offer()!=0||f.phase()!=Journey.Phase.COMBAT.ordinal())return null;
        return b.matches(f)?b:null;
    }
    private static boolean danger(Cast c){
        var p=Minecraft.m_91087_().f_91074_;
        return p!=null&&c.contains(p.m_20185_(),p.m_20189_());
    }
    private static int charge(Cast c,int size){
        return size-size*max(0,min(c.left(),c.total()))/max(1,c.total());
    }
    private static String seconds(int ticks){
        int tenths=(ticks+1)/2;
        return (tenths/10)+"."+(tenths%10)+"s";
    }
    private static int textWidth(String text){
        int width=0;
        for(int i=0;i<text.length();i++)width+=text.charAt(i)>255?9:6;
        return width;
    }
    private static void middle(GuiGraphics g,int x,int y,String text,int color){
        label(g,x-textWidth(text)/2,y,text,color);
    }
    /** Place the nameplate between the existing corner widgets. On compact windows
     * the attack hint moves below them, clear of the relic rail and resonance meter. */
    static void panel(GuiGraphics g,int w,VaultNet.Frame f){
        Battle b=current(f);
        if(b==null||w<300)return;
        Cast next=null;
        int best=Integer.MAX_VALUE;
        for(Cast c:b.casts()){
            int score=c.left()+(danger(c)?0:1000);
            if(score<best){next=c;best=score;}
        }
        int wide=min(188,w-262),x=(w-wide+14)/2;
        boolean boss=b.leader()>=0&&b.maxHp()>0,compact=wide<132;
        if(boss){
            String phase=switch(b.phase()){case 3->"第三阶段";case 2->"第二阶段";default->"第一阶段";};
            frame(g,x,5,wide,compact?34:18,DARK,0xff875642);
            if(compact){
                String name=b.name();
                if(textWidth(name)>wide-2)name=name.substring(name.length()-3);
                middle(g,x+wide/2,9,name,WHITE);
                middle(g,x+wide/2,26,phase,GOLD);
            }else{
                label(g,x+6,8,b.name(),WHITE);
                label(g,x+wide-6-textWidth(phase),8,phase,GOLD);
                if(Moon.city(f.atlas())&&f.node()==Moon.BOSS){
                    boolean calm=Moon.gates(f.visited())==2;
                    middle(g,x+wide/2,8,calm?"潮已退":"有潮汐",calm?MINT:WARM);
                }
            }
            int full=wide-8,y=compact?20:18;
            int hp=(int)ceil(full*min(1,max(0,b.hp()/(double)b.maxHp())));
            box(g,x+4,y,full,3,0xff512632);
            box(g,x+4,y,hp,3,0xffdb4753);
            box(g,x+4,y,hp,1,0xffff9779);
        }
        if(next==null&&(!boss||b.recovery()<=0))return;
        int y=boss?23:5;
        if(compact){
            int right=f.meter()>0?w-124:w-8;
            wide=min(160,right-48);
            x=min(right-wide,(w-wide)/2);y=42;
        }
        if(next==null){
            frame(g,x,y,wide,16,0xf009292a,0xff419688);
            middle(g,x+wide/2,y+4,"反击 +25%   "+seconds(b.recovery()),MINT);
            return;
        }
        int hue=danger(next)?HOT:WARM;
        frame(g,x,y,wide,16,DARK,next.move()==Battle.Move.SURGE?0xff69bed9:0xff764337);
        String title=next.move().title,hint=next.move().hint;
        int hintWidth=textWidth(hint);
        if(textWidth(title)+hintWidth+17<=wide){
            label(g,x+6,y+3,title,hue);
            label(g,x+wide-6-hintWidth,y+3,hint,WHITE);
        }else middle(g,x+wide/2,y+3,hint,WHITE);
        box(g,x+4,y+13,wide-8,2,0xff4c3034);
        box(g,x+4,y+13,charge(next,wide-8),2,hue);
    }
}
