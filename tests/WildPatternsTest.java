package io.embercrypt;

import io.embercrypt.Battle.*;
import java.util.*;
import static java.lang.Math.*;
import static io.embercrypt.Battle.Move.*;

/** Geometry checks in an open court. Terrain-specific collision has its own suite. */
public final class WildPatternsTest {
    private static void require(boolean ok,String why){
        if(!ok)throw new AssertionError(why);
    }
    private static boolean safe(List<Cast> zones,double x,double z){
        for(Cast c:zones)if(c.contains(x,z))return false;
        return true;
    }
    private static boolean escape(List<Cast> zones,double tx,double tz){
        // Reserve 5 ticks for reaction. Search for a safe landing with a margin.
        double maxStep=(zones.get(0).total()-5)*.21;
        for(double r=.5;r<=maxStep;r+=.25){
            for(int i=0;i<48;i++){
                double x=tx+cos(i*PI/24)*r,z=tz+sin(i*PI/24)*r;
                if(safe(zones,x,z)&&safe(zones,x+.14,z)&&safe(zones,x-.14,z)
                        &&safe(zones,x,z+.14)&&safe(zones,x,z-.14))return true;
            }
        }
        return false;
    }
    private static List<Cast> lock(Move m){
        return Patterns.lock(71,m,0,0,4,0,1,0);
    }
    private static void counters(){
        require(safe(lock(WEB),1.6,0),"through the web seam");
        require(safe(lock(FANGS),0,2.8)&&!safe(lock(FANGS),-3,0),"both ends bite");
        require(safe(lock(CLAW),4,1.4),"between claws");
        require(safe(lock(AVALANCHE),4,-2.6),"side of rockfall");
        require(safe(lock(CINDERS),1,0)&&!safe(lock(CINDERS),4,0),"inner hearth");
        require(safe(lock(BELLOWS),-2,0),"behind bellows");
        require(safe(lock(PRISM),4,2)&&!safe(lock(PRISM),4,0),"past reflected rays");
        require(safe(lock(MIRRORS),2,2),"between mirrors");
        require(safe(lock(AXE),-2,0)&&!safe(lock(AXE),0,2),"behind axe");
        require(safe(lock(FAULT),2,2.5),"outside both impacts");
        require(safe(lock(RIPPLE),4,3.25),"enter whirlpool eye");
        require(safe(lock(BRINE),5.6,0)&&!safe(lock(BRINE),4,2),"between currents");
        require(safe(lock(TUSKS),4,-1.4)&&!safe(lock(TUSKS),4,0),"outer flank");
        require(safe(lock(ROAR),1,1.75),"between roars");
        require(safe(lock(LOOM),4,2.4),"between six rays");
        require(safe(lock(VOID_EYE),7,1.25),"between eight rays");
    }
    public static void main(String[] args){
        var counts=new int[]{3,2,3,3,2,1,2,2,1,2,2,3,2,3,3,2};
        int n=0;
        for(Move move:EnumSet.range(WEB,VOID_EYE)){
            int expected=counts[move.ordinal()-WEB.ordinal()];
            for(int phase=1;phase<=3;phase++)for(int i=0;i<32;i++){
                double a=2*PI*i/32,x=16.5,z=-29000480.5;
                boolean ranged=move==WEB||move==AVALANCHE||move==CINDERS||move==PRISM
                    ||move==MIRRORS||move==FAULT||move==RIPPLE||move==BRINE||move==LOOM||move==VOID_EYE;
                for(double d:new double[]{1.8,2.6,4.25,ranged?13:move.reach-.25}){
                    double tx=x+cos(a)*d,tz=z+sin(a)*d;
                    var zones=Patterns.lock(71,move,x,z,tx,tz,phase,i);
                    require(zones.size()==expected,"cast count "+move);
                    for(Cast c:zones){
                        require(c.move()==move&&c.entity()==71,"same actor");
                        require(c.left()==c.total()&&c.total()>=20,"insufficient warning");
                        require(abs(hypot(c.dx(),c.dz())-1)<1e-9,"unit direction");
                        require(c.countdown(1).contains(tx,tz)==c.contains(tx,tz),"locked geometry");
                    }
                    require(!safe(zones,tx,tz),"initial target missed "+move);
                    require(escape(zones,tx,tz),"no walking escape "+move+" at "+d+" phase "+phase);
                    n++;
                }
            }
        }
        counters();
        System.out.println("Pass (open court): 16 new boss moves, "+n+" snapshots at multiple headings, ranges and phases with counterplay, shared timers and reachable escape samples.");
    }
}
