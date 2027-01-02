package io.embercrypt;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import static io.embercrypt.VoyageCheck.*;

/** Server fixtures. Exercise the actual patched journey, snapshot and click handlers. */
@SuppressWarnings("unchecked")
public final class MarketRouteCheck {
    static final Set<String> seen=new HashSet<>();
    static void move(Mate p,Journey j,MarketPlan.Site site){
        p.x=site.u()+.5;p.z=j.origin+site.v()+.5;p.y=MarketPlan.level(j.atlas());
    }
    static void floor(int tier,int seed)throws Exception{
        World world=new World();
        world.key=(ResourceKey<Level>)field(EmberCrypt.class,"VAULT",null);
        int mask=0;for(int n=0;n<(tier==4?1:7);n++)mask=Moon.mark(mask,n);
        var j=Journey.mapped(-240064,Moon.EXPEDITION|seed,tier,tier==4?0:3,mask,Journey.Phase.OPEN);
        ((Map<ServerLevel,Journey>)field(EmberCrypt.class,"RUNS",null)).put(world,j);
        var w=new VaultWorld(world,j);
        var a=new Mate(world);var b=new Mate(world);
        for(var p:List.of(a,b)){
            p.book().bind(new CompoundTag());
            p.book().equip(Weapon.SPELL,1);Raid.of(p).kit.offer=0;
            p.book().coins=100;
        }
        var points=MarketPlan.sites(j.atlas());
        if(points.isEmpty())return;
        assert !Voyage.tick(world,j,w);
        var v=((Map<Journey,Voyage>)field(Voyage.class,"RUNS",null)).get(j);
        for(var s:points){
            if(s.chest())continue;
            move(a,j,s);
            var data=state(v,j,a);
            int service=MarketEvents.service(s);
            assert data[9]==service&&data[35]==service&&data[39]==MarketEvents.number(s)&&data[19]==1:
                "snapshot "+s.id()+" "+Arrays.toString(data);
            if(service<=44){
                assert MarketEvents.shop(a,j)==service;
                int station=MarketEvents.station(a,j,service);
                assert station==(tier==4?28:tier==3?24:7*tier+s.node());
                a.x+=100;
                assert MarketEvents.shop(a,j)==0;
                assert MarketEvents.station(a,j,service)==-1;
                move(a,j,s);
            }
            if(service==45||service==50){
                int seq=data[1],paid=a.book().coins;
                a.x+=80;world.time+=10;
                Voyage.action(a,service,seq);
                assert !a.book().market.used(tier+1,s.bit());
                move(a,j,s);act(v,j,a,service);
                assert a.book().market.used(tier+1,s.bit());
                world.time+=10;Voyage.action(a,service,seq);
                assert a.book().coins==paid-(service==45?5:0);
                assert b.book().market.used(tier+1,s.bit())==(service==50);
                assert b.book().coins==100;
            }
            seen.add(s.id());
        }
        for(var s:points)if(s.chest()){
            move(a,j,s);int old=a.book().coins,other=b.book().coins;
            world.time+=10;Voyage.tick(world,j,w);
            int price=s.id().equals("2h")?0:tier==2?6:5;
            assert a.book().coins==old+price&&b.book().coins==other+price:s.id();
            assert a.book().market.used(tier+1,s.bit())&&b.book().market.used(tier+1,s.bit());
            world.time+=10;Voyage.tick(world,j,w);
            assert a.book().coins==old+price&&b.book().coins==other+price;
            seen.add(s.id());
        }
    }
    public static void main(String[] args)throws Exception{
        BuiltInRegistries.f_256975_=name->new Block();
        var link=VaultNet.class.getDeclaredField("channel");link.setAccessible(true);link.set(null,new Wire());
        for(int i=0;i<40&&seen.size()<30;i++)for(int tier=1;tier<=4;tier++)floor(tier,i);
        assert seen.size()==30:seen;
        System.out.println("PASS multiplayer market routes, all 30 sites, stable station keys, tower signal, personal rewards and stale requests");
    }
}

