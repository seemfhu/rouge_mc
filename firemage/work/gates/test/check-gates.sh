#!/usr/bin/env bash
# Run from firemage/ against the packaged mod, with only the external API stubs.
set -euo pipefail
cp="${1:?supply the packaged EmberCrypt JAR}:source/build/api"
d=$(mktemp -d build/gate-check.XXXXXXXX)
trap 'rm -rf "$d"' EXIT
cat > "$d/CityTest.java" <<'JAVA'
package io.embercrypt;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static io.embercrypt.Journey.Phase.*;

public class CityTest {
    public static void ok(boolean value,String message){if(!value)throw new AssertionError(message);}
    static class Port implements Journey.Port {
        int floors,spawns;
        public void floor(int room){floors++;}
        public void spawn(int room){spawns++;}
        public boolean alive(int room){return false;}
        public void seal(int room,boolean closed){}
        public void save(int room,Journey.Phase p){}
        public void message(String msg){}
        public void chime(int room){}
    }
    static boolean move(Journey j,Port p,int target){
        var node=j.atlas().node(target);
        return j.arrive(p,node.x(),node.z());
    }
    public static void main(String[] argv)throws Exception{
        var confined=MoonParty.class.getDeclaredMethod("confined",Journey.class);
        confined.setAccessible(true);
        for(int i=0;i<16;i++){
            int seed=Moon.EXPEDITION+i*821;
            for(int side:new int[]{2,4}){
                var p=new Port();
                int both=Moon.mark(Moon.mark(0,0),side);
                int done=Moon.mark(both,6);
                var j=Journey.mapped(2048,seed,3,6,both,COMBAT);
                ok((Boolean)confined.invoke(null,j)&&!move(j,p,side),"combat stays locked");
                ok(!Harbor.approve(j,true)&&!Harbor.open(j.atlas(),j.visited()),"premature lift");
                j=Journey.mapped(2048,seed,3,6,done,OPEN);
                ok(!(Boolean)confined.invoke(null,j)&&Harbor.open(j.atlas(),done),"unlock at clear");
                ok(Moon.route(j.atlas(),6,side,done).equals(List.of(6,side)),"open bridge");
                ok(!Moon.route(j.atlas(),6,6-side,done).equals(List.of(6,6-side)),"closed bridge never used");
                ok(!Harbor.approve(j,true),"standing on ferry during clear");
                j.tick(p,true,Harbor.approve(j,false));
                ok(j.node()==6&&p.floors==0,"no auto lift");
                ok(move(j,p,side)&&j.phase()==OPEN&&j.node()==side,"backtrack");
                FireGateRules.landGroup(null,j,11);
                ok(move(j,p,3)&&j.phase()==OPEN&&j.node()==3,"market");
                ok(move(j,p,side)&&move(j,p,6)&&j.phase()==OPEN,"no repeat battle");
                ok(!Harbor.approve(j,true),"re-entering arena resets activation");
                ok(!Harbor.approve(j,false)&&Harbor.approve(j,true),"deliberate lift crossing");
                j.tick(p,true,true);
                ok(j.atlas().tier()==4&&j.atEntry()==false&&j.node()==0&&p.floors==1&&p.spawns==0,"fifth floor once");
                j=Journey.mapped(2048,seed,3,6,done,OPEN);
                ok(move(j,p,side)&&move(j,p,3)&&move(j,p,6-side)&&j.phase()==READY,"unvisited sluice stays available");
            }
            for(int tier=0;tier<5;tier++){
                var a=Atlas.generate(seed,tier);
                ok(Moon.explore(a)==(tier<3),"map type preserved");
                ok(Harbor.open(a,Moon.mark(0,6))==(tier<4),"return only on non-final floors");
            }
        }
        var data=new CompoundTag();var b=new FireBuild();b.bind(data);
        ok(b.clear(3,6,true)&&!b.clear(3,6,true),"no repeat elite reward");
        b=new FireBuild();b.bind(data);ok(!b.clear(3,6,true),"no repeat on reconnect");
        System.out.println("PASS fourth floor server: 32 re-entry paths, combat lock, bridge side, backtrack, market, optional sluice, ferry re-arm, reward guard");
    }
}
JAVA
cat > "$d/CrossTest.java" <<'JAVA'
package io.embercrypt.client;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.CityTest.ok;
import java.util.*;

public class CrossTest{
    static Frame frame(int seed,int tier,int node,int seen,Journey.Phase state){
        var a=Atlas.generate(seed,tier);
        return new Frame(a.node(node).room(),state.ordinal(),0,0,0,0,0,0,0,0,0,0,2048,0,0,0,0,0,null,null,0,0,0,0,0)
            .route(seed,node,seen);
    }
    static void route(Frame f,int to){
        var here=f.atlas().node(f.node());
        var point=new Navigation.Point(here.x()+.5,f.origin()+here.z()+.5);
        var options=MoonTravel.options(f,f.node());
        int index=options.indexOf(to);
        ok(index>=0,"route absent "+f.node()+"->"+to+" "+options);
        ok(VoyageBar.show(null,320,180,f,264,55+21*index)==to,"route hit");
        if(to!=7){
            var leg=MoonTravel.steps(f,point,to);
            ok(leg.via()==to&&leg.points().length>0,"route ends at target "+f.node()+"->"+to+" via "+leg.via());
        }
        ok(new Crossing(f,point,to).choice==to,"manual route");
    }
    public static void main(String[] argv){
        for(int k=0;k<16;k++){
            int seed=Moon.EXPEDITION+k*821;
            int start=Moon.mark(0,0);
            var f=frame(seed,3,0,start,OPEN);
            ok(Moon.gate(Crossing.automatic(f)),"auto to first gate");
            ok(!MoonTravel.options(f,0).contains(6),"elite stays locked");
            ok(Crossing.automatic(frame(seed,3,0,0,READY))<0,"entry pier");
            for(int gate:new int[]{2,4}){
                int seen=Moon.mark(start,gate);
                f=frame(seed,3,gate,seen,OPEN);
                ok(Crossing.automatic(f)<0,"pause on first sluice");
                route(f,3);route(f,6);route(f,6-gate);
                ok(FireGateMenu.title(6,seen).equals("挑战精英"),"challenge label");
                var c=frame(seed,3,6,seen,COMBAT);
                ok(MoonTravel.options(c,6).isEmpty()&&VoyageBar.show(null,320,180,c,264,55)<0,"locked during fight");
                for(int count=1;count<=2;count++){
                    if(count==2)seen=Moon.mark(seen,6-gate);
                    var market=frame(seed,3,3,Moon.mark(seen,3),OPEN);
                    ok(Crossing.automatic(market)<0,"manual elite both gate counts");
                    route(market,6);
                    int cleared=Moon.mark(seen,6);
                    f=frame(seed,3,6,cleared,OPEN);
                    ok(Crossing.automatic(f)<0,"do not auto board");
                    route(f,7);route(f,gate);route(f,3);route(f,6-gate);
                    f=frame(seed,3,gate,cleared,OPEN);
                    ok(!MoonTravel.options(f,gate).contains(7),"no lift shortcut");
                    ok(FireGateMenu.title(6,cleared).equals("返回传送门"),"return label");
                    route(f,6);
                }
            }
            ok(Crossing.automatic(frame(seed,4,0,start,OPEN))==6,"fifth-floor unchanged");
            ok(Crossing.automatic(frame(seed,2,6,Moon.mark(start,6),OPEN))<0,"third-floor unchanged");
        }
        System.out.println("PASS fourth floor client: 16 seeds, manual challenge at either sluice, optional routes, real button hits and waypoints, no automatic exit");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$cp" -d "$d" "$d/"*.java
for cls in CityTest client.CrossTest; do
    java -XX:TieredStopAtLevel=1 -Xverify:all -cp "$d:$cp" "io.embercrypt.$cls"
done
