#!/usr/bin/env bash
# Exercise effect contracts in the packaged classes, including the path from
# a live encounter to a nearby viewer. No actual world or renderer is needed.
set -euo pipefail
d=$(mktemp -d work/nativefx/test/tmp.XXXXXXXX)
trap 'rm -rf "$d"' EXIT
cp="${1:?test jar required}:source/build/api"
cat >"$d/ParticleHelper.java" <<'JAVA'
package io.redspace.ironsspellbooks.util;
import net.minecraft.core.particles.*;
public class ParticleHelper{
    public static final ParticleOptions ELECTRICITY=new SimpleParticleType(),EMBERS=new SimpleParticleType();
}
JAVA
cat >"$d/ZapParticleOption.java" <<'JAVA'
package io.redspace.ironsspellbooks.particle;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleOptions;
public record ZapParticleOption(Vec3 destination) implements ParticleOptions{}
JAVA
cat >"$d/SoundRegistry.java" <<'JAVA'
package io.redspace.ironsspellbooks.registries;
import net.minecraft.sounds.SoundEvent;
import java.util.function.Supplier;
public class SoundRegistry {
    public static final Supplier<SoundEvent> CHAIN_LIGHTNING_CHAIN=SoundEvent::new,FIREBALL_START=SoundEvent::new;
}
JAVA
cat >"$d/ClientSpellCastHelper.java" <<'JAVA'
package io.redspace.ironsspellbooks.player;
import net.minecraft.world.phys.Vec3;
public class ClientSpellCastHelper {
    public static int count;
    public static void handleClientboundFieryExplosion(Vec3 pos,float radius){
        assert radius==4 && pos.f_82480_==1; count++;
    }
}
JAVA
cat >"$d/EffectServer.java" <<'JAVA'
package io.embercrypt;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.particles.*;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import io.redspace.ironsspellbooks.particle.ZapParticleOption;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.*;
import java.util.function.*;
public class EffectServer {
    static int sounds,arcs,sparks;
    static final ServerLevel level=new ServerLevel(){
        public <T extends ParticleOptions> int m_8767_(T t,double x,double y,double z,int n,double a,double b,double c,double speed){
            if(t instanceof ZapParticleOption arc){
                assert n==1&&arc.destination().f_82479_==15;
                arcs++;
            }else if(t==ParticleHelper.ELECTRICITY)sparks+=n;
            else throw new AssertionError("unexpected particle");
            return 0;
        }
        public void m_6263_(Player p,double x,double y,double z,SoundEvent sound,SoundSource src,float vol,float pitch){
            assert sound!=null&&src==SoundSource.PLAYERS;sounds++;
        }
        public boolean m_7967_(Entity e){throw new AssertionError("created a world entity");}
    };
    public static void main(String[] args){
        var p=new ServerPlayer(){public ServerLevel m_284548_(){return level;}};
        var m=new Mob(){
            public double m_20185_(){return 15;}
            public boolean m_6469_(net.minecraft.world.damagesource.DamageSource d,float amount){
                throw new AssertionError("native effect applied damage");
            }
        };
        FireIronEffects.charge(p);
        assert FireIronEffects.lightning(p,null,m,0);
        assert FireIronEffects.lightning(p,new Mob(),m,1);
        assert arcs==2&&sparks==20&&sounds==2;
        System.out.println("PASS native Zap, sparks and sounds, no secondary damage or world entities");
    }
}
JAVA
cat >"$d/EffectClient.java" <<'JAVA'
package io.embercrypt.client;
import java.util.*;
import io.embercrypt.*;
import net.minecraft.client.*;
import net.minecraft.client.player.*;
import net.minecraft.client.multiplayer.*;
import net.minecraft.core.particles.*;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import io.redspace.ironsspellbooks.player.ClientSpellCastHelper;
public class EffectClient {
    static int particles;
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        var mc=Minecraft.m_91087_();
        mc.f_91074_=new LocalPlayer();
        mc.f_91073_=new ClientLevel(){
            public void m_7106_(ParticleOptions p,double x,double y,double z,double a,double b,double c){
                assert p==ParticleHelper.EMBERS; particles++;
            }
        };
        var fight=new VaultNet.Frame(1,Journey.Phase.COMBAT.ordinal(),0,0,0,0,0,20,20,0,0,0,42,0,0);
        var field=FireTrails.class.getDeclaredField("queue");field.setAccessible(true);
        var q=(ArrayDeque<FireTrails.Batch>)field.get(null);
        var traces=List.of(new FireTrails.Trace(4,4,0,0,0,1,1,1),new FireTrails.Trace(400,3,0,0,0,1,1,1));
        var good=new FireTrails.Batch(fight.origin(),fight.room(),fight.node(),0,0,0,traces);
        q.add(new FireTrails.Batch(fight.origin()+1,fight.room(),fight.node(),0,0,0,traces));
        q.add(new FireTrails.Batch(fight.origin(),fight.room()+1,fight.node(),0,0,0,traces));
        q.add(new FireTrails.Batch(fight.origin(),fight.room(),fight.node()+1,0,0,0,traces));
        FireCastPlayer.tick(fight,true);
        assert particles==0&&ClientSpellCastHelper.count==0&&q.isEmpty();
        q.add(good);q.add(good);FireCastPlayer.tick(fight,true);
        assert particles==6&&ClientSpellCastHelper.count==1;
        q.add(good);FireCastPlayer.tick(fight,false);
        assert particles==6&&ClientSpellCastHelper.count==1&&q.isEmpty();
        System.out.println("PASS client impact hook, native embers, plume budget, stale room suppression and exit reset");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$cp" -d "$d" "$d"/*.java
for test in EffectServer client.EffectClient; do
    java -XX:TieredStopAtLevel=1 -ea -Xverify:all -cp "$d:$cp" "io.embercrypt.$test"
done
