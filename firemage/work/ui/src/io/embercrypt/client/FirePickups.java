package io.embercrypt.client;

import io.embercrypt.FireView;
import io.embercrypt.Navigation;
import io.embercrypt.VaultNet;
import java.util.ArrayDeque;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/** One stream of receipts rising from the player's head. The original
 * scatter, attraction, pickup flash and sound timings are unchanged. */
final class FirePickups {
    private static final int FLIGHT=16, GAP=5, LIFE=15, MAX_WAIT=5*GAP;
    private static final ArrayDeque<Pop> lines=new ArrayDeque<>();
    private static float partial;

    private static final class Pop {
        final int due;
        final boolean gold;
        long amount;
        String text;
        Pop(int due,boolean gold,int n){this.due=due;this.gold=gold;add(n);}
        void add(int n){amount+=n;text="+"+amount;}
        float age(){return Harvest.clock-due+partial;}
        int span(){return 12+width(text);}
        void paint(GuiGraphics g,int cx,int y){
            int x=cx-span()/2;
            int alpha=max(8,min(255,round(56*(LIFE-age()))));
            int rgb=gold?PickupHud.Kind.GOLD.tint:PickupHud.Kind.XP.tint;
            if(gold)PickupHud.coin(g,x+4,y+4,.2,alpha);
            else PickupHud.shard(g,x+4,y+4,.2,alpha);
            label(g,x+12,y,text,(rgb&0xffffff)|(alpha<<24));
        }
    }
    static void reset(){lines.clear();partial=0;}
    private static void prune(){
        while(!lines.isEmpty()&&Harvest.clock-lines.peek().due>=LIFE)lines.remove();
    }
    private static void schedule(boolean gold,int amount){
        if(amount<=0)return;
        int arrival=Harvest.clock+FLIGHT;
        int due=lines.isEmpty()?arrival:max(arrival,lines.getLast().due+GAP);
        if(due>arrival+MAX_WAIT){
            // A burst kill can pay dozens of rewards in one tick. Only combine
            // future entries of the same kind, never change a visible number.
            for(var it=lines.descendingIterator();it.hasNext();){
                var pending=it.next();
                if(pending.due<arrival)break;
                if(pending.gold==gold){pending.add(amount);return;}
            }
        }
        lines.add(new Pop(due,gold,amount));
    }
    static void receive(VaultNet.HarvestCue cue){
        prune();
        schedule(true,cue.gold());
        schedule(false,cue.xp());
    }
    static void draw(GuiGraphics g,Navigation.Camera cam,float interpolation){
        Harvest.prior$draw(g,cam,interpolation);
        partial=min(.9999f,max(0,interpolation));
        prune();
        if(lines.isEmpty()||lines.peek().age()<0)return;
        var frame=VaultNet.frame();
        if(Harvest.hero==null||frame==null||frame.offer()!=0||Harvest.hidden()||cam==null)return;
        var p=cam.project(Harvest.x0+partial*(Harvest.x-Harvest.x0),
                Harvest.y0+partial*(Harvest.y-Harvest.y0)+1.95,Harvest.z0+partial*(Harvest.z-Harvest.z0));
        int w=g.m_280182_(),h=g.m_280206_();
        int cx=sx(w,p.x()),base=sy(h,p.z())-12;
        // Move the whole track together on a small viewport, never separate
        // resources by kind. Leave the wallet, character panel and routes clear.
        var view=FireView.current();
        int top=view!=null&&view.near?51:30;
        base=min(h-12,max(top+36,base));
        int radius=0;
        for(var pop:lines){
            if(pop.age()<0)break;
            radius=max(radius,(pop.span()+1)/2);
        }
        int left=(base-36<114?155:3)+radius,right=w-76-radius-2;
        cx=left<=right?max(left,min(right,cx)):w/2;
        for(var pop:lines){
            float age=pop.age();
            if(age<0)break;
            // 12 px between starts clears the 11 px XP shard, even mid-frame.
            int drift=(int)round(2*sin(age*.2));
            pop.paint(g,cx+drift,base-round(age*12/GAP));
        }
    }
    static void deal(GuiGraphics g){
        if(Harvest.hero==null||Harvest.hidden())return;
        prune();
        // The smallest card layout leaves a 21 px header. Show one receipt
        // at a time in that space without changing its normal start time.
        for(var it=lines.descendingIterator();it.hasNext();){
            var pop=it.next();
            if(pop.age()<0)continue;
            pop.paint(g,g.m_280182_()/2,11-round(pop.age()*.6f));
            return;
        }
    }
}
