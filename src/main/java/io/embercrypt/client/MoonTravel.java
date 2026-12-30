package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Point;
import java.util.*;
import static io.embercrypt.Moon.*;

/** Local itinerary only. Reaching a room, opening a gate and taking a reward
 * are all server decisions. A party member may be on a different safe island. */
final class MoonTravel {
    static final int LIFT=7;
    private MoonTravel(){}

    // The first sluice is shared by the party even when its members stand on
    // opposite shores. Recompute from receipts so manual detours need no reset.
    static int tour(VaultNet.Frame f){
        if(f.node()==BOSS)return f.room()+1<Arena.COUNT?LIFT:-1;
        int seen=f.visited(),count=gates(seen);
        if(count==0)return ((f.seed()^(f.room()/3))&1)==0?WEST:EAST;
        if(!cleared(seen,MARKET))return MARKET;
        if(count==1)return cleared(seen,WEST)?EAST:WEST;
        return BOSS;
    }
    static int source(VaultNet.Frame f,Point at){
        int nearest=f.node();
        if(at==null||nearest==BOSS)return nearest;
        double best=Double.MAX_VALUE;
        for(var n:f.atlas().nodes()){
            // A teammate can still be choosing a card, so either promenade
            // may be physically underfoot before its receipt reaches the HUD.
            boolean promenade=series(f.seed())&&(n.index()==WALK_W||n.index()==WALK_E);
            if(!promenade&&n.index()!=f.node()&&!cleared(f.visited(),n.index()))continue;
            double d=Math.hypot(at.x()-n.x()-.5,at.z()-f.origin()-n.z()-.5);
            if(d<best){best=d;nearest=n.index();}
        }
        return nearest;
    }
    static int viaGate(int from){
        return from==WALK_W?WEST:from==WALK_E?EAST:-1;
    }
    static List<Integer> options(VaultNet.Frame f,int from){
        if(f.node()==BOSS)return List.of(LIFT);
        int seen=f.visited(),count=gates(seen);
        if(count==0){
            int next=viaGate(from);
            return next<0?List.of(WEST,EAST):List.of(next);
        }
        // Only the second sluice and market are optional. Never walk back to a
        // cleared gate just because it is first in a junction's adjacency list.
        if(count==2)return cleared(seen,MARKET)?List.of(BOSS):List.of(BOSS,MARKET);
        int other=first(seen)==WEST?EAST:WEST;
        return cleared(seen,MARKET)?List.of(BOSS,other):List.of(BOSS,other,MARKET);
    }
    static List<Integer> path(VaultNet.Frame f,int from,int target){
        var a=f.atlas();
        // Only an explicit market click from a chosen promenade can queue a
        // first fight. Never decide the player's first passive, second gate or boss.
        if(target==MARKET&&f.hunt()>=0&&gates(f.visited())==0&&viaGate(from)>=0)
            return List.of(from,viaGate(from),MARKET);
        return route(a,from,target,f.visited());
    }
    record Leg(Point[] points,int via){}
    static Leg steps(VaultNet.Frame f,Point start,int choice){
        int from=source(f,start);
        var route=path(f,from,choice);
        if(route.size()<2)throw new IllegalArgumentException("Unreachable waterway");
        var points=new ArrayList<Point>();
        int next=from;
        for(int i=1;i<route.size();i++){
            next=route.get(i);
            var line=way(f.atlas(),route.get(i-1),next);
            for(int j=1;j<line.size();j++){
                Point p=line.get(j);
                points.add(new Point(p.x(),p.z()+f.origin()));
            }
            // Wait in the actual encounter zone for the party, the combat
            // result or the shop. Plan the rest on the authoritative new map.
            if(!cleared(f.visited(),next)&&(gate(next)||next==MARKET))break;
        }
        if(series(f.seed())){
            // On a manual detour one can be a full corridor behind the nearest
            // junction. Rejoin it before asking local A* to cross the next leg.
            var n=f.atlas().node(from);
            var center=new Point(n.x()+.5,f.origin()+n.z()+.5);
            if(start.distance(center)>10&&start.distance(points.get(0))>22)points.add(0,center);
        }
        return new Leg(points.toArray(Point[]::new),next);
    }

    /** The only state retained across a fight or a modal reward. */
    record Resume(int origin,int seed,int via,int target){
        boolean valid(VaultNet.Frame f){
            return f!=null&&f.origin()==origin&&f.seed()==seed&&city(f.atlas())
                &&(via==MARKET||f.hunt()>=0)&&f.node()!=BOSS;
        }
        boolean ready(VaultNet.Frame f){
            return f.offer()==0&&f.phase()==Journey.Phase.OPEN.ordinal()&&cleared(f.visited(),via);
        }
    }
}
