#!/usr/bin/env bash
# Check the optional client texture path using a small in-memory PNG.
# The fixture types exist only on this test's classpath.
set -euo pipefail
dir=$(dirname "$0")
base=${1:-dist/EmberCrypt-3.1.0-render.1-Forge-1.20.1.jar}
tmp=$(mktemp -d "$dir/material.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/ResourceLocation.java" <<'JAVA'
package net.minecraft.resources;
public record ResourceLocation(String namespace,String path){}
JAVA
cat > "$tmp/ResourceProvider.java" <<'JAVA'
package net.minecraft.server.packs.resources;
import net.minecraft.resources.ResourceLocation;
public interface ResourceProvider {
    java.io.InputStream m_open(ResourceLocation id)throws java.io.IOException;
}
JAVA
cat > "$tmp/ResourceManager.java" <<'JAVA'
package net.minecraft.server.packs.resources;
public interface ResourceManager extends ResourceProvider {}
JAVA
cat > "$tmp/Minecraft.java" <<'JAVA'
package net.minecraft.client;
import net.minecraft.server.packs.resources.ResourceManager;
import java.io.*;
public class Minecraft {
    public static int opens;
    public static Minecraft m_client(){return new Minecraft();}
    private static final ResourceManager source=id->{
        opens++;
        if(!id.path().equals("textures/block/prismarine.png"))throw new IOException("not present");
        var img=new java.awt.image.BufferedImage(16,16,2);
        for(int i=1;i<256;i++)img.setRGB(i%16,i/16,i%2==0?0xff282828:0xffb0b0b0);
        var bytes=new ByteArrayOutputStream();
        try(var out=new javax.imageio.stream.MemoryCacheImageOutputStream(bytes)){
            javax.imageio.ImageIO.write(img,"png",out);
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    };
    public ResourceManager m_resources(){return source;}
}
JAVA
cat > "$tmp/Check.java" <<'JAVA'
package io.embercrypt.client;
import net.minecraft.client.Minecraft;
public class Check {
    public static void main(String[] args) {
        var pack=SurfaceTexture.active();
        byte[] a=pack.get("prismarine_wall");
        if(a.length!=256||a[0]!=-128||a[1]<=0||a[2]>=0)throw new AssertionError("Invalid detail");
        if(pack.get("prismarine")!=a||Minecraft.opens!=1)throw new AssertionError("cache");
        if(pack.get("missing").length!=0)throw new AssertionError("fallback");
        System.setProperty("embercrypt.paletteOnly","true");
        if(SurfaceTexture.active()!=null)throw new AssertionError("palette only");
        System.out.println("PASS  synthetic client PNG, cache, alpha, missing resource, opt-out");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$base" -d "$tmp" "$tmp"/*.java
java -Djava.awt.headless=true -cp "$tmp:$base" io.embercrypt.client.Check
