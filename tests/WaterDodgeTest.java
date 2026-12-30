package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Battle.Cast;
import io.embercrypt.Navigation.*;
import java.util.*;
import static io.embercrypt.Battle.Move.*;
import static io.embercrypt.Navigation.Surface.*;
import static java.lang.Math.*;

public final class WaterDodgeTest {
    private static final int ORIGIN=-4096,SEED=0x82ed1794;
    private static final Grid OPEN=t->FLOOR;
    private static final Grid NO_READ=t->{throw new AssertionError("unnecessary terrain read");};
    private static void check(boolean valid,String msg){if(!valid)throw new AssertionError(msg);}
    private static VaultNet.Frame frame(int site,int hunt,int phase,int offer){
        int room=Atlas.generate(SEED,5).node(site).room();
        var b=new VaultNet.Frame(room,phase,0,0,0,offer,0,0,0,0,0,0,ORIGIN,0,0);
        return new VaultNet.Frame(room,phase,0,0,0,offer,0,0,0,0,0,0,ORIGIN,0,0,0,0,0,
                b.stats(),b.skills(),0,0,hunt).route(SEED,site,1<<site);
    }
    private static Point center(VaultNet.Frame f){
        var n=f.atlas().node(f.node());
        return new Point(n.x()+.5,f.origin()+n.z()+.5);
    }
    private static Point shift(Point at,double x,double z){return new Point(at.x()+x,at.z()+z);}
    private static Cast cast(Battle.Move move,Point origin,int ticks){
        return new Cast(7,move,origin.x(),origin.z(),1,0,ticks,ticks);
    }
    private static Battle warn(VaultNet.Frame f,Cast... danger){
        return new Battle(f.room(),f.origin(),f.node(),-1,0,0,1,0,List.of(danger));
    }
    private static List<Point> walk(VaultNet.Frame f,Battle b,Point at,Grid grid){
        Set<Tile> read=new HashSet<>();
        List<Point> path=WaterDodge.escape(f,b,at,t->{
            check(read.add(t),"duplicate block scan");
            return grid.at(t);
        });
        check(read.size()<=169,"bounded local search");
        Point prev=at,center=center(f);
        double length=0;
        for(Point p:path){
            check(Navigation.permitted(prev.tile(),p.tile(),grid),"corner clip or broken deck");
            check(abs(p.x()-center.x())<=9&&abs(p.z()-center.z())<=9,"left court");
            length+=prev.distance(p);prev=p;
        }
        check(length<=6,"long retreat");
        for(var c:b.casts()){
            if(c.contains(at.x(),at.z()))check(length<=(c.left()-2)*.26,"late arrival");
            if(!path.isEmpty())check(!c.contains(prev.x(),prev.z()),"stopped on a warning");
        }
        if(!path.isEmpty())check(WaterDodge.escape(f,b,prev,NO_READ).isEmpty(),"keep running after reaching safety");
        return path;
    }
    public static void main(String[] args){
        var f=frame(Moon.EAST,8,1,0);
        Point at=center(f);
        var disc=warn(f,cast(WARD,at,23));
        for(var stale:List.of(frame(Moon.WEST,8,1,0),frame(Moon.EAST,-1,1,0),
                frame(Moon.EAST,8,1,3),frame(Moon.EAST,8,2,0),f.route(7,f.node(),1))){
            check(WaterDodge.escape(stale,disc,at,NO_READ).isEmpty(),"manual, paused, old floor or wrong gate");
        }
        check(WaterDodge.escape(f,null,at,NO_READ).isEmpty(),"missing update");
        check(WaterDodge.escape(f,warn(f,cast(WARD,at,1)),at,NO_READ).isEmpty(),"already landing");
        check(WaterDodge.escape(f,warn(f,cast(FROST,at,30)),at,NO_READ).isEmpty(),"already inside ring");
        check(walk(f,disc,at,OPEN).size()==4,"shortest clear point");
        check(!walk(f,warn(f,cast(WAVE,shift(at,-2,0),25)),at,OPEN).isEmpty(),"cone");
        check(!walk(f,warn(f,cast(STAR,at,26)),at,OPEN).isEmpty(),"cross");
        var ring=walk(f,warn(f,cast(TIDE,at,30)),shift(at,5,0),OPEN);
        check(!ring.isEmpty()&&ring.get(ring.size()-1).distance(at)<2.5,"move inward through ring");
        var lanes=warn(f,cast(MOON,shift(at,-7,0),21),new Cast(2,MOON,at.x(),at.z()-7,0,1,21,21));
        check(!walk(f,lanes,at,OPEN).isEmpty(),"overlapping lanes");
        // A dogleg around a wall with water on both sides. No diagonal through the corner.
        Tile start=at.tile();
        Grid alley=t->{
            int x=t.x()-start.x(),z=t.z()-start.z();
            if(x==0&&z==0)return FLOOR;
            if(x==1&&z>=0&&z<=3)return z==1?HALF:FLOOR;
            return x==0?BLOCKED:VOID;
        };
        var shot=warn(f,cast(SURGE,shift(at,-7,0),30));
        check(walk(f,shot,at,alley).size()==4,"walk through narrow entrance");
        var earlier=new Cast(3,BOLT,at.x(),at.z()+1,1,0,8,26);
        check(walk(f,warn(f,shot.casts().get(0),earlier),at,alley).isEmpty(),"avoid a second earlier strike");
        check(walk(f,warn(f,cast(WARD,at,9)),at,OPEN).isEmpty(),"insufficient time");
        check(walk(f,disc,at,t->t.equals(start)?FLOOR:VOID).isEmpty(),"stranded");
        check(walk(f,disc,at,t->t.equals(start)?FLOOR:HIGH).isEmpty(),"high ledge");
        check(walk(f,disc,at,t->hypot(t.x()-start.x(),t.z()-start.z())<3.5?FLOOR:VOID).isEmpty(),"enclosed");
        var edge=shift(at,8.3,.1);
        var inward=walk(f,warn(f,cast(RUNE,edge,26)),edge,OPEN);
        check(!inward.isEmpty()&&inward.get(inward.size()-1).x()<edge.x(),"avoid running off the deck");
        System.out.println("Pass: automatic water dodge, five footprints, impact timing, overlapping casts, walls, water, court bounds, reach and scan limits.");
    }
}
