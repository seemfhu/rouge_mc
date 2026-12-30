package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import java.util.*;
import static java.lang.Math.*;

/** A short walk to the nearest safe footing, using the same warning footprints
 * as the server. The normal movement controller walks and rechecks each step. */
final class WaterDodge {
    private WaterDodge(){}
    private static final double SPEED=.26, MAX_WALK=6, MARGIN=.28;
    private record Step(Tile tile,Point at,double length,Step previous){}

    static List<Point> escape(VaultNet.Frame f,Battle battle,Point at,Grid terrain){
        if(f==null||battle==null||f.phase()!=Journey.Phase.COMBAT.ordinal()||f.offer()!=0
                ||f.hunt()<0||!Moon.series(f.seed())||battle.casts().isEmpty()||!battle.matches(f))return List.of();
        int left=Integer.MAX_VALUE;
        for(var c:battle.casts())if(c.left()>0&&c.contains(at.x(),at.z()))left=min(left,c.left());
        if(left==Integer.MAX_VALUE||left<=2)return List.of();
        var map=f.atlas();
        if(f.node()<0||f.node()>=map.nodes().size())return List.of();
        var room=map.node(f.node());
        int cx=room.x(),cz=f.origin()+room.z();
        if(room.room()!=f.room()||abs(at.x()-cx-.5)>=9.5||abs(at.z()-cz-.5)>=9.5)return List.of();

        // Reserve two ticks for reacting and braking. Bound both path length
        // and actual block reads, even when every reachable tile is unsafe.
        double budget=min(MAX_WALK,(left-2)*SPEED);
        Map<Tile,Surface> cells=new HashMap<>();
        Grid grid=t->abs(t.x()-cx)>9||abs(t.z()-cz)>9?Surface.VOID:cells.computeIfAbsent(t,terrain::at);
        Tile start=at.tile();
        if(!grid.at(start).walkable())return List.of();
        var open=new PriorityQueue<>(Comparator.comparingDouble(Step::length)
                .thenComparingDouble(s->hypot(s.tile.x()-cx,s.tile.z()-cz)));
        Map<Tile,Double> costs=new HashMap<>();
        open.add(new Step(start,at,0,null));costs.put(start,0d);
        while(!open.isEmpty()){
            var cur=open.remove();
            if(cur.length>costs.get(cur.tile))continue;
            if(cur.previous!=null&&clear(cur.at,battle)){
                var path=new ArrayDeque<Point>();
                for(var step=cur;step.previous!=null;step=step.previous)path.addFirst(step.at);
                return List.copyOf(path);
            }
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                if(i==0&&j==0)continue;
                Tile next=new Tile(cur.tile.x()+i,cur.tile.z()+j);
                Point point=new Point(next.x()+.5,next.z()+.5);
                double distance=cur.length+cur.at.distance(point);
                if(distance>budget||distance>=costs.getOrDefault(next,Double.POSITIVE_INFINITY)
                        ||!Navigation.permitted(cur.tile,next,grid))continue;
                if(grid.at(cur.tile)!=grid.at(next))distance+=.1;
                if(distance>budget||distance>=costs.getOrDefault(next,Double.POSITIVE_INFINITY)
                        ||crossesImpact(cur,point,distance,battle))continue;
                costs.put(next,distance);
                open.add(new Step(next,point,distance,cur));
            }
        }
        return List.of();
    }
    static boolean clear(Point p,Battle battle){
        if(battle==null)return true;
        double x=p.x(),z=p.z();
        for(var c:battle.casts())if(c.left()>0&&(c.contains(x,z)||c.contains(x-MARGIN,z)||c.contains(x+MARGIN,z)
                ||c.contains(x,z-MARGIN)||c.contains(x,z+MARGIN)))return false;
        return true;
    }
    // A different enemy may strike before the one underfoot. Avoid crossing
    // that warning at impact, including halfway between adjacent tile centers.
    private static boolean crossesImpact(Step from,Point to,double length,Battle battle){
        for(var c:battle.casts()){
            double when=c.left()*SPEED;
            if(c.left()<=0||when<from.length-SPEED||when>length+SPEED)continue;
            double t=max(0,min(1,(when-from.length)/(length-from.length)));
            if(c.contains(from.at.x()+(to.x()-from.at.x())*t,from.at.z()+(to.z()-from.at.z())*t))return true;
        }
        return false;
    }
}
