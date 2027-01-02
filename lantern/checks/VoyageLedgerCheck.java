package io.embercrypt;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import static io.embercrypt.FireLedger.*;
import static io.embercrypt.RunCheck.*;

/** Synthetic deterministic encounters, exercising the live save and wire. */
public final class VoyageLedgerCheck {
    static Book wire(FireLedger l){
        var buf=new Buffer();
        l.snapshot(3).write(buf);
        var book=Book.read(buf);
        ok(buf.ints.isEmpty(),"packet has a tail");
        return book;
    }
    static void battle(FireLedger l,int seconds,int fireball,int fireArrow,int max){
        l.add(FIGHT,seconds*20);
        l.add(TIME,seconds*20);
        l.add(DMG+2,fireball);l.add(DMG,fireArrow);l.add(MAX,max);
        l.add(TAKEN,5);l.add(HURTS,2);l.add(HEALED,3);l.kill();
    }
    public static void main(String[] args){
        var l=new FireLedger();
        var tag=new CompoundTag();
        l.place(0,1,0);l.spend(3,3);l.add(TIME,55);
        ok(wire(l).at(LIVE)==null,"quiet arrival");
        battle(l,14,1500,1000,1400);l.freeze();
        var cleared=wire(l);
        l.place(0,2,0);l.add(TIME,30);l.spend(1,20);
        l.place(0,1,0);l.add(TIME,45);l.place(0,3,0);
        ok(!wire(l).fighting()&&Arrays.equals(wire(l).at(LIVE),cleared.at(LIVE)),"freeze through visits");
        l.place(0,3,0,1);battle(l,9,1300,600,1200);
        ok(wire(l).fighting()&&wire(l).at(LIVE)[FIGHT]==180,"pirate start");
        l.save(tag);l=new FireLedger();l.load(tag);l.add(FIGHT,20);
        ok(wire(l).fighting()&&wire(l).at(LIVE)[FIGHT]==200,"resume in-progress side combat");
        l.freeze();l.place(0,3,0);
        ok(wire(l).at(LIVE)[DMG+2]==1300,"pirate freeze");
        l.place(0,3,0,2);battle(l,8,2200,1000,2000);
        l.freeze();l.place(0,3,0);l.place(4,6,0);
        ok(wire(l).at(LIVE)[DMG+2]==2200,"after the island");
        battle(l,7,1000,1400,1000);
        l.freeze();l.spend(0,35);l.spend(2,8);
        l.place(4,6,1);
        ok(wire(l).at(LIVE)[FIGHT]==140&&!wire(l).fighting(),"do not reset on endless vote");
        battle(l,6,10000,1200,1000);
        l.place(4,6,2);
        ok(wire(l).at(LIVE)[FIGHT]==120&&!wire(l).fighting(),"between waves");
        battle(l,5,8000,800,800);
        l.freeze();
        l.save(tag);l=new FireLedger();l.load(tag);
        Book b=wire(l);
        ok(b.at(PIRATES)[DMG+2]==1300&&b.at(ISLAND)[DMG+2]==2200&&(b.at(AREA+3)==null||b.at(AREA+3)[DMG+2]==0),"separate side battles");
        ok(b.at(RUN)[DMG+2]==6000&&b.at(RUN)[DMG]==4000,"normal totals");
        ok(b.at(DEEP)[DMG+2]==18000&&b.at(DEEP)[DMG]==2000,"endless totals");
        ok(b.at(WAVE)[DMG+2]==8000&&b.at(LIVE)[DMG+2]==8000&&!b.fighting(),"last unfinished wave");
        double[] a=b.combined();
        ok(a[DMG+2]==24000&&a[DMG]==6000&&a[MAX]==2000&&a[FIGHT]==1000,"global totals");
        ok(a[TAKEN]==30&&a[HURTS]==12&&a[KILLS]==6&&a[HEALED]==18,"global combat");
        ok(a[INCENSE]+a[FORGE]+a[MERCHANT]+a[REROLL]==66,"global spending");
        ok(b.at(RUN)[DMG+2]==6000&&b.combined()[DMG+2]==24000,"immutable combined view");

        // 3.2 sparse saves do not have the new scratch row or incense column.
        tag=new CompoundTag();
        tag.m_128405_("ember_report_area",8);
        tag.m_128359_("ember_report_8","0=110,1=90,10=51,999=77");
        l.load(tag);
        ok(!wire(l).fighting()&&wire(l).at(LIVE)[DMG]==51,"legacy area fallback");
        l.load(new CompoundTag());
        ok(wire(l).at(LIVE)==null&&wire(l).at(RUN)==null,"replay reset");
        for(int i=1;i<=5000;i++){l.place(4,6,i);l.add(FIGHT,1);l.add(DMG,3);}
        ok(wire(l).combined()[DMG]==15000&&wire(l).at(LIVE)[DMG]==3,"bounded wave history");
        System.out.println("PASS ledger: freeze/revisit, pirates + island, save/wire, incense, 80% global incl failed wave, legacy, replay, 5000 waves");
    }
}

