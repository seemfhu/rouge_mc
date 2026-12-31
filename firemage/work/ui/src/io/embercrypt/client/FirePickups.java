package io.embercrypt.client;

import io.embercrypt.Navigation;
import io.embercrypt.VaultNet;
import java.util.ArrayDeque;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/**
 * Individual, unsummed receipts use the same level-scoped clock as the pickup
 * motes. Two queues give gold and XP independent trajectories and start times.
 * The original pickup physics, attraction pulse and sound limiter remain intact.
 */
final class FirePickups {
    static final int FLIGHT=16, GAP=6, LIFE=18, LIMIT=48;
    private static final Lane coins=new Lane(true), experience=new Lane(false);
    private static float partial;
    private record Pop(int due,String text,int slot) {}
    private static final class Lane {
        final boolean gold;
        final ArrayDeque<Pop> lines=new ArrayDeque<>();
        int serial;
        Lane(boolean gold){this.gold=gold;}
        void clear(){lines.clear();serial=0;}
        void prune(){
            while(!lines.isEmpty()&&Harvest.clock-lines.peek().due>=LIFE)lines.remove();
        }
        void schedule(int due,int amount){
            if(amount<=0)return;
            prune();
            // Bound work even if a modded server floods the cosmetic channel.
            if(lines.size()>=LIMIT)return;
            if(!lines.isEmpty())due=max(due,lines.getLast().due+GAP);
            lines.add(new Pop(due,"+"+amount,serial++%3));
        }
        void paint(GuiGraphics g,int cx,int cy,boolean draft){
            prune();
            if(lines.isEmpty())return;
            int w=g.m_280182_(),h=g.m_280206_();
            for(Pop pop:lines){
                float age=Harvest.clock-pop.due+partial;
                if(age<0)break;
                if(age>=LIFE)continue;
                int alpha=max(8,min(255,round(50*(LIFE-age))));
                int span=width(pop.text)+12;
                int x,y;
                if(draft){
                    // Keep the entire hand, including buttons, unobstructed.
                    // A slot is only reused once the preceding line has faded.
                    int slot=min(50,(w-8)/6);
                    x=w/2+(gold?-1:1)*(4+pop.slot*slot)-(gold?span:0);
                    y=round((gold?10:11)-age*.46f);
                }else{
                    // These lanes are strictly separated even at minimum GUI
                    // size. Consecutive popups stay 12 pixels apart in height.
                    int middle=max(112,min(w-156,cx));
                    int drift=round(age*.33f);
                    x=gold?middle-16-span-drift:middle+16+drift;
                    int top=gold?(middle<225?115:52):52;
                    int base=max(top+LIFE*2,min(h-12,cy+(gold?-7:4)));
                    y=base-round(age*2);
                }
                int rgb=gold?PickupHud.Kind.GOLD.tint:PickupHud.Kind.XP.tint;
                if(gold)PickupHud.coin(g,x+4,y+4,.2,alpha);
                else PickupHud.shard(g,x+4,y+4,.2,alpha);
                label(g,x+12,y,pop.text,(rgb&0xffffff)|(alpha<<24));
            }
        }
    }
    static void reset(){coins.clear();experience.clear();partial=0;}
    static void receive(VaultNet.HarvestCue cue){
        int due=Harvest.clock+FLIGHT;
        coins.schedule(due,cue.gold());
        experience.schedule(due+(cue.gold()>0?4:0),cue.xp());
    }
    static void draw(GuiGraphics g,Navigation.Camera cam,float interpolation){
        Harvest.prior$draw(g,cam,interpolation);
        partial=min(1,max(0,interpolation));
        if(coins.lines.isEmpty()&&experience.lines.isEmpty())return;
        var frame=VaultNet.frame();
        if(Harvest.hero==null||frame==null||frame.offer()!=0||Harvest.hidden()||cam==null)return;
        var p=cam.project(Harvest.x0+partial*(Harvest.x-Harvest.x0),
                Harvest.y0+partial*(Harvest.y-Harvest.y0)+1.5,Harvest.z0+partial*(Harvest.z-Harvest.z0));
        int x=sx(g.m_280182_(),p.x()),y=sy(g.m_280206_(),p.z());
        coins.paint(g,x,y,false);experience.paint(g,x,y,false);
    }
    static void deal(GuiGraphics g){
        if(Harvest.hero==null||Harvest.hidden())return;
        coins.paint(g,0,0,true);experience.paint(g,0,0,true);
    }
}
