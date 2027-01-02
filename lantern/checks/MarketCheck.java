package io.embercrypt;

import java.util.*;
import net.minecraft.nbt.CompoundTag;

public final class MarketCheck {
    static MarketPlan.Site s(String id){return new MarketPlan.Site(id,0,0,1,0,3);}
    static FireBuild build(CompoundTag tag){
        var b=new FireBuild();b.bind(tag);b.equip(Weapon.SPELL,1);return b;
    }
    static void purchases(){
        var tag=new CompoundTag();
        var b=build(tag);
        b.coins=4;
        assert !MarketEvents.trade(b,2,s("2a"),45,45);
        assert !b.market.used(2,1)&&b.port.free==0&&b.coins==4;
        b.coins=100;
        assert !MarketEvents.trade(b,2,s("2a"),46,46);
        assert !MarketEvents.trade(b,3,s("2a"),45,45);
        assert MarketEvents.trade(b,2,s("2a"),45,45);
        assert !MarketEvents.trade(b,2,s("2a"),45,45);
        assert b.coins==95&&b.port.free==1;
        assert !MarketEvents.grant(b,2,s("2i"));
        assert !MarketEvents.grant(b,3,s("2d"));
        assert MarketEvents.grant(b,2,s("2d"));
        assert !MarketEvents.grant(b,2,s("2d"));
        assert MarketEvents.grant(b,3,s("3d"));
        assert MarketEvents.grant(b,2,s("2h"));
        assert b.coins==106&&b.port.free==2;
        b.market.mark(2,1<<10);
        b.commit();
        b=build(tag);
        assert !MarketEvents.grant(b,2,s("2d"))&&!MarketEvents.grant(b,3,s("3d"));
        assert !MarketEvents.trade(b,2,s("2a"),45,45);
        assert b.coins==106&&b.port.free==2&&b.market.used(2,1<<10);
        assert MarketEvents.trade(b,2,s("2b"),46,46);
        assert b.port.free==3&&b.coins==101;
        assert MarketEvents.trade(b,3,s("3c"),47,47);
        b.market.shield=4.125f;
        assert b.market.absorb(3,3,true,6)==6;
        assert b.market.absorb(3,6,false,6)==6;
        assert b.market.absorb(2,6,true,6)==6;
        assert b.market.absorb(3,6,true,2)==0;
        b.commit();b=build(tag);
        assert b.market.absorb(3,6,true,3)==.875f;
        assert b.market.absorb(3,6,true,3)==3;
        b.market.advance(3,true);
        assert b.market.shieldFloor==0;
        assert MarketEvents.trade(b,4,s("4f"),48,48)&&b.coins==76;
        b.market.shield=8;b.market.advance(4,true);
        assert b.market.shieldFloor==5&&b.market.shield==8;
        b.market.advance(5,true);
        assert b.market.shield==0;
        for(int i:FireCard.BASE)b.levels[i]=FireCard.cap(i);
        assert !MarketEvents.trade(b,4,s("4e"),45,45)&&b.coins==76;
    }
    static void draw(){
        for(int id:FireCard.BASE)for(int seed=0;seed<64;seed++){
            var tag=new CompoundTag();var b=build(tag);b.coins=8;b.levels[id]=1;
            assert MarketBook.targets(b)==1<<id;
            assert !MarketEvents.trade(b,2,s("2b"),46,46);
            assert !MarketEvents.trade(b,2,s("2b"),46,65);
            assert MarketEvents.trade(b,2,s("2b"),46,60+id);
            b.commit();b=build(tag);
            assert b.coins==0&&b.market.locked==id;
            b.xp=Blessings.GOAL;b.draft(new Random(seed));
            assert b.market.locked==-1&&Arrays.stream(b.cards).filter(x->x==id).count()==1;
            assert Arrays.stream(b.cards).anyMatch(FireCard::spell);
            assert Arrays.stream(b.cards).distinct().count()==b.cards.length;
        }
        var b=build(new CompoundTag());b.market.locked=7;b.levels[7]=5;
        b.market.guarantee(b,new int[]{1,2,3});
        assert b.market.locked==-1&&b.port.free==1;
    }
    static void stations(){
        Random r=new Random(23);
        for(int id:FireCard.MARKS){
            assert MarketBook.permits(41,20+id)&&MarketBook.permits(40,20+id);
            for(int svc=42;svc<=44;svc++)assert !MarketBook.permits(svc,20+id);
            var tag=new CompoundTag();var b=build(tag);
            for(int key:FireCard.BASE)b.levels[key]=FireCard.cap(key);
            b.levels[16]=1;b.form=2;b.coins=200;b.stationId(24);
            assert b.act(4,b.ticket(),true,null,r);
            assert b.act(20+id,b.ticket(),true,null,r):"mark "+id;
            assert b.etched();
            int after=b.coins;
            assert !b.act(20+id,b.ticket(),true,null,r);
            assert b.act(5,b.ticket(),false,null,r);
            b=build(tag);b.stationId(24);
            assert b.etched()&&b.coins==after;
            assert b.act(4,b.ticket(),true,null,r);
            for(int other:FireCard.MARKS)assert !b.act(20+other,b.ticket(),true,null,r);
            b.stationId(20);assert !b.etched();
        }
        for(int id:FireCard.GIFTS)for(int i=40;i<=44;i++)assert MarketBook.permits(i,id+20)==(i==44);
        for(int id:FireCard.ECHOES)for(int i=40;i<=44;i++)assert MarketBook.permits(i,id+20)==(i==43||i==40);
        assert !MarketBook.permits(41,6)&&MarketBook.permits(42,6);
        assert !MarketBook.permits(43,7)&&MarketBook.permits(40,7);
        assert !MarketBook.permits(44,11)&&MarketBook.permits(43,11);
    }
    static void elite(){
        var rng=new Random(310);
        var b=build(new CompoundTag());
        b.form=2;b.coins=40;b.clears=1;b.port.free=1;
        int old=b.xp;
        b.singleGateBonus();
        assert b.xp==old+5;
        b.draft(rng);
        assert b.mode==FireBuild.ELITE&&b.refreshPrice()==-1;
        int key=b.ticket();
        assert b.act(3,key,false,null,rng)&&!b.act(3,key,false,null,rng);
        assert b.coins==40&&b.port.free==1&&!b.market.freeElite&&b.refreshPrice()==6;
    }
    public static void main(String... a){
        purchases();draw();stations();elite();
        System.out.println("PASS market stock, single station for all five marks, replay guards, saves, shields, elite reroll, 448 guided draws");
    }
}

