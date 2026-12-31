#!/usr/bin/env bash
# The production class is compiled against the project's ordinary API only.
# Runtime-only doubles exercise both optional renderer discovery and absence.
set -euo pipefail
d=$(mktemp -d work/nativefx/test/tmp.XXXXXX)
trap 'rm -rf "$d"' EXIT
mkdir -p "$d/mock" "$d/optional" "$d/classes"
cat >"$d/mock/Entity.java" <<'JAVA'
package net.minecraft.world.entity;
public class Entity {
    public int f_19797_;
    public static int emits,materials;
    public double dx;
    public double m_20185_(){return 0;}
    public double m_20186_(){return 0;}
    public double m_20189_(){return 0;}
    public float m_20206_(){return 0.5f;}
    public void m_6034_(double x,double y,double z){}
    public void m_20334_(double x,double y,double z){dx=x;}
    public void m_146922_(float yaw){}
    public void tick(){throw new AssertionError("simulated world entity");}
}
JAVA
cat >"$d/mock/Minecraft.java" <<'JAVA'
package net.minecraft.client;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.Entity;
import com.mojang.blaze3d.vertex.PoseStack;
public class Minecraft {
    private static final Minecraft mc=new Minecraft();
    public static Minecraft m_91087_(){return mc;}
    public ClientLevel f_91073_;
    public LocalPlayer f_91074_=new LocalPlayer();
    public static int draws,age;
    public static boolean broken;
    public static double x,y,scale;
    public Minecraft m_91290_(){return mc;}
    public Minecraft m_114382_(Entity e){return mc;}
    public void m_7392_(Entity e,float yaw,float partial,PoseStack ps,MultiBufferSource src,int light){
        if(broken)throw new IllegalArgumentException("incompatible renderer");
        assert e.dx==2&&light==0xF000F0;
        draws++;x=ps.translated;y=ps.y;scale=ps.scale;age=e.f_19797_;
        src.m_6299_(new RenderType());
    }
}
JAVA
cat >"$d/mock/PoseStack.java" <<'JAVA'
package com.mojang.blaze3d.vertex;
import org.joml.*;
public class PoseStack {
    public double translated,y,scale=1;
    public void m_85841_(float a,float b,float c){assert a==b&&a==c;scale=a;}
    public void m_85836_(){}
    public void m_85849_(){translated=0;scale=1;}
    public void m_85837_(double x,double y,double z){translated=x;this.y=y;}
    public Pose m_85850_(){return new Pose();}
    public static class Pose implements Matrix3fc {
        public Matrix4f m_252922_(){return new Matrix4f();}
        public Pose m_252943_(){return this;}
        public void set(Matrix3fc ignored){}
    }
}
JAVA
cat >"$d/mock/BufferBuilder.java" <<'JAVA'
package com.mojang.blaze3d.vertex;
public class BufferBuilder {public BufferBuilder(int length){}}
JAVA
cat >"$d/mock/RenderType.java" <<'JAVA'
package net.minecraft.client.renderer;
public class RenderType {
    static final RenderType quad=new RenderType();
    public static RenderType m_269166_(){return quad;}
}
JAVA
cat >"$d/mock/MultiBufferSource.java" <<'JAVA'
package net.minecraft.client.renderer;
import com.mojang.blaze3d.vertex.*;
import java.util.Map;
public interface MultiBufferSource {
    VertexConsumer m_6299_(RenderType layer);
    static BufferSource m_109900_(Map<?,?> map,BufferBuilder fallback){return new BufferSource();}
    class BufferSource implements MultiBufferSource {
        public static int flushes,vertices;
        public static boolean orb;
        public VertexConsumer m_6299_(RenderType layer){
            if(layer!=RenderType.quad)return null;
            return (VertexConsumer)java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{VertexConsumer.class},(proxy,method,args)->{
                switch(method.getName()){
                    case "m_5483_" -> {
                        if(orb){
                            double xx=(Double)args[0]-3,yy=(Double)args[1]-2,zz=(Double)args[2];
                            assert Math.abs(xx*xx+yy*yy+zz*zz-1)<.001;
                            break;
                        }
                        double r=Math.hypot((Double)args[0]-3,(Double)args[2]-2);
                        assert r>1.899&&r<2.001&&(Double)args[1]==1.25;
                    }
                    case "m_6122_" -> {if(orb)assert (int)args[0]==255&&(int)args[3]==255;else assert java.util.Arrays.equals(args,new Object[]{255,165,51,128});}
                    case "m_5752_" -> {vertices++;return null;}
                    default -> throw new AssertionError(method);
                }
                return proxy;
            });
        }
        public void m_109911_(){flushes++;}
    }
}
JAVA
cat >"$d/optional/FlameStrike.java" <<'JAVA'
package io.redspace.ironsspellbooks.entity.spells.flame_strike;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
public class FlameStrike extends Entity {
    public FlameStrike(Level world,boolean reverse){materials++;}
}
JAVA
for t in firebolt.FireboltProjectile fireball.SmallMagicFireball fireball.MagicFireball magma_ball.FireBomb; do
cat >"$d/optional/${t#*.}.java" <<JAVA
package io.redspace.ironsspellbooks.entity.spells.${t%.*};
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
public class ${t#*.} extends Entity {
    public ${t#*.}(Level world, LivingEntity shooter){materials++;}
    public void trailParticles(){assert dx==2;emits++;}
}
JAVA
done
cat >"$d/optional/ParticleHelper.java" <<'JAVA'
package io.redspace.ironsspellbooks.util;
public class ParticleHelper {public static final net.minecraft.core.particles.SimpleParticleType EMBERS=new net.minecraft.core.particles.SimpleParticleType();}
JAVA
cat >"$d/mock/NativeCheck.java" <<'JAVA'
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.core.particles.*;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import io.embercrypt.client.FireProjectileFX;
class NativeCheck extends ClientLevel {
    int count;
    public void m_7106_(ParticleOptions type,double x,double y,double z,double u,double v,double w){
        assert type!=null;
        count++;
    }
    public void m_104627_(int id,Entity e){throw new AssertionError("registered client entity");}
    private static void flight(int id,int kind){
        FireProjectileFX.sample(id,kind,2,2,0,4,2,0);
    }
    public static void main(String[] args)throws ReflectiveOperationException{
        var level=new NativeCheck();
        Minecraft.m_91087_().f_91073_=level;
        ParticleTypes.f_123744_=new SimpleParticleType();
        var event=new RenderLevelStageEvent(){
            public Stage getStage(){return Stage.AFTER_ENTITIES;}
        };
        FireProjectileFX.tick(true);
        for(int i=0;i<5;i++)flight(i,i);
        flight(42,1);
        FireProjectileFX.render(event);
        if(args.length==0){
            assert Minecraft.draws==0&&level.count==37;
            FireProjectileFX.embers(0,0,0,400,.12);
            assert level.count==192;
            BufferSource.orb=true;
            FireProjectileFX.tick(true);
            FireProjectileFX.orb(5,2,2,2,0,4,2,0);
            FireProjectileFX.render(event);
            assert BufferSource.vertices==7*12*4;
            FireProjectileFX.tick(true);
            FireProjectileFX.render(event);
            assert BufferSource.vertices==7*12*4;
            System.out.println("PASS no Iron: molten shell radius and age, particle budget");
            return;
        }
        assert Entity.materials==5&&Entity.emits==5&&Minecraft.draws==6;
        assert Minecraft.x==3&&Minecraft.age==0&&BufferSource.flushes==1;
        FireProjectileFX.render(event);
        assert Entity.emits==5&&Minecraft.draws==12;
        FireProjectileFX.tick(true);
        flight(42,1);
        FireProjectileFX.render(event);
        assert Minecraft.draws==13&&Minecraft.age==1&&Entity.materials==5;
        FireProjectileFX.tick(true);
        FireProjectileFX.render(event);
        assert Minecraft.draws==13;
        FireProjectileFX.tick(true);
        for(int i=0;i<500;i++)flight(i,1);
        FireProjectileFX.render(event);
        assert Minecraft.draws==13+128&&Entity.emits==6+32;
        FireProjectileFX.tick(false);
        flight(42,1);
        FireProjectileFX.render(event);
        assert Minecraft.draws==13+128;
        FireProjectileFX.tick(true);
        flight(42,1);
        FireProjectileFX.tick(true);
        FireProjectileFX.orb(5,1,2,2,0,4,2,0);
        FireProjectileFX.render(event);
        assert Minecraft.scale==1&&Minecraft.y==1.75;
        FireProjectileFX.tick(true);
        FireProjectileFX.orb(5,2,2,2,0,4,2,0);
        FireProjectileFX.render(event);
        assert Minecraft.scale==1.5&&Minecraft.y==1.625&&Minecraft.age==1;
        System.out.println("PASS native MagicFireball: continuous model identity, growth interpolation, centred render transform");
        FireProjectileFX.tick(true);
        flight(42,1);
        level.count=0;
        Minecraft.broken=true;
        FireProjectileFX.render(event);
        flight(42,1);
        assert level.count==3;
        FireProjectileFX.tick(true);
        int flushed=BufferSource.flushes;
        var band=FireProjectileFX.class.getDeclaredMethod("band",double.class,double.class,double.class,
            double.class,double.class,double.class,double.class,int.class,int.class);
        band.setAccessible(true);
        for(int i=0;i<45;i++)band.invoke(null,3.,1.25,2.,2.,.1,0.,2*Math.PI,0xffa533,128);
        FireProjectileFX.render(event);
        assert BufferSource.flushes==flushed+1&&BufferSource.vertices==40*56*4;
        FireProjectileFX.tick(false);
        FireProjectileFX.render(event);
        assert BufferSource.flushes==flushed+1;
        System.out.println("PASS ground outline vertex positions, colors, single flush, budget and reset");
        System.out.println("Optional FX: all 5 models (bolt, small, heavy, magma, slash), interpolation, reuse, expiry, budgets and renderer-failure fallback OK");
    }
}
JAVA
javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17)
if [ -z "${1:-}" ]; then
    "${javac[@]}" -cp source/build/api -d "$d/classes" work/nativefx/src/io/embercrypt/client/*.java
fi
cp="${1:-$d/classes}:source/build/api"
"${javac[@]}" -cp "$cp" -d "$d/mock" "$d"/mock/*.java "$d"/optional/*.java
mv "$d/mock/io" "$d/optional/"
java -XX:TieredStopAtLevel=1 -Xverify:all -ea -cp "$d/mock:$cp" NativeCheck
java -XX:TieredStopAtLevel=1 -Xverify:all -ea -cp "$d/mock:$d/optional:$cp" NativeCheck yes 2>"$d/failure.log" || { cat "$d/failure.log";exit 1; }
grep -q 'incompatible renderer' "$d/failure.log"
