#!/usr/bin/env bash
# Exercise the packaged key handler + GL upload with capture-only test doubles.
set -euo pipefail
dir=$(dirname "$0")
base=${1:-dist/EmberCrypt-3.1.0-render.3-Forge-1.20.1.jar}
tmp=$(mktemp -d "$dir/styles.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/Minecraft.java" <<'JAVA'
package net.minecraft.client;
public class Minecraft {
    public static Minecraft m_91087_(){return new Minecraft();}
    public final net.minecraft.client.player.LocalPlayer f_91074_=new net.minecraft.client.player.LocalPlayer();
}
JAVA
cat > "$tmp/Component.java" <<'JAVA'
package net.minecraft.network.chat;
public interface Component {
    static MutableComponent m_237113_(String s){return new MutableComponent(s);}
}
JAVA
cat > "$tmp/MutableComponent.java" <<'JAVA'
package net.minecraft.network.chat;
public record MutableComponent(String text) implements Component {}
JAVA
cat > "$tmp/LocalPlayer.java" <<'JAVA'
package net.minecraft.client.player;
import net.minecraft.network.chat.*;
public class LocalPlayer {
    public static String tip;
    public void m_5661_(Component c,boolean bar){
        if(!bar)throw new AssertionError();
        tip=((MutableComponent)c).text();
    }
}
JAVA
cat > "$tmp/GL33C.java" <<'JAVA'
package org.lwjgl.opengl;
public class GL33C {
    public static float[] weights;
    public static void glUniform4f(int location,float a,float b,float c,float d){
        if(location!=25)throw new AssertionError("location");
        weights=new float[]{a,b,c,d};
    }
}
JAVA
cat > "$tmp/Check.java" <<'JAVA'
package io.embercrypt.client;
import java.util.Arrays;
import static org.lwjgl.opengl.GL33C.*;
import static net.minecraft.client.player.LocalPlayer.*;
public class Check {
    static void verify(int override){
        for(int tier:new int[]{3,0,1,4,2,3}){
            Look.apply(25,tier);
            Dusk p=Dusk.resolve(tier,override);
            if(!Arrays.equals(weights,new float[]{p.a,p.b,p.c,p.d}) || Look.fog(tier)!=p.fog)
                throw new AssertionError("mismatch on tier "+tier);
        }
    }
    public static void main(String[] args){
        verify(0);
        String[] labels={"自动","A","B","C","D"};
        for(int index:new int[]{1,2,3,4,0,1}){
            tip=null;
            if(Look.key(296,2)!=296 || !tip.contains(labels[index]))throw new AssertionError("key or tip");
            verify(index);
        }
        tip=null;
        Look.key(296,6);
        Look.key(297,2);
        verify(1);
        if(tip!=null)throw new AssertionError("unrelated keys");
        Look.key(296,3);
        verify(0);
        if(!tip.contains("自动"))throw new AssertionError("reset");
        System.out.println("PASS  Ctrl+F7, cycle/reset, unrelated keys, action bar, fog and GL uploads");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$base" -d "$tmp" "$tmp"/*.java
java -Xverify:all -cp "$tmp:$base" io.embercrypt.client.Check
