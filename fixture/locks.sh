#!/usr/bin/env bash
# Compare every cell of real multi-tier shutters before and after this patch.
set -euo pipefail
dir=$(dirname "$0")
old=${1:-dist/EmberCrypt-3.1.0-render.3-Forge-1.20.1.jar}
new=${2:-dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar}
tmp=$(mktemp -d "$dir/locks.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/CheckLocks.java" <<'JAVA'
package io.embercrypt.client;
import io.embercrypt.*;
import java.util.*;
import java.net.*;
import java.nio.file.*;
import java.lang.reflect.*;
public class CheckLocks {
    record Pos(int x,int y,int z) {}
    static long checks,changes,faces;
    static final Set<String> replaced=Set.of("polished_blackstone_bricks","shroomlight",
            "gold_block","red_terracotta","orange_stained_glass");
    static final String GLASS="light_blue_stained_glass";
    static void need(boolean v,String msg){if(!v)throw new AssertionError(msg);}
    public static void main(String[] args) throws Exception {
        try(var loader=new URLClassLoader(new URL[]{Path.of(args[0]).toUri().toURL()},ClassLoader.getPlatformClassLoader())){
            Class<?> atlas=loader.loadClass("io.embercrypt.Atlas");
            Class<?> city=loader.loadClass("io.embercrypt.MoonCity");
            Class<?> gate=loader.loadClass("io.embercrypt.TideGate");
            Class<?> cell=loader.loadClass("io.embercrypt.Arena$Cell");
            var x=cell.getMethod("x"); var y=cell.getMethod("y"); var z=cell.getMethod("z");
            var block=cell.getMethod("block");
            for(int roll=0;roll<32;roll++)for(int tier=0;tier<5;tier++){
                int seed=Moon.EXPEDITION | (roll*8743);
                Atlas map=Atlas.generate(seed,tier);
                var before=atlas.getMethod("generate",int.class,int.class).invoke(null,seed,tier);
                HashSet<Pos> glass=new HashSet<>();
                for(boolean closed:new boolean[]{true,false}){
                    List<Object> old=new ArrayList<>();
                    List<Arena.Cell> actual=new ArrayList<>();
                    for(var n:map.nodes()){
                        old.addAll((List<?>)city.getMethod("seal",atlas,int.class,boolean.class).invoke(null,before,n.index(),closed));
                        actual.addAll(MoonCity.seal(map,n.index(),closed));
                    }
                    old.addAll((List<?>)city.getMethod("entrySeal",atlas,boolean.class).invoke(null,before,closed));
                    actual.addAll(MoonCity.entrySeal(map,closed));
                    if(tier==3){
                        old.addAll((List<?>)city.getMethod("shutters",atlas,boolean.class).invoke(null,before,closed));
                        actual.addAll(MoonCity.shutters(map,closed));
                        for(int n:new int[]{Moon.WEST,Moon.EAST}){
                            old.addAll((List<?>)gate.getMethod("channel",atlas,int.class,boolean.class).invoke(null,before,n,closed));
                            actual.addAll(TideGate.channel(map,n,closed));
                        }
                    }
                    need(old.size()==actual.size(),"number of cell updates");
                    for(int i=0;i<old.size();i++){
                        var a=old.get(i);var b=actual.get(i);
                        need((int)x.invoke(a)==b.x() && (int)y.invoke(a)==b.y() && (int)z.invoke(a)==b.z(),"position");
                        String was=(String)block.invoke(a);
                        if(!was.equals(b.block())){
                            need(closed && replaced.contains(was) && GLASS.equals(b.block()) && b.y()>96,"unexpected cell replacement");
                            glass.add(new Pos(b.x(),b.y(),b.z()));
                            changes++;
                        }
                        checks++;
                    }
                }
                var doors=Locks.layout(map);
                need(doors.length>0 && doors.length<=32,"missing shutter");
                for(var d:doors){
                    faces++;
                    for(int i=-d.width/2;i<=d.width/2;i++)for(int j=1;j<=d.height;j++)
                        need(glass.remove(new Pos(d.x+i*d.dx,96+j,d.z+i*d.dz)),"extra or overlapping animation");
                    d.update(true,2557);
                    d.update(false,2559);
                    need(d.openness(2559)==0 && d.openness(2563)>0 && d.openness(2572)==1,"opening crosses clock wrap");
                    d.update(true,2573);
                    float f=d.openness(2576);
                    d.update(false,2576);
                    need(f>0 && f<1 && d.openness(2576)==f,"reversing a moving shutter");
                    d.update(false,100);
                    need(d.openness(100)==1,"time reset");
                }
                need(glass.isEmpty(),"missing face on tier "+tier);
            }
        }
        System.out.printf("PASS  32 seeds / 5 floors / %d cell updates / %d material replacements / %d faces, no occupancy changes%n",
                checks,changes,faces);
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$new" -d "$tmp" "$tmp/CheckLocks.java"
java -Xverify:all -cp "$tmp:$new" io.embercrypt.client.CheckLocks "$old"
