#!/usr/bin/env bash
# Run against the finished mod twice, with and without the PlayerAnimator 1.20 signatures.
set -euo pipefail
cp="$1:source/build/api"
mkdir -p build
d=$(mktemp -d build/pose-check.XXXXXXXX)
trap 'rm -rf "$d"' EXIT
mkdir -p "$d"/{src,out,animator,iron/io}
cat >"$d/src/IAnimation.java" <<'JAVA'
package dev.kosmx.playerAnim.api.layered;
public interface IAnimation {boolean isActive();}
JAVA
cat >"$d/src/KeyframeAnimation.java" <<'JAVA'
package dev.kosmx.playerAnim.core.data;
public record KeyframeAnimation(String name){}
JAVA
cat >"$d/src/Ease.java" <<'JAVA'
package dev.kosmx.playerAnim.core.util;
public enum Ease { INOUTSINE }
JAVA
cat >"$d/src/AbstractFadeModifier.java" <<'JAVA'
package dev.kosmx.playerAnim.api.layered.modifier;
import dev.kosmx.playerAnim.core.util.Ease;
public abstract class AbstractFadeModifier {
    public static AbstractFadeModifier standardFadeIn(int length,Ease ease){
        if(length<=0 || ease!=Ease.INOUTSINE)throw new AssertionError("invalid fade");
        return new AbstractFadeModifier(){};
    }
}
JAVA
cat >"$d/src/KeyframeAnimationPlayer.java" <<'JAVA'
package dev.kosmx.playerAnim.api.layered;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
public class KeyframeAnimationPlayer implements IAnimation {
    public final KeyframeAnimation data;
    private boolean active=true;
    public KeyframeAnimationPlayer(KeyframeAnimation data){this.data=java.util.Objects.requireNonNull(data);}
    public void stop(){active=false;}
    public boolean isActive(){return active;}
}
JAVA
cat >"$d/src/ModifierLayer.java" <<'JAVA'
package dev.kosmx.playerAnim.api.layered;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
public class ModifierLayer<T extends IAnimation> implements IAnimation {
    private T current;
    public int starts,fades;
    public T getAnimation(){return current;}
    public boolean isActive(){return current!=null && current.isActive();}
    public void setAnimation(T next){current=next;if(next!=null)starts++;}
    public void replaceAnimationWithFade(AbstractFadeModifier fade,T next,boolean fromNothing){
        java.util.Objects.requireNonNull(fade);
        fades++;setAnimation(next);
    }
}
JAVA
cat >"$d/src/PlayerAnimationRegistry.java" <<'JAVA'
package dev.kosmx.playerAnim.minecraftApi;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import net.minecraft.resources.ResourceLocation;
public final class PlayerAnimationRegistry {
    public static String missing="";
    public static final String[] names={"","continuous_thrust_one_handed","long_cast","continuous_thrust","continuous_overhead","long_cast_finish"};
    public static KeyframeAnimation getAnimation(ResourceLocation id){
        for(int i=1;i<names.length;i++)if(!missing.equals(names[i]) && id.toString().equals("irons_spellbooks:"+names[i]))return new KeyframeAnimation(names[i]);
        return null;
    }
}
JAVA
cat >"$d/src/PlayerAnimationAccess.java" <<'JAVA'
package dev.kosmx.playerAnim.minecraftApi;
import dev.kosmx.playerAnim.api.layered.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
public final class PlayerAnimationAccess {
    private static final Map<AbstractClientPlayer,PlayerAssociatedAnimationData> data=new IdentityHashMap<>();
    public static PlayerAssociatedAnimationData getPlayerAssociatedData(AbstractClientPlayer p){
        return data.computeIfAbsent(Objects.requireNonNull(p),k->new PlayerAssociatedAnimationData());
    }
    public static class PlayerAssociatedAnimationData {
        public final ModifierLayer<IAnimation> layer=new ModifierLayer<>();
        public IAnimation get(ResourceLocation id){
            return "irons_spellbooks:animation".equals(id.toString()) ? layer : null;
        }
    }
}
JAVA
cat >"$d/src/FireBreathProjectile.java" <<'JAVA'
package io.redspace.ironsspellbooks.entity.spells.fire_breath;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
public class FireBreathProjectile {
    public static int constructed,emitted;
    public static LivingEntity last;
    public static float yaw,pitch;
    public static java.util.List<Float> lanes=new java.util.ArrayList<>();
    public static boolean fail;
    private final LivingEntity owner;
    public FireBreathProjectile(Level level,LivingEntity owner){
        if(!(level instanceof net.minecraft.client.multiplayer.ClientLevel))throw new AssertionError("server projectile");
        this.owner=owner;constructed++;
    }
    public void tick(){throw new AssertionError("must not tick the projectile");}
    public void spawnParticles(){
        if(fail)throw new IllegalStateException("unsupported version");
        last=owner;emitted++;yaw=owner.m_146908_();pitch=owner.m_146909_();lanes.add(yaw);
    }
}
JAVA
cat >"$d/src/ParticleHelper.java" <<'JAVA'
package io.redspace.ironsspellbooks.util;
import net.minecraft.core.particles.*;
public class ParticleHelper { public static final ParticleOptions FIRE=new SimpleParticleType(); }
JAVA
cat >"$d/src/PoseRoom.java" <<'JAVA'
package io.embercrypt.client;
import java.util.*;
import io.embercrypt.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.*;
import net.minecraft.world.entity.Entity;
class PoseRoom {
    static final Minecraft mc=Minecraft.m_91087_();
    static int fallback,fringe,sounds;
    static double farthest;
    static final LocalPlayer self=new LocalPlayer(){
        public int m_19879_(){return 21;}
        float yaw=41,pitch=-7;
        public float m_146908_(){return yaw;}
        public float m_146909_(){return pitch;}
        public void m_146922_(float f){yaw=f;}
        public void m_146926_(float f){pitch=f;}
        public void m_5496_(net.minecraft.sounds.SoundEvent s,float volume,float pitch){
            check(s.location.toString().equals("irons_spellbooks:loop.fire_breath"),"wrong loop");
            sounds++;
        }
    };
    static final AbstractClientPlayer peer=new AbstractClientPlayer(){public int m_19879_(){return 22;}};
    static final VaultNet.Frame fight=new VaultNet.Frame(1,Journey.Phase.COMBAT.ordinal(),0,0,0,0,0,20,20,0,0,0,0,0,0);
    static final VaultNet.Frame open=new VaultNet.Frame(1,Journey.Phase.OPEN.ordinal(),0,0,0,0,0,20,20,0,0,0,0,0,0);
    static final Map<Integer,Entity> seen=new HashMap<>();
    static ArrayDeque<FireCasting.Pose> inbox;
    static long tick;
    static void check(boolean good,String message){if(!good)throw new AssertionError("tick "+tick+": "+message);}
    @SuppressWarnings("unchecked")
    static void load()throws Exception{
        var field=FireCasting.class.getDeclaredField("inbox");
        field.setAccessible(true);
        inbox=(ArrayDeque<FireCasting.Pose>)field.get(null);
        mc.f_91074_=self;
        mc.f_91073_=new ClientLevel(){
            public Entity m_6815_(int id){return seen.get(id);}
            public long m_46467_(){return tick;}
            public void m_7106_(net.minecraft.core.particles.ParticleOptions type,double x,double y,double z,double u,double v,double w){
                check(Double.isFinite(x+y+z+u+v+w)&&u*u+w*w>0,"invalid particle velocity");
                if(type==net.minecraft.core.particles.ParticleTypes.f_123744_)fallback++;
                else {fringe++;farthest=Math.max(farthest,Math.hypot(x,z));}
            }
        };
        seen.put(21,self);seen.put(22,peer);
    }
    static void cue(Entity e,int kind){inbox.add(new FireCasting.Pose(e.m_19879_(),e.m_20148_(),kind));}
    static void advance(int delta){
        for(int i=0;i<delta;i++){tick++;FireCastPlayer.tick(fight,true);}
    }
    static void send(int form){cue(self,form);advance(1);}
    public static void main(String[] args)throws Exception{
        load();
        try{Class.forName("dev.kosmx.playerAnim.api.layered.IAnimation");throw new AssertionError("optional jar leaked");}
        catch(ClassNotFoundException expected){}
        for(int form:new int[]{1,2,5,2,3,4,0}){cue(peer,form);send(form);}
        advance(65);
        check(fallback==16&&sounds==0,"missing local and peer vanilla fallback");
        FireCastPlayer.tick(open,false);
        mc.f_91073_=null;mc.f_91074_=null;
        FireCastPlayer.reset();
        System.out.println("PASS optional PlayerAnimator absent: all pose events, world exit and reset");
    }
}
JAVA
cat >"$d/src/BreathCheck.java" <<'JAVA'
package io.embercrypt.client;
import io.embercrypt.FireCasting.Pose;
import static io.redspace.ironsspellbooks.entity.spells.fire_breath.FireBreathProjectile.*;
public class BreathCheck extends PoseRoom {
    static void aim(int yaw,int half,int range){
        inbox.add(new Pose(21,self.m_20148_(),3,yaw|(half<<9)|(range<<16)));advance(1);
        check(self.m_146908_()==41&&self.m_146909_()==-7,"leaked aim to player");
    }
    public static void main(String[] args)throws Exception{
        load();
        aim(270,30,9);advance(19);aim(270,30,9);
        check(constructed==1&&emitted==21&&last==self&&yaw==270&&pitch==0,"native continuous stream");
        check(fallback==0&&fringe==0&&sounds==3,"base breath should only use native emission");
        aim(45,75,15);
        check(constructed==1&&emitted==24&&fringe==20&&farthest>6,"talent cone reach or emitter turn");
        check(lanes.get(21)==45&&lanes.get(22)<45&&lanes.get(23)>45,"left/right native plumes");
        check(Math.abs(lanes.get(22)+lanes.get(23)-90)<.01,"centred native plumes");
        cue(peer,3);send(0);
        check(constructed==2&&last==peer&&emitted==25&&sounds==3,"local/remote separation");
        cue(peer,0);advance(5);
        check(emitted==25,"emitting after stop");
        send(3);advance(47);advance(10);
        check(emitted==73&&constructed==3,"expiry must stop the stream");
        aim(30,30,9);FireCastPlayer.tick(open,true);advance(12);
        check(emitted==74,"continued after leaving room");
        fail=true;aim(150,45,11);
        check(fallback==22,"incompatible native emitter did not fall back");
        System.out.println("PASS FireBreathProjectile: continuous native visual, sound, turn, upgrades, peer, stop, timeout, failure fallback");
    }
}
JAVA
cat >"$d/src/PoseCheck.java" <<'JAVA'
package io.embercrypt.client;
import dev.kosmx.playerAnim.api.layered.*;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.minecraftApi.*;
import io.embercrypt.FireCasting;
import java.util.*;
public class PoseCheck extends PoseRoom {
    static final ModifierLayer<IAnimation> layer=PlayerAnimationAccess.getPlayerAssociatedData(self).layer;
    static final ModifierLayer<IAnimation> other=PlayerAnimationAccess.getPlayerAssociatedData(peer).layer;
    static KeyframeAnimationPlayer expect(ModifierLayer<IAnimation> at,int kind){
        check(at.isActive()&&at.getAnimation() instanceof KeyframeAnimationPlayer,"missing active pose "+kind);
        var now=(KeyframeAnimationPlayer)at.getAnimation();
        check(PlayerAnimationRegistry.names[kind].equals(now.data.name()),"expected "+kind+" but got "+now.data.name());
        return now;
    }
    static void idle(){check(!layer.isActive(),"pose still active");}
    static void loops(){
        cue(self,3);TacticalFlow.tick(open,true);idle();
        TacticalFlow.tick(fight,true);expect(layer,3);
        send(0);idle();
        cue(self,1);
        for(int i=0;i<5;i++)TacticalFlow.tick(open,true);
        TacticalFlow.tick(fight,true);idle();
        inbox.add(new FireCasting.Pose(21,peer.m_20148_(),1));
        inbox.add(new FireCasting.Pose(999,self.m_20148_(),3));
        advance(1);idle();
        send(1);
        var first=expect(layer,1);
        int starts=layer.starts;
        for(int i=0;i<4;i++){advance(19);send(1);}
        check(layer.starts==starts && expect(layer,1)==first,"heartbeats restarted animation");
        cue(peer,4);send(3);expect(layer,3);expect(other,4);
        cue(peer,0);send(4);expect(layer,4);
        check(!other.isActive(),"peer stop failed");
        send(0);idle();
        check(layer.fades>0,"did not use fade API");
    }
    static void charge(){
        send(2);expect(layer,2);
        send(5);var release=expect(layer,5);
        send(2);check(expect(layer,5)==release,"recast clipped finish");
        advance(2);check(expect(layer,5)==release,"finish held fewer than four ticks");
        release.stop(); // PlayerAnimator's one-shot clip is 0.1875 s.
        advance(1);expect(layer,2);
        cue(self,5);cue(self,2);advance(1);
        var batched=expect(layer,5);
        advance(3);check(expect(layer,5)==batched,"batched recharge clipped finish");
        advance(1);expect(layer,2);
        send(5);expect(layer,5);advance(4);idle();
    }
    static void missing(){
        PlayerAnimationRegistry.missing="continuous_thrust_one_handed";
        send(1);expect(layer,3);send(0);idle();
        PlayerAnimationRegistry.missing="long_cast";
        send(2);idle();
        PlayerAnimationRegistry.missing="";
    }
    static void ownership(){
        var external=new KeyframeAnimationPlayer(new KeyframeAnimation("gear_action"));
        layer.setAnimation(external);
        send(3);
        check(layer.getAnimation()==external && external.isActive(),"replaced another animation");
        send(0);
        check(layer.getAnimation()==external && external.isActive(),"stopped another animation");
        external.stop();layer.setAnimation(null);
        send(1);expect(layer,1);
        external=new KeyframeAnimationPlayer(new KeyframeAnimation("book_cast"));
        layer.setAnimation(external);
        send(1);send(0);FireCastPlayer.reset();
        check(layer.getAnimation()==external && external.isActive(),"overwrote another mod after handoff");
        external.stop();layer.setAnimation(null);
        send(4);var displaced=expect(layer,4);
        layer.setAnimation(null);send(4);
        check(displaced!=expect(layer,4),"failed to resume on a free layer");
        send(0);idle();
    }
    static void lifetime(){
        send(3);expect(layer,3);
        advance(47);expect(layer,3);advance(1);idle();advance(12);idle();
        cue(peer,4);advance(1);expect(other,4);seen.remove(22);advance(1);
        check(!other.isActive(),"untracked player loop leaked");
        seen.put(22,peer);
        send(4);expect(layer,4);FireCastPlayer.tick(fight,false);idle();
        send(1);expect(layer,1);FireCastPlayer.tick(open,true);idle();
        cue(peer,2);send(3);expect(layer,3);expect(other,2);
        mc.f_91073_=null;mc.f_91074_=null;
        FireCastPlayer.reset();idle();
        check(!other.isActive(),"peer loop leaked after disconnect");
    }
    public static void main(String[] args)throws Exception{
        load();loops();charge();missing();ownership();lifetime();
        System.out.println("PASS PlayerAnimator poses: 5 clips, per-player IDs, stable loop, 4-tick release, ownership, expiry, exit and logout");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$cp" -d "$d/out" "$d"/src/*.java
mv "$d/out/dev" "$d/animator/"
mv "$d/out/io/redspace" "$d/iron/io/"
java -XX:TieredStopAtLevel=1 -Xverify:all -cp "$d/out:$cp" io.embercrypt.client.PoseRoom
java -XX:TieredStopAtLevel=1 -Xverify:all -cp "$d/out:$d/animator:$cp" io.embercrypt.client.PoseCheck
echo '.level=OFF' > "$d/logging.properties"
for extra in "$d/iron" "$d/iron:$d/animator"; do
    java -Djava.util.logging.config.file="$d/logging.properties" -XX:TieredStopAtLevel=1 -Xverify:all -cp "$d/out:$extra:$cp" io.embercrypt.client.BreathCheck
done
