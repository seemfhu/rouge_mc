package io.embercrypt;

import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** Standalone checks against the packaged campaign classes and the lightweight
 * Minecraft compile fixtures. Run with assertions enabled. */
public final class PortRules {
    static FireBuild build(CompoundTag t){
        FireBuild b=new FireBuild();
        b.bind(t);
        b.equip(Weapon.SPELL,1);
        return b;
    }
    static void slip(){
        int[] odds=new int[5],dock=new int[4];
        for(int i=0;i<100;i++){odds[PortBook.slip(i)]++;dock[PortPlan.dockRoll(i)]++;}
        assert Arrays.equals(odds,new int[]{0,15,25,45,15});
        assert Arrays.equals(dock,new int[]{15,40,20,25});
    }
    static void hand(){
        var root=new CompoundTag();
        var rng=new Random(249);
        var b=build(root);
        b.xp=2*Blessings.GOAL;b.coins=100;b.draft(rng);
        assert b.cards.length==3;
        int[] before=b.cards.clone();
        assert !b.act(10,b.ticket(),false,null,rng);
        assert b.act(15,b.ticket(),false,null,rng);
        b.port.extra=true;
        b.port.free=2;
        assert b.act(16,b.ticket(),false,null,rng);
        assert b.cards.length==4;
        assert Arrays.equals(before,Arrays.copyOf(b.cards,3));
        assert b.refreshPrice()==-1;
        int stale=b.ticket();
        assert b.act(3,stale,false,null,rng);
        assert !b.act(3,stale,false,null,rng);
        assert b.port.free==1&&b.refreshes==0&&b.coins==100;
        int[] first=b.cards.clone();
        b=build(root);
        assert b.port.extra&&b.port.free==1&&b.cards.length==4;
        assert b.act(16,b.ticket(),false,null,rng);
        assert Arrays.equals(first,b.cards);
        assert b.act(3,b.ticket(),false,null,rng);
        assert b.refreshPrice()==6&&b.port.free==0&&b.refreshes==0&&b.coins==100;
        assert b.act(3,b.ticket(),false,null,rng);
        assert b.refreshPrice()==10&&b.coins==94;
        int id=b.cards[3];
        assert b.act(10,b.ticket(),false,null,rng);
        assert !b.port.extra&&b.lv(id)==1;
        b.draft(rng);
        assert b.cards.length==3;
        assert !b.act(10,b.ticket(),false,null,rng);
    }
    static void incense(){
        var b=build(new CompoundTag());
        var first=new Random(7){public double nextDouble(){return .49;}};
        b.coins=2;
        assert !PortEvents.incense(b,null,first);
        assert b.port.attempts==0&&b.port.chance()==.5;
        b.coins=50;
        for(int id:FireCard.BASE)b.levels[id]=FireCard.cap(id);
        assert !PortEvents.incense(b,null,first);
        assert b.port.attempts==0&&b.coins==50;
        b.levels[6]=4;
        b.progress=4;
        assert PortEvents.incense(b,null,first);
        assert b.port.result==8&&b.lv(6)==5&&b.progress==5&&b.ascension();
        assert b.port.chance()==.25&&b.coins==47;
        b.levels[1]=2;
        assert PortEvents.incense(b,null,first);
        assert b.port.result==1&&b.lv(1)==2&&b.port.chance()==.125&&b.coins==44;
        b.port.mark(PortBook.KOI|PortBook.FISH|PortBook.CHEST|PortBook.ISLAND|PortBook.PORT);
        b.port.bounty=true;
        b.commit();
        var reload=build(b.data);
        assert reload.port.flags==b.port.flags&&reload.port.bounty&&reload.port.chance()==.125;
        assert reload.progress==5;
        reload.bind(new CompoundTag());
        assert !reload.port.bounty&&reload.port.flags==0&&reload.port.attempts==0;
    }
    static void gaze(){
        var b=build(new CompoundTag());
        b.port.sign=PortBook.FAVOR;
        b.form=2;
        assert !PortEvents.activate(b,0);
        b.levels[9]=b.levels[26]=b.levels[13]=1;
        assert b.port.gift(b,0)==29&&b.port.gift(b,1)==32;
        assert PortEvents.activate(b,1);
        assert b.lv(32)==1&&b.lv(29)==0&&b.port.has(PortBook.USED);
        assert !PortEvents.activate(b,0);
        b.commit();
        b=build(b.data);
        assert !PortEvents.activate(b,1)&&b.lv(32)==1;
        b.form=1;b.levels[24]=b.levels[10]=1;
        assert !PortEvents.activate(b,0);
    }
    public static void main(String...args){
        if(!PortRules.class.desiredAssertionStatus())throw new IllegalStateException("Use -ea");
        slip();hand();incense();gaze();
        System.out.println("OK: odds, manual draft and fourth choice, sticky free refresh, save/resume, incense, progress, gaze and reforge exclusivity.");
    }
}

