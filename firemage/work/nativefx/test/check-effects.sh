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
    public static final ParticleOptions ELECTRIC_SPARKS=new SimpleParticleType(),EMBERS=new SimpleParticleType(),
        FIRE=new SimpleParticleType(),FIERY_SPARKS=new SimpleParticleType(),
        FOG_THUNDER_DARK=new SimpleParticleType(),FOG_THUNDER_LIGHT=new SimpleParticleType();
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
    public static final Supplier<SoundEvent> SMALL_LIGHTNING_STRIKE=SoundEvent::new,FIREBALL_START=SoundEvent::new;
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
cat >"$d/Vector3f.java" <<'JAVA'
package org.joml;
public record Vector3f(float red,float green,float blue){}
JAVA
cat >"$d/BlastwaveParticleOptions.java" <<'JAVA'
package io.redspace.ironsspellbooks.particle;
import net.minecraft.core.particles.ParticleOptions;
public record BlastwaveParticleOptions(org.joml.Vector3f color,float radius) implements ParticleOptions{}
JAVA
cat >"$d/ShockwaveParticleOptions.java" <<'JAVA'
package io.redspace.ironsspellbooks.particle;
import net.minecraft.core.particles.ParticleOptions;
public record ShockwaveParticleOptions(org.joml.Vector3f color,float radius,boolean glow) implements ParticleOptions{}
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
    static int sounds;
    static final ServerLevel level=new ServerLevel(){
        public <T extends ParticleOptions> int m_8767_(T t,double x,double y,double z,int n,double a,double b,double c,double speed){
            throw new AssertionError("server particle");
        }
        public void m_6263_(Player p,double x,double y,double z,SoundEvent sound,SoundSource src,float vol,float pitch){
            assert sound!=null&&src==SoundSource.PLAYERS;sounds++;
        }
        public boolean m_7967_(Entity e){throw new AssertionError("created a world entity");}
        public List<ServerPlayer> m_6907_(){return List.of(actor,peer,far);}
    };
    static final ServerPlayer actor=new ServerPlayer(){public ServerLevel m_284548_(){return level;}};
    static final ServerPlayer peer=new ServerPlayer(){public double m_20185_(){return 60;}};
    static final ServerPlayer far=new ServerPlayer(){public double m_20185_(){return 67;}};
    static class Wire extends net.minecraft.network.FriendlyByteBuf {
        final ArrayDeque<Integer> values=new ArrayDeque<>();
        public Wire m_130130_(int n){values.add(n);return this;}
        public int m_130242_(){return values.remove();}
    }
    public static void main(String[] args){
        FireIronEffects.charge(actor);
        assert sounds==1;
        var cues=new FireTrails(15,0,0);
        cues.cloud(15,0,0,23);cues.warn(15,0,0,2,5);cues.strike(15,0,0);cues.field(15,0,0,3.5,80);
        cues.slash(15,0,0,-Math.PI/2,4,160);cues.surge(15,0,0,4);cues.vortex(15,0,0,5,8);
        var records=new ArrayList<FireTrails.Trace>();
        try {
            var f=FireTrails.class.getDeclaredField("samples");f.setAccessible(true);
            for(Object v:(List<?>)f.get(cues))records.add((FireTrails.Trace)v);
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
        var original=new FireTrails.Batch(42,1,0,15,0,0,records);
        var wire=new Wire();original.write(wire);
        var copy=FireTrails.Batch.read(wire);
        assert copy.equals(original)&&wire.values.isEmpty()&&records.size()==7;
        assert records.get(4).id()>>>16==512+270;
        assert (records.get(3).id()&255)==80;
        System.out.println("PASS area effect codec, radii, poses and orientation, no server particles or world entities");
    }
}
JAVA
cat >"$d/NoIron.java" <<'JAVA'
package io.embercrypt.client;
import io.embercrypt.*;
import net.minecraft.client.*;
import net.minecraft.client.player.*;
import net.minecraft.client.multiplayer.*;
import net.minecraft.core.particles.*;
public class NoIron {
    static int sparks,flames;
    public static void main(String[] args){
        ParticleTypes.f_175830_=new SimpleParticleType();
        ParticleTypes.f_123744_=new SimpleParticleType();
        var mc=Minecraft.m_91087_();
        mc.f_91074_=new LocalPlayer();
        mc.f_91073_=new ClientLevel(){
            public void m_7106_(ParticleOptions p,double x,double y,double z,double a,double b,double c){
                assert x>10&&x<20&&Math.abs(z)<5;
                if(p==ParticleTypes.f_175830_)sparks++;
                else if(p==ParticleTypes.f_123744_)flames++;
                else throw new AssertionError();
            }
        };
        var fight=new VaultNet.Frame(1,Journey.Phase.COMBAT.ordinal(),0,0,0,0,0,20,20,0,0,0,42,0,0);
        FireAreaFX.begin(fight);
        for(int i=0;i<80;i++)FireAreaFX.accept(new FireTrails.Trace((48<<8)|30,9,15,1,0,15,1,0));
        FireAreaFX.accept(new FireTrails.Trace((16<<8)|1,8,15,1,0,15,1,0));
        FireAreaFX.advance();
        assert sparks==58&&flames==51;
        System.out.println("PASS vanilla fallback lightning above the enemy, overlapping field budget, priority");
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
import io.redspace.ironsspellbooks.particle.*;
import io.redspace.ironsspellbooks.player.ClientSpellCastHelper;
public class EffectClient {
    static int particles,arcs,fire,clouds,embers,glow,blast,sounds;
    static FireTrails.Trace cue(int kind,int detail,int ticks){
        return new FireTrails.Trace((detail<<16)|(48<<8)|ticks,kind,15,1,0,15,1,0);
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        var mc=Minecraft.m_91087_();
        mc.f_91074_=new LocalPlayer();
        mc.f_91073_=new ClientLevel(){
            public void m_7106_(ParticleOptions p,double x,double y,double z,double a,double b,double c){
                assert Double.isFinite(x+y+z+a+b+c);particles++;
                if(p instanceof ZapParticleOption arc){
                    assert x>12 && x<18 && arc.destination().f_82479_>12 && arc.destination().f_82479_<18;
                    assert Math.abs(y-arc.destination().f_82480_)>1;
                    arcs++;
                }
                if(p==ParticleHelper.FIRE)fire++;
                if(p==ParticleHelper.FOG_THUNDER_LIGHT||p==ParticleHelper.FOG_THUNDER_DARK)clouds++;
                if(p==ParticleHelper.EMBERS)embers++;
                if(p instanceof ShockwaveParticleOptions opt){assert opt.radius()<0;glow++;}
                if(p instanceof BlastwaveParticleOptions opt){assert opt.radius()==3;blast++;}
            }
            public void m_6263_(net.minecraft.world.entity.player.Player p,double x,double y,double z,
                   net.minecraft.sounds.SoundEvent sound,net.minecraft.sounds.SoundSource src,float vol,float pitch){
                sounds++;
            }
            public void m_104627_(int id,net.minecraft.world.entity.Entity e){throw new AssertionError("live entity");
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
        assert particles==6&&embers==6&&ClientSpellCastHelper.count==1&&q.isEmpty();
        q.add(new FireTrails.Batch(fight.origin(),fight.room(),fight.node(),0,0,0,
            List.of(cue(6,0,6),cue(7,0,5),cue(9,0,80),cue(12,0,8),cue(11,0,4),cue(10,0,8))));
        FireCastPlayer.tick(fight,true);
        assert clouds==5&&arcs==0&&glow==1&&blast==1&&fire>0;
        int before=fire;
        for(int i=0;i<4;i++)FireCastPlayer.tick(fight,true);
        assert fire>before&&glow==1&&blast==1;
        q.add(new FireTrails.Batch(fight.origin(),fight.room(),fight.node(),0,0,0,List.of(cue(8,0,1))));
        FireCastPlayer.tick(fight,true);
        assert arcs==3&&sounds==1;
        var open=new VaultNet.Frame(1,Journey.Phase.OPEN.ordinal(),0,0,0,0,0,20,20,0,0,0,42,0,0);
        before=particles;FireCastPlayer.tick(open,true);
        assert particles==before;
        for(int form:new int[]{1,2,4}){
            q.add(new FireTrails.Batch(open.origin(),open.room(),open.node(),0,0,0,List.of(cue(13,form,30))));
            FireCastPlayer.tick(open,true);assert particles>before;
            for(int i=1;i<30;i++)FireCastPlayer.tick(open,true);
            before=particles;FireCastPlayer.tick(open,true);assert particles==before;
        }
        System.out.println("PASS vertical Zap, thunder warning, fire field, heat surge, noncombat promotions and scoped expiry");
        System.out.println("PASS client impact hook, native embers, plume budget, stale room suppression and exit reset");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$cp" -d "$d" "$d"/*.java
for test in EffectServer client.EffectClient; do
    java -XX:TieredStopAtLevel=1 -ea -Xverify:all -cp "$d:$cp" "io.embercrypt.$test"
done
mv "$d/io/redspace" "$d/redspace"
java -XX:TieredStopAtLevel=1 -ea -Xverify:all -cp "$d:$cp" io.embercrypt.client.NoIron
