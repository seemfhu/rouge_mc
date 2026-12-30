package io.embercrypt.client;

import io.embercrypt.Moon;
import io.embercrypt.Navigation.Camera;
import io.embercrypt.VaultNet;
import io.embercrypt.VaultNet.HarvestCue;
import io.embercrypt.client.PickupHud.Kind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** Private water-city receipts. The server has already credited both amounts.
 * These projected sprites never spawn an entity or change an inventory. */
final class Harvest {
    private Harvest(){}
    private record Mote(LootArc arc,Kind kind,int born){}
    private record Receipt(int due,int gold,int xp){}
    private static final int FLIGHT=16,LIFE=26,LIMIT=36;
    private static final ArrayList<Mote> motes=new ArrayList<>();
    private static final ArrayDeque<Receipt> pending=new ArrayDeque<>();
    private static ClientLevel world;
    private static LocalPlayer hero;
    private static int origin,seed,tier,clock,age=LIFE,rising,gold,xp;
    private static double x,y,z,x0,y0,z0;

    private static boolean hidden(){
        return FloorTide.blocking()||Minecraft.m_91087_().f_91080_!=null;
    }
    private static void scatter(HarvestCue cue){
        if(hypot(x-cue.x(),z-cue.z())>28||abs(y-cue.y())>7)return;
        int coins=min(cue.gold(),6),n=coins+min(cue.xp(),3);
        for(int i=0;i<n&&motes.size()<LIMIT;i++){
            var arc=LootArc.from(world,cue.x(),cue.y(),cue.z(),tier,i,n);
            motes.add(new Mote(arc,i<coins?Kind.GOLD:Kind.XP,clock));
        }
    }
    static void tick(boolean inside){
        var mc=Minecraft.m_91087_();
        var f=VaultNet.frame();
        boolean active=inside&&f!=null&&Moon.series(f.seed())&&mc.f_91073_!=null&&mc.f_91074_!=null;
        if(!active||world!=mc.f_91073_||hero!=mc.f_91074_||f.origin()!=origin||f.seed()!=seed||f.room()/3!=tier){
            motes.clear();pending.clear();age=LIFE;clock=rising=gold=xp=0;
            world=active?mc.f_91073_:null;
            hero=active?mc.f_91074_:null;
            if(!active){
                while(VaultNet.pollHarvest()!=null){}
                return;
            }
            origin=f.origin();seed=f.seed();tier=f.room()/3;
            x=hero.m_20185_();y=hero.m_20186_();z=hero.m_20189_();
        }
        x0=x;y0=y;z0=z;
        x=hero.m_20185_();y=hero.m_20186_();z=hero.m_20189_();
        boolean hold=hidden()||f.offer()<0;
        if(!hold){
            clock++;
            if(age<LIFE){age++;rising++;}
            if(!motes.isEmpty())motes.removeIf(m->clock-m.born>=FLIGHT);
        }
        int coins=0,experience=0;
        HarvestCue cue;
        while((cue=VaultNet.pollHarvest())!=null){
            if(cue.origin()!=origin||cue.seed()!=seed||cue.tier()!=tier)continue;
            scatter(cue);
            coins+=cue.gold();experience+=cue.xp();
        }
        // One group per visible tick, even if many kills arrive while the book is open.
        int due=clock+FLIGHT;
        if(coins!=0||experience!=0){
            if(!pending.isEmpty()&&pending.getLast().due==due){
                var same=pending.removeLast();coins+=same.gold;experience+=same.xp;
            }
            pending.addLast(new Receipt(due,coins,experience));
        }
        if(hold)return;
        // The last kill can open a draft immediately. Move its receipt above
        // the cards now, without requiring a card pick or delaying the draft.
        while(!pending.isEmpty()&&(f.offer()>0||pending.getFirst().due<=clock)){
            var hit=pending.removeFirst();
            // A quick succession of kills refreshes the fade, not the upward motion.
            if(age>8)gold=xp=rising=0;
            if(age>=5)hero.m_5496_(SoundEvents.f_12019_,.22f,hit.gold>0?1.48f:1.87f);
            gold+=hit.gold;xp+=hit.xp;age=0;
        }
    }

    static void draw(GuiGraphics g,Camera cam,float partial){
        if(hero==null||motes.isEmpty()&&age>=LIFE||hidden())return;
        var f=VaultNet.frame();
        if(f==null||f.offer()<0)return;
        double t=max(0,min(1,partial));
        double px=x0+(x-x0)*t,py=y0+(y-y0)*t,pz=z0+(z-z0)*t;
        if(!motes.isEmpty())g.m_286007_(() -> {
            for(var m:motes){
                // Stagger takeoff, but converge on the moving player together.
                int lag=m.arc.index()%3;
                double time=(clock-m.born+t-lag)*LootArc.END/(FLIGHT-lag);
                if(time>=0&&time<LootArc.END)PickupHud.token(g,cam,m.arc,time,m.kind,0,px,py,pz);
            }
        });
        if(age>=LIFE||f.offer()>0)return;
        int w=g.m_280182_(),h=g.m_280206_();
        double life=age+t;
        if(life<7){
            var body=cam.project(px,py+.93,pz);
            int cx=sx(w,body.x()),cy=sy(h,body.z());
            for(int i=0;i<8;i++){
                double a=PI*i/4+life*.09,r=5+life*1.55;
                int col=xp==0||gold!=0&&(i&1)==0?Kind.GOLD.tint:Kind.XP.tint;
                int u=cx+(int)round(cos(a)*r),v=cy+(int)round(sin(a)*r);
                box(g,u-1,v,3,1,color(col,(int)((7-life)*34)));
                box(g,u,v-1,1,3,color(0xffffff,(int)((7-life)*35)));
            }
        }
        var top=cam.project(px,py+2.15,pz);
        note(g,sx(w,top.x()),sy(h,top.z())-14,t,false);
    }
    /** The row above the cards has room for a shorter lift, even at 180 GUI pixels. */
    static void deal(GuiGraphics g){
        if(hero!=null&&age<LIFE&&!hidden())note(g,0,9,0,true);
    }
    private static int color(int rgb,int alpha){return rgb&0xffffff|alpha<<24;}
    private static int span(String number){return number.isEmpty()?0:WaterHud.width(number)+12;}
    private static void note(GuiGraphics g,int cx,int baseline,double partial,boolean draft){
        int w=g.m_280182_(),h=g.m_280206_();
        String coins=gold>0?"+"+gold:"",experience=xp>0?"+"+xp:"";
        int first=span(coins),gap=gold>0&&xp>0?6:0;
        int size=first+gap+span(experience);
        int available=draft?(h<170?w/2-131:h<224?w-10:w-162):w-8;
        if(size>available||h<26)return;
        int height=draft?7:19;
        int left=draft?w-size-5:min(w-size-3,max(WaterHud.pickupMargin(baseline-height-1),cx-size/2));
        int rise=PickupHud.lift((rising+partial)/LIFE,height);
        int y=max(draft?2:30,min(h-11,baseline-rise));
        int alpha=(int)min(255,max(8,(LIFE-age-partial)*42));
        // Only the small silhouettes and the game's shadowed digits are drawn.
        // In particular there is no tinted backing across the space between them.
        if(gold>0){
            PickupHud.coin(g,left+4,y+4,.2,alpha);
            label(g,left+12,y,coins,color(Kind.GOLD.tint,alpha));
            left+=first+gap;
        }
        if(xp>0){
            PickupHud.shard(g,left+4,y+4,.2,alpha);
            label(g,left+12,y,experience,color(Kind.XP.tint,alpha));
        }
    }
}
