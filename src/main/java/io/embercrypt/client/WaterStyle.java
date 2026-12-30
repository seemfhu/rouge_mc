package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import java.util.*;
import static java.lang.Math.*;

/** Short tactical walks around the server's target. Neighbouring bodies only
 * influence footwork; target selection and all damage remain server-side. */
final class WaterStyle {
    private WaterStyle(){}
    private record Step(Point at,double cost,Step previous){}
    private static boolean ranged(Weapon w){return w==Weapon.BOW||w==Weapon.SPELL;}
    private static double nearest(Point at,Point target,List<Point> others){
        double distance=at.distance(target);
        for(Point other:others)distance=min(distance,at.distance(other));
        return distance;
    }
    private static double value(Weapon w,double reach,Point at,Point target,List<Point> others,Point center){
        double d=at.distance(target);
        if(!ranged(w)){
            // Stay in swing range. A heavy axe can step around a guard to
            // catch several others in the same cleave without chasing past it.
            double score=-4*max(0,d-reach+.48)-max(0,1.45-d);
            if(w==Weapon.AXE)for(Point p:others)score+=2*min(1,max(0,4.25-at.distance(p)));
            return score;
        }
        double near=nearest(at,target,others);
        double low=w==Weapon.BOW?8:5.5,high=w==Weapon.BOW?10.5:8;
        // Prefer a firing lane with room to dodge either way. Don't keep
        // retreating down a bridge or into a second enemy to gain distance.
        double edge=max(abs(at.x()-center.x()),abs(at.z()-center.z()));
        return -max(0,low-d)-1.4*max(0,d-min(high,reach-.45))
            -2*max(0,low-1.5-near)-.7*max(0,edge-7);
    }
    private static boolean lane(Point from,Point target,Grid grid){
        // Only a preference. A column solid above the floor often blocks
        // the shot, but the actual visibility test still runs on the server.
        int samples=(int)ceil(from.distance(target)*2);
        for(int i=1;i<samples;i++){
            var t=new Tile((int)floor(from.x()+(target.x()-from.x())*i/samples),
                           (int)floor(from.z()+(target.z()-from.z())*i/samples));
            if(grid.at(t)==Surface.BLOCKED)return false;
        }
        return true;
    }
    static List<Point> route(Weapon w,double reach,Point at,Point target,List<Point> others,Point center,
                             boolean visible,Battle warnings,Grid terrain){
        if(reach<=0||abs(at.x()-center.x())>=9.5||abs(at.z()-center.z())>=9.5)return List.of();
        boolean ranged=ranged(w);
        double d=at.distance(target);
        if(visible&&WaterDodge.clear(at,warnings)){
            if(!ranged&&d<=reach-.25&&(w!=Weapon.AXE||others.isEmpty()))return List.of();
            if(ranged&&d<=reach-.45&&value(w,reach,at,target,others,center)==0)return List.of();
        }

        // A single bounded search compares reachable firing positions, not
        // ideal points across a wall. Reuse all terrain reads for this plan.
        var cells=new HashMap<Tile,Surface>();
        Grid grid=t->abs(t.x()+.5-center.x())>9||abs(t.z()+.5-center.z())>9
            ?Surface.VOID:cells.computeIfAbsent(t,terrain::at);
        if(!grid.at(at.tile()).walkable())return List.of();
        double budget=visible?5:32;
        double best=visible&&WaterDodge.clear(at,warnings)?value(w,reach,at,target,others,center)+.35:-1e6;
        boolean strafe=w==Weapon.SPELL&&nearest(at,target,others)<5.5;
        Step chosen=null;
        var open=new PriorityQueue<>(Comparator.comparingDouble(Step::cost));
        var costs=new HashMap<Tile,Double>();
        open.add(new Step(at,0,null));costs.put(at.tile(),0.);
        while(!open.isEmpty()){
            var step=open.remove();
            Point here=step.at;
            Tile cell=here.tile();
            if(step.cost>costs.get(cell))continue;
            if(step.previous!=null){
                double score=value(w,reach,here,target,others,center)-step.cost*.28;
                if(strafe){
                    double dx=here.x()-at.x(),dz=here.z()-at.z();
                    // Cast while moving round the flank, rather than only
                    // backpedalling. Bound the bonus so safety still wins.
                    score+=.68*min(3,abs(dx*(at.z()-target.z())-dz*(at.x()-target.x()))/max(.01,d));
                }
                if(score>best&&!lane(here,target,grid))score-=25;
                if(score>best){chosen=step;best=score;}
            }
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                if(i==0&&j==0)continue;
                var next=new Tile(cell.x()+i,cell.z()+j);
                var p=new Point(next.x()+.5,next.z()+.5);
                double cost=step.cost+here.distance(p);
                if(cost>budget||cost>=costs.getOrDefault(next,Double.POSITIVE_INFINITY)
                    ||!Navigation.permitted(cell,next,grid)||!WaterDodge.clear(p,warnings))continue;
                if(warnings!=null&&!WaterDodge.clear(new Point((here.x()+p.x())/2,(here.z()+p.z())/2),warnings)
                        &&WaterDodge.clear(here,warnings))continue;
                costs.put(next,cost);
                open.add(new Step(p,cost,step));
            }
        }
        if(chosen==null)return List.of();
        var path=new ArrayDeque<Point>();
        for(var step=chosen;step.previous!=null;step=step.previous)path.addFirst(step.at);
        return List.copyOf(path);
    }
}
