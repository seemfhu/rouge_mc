package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import static java.lang.Math.*;
import io.embercrypt.client.PickupHud.Kind;

/** Only renders receipts. Never debits the chest, grants items, or tests pickup distance. */
final class Spoils {
    private Spoils(){}
    private record Flight(ItemEntity item,LootArc arc,int start){}
    private record Token(LootArc arc,Kind kind,int relic,int start){}
    private record Receipt(VaultNet.Burst burst,int due){}
    private static final List<Flight> flights=new ArrayList<>();
    private static final List<Token> tokens=new ArrayList<>();
    private static final Queue<Receipt> receipts=new ArrayDeque<>();
    private static final PickupHud hud=new PickupHud();
    private static ClientLevel world;
    private static LocalPlayer hero;
    private static int origin,seed,tier,time,scene,soundWait,id=-1750000000;
    private static double lastX,lastY,lastZ,px,py,pz;
    private static void reset(){
        for(var f:flights)f.item.m_146870_();
        flights.clear();tokens.clear();receipts.clear();hud.clear();
        time=scene=soundWait=0;
    }
    private static boolean hidden(VaultNet.Frame f){
        return FloorTide.blocking()||f!=null&&f.offer()!=0||VaultView.book||VaultView.guide||VaultView.sheet||VaultView.spellMenu
            ||Minecraft.m_91087_().f_91080_!=null;
    }
    private static int scatter(VaultNet.Burst b,Kind kind,int n,int i,int total){
        for(int j=0;j<n&&tokens.size()<48;j++,i++)
            tokens.add(new Token(LootArc.from(world,b,i,total),kind,b.relic(),scene+i%4));
        return i;
    }
    private static void accept(VaultNet.Burst b){
        // A late co-op award can arrive after its source has left the view. Still
        // show the receipt, without drawing a long arc through another room.
        boolean near=hypot(px-b.x(),pz-b.z())<28&&abs(py-b.y())<7;
        int coins=min(b.gold(),7),vials=min(b.potions(),2);
        int total=coins+vials+(b.relic()>0?1:0)+(b.smith()>0?1:0)+(b.magic()>0?1:0)+b.items().size();
        if(total==0)return;
        if(receipts.size()>=32)receipts.remove();
        receipts.add(new Receipt(b,scene+(near?LootArc.END:1)));
        if(!near)return;
        int i=scatter(b,Kind.GOLD,coins,0,total);
        i=scatter(b,Kind.POTION,vials,i,total);
        if(b.smith()>0)i=scatter(b,Kind.SMITH,1,i,total);
        if(b.magic()>0)i=scatter(b,Kind.MAGIC,1,i,total);
        if(b.relic()>0)i=scatter(b,Kind.RELIC,1,i,total);
        for(var stack:b.items()){
            if(stack.m_41619_()||flights.size()>=48)continue;
            var item=new ItemEntity(world,b.x(),b.y()+.88,b.z(),stack,0,0,0);
            item.m_32062_();item.m_20242_(true);
            do{if(++id>=-1700000000)id=-1750000000;}while(world.m_6815_(id)!=null);
            item.m_20234_(id);world.m_104627_(id,item);
            flights.add(new Flight(item,LootArc.from(world,b,i,total),time+i%4));
            i++;
        }
    }
    static void tick(boolean inside){
        var mc=Minecraft.m_91087_();
        var f=VaultNet.frame();
        ClientLevel next=inside?mc.f_91073_:null;
        LocalPlayer player=next==null?null:mc.f_91074_;
        int o=f==null?0:f.origin(),s=f==null?0:f.seed(),floor=f==null?0:f.room()/3;
        boolean fresh=next!=world||hero!=player||o!=origin||s!=seed||floor!=tier;
        if(fresh){
            reset();world=next;hero=player;origin=o;seed=s;tier=floor;
        }
        if(hero==null){
            while(VaultNet.pollBurst()!=null){} // discarded with the former client world
            return;
        }
        lastX=px;lastY=py;lastZ=pz;
        px=hero.m_20185_();py=hero.m_20186_();pz=hero.m_20189_();
        if(fresh){lastX=px;lastY=py;lastZ=pz;}
        time++;
        if(soundWait>0)soundWait--;
        boolean paused=hidden(f);
        if(!paused)scene++;
        VaultNet.Burst b;
        while((b=VaultNet.pollBurst())!=null)
            if(b.origin()==origin&&b.seed()==seed&&b.tier()==tier)accept(b);
        // Always retire the client entities, even if a screen opens over the dungeon.
        for(var it=flights.iterator();it.hasNext();){
            Flight flight=it.next();
            int age=time-flight.start;
            if(age>=LootArc.END||!flight.item.m_6084_()){
                flight.item.m_146870_();it.remove();continue;
            }
            var pos=flight.arc.sample(age,px,py,pz);
            flight.item.m_20334_(0,0,0);
            flight.item.m_6034_(pos.x(),pos.y(),pos.z());
        }
        if(paused)return;
        tokens.removeIf(token->scene-token.start>=LootArc.END);
        hud.tick();
        for(var it=receipts.iterator();it.hasNext();){
            Receipt receipt=it.next();
            if(scene<receipt.due)continue;
            it.remove();hud.gain(receipt.burst);
            if(soundWait==0){
                hero.m_5496_(SoundEvents.f_12019_,.27f,receipt.burst.gold()>0?1.47f:1.18f);
                soundWait=5;
            }
        }
    }

    static void draw(GuiGraphics g,Camera cam,float partial){
        if(hero==null||hidden(VaultNet.frame())||tokens.isEmpty()&&hud.empty())return;
        double t=min(1,max(0,partial));
        double x=lastX+(px-lastX)*t,y=lastY+(py-lastY)*t,z=lastZ+(pz-lastZ)*t;
        g.m_286007_(() -> {
            for(Token token:tokens){
                double age=scene+t-token.start;
                if(age>=0)PickupHud.token(g,cam,token.arc,age,token.kind,token.relic,x,y,z);
            }
        });
        hud.draw(g,cam,x,y,z,t);
    }
}
