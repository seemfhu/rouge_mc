package io.embercrypt;

import io.embercrypt.Navigation.*;
import io.embercrypt.Atlas.Node;
import java.util.*;
import static java.lang.Math.*;

/** Verify links in isolation so routes cannot take an unintended shortcut through a room. */
public final class CausewayTest {
    private static int edges,bonuses,gaps;
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static Point pier(Node n){return new Point(n.x()+.5,n.z()-9.5);}
    private static Point dock(Node n){return new Point(n.x()+.5,n.z()+10.5);}
    private static List<Point> route(Point start,Point goal,Grid map){
        var path=Navigation.route(start,goal,map);
        if(path.isEmpty())throw new AssertionError("no path "+start+" -> "+goal);
        Point p=start;
        for(Point q:path){
            check(Navigation.permitted(p.tile(),q.tile(),map),"blocked step");
            p=q;
        }
        check(p.distance(goal)<(map.at(goal.tile()).walkable()?.01:1.01),"unreachable endpoint");
        return path;
    }
    private static void verify(Atlas plan){
        var blocks=new HashMap<Tile,Surface>();
        var columns=Causeways.build(plan);
        var expected=new HashMap<Tile,Causeways.Bonus>();
        for(var b:Causeways.bonuses(plan))expected.put(new Tile(b.x(),b.z()),b);
        for(var c:columns){
            Tile t=new Tile(c.x(),c.z());
            check(abs(c.x())<=54,"oversized bridge");
            check(blocks.put(t,c.walkable()?Surface.level(c.halfSteps()):Surface.BLOCKED)==null,"overlapping columns");
            var b=expected.remove(t);
            if(b!=null){
                String id=b.spring()?"prismarine_bricks":"chest";
                check(!c.walkable()&&c.blocks().stream().anyMatch(v->v.y()==Arena.Y+1&&v.block().equals(id)),"bonus elevation");
            }
        }
        check(expected.isEmpty(),"missing landmark");
        Grid map=t->blocks.getOrDefault(t,Surface.VOID);
        for(var b:Causeways.bonuses(plan)){
            route(pier(plan.node(b.source())),new Point(b.x()+.5,b.z()+.5),map);
            bonuses++;
        }
        // Find physical components, then compare against the undirected incidence graph
        // of each pair of rows. Joins share planks; unrelated lanes must never touch.
        var physical=new HashMap<Tile,Integer>();
        var logical=new HashMap<Tile,Integer>();
        int groups=0;
        for(Node n:plan.nodes()){
            if(n.exits().isEmpty())continue;
            var start=pier(n);
            for(int i=-1;i<=1;i++){
                check(map.at(start.tile().step(i,0))==Surface.FLOOR,"uneven threshold");
                for(int j=-1;j<=1;j++)
                    check(map.at(start.tile().step(i,j-5))==Surface.VOID,"filled void");
            }
            int group=groups++;
            gaps++;
            logical.put(start.tile(),group);
            for(int id:n.exits()){
                var to=plan.node(id);
                var end=dock(to);
                for(int i=-1;i<=1;i++)check(map.at(end.tile().step(i,0))==Surface.FLOOR,"uneven landing");
                var via=Causeways.via(plan,n,to);
                check(map.at(via.tile()).walkable(),"invalid waypoint");
                var detour=route(start,via,map);
                check(detour.stream().anyMatch(q->abs(q.x()-start.x())>=3&&abs(q.z()-start.z()+5)<1.5),"no detour");
                route(via,end,map);
                edges++;
                Integer joined=logical.put(end.tile(),group);
                if(joined!=null)logical.replaceAll((k,v)->v.equals(joined)?group:v);
            }
        }
        var queue=new ArrayDeque<Tile>();
        for(var e:logical.entrySet()){
            queue.add(e.getKey());
            while(!queue.isEmpty()){
                Tile t=queue.removeFirst();
                Integer seen=physical.put(t,e.getValue());
                if(seen!=null){check(seen.equals(e.getValue()),"unrelated roads touched");continue;}
                for(int d:new int[]{-1,1})for(Tile next:new Tile[]{t.step(d,0),t.step(0,d)})
                    if(map.at(t).joins(map.at(next)))queue.add(next);
            }
        }
        check(physical.size()==blocks.values().stream().filter(Surface::walkable).count(),"stranded floor");
        // Reconstruct the entire floor with every valid gate open. No legal
        // step has a missing neighbour, even around the two ends of each gap.
        for(Node n:plan.nodes()){
            for(var c:Arena.chamber(n)){
                Tile t=new Tile(c.x(),c.z());
                check(blocks.put(t,c.walkable()?Surface.FLOOR:Surface.BLOCKED)==null,"room/bridge overlap");
                check(!c.walkable()||c.halfSteps()==0,"raised encounter tile");
            }
            for(int i=-1;i<=1;i++){
                if(n.row()>0)blocks.put(new Tile(n.x()+i,n.z()+9),Surface.FLOOR);
                if(!n.exits().isEmpty())blocks.put(new Tile(n.x()+i,n.z()-9),Surface.FLOOR);
            }
        }
        for(var e:blocks.entrySet())if(e.getValue().walkable()){
            var t=e.getKey();
            check(e.getValue().steps<=2,"oversized stair");
            for(int d:new int[]{-1,1})
                check(blocks.containsKey(t.step(0,d))&&blocks.containsKey(t.step(d,0)),"exposed edge "+t);
        }
    }
    public static void main(String[] args){
        int runs=args.length==0?4:Integer.parseInt(args[0]);
        for(int seed=1;seed<=runs;seed++)for(int tier=0;tier<Arena.TIERS;tier++){
            int key=(149297119*seed)&Integer.MAX_VALUE;
            try{verify(Atlas.generate(key,tier));}
            catch(Throwable e){throw new AssertionError("map seed "+key+" tier "+tier,e);}
        }
        check(bonuses==2*gaps,"missing rewards");
        System.out.println("Pass: "+runs*Arena.TIERS+" random floors, "+edges+" links, "+gaps+" guarded 3x3 gaps, "+bonuses+" rewards, level rooms, enclosed edges, isolated lanes and shoulder clearance.");
    }
}
