#!/usr/bin/env bash
# Test the packaged reader against a throwaway Forge config folder.
set -euo pipefail
dir=$(dirname "$0")
tmp=$(mktemp -d "$dir/tides.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
jar=${1:-dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar}
cat > "$tmp/FMLPaths.java" <<'JAVA'
package net.minecraftforge.fml.loading;
public enum FMLPaths {
    CONFIGDIR;
    public java.nio.file.Path get(){ return java.nio.file.Path.of(System.getProperty("test.dir")); }
}
JAVA
cat > "$tmp/Check.java" <<'JAVA'
package io.embercrypt.client;
import java.nio.file.*;
public class Check{
    static String resource(String name)throws Exception{
        try(var in=Check.class.getResourceAsStream("/assets/embercrypt/shaders/passage/"+name)){
            return new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
        }
    }
    public static void main(String[] args)throws Exception{
        var path=Path.of(System.getProperty("test.dir"),"embercrypt-tides.properties");
        if(args[0].equals("create")){
            if(Tides.disabled("storm.flash","noFlash") || !Files.readString(path).contains("gate.openSeconds=0.65"))
                throw new AssertionError("template");
            Files.writeString(path,"gate.openSeconds=1.1\nportal.unfoldSeconds=NaN\nstorm.flash=false\n"+
                                   "portal.gold=123abc\ngate.water=invalid\n");
        }else{
            if(!Tides.disabled("storm.flash","noFlash") || Tides.seconds("gate.openSeconds",.65f,1.5f)!=1.1f ||
                Tides.seconds("portal.unfoldSeconds",1.45f,4)!=1.45f)throw new AssertionError("options");
            String water=resource("locks.frag"), gate=resource("tidewindow.frag");
            if(!Tides.paint(water).equals(water)||Tides.paint(gate).contains("/*portal.gold*/")||
                    !Files.readString(path).contains("gate.water=invalid"))throw new AssertionError("colour");
            System.out.println("PASS  settings, template, bounded timings, color substitution, invalid fallback, no overwrite");
        }
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$jar" -d "$tmp" "$tmp"/*.java
for run in create read; do
    java -Xverify:all "-Dtest.dir=$tmp" -cp "$tmp:$jar" io.embercrypt.client.Check "$run"
done
