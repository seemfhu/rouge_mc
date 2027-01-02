package io.embercrypt;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

final class WaterCheck {
    static final int ORIGIN=-512;
    static final Random rng=new Random(218);
    static MethodHandle project, shortcut;
    static boolean baseline;
    static int rejected, packets;
    static void check(boolean result,String detail) {
        if(!result)throw new AssertionError(detail);
    }
    /** A FIFO for the two SRG VarInt methods. This tests field order and values, not Netty transport. */
    static final class Buffer extends FriendlyByteBuf {
        final ArrayDeque<Integer> q=new ArrayDeque<>();
        public FriendlyByteBuf m_130130_(int i){q.add(i);return this;}
        public int m_130242_(){return q.removeFirst();}
    }
    static void verify(FireBuild build,int expected) throws Throwable {
        check(build.refreshPrice()==expected, "wrong authoritative price");
        var view = new FireView(ORIGIN,build.token(),build,FireMana.get(null,build),false);
        var buf = new Buffer();
        view.encode(buf);
        var copy = FireView.read(buf);
        check(buf.q.isEmpty() && copy.price==expected && Arrays.equals(copy.hand,build.cards)
            && copy.mode==build.mode && copy.origin==ORIGIN && copy.offer==build.token(),"FireView mismatch");
        if(expected==-1)
            check((int)shortcut.invokeExact(copy, VaultKeys.REROLL)==3,"client lost free reroll shortcut");
        if(copy.hand.length==4)
            check((int)shortcut.invokeExact(copy, 52)==10,"fourth selection and reroll must be distinct");
        try {
            var water=(VaultNet.Water)project.invokeExact((Blessings)build,List.of(),ORIGIN,build.token());
            check(!(baseline && expected==-1),"baseline no longer reproduces");
            check(water.refreshPrice()==(expected==-1?0:expected),"wrong legacy price");
            check(water.cards().isEmpty() && water.choices().isEmpty() && water.ranks().equals(build.ranks())
                && water.level()==build.level() && water.origin()==ORIGIN && water.offer()==build.token()
                && water.xp()==build.xp() && water.premium()==build.premium(),"legacy payload mismatch");
            water.encode(buf);
            check(water.equals(VaultNet.Water.read(buf)) && buf.q.isEmpty(),"Water codec mismatch");
            packets++;
        } catch (IllegalArgumentException e) {
            if (!baseline || expected!=-1 || !"Invalid water hand".equals(e.getMessage())) throw e;
            StackTraceElement at = e.getStackTrace()[0];
            check("io.embercrypt.VaultNet$Water".equals(at.getClassName()),"wrong failure site");
            if(rejected++==0)System.out.println("REPRODUCED "+e+" at "+at);
        }
    }
    static FireBuild bind(CompoundTag tag){
        var b=new FireBuild();
        b.bind(tag);
        b.equip(Weapon.SPELL,1);
        return b;
    }
    static void run(boolean elite, boolean extra) throws Throwable {
        CompoundTag tag=new CompoundTag();
        FireBuild b=bind(tag);
        b.coins=0;
        verify(b,0);
        if(elite) {
            b.form=1;
            b.clears=1;
            b.singleGateBonus();
            check(b.market.freeElite,"elite coupon absent");
        } else {
            b.port.free=1;
            b.port.extra=extra;
            b.xp=5;
        }
        b.draft(rng);
        check(b.mode==(elite?FireBuild.ELITE:FireBuild.NORMAL) && b.cards.length==(extra?4:3),"wrong draw");
        verify(b,-1);
        int[] old=b.cards.clone();
        // Saved unclaimed draw, including the free reroll, must survive reconnect.
        b=bind(tag);
        b.draft(rng);
        check(Arrays.equals(old,b.cards),"lost pending draw on reconnect");
        verify(b,-1);
        int receipt=b.ticket();
        check(b.act(3,receipt,false,null,rng),"free reroll at zero gold refused");
        check(b.coins==0 && b.refreshes==0 && b.port.free==0 && !b.market.freeElite,"coupon charged or duplicated");
        check(!Arrays.equals(old,b.cards),"cards did not change");
        verify(b,6);
        check(!b.act(3,b.ticket(),false,null,rng),"unfunded reroll permitted");
        b.coins=16;
        check(!b.act(3,receipt,false,null,rng),"stale ticket accepted");
        check(b.act(3,b.ticket(),false,null,rng) && b.coins==10 && b.refreshes==1,"first paid roll");
        verify(b,10);
        check(b.act(3,b.ticket(),false,null,rng) && b.coins==0 && b.refreshes==2,"second paid roll");
        verify(b,14);
        check(b.act(0,b.ticket(),false,null,rng),"could not accept blessing");
        verify(b,0);
    }
    static void rejectsMalformed() {
        var b=bind(new CompoundTag());
        for(int i=0;i<3;i++){
            try {
                new VaultNet.Water(ORIGIN,0,0,1,false,List.of(),
                    i==0?java.util.Collections.nCopies(4,Blessings.Card.CHANCE):List.of(),
                    i==1?List.of():b.ranks(), i==2?-2:0);
                throw new AssertionError("malformed legacy packet accepted");
            } catch(IllegalArgumentException expected){
                check("Invalid water hand".equals(expected.getMessage()),"wrong rejection");
            }
        }
    }
    public static void main(String[] args) throws Throwable {
        baseline="baseline".equals(args[0]);
        project=DiveProjection.load();
        var ui = Class.forName("io.embercrypt.client.HarborDraft");
        shortcut=MethodHandles.privateLookupIn(ui,MethodHandles.lookup()).findStatic(ui,"shortcut",
            MethodType.methodType(int.class,FireView.class,int.class));
        for (int i=0;i<32;i++){
            run(false,false); run(false,true); run(true,false);
        }
        rejectsMalformed();
        check(rejected==(baseline?192:0) && packets+rejected==672,"unexpected case count");
        System.out.printf("PASS %s: 96 drafts (normal, lucky four, elite), %d accepted Water round trips, %d expected reproductions, 672 FireView round trips, 3 malformed cases rejected.%n",args[0],packets,rejected);
    }
}
