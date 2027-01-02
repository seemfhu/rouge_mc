package io.embercrypt;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.registries.ForgeRegistries;
import static io.embercrypt.RunCheck.*;
import static io.embercrypt.FireLedger.*;

public final class ReportCheck {
    static class Stat extends AttributeInstance{
        Map<UUID,AttributeModifier> mods=new HashMap<>();
        double base;
        Stat(double base){this.base=base;}
        @Override public AttributeModifier m_22111_(UUID u){return mods.get(u);}
        @Override public void m_22118_(AttributeModifier m){mods.put(m.m_22209_(),m);}
        @Override public void m_22120_(UUID u){mods.remove(u);}
        double val(){double v=base;for(var m:mods.values())v=m.m_22217_()==AttributeModifier.Operation.ADDITION?v+m.m_22218_():v*(1+m.m_22218_());return v;}
    }
    static class Mage extends ServerPlayer{
        Stat c=new Stat(.8),d=new Stat(2);
        @Override public Stat m_21051_(Attribute a){return a==Criticals.CHANCE?c:d;}
        @Override public double m_21133_(Attribute a){return m_21051_(a).val();}
    }
    static class Dummy extends Mob{
        float hp=14;
        Runnable check=()->{};
        @Override public float m_21223_(){return hp;}
        @Override public boolean m_6469_(DamageSource source,float amount){
            check.run(); if(amount==0)return false;hp-=amount;return true;
        }
    }
    static void validate(){
        var data=new CompoundTag();var b=create(data);b.form=2;b.coins=500;b.progress=5;
        b.stationId(1);go(b,4);
        ok(!b.act(52,b.ticket(),true,p,random),"missing charge");
        b.levels[13]=1;
        ok(!b.act(52,b.ticket(),true,p,random),"missing other");
        b.levels[9]=b.levels[10]=b.levels[21]=1;
        b.levels[26]=1;go(b,52);
        ok(b.lv(32)==1&&b.lv(26)==1&&b.coins==500&&b.prayed(),"grant");
        b.stationId(6);
        ok(!b.act(49,b.ticket(),true,p,random),"exclusive");
        go(b,34);go(b,35);go(b,5);b=create(data);ok(b.lv(32)==1&&b.lv(14)==1&&b.lv(15)==1,"keep unrelated");
        ok(FireRates.radius(b.levels)==8&&FireRates.primary(2,b.levels)==141.75f,"stats");
        var m=new Mage();var mob=new Dummy();
        mob.check=()->ok(Math.abs(m.c.val()-1)<1e-6&&Math.abs(m.d.val()-2.15)<1e-6,"native overflow");
        ok(hit(m,b,mob,null,1000,-3),"orb damage");
        ok(m.c.mods.isEmpty()&&m.d.mods.isEmpty(),"no native leftovers");
        mob.hp=14;
        mob.check=()->{throw new IllegalStateException();};
        try{hit(m,b,mob,null,3,-3);throw new AssertionError();}catch(IllegalStateException expected){}
        ok(m.c.mods.isEmpty()&&m.d.mods.isEmpty(),"failed hit cleanup");
        mob.check=()->ok(m.c.val()==.8&&m.d.val()==2,"ordinary damage unaffected");
        hit(m,b,mob,null,5,14);ok(!hit(m,b,mob,null,0,14),"immune");
        mob.check=()->{};
        var l=b.ledger;
        l.place(3,6,0);l.add(TIME,75);l.add(FIGHT,60);l.kill();l.spend(2,6);
        hit(p,b,mob,null,3.25f,10);
        ok(bucket(1,10)!=bucket(2,10)&&label(bucket(2,10)).equals("连环爆破"),"talent origin");
        l.place(3,3,0);l.spend(1,30);l.place(3,6,0);l.kill();
        l.place(4,0,1);l.add(DMG,123);l.place(4,0,2);l.add(DMG,99);
        b.save();b=create(data);
        var book=b.ledger.snapshot(920);Buffer buf=new Buffer();book.write(buf);var copy=Book.read(buf);
        ok(copy.at(DEEP)[DMG]==222&&copy.at(WAVE)[DMG]==99&&copy.at(RUN)[DMG]==0,"endless separate");
        var global=copy.at(RUN);
        ok(copy.origin()==920&&buf.ints.isEmpty()&&copy.endless(),"wire");
        ok(global[MERCHANT]==40&&global[FORGE]==30&&global[REROLL]==6,"spending");
        ok(global[MAX]==14&&global[bucket(2,-3)]==14&&global[bucket(2,14)]==5,"health capped");
        ok(copy.at(4)[KILLS]==2&&copy.at(33)[KILLS]==2&&copy.at(33)[bucket(2,10)]==3.25,"revisit");
        var other=create(new CompoundTag());other.form=2;other.levels[13]=other.levels[9]=other.levels[26]=1;
        other.stationId(1);go(other,4);go(other,49);other.stationId(3);
        ok(!other.act(52,other.ticket(),true,p,random),"reverse lock");
        ok(other.ledger.snapshot(0).at(RUN)==null,"different run");
        b.levels[24]=1;b.levels[0]=5;b.levels[11]=b.levels[12]=1;
        final var fb=b;mob.check=()->ok(fb.critChance()==100,"fallback inside");
        hit(p,b,mob,null,1,-3);ok(b.critChance()==50,"fallback restored");
        b.stationId(9);go(b,4);go(b,6);
        ok(b.lv(32)==1&&b.lv(26)==1&&b.lv(14)==1&&b.lv(13)==0&&!FireRates.fused(b.form,b.levels),"reforge");
    }
    public static void main(String[] args){
        ForgeRegistries.ATTRIBUTES=key->new Attribute();
        validate();
        System.out.println("PASS report protocol, effective damage, per-room/level/endless, currency and save, shrine exclusion, scoped native and fallback criticals");
    }
}


