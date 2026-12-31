#!/usr/bin/env bash
# Run from the project root. Native tests use a signature fixture, never a live Minecraft world.
set -euo pipefail
dir=$(mktemp -d work/mana/test/tmp.XXXXXX)
trap 'rm -rf "$dir"' EXIT
api=source/build/api
mkdir "$dir"/{tests,native}
cat > "$dir/FireBuild.java" <<'JAVA'
package io.embercrypt;
public class FireBuild {
    public int[] levels=new int[32]; public int form; public float recycled;
    public int lv(int i){return levels[i];}
    public float reserve=-1,bookBonus;
    public transient Object manaCache;
}
JAVA
cat > "$dir/FireManaTest.java" <<'JAVA'
package io.embercrypt;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.registries.ForgeRegistries;

public class FireManaTest {
    public static final Map<String,Attribute> ids=new HashMap<>();
    static final class Live extends AttributeInstance {
        final Map<UUID,AttributeModifier> mods=new HashMap<>();
        double base;
        Live(double b){base=b;}
        public AttributeModifier m_22111_(UUID id){return mods.get(id);}
        public void m_22118_(AttributeModifier m){if(mods.put(m.m_22209_(),m)!=null)throw new AssertionError("duplicate modifier");}
        public void m_22120_(UUID id){mods.remove(id);}
        double value(){return base+mods.values().stream().mapToDouble(AttributeModifier::m_22218_).sum();}
    }
    public static final class Mage extends ServerPlayer {
        final Map<Attribute,Live> attrs=new HashMap<>();
        public float value=27.5f;
        public boolean installed=true,cancel;
        public int packets;
        public AttributeInstance m_21051_(Attribute a){return attrs.get(a);}
        public double m_21133_(Attribute a){return attrs.get(a).value();}
        public double cap(){return m_21133_(ids.get("irons_spellbooks:max_mana"));}
        void add(String name,double value){
            Attribute a=ids.computeIfAbsent("irons_spellbooks:"+name,k->new Attribute());
            attrs.put(a,new Live(value));
        }
        Mage(){
            add("max_mana",160);add("mana_regen",1.25);add("spell_power",1.2);
            add("fire_spell_power",999);add("cooldown_reduction",1.25);add("cast_time_reduction",1.2);
        }
    }
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void eq(double expected,double measured){
        if(!Double.isFinite(measured)||Math.abs(expected-measured)>1e-4)throw new AssertionError(expected+" vs "+measured);
    }
    static void step(FireMana m,int n){ for(int i=0;i<n;i++)m.tick(); }
    public static void main(String[] args) {
        ForgeRegistries.ATTRIBUTES=k->ids.get(k.toString());
        Mage p=new Mage();
        FireBuild b=new FireBuild();
        boolean nativeTest=args[0].equals("native");
        if(nativeTest)Arrays.fill(b.levels,0,8,2);
        FireMana m=FireMana.get(p,b);
        check(m.nativeMana()==nativeTest);
        check(m==FireMana.get(p,b));
        check(!m.spend(Float.POSITIVE_INFINITY)&&!m.spend(Float.NaN)&&!m.spend(-1));
        if(nativeTest){
            eq(200,m.max());eq(27.5,m.mana());eq(9,m.regen());eq(1.4,m.power());
            eq(.35,m.cdr());eq(1.36,m.speed());
            Live cast=p.attrs.get(ids.get("irons_spellbooks:cast_time_reduction"));
            Live cd=p.attrs.get(ids.get("irons_spellbooks:cooldown_reduction"));
            cast.base=100;cd.base=100;eq(4,m.speed());eq(.9,m.cdr());
            cast.base=-100;cd.base=-100;eq(.1,m.speed());eq(-1,m.cdr());
            cast.base=1.2;cd.base=1.25;
            check(m.spend(25));eq(2.5,p.value);eq(1,p.packets);
            check(!m.spend(3));eq(2.5,p.value);eq(1,p.packets);
            step(m,20);eq(6.5,p.value);eq(3,p.packets);
            p.value=150;eq(150,m.mana());
            p.cancel=true;check(!m.spend(2));eq(150,m.mana());
            p.cancel=false;
            b.levels[4]=3;eq(220,FireMana.get(p,b).max());
            m.give(999);eq(220,p.value);eq(220,m.mana());eq(5,p.packets);
            step(m,20);eq(5,p.packets);
            FireMana.clear(p);eq(160,p.value);eq(160,p.cap());eq(6,p.packets);
            FireMana.clear(p);eq(160,p.cap());eq(6,p.packets);
            Mage other=new Mage();other.installed=false;
            check(!FireMana.get(other,new FireBuild()).nativeMana());
            eq(-1,b.reserve);
        }else{
            eq(100,m.max());eq(100,m.mana());eq(2,m.regen());eq(1,m.power());eq(0,m.cdr());eq(1,m.speed());
            check(m.spend(100));check(!m.spend(.1f));eq(0,m.mana());
            step(m,20);eq(2,m.mana());
            Arrays.fill(b.levels,0,8,5);eq(200,m.max());eq(14,m.regen());
            eq(1.5,m.power());eq(.25,m.cdr());eq(1.4,m.speed());
            step(m,20);eq(16,m.mana());b.manaCache=null;eq(16,FireMana.get(p,b).mana());
            b.levels[25]=1;b.form=2;b.levels[27]=1;eq(1.55,m.speed());eq(15,m.regen());
            b.form=1;eq(1.4,m.speed());m.give(500);eq(14,m.regen());
            check(m.spend(80));check(!m.spend(140));eq(80,b.recycled);check(m.spend(20));eq(115,m.mana());eq(0,b.recycled);
            m.give(500);eq(200,b.reserve);eq(0,p.packets);eq(27.5,p.value);
            FireMana.clear(p);
        }
        System.out.println("PASS "+args[0]);
    }
}
JAVA
cat > "$dir/MagicData.java" <<'JAVA'
package io.redspace.ironsspellbooks.api.magic;
import java.util.*;
import net.minecraft.world.entity.LivingEntity;
import io.embercrypt.FireManaTest.Mage;
public class MagicData {
    private static final Map<Mage,MagicData> caps=new IdentityHashMap<>();
    private final Mage player;
    public MagicData(Mage p){player=p;}
    public static MagicData getPlayerMagicData(LivingEntity e) {
        Mage p=(Mage)e;
        return p.installed ? caps.computeIfAbsent(p,MagicData::new) : new MagicData(p);
    }
    public float getMana(){return player.value;}
    public void setMana(float mana){if(!player.cancel)player.value=Math.min((float)player.cap(),mana);}
}
JAVA
cat > "$dir/ClientboundSyncMana.java" <<'JAVA'
package io.redspace.ironsspellbooks.network;
import io.redspace.ironsspellbooks.api.magic.MagicData;
public record ClientboundSyncMana(MagicData data){}
JAVA
cat > "$dir/Messages.java" <<'JAVA'
package io.redspace.ironsspellbooks.setup;
import io.embercrypt.FireManaTest.Mage;
import net.minecraft.server.level.ServerPlayer;
public class Messages {
    public static <MSG> void sendToPlayer(MSG msg,ServerPlayer p){((Mage)p).packets++;}
}
JAVA
javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -source 17 -target 17 -Xlint:-options)
"${javac[@]}" -cp "$api" -d "$dir/tests" "$dir"/Fire*.java work/mana/src/io/embercrypt/FireMana.java
"${javac[@]}" -cp "$dir/tests:$api" -d "$dir/native" "$dir"/{MagicData,ClientboundSyncMana,Messages}.java
for test in absent incompatible native; do
   cp="$dir/tests:$api"
   if [ "$test" = native ];then cp="$cp:$dir/native";fi
   if [ "$test" = incompatible ];then cp="$cp:source/build/iron";fi
   java -Xverify:all -cp "$cp" io.embercrypt.FireManaTest "$test"
done
