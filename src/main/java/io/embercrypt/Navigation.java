package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;

/** The camera looks diagonally north-west. Screen coordinates range from -1 to +1. */
public final class Navigation {
    private Navigation(){}
    public static final float PITCH=38, YAW=135;
    private static final double K=sqrt(.5), SIN=sin(toRadians(PITCH)), COS=cos(toRadians(PITCH));
    public record Point(double x,double z) {
        public double distance(Point b){return hypot(x-b.x,z-b.z);}
        public Tile tile(){return new Tile((int)floor(x),(int)floor(z));}
    }
    public record Tile(int x,int z){
        Point center(){return new Point(x+.5,z+.5);}
        Tile step(int i,int j){return new Tile(x+i,z+j);}
    }
    public record Camera(double x,double y,double z,double halfHeight,double aspect){
        public Point ray(double u,double v,double height){
            double side=u*halfHeight*aspect,down=(v*halfHeight+(height-y)*COS)/SIN;
            return new Point(x+K*(down+side),z+K*(down-side));
        }
        public Point project(double px,double py,double pz){
            return new Point(K*((px-x)-(pz-z))/(halfHeight*aspect),
                (K*((px-x)+(pz-z))*SIN-(py-y)*COS)/halfHeight);
        }
    }
    public enum Surface { FLOOR, BLOCKED, VOID }
    @FunctionalInterface public interface Grid { Surface at(Tile p); }
    private record Node(Tile tile, double cost,double rank) {}
    private static double estimate(Tile a,Tile b){
        int x=abs(a.x-b.x),z=abs(a.z-b.z);
        return max(x,z)+(sqrt(2)-1)*min(x,z);
    }
    /** Inspect only loaded walkable cells. A blocked target permits an adjacent approach.
     * No nearest-tile fallback for a click into the void or through a locked door. */
    public static List<Point> route(Point from,Point goal,Grid grid){
        Tile start=from.tile(), end=goal.tile();
        if(from.distance(goal)>62)return List.of();
        Map<Tile,Surface> cache=new HashMap<>();
        Grid map=t->cache.computeIfAbsent(t,grid::at);
        Surface dest=map.at(end);
        if(dest==Surface.VOID||map.at(start)==Surface.VOID)return List.of();
        var queue=new PriorityQueue<Node>(Comparator.comparingDouble(Node::rank));
        Map<Tile,Tile> prev=new HashMap<>();
        Map<Tile,Double> costs=new HashMap<>();
        queue.add(new Node(start,0,0));costs.put(start,0d);
        while(!queue.isEmpty()&&costs.size()<3300){
            Node current=queue.remove();Tile t=current.tile;
            if(current.cost>costs.get(t))continue;
            if(t.equals(end)||(dest==Surface.BLOCKED&&estimate(t,end)<=1)){
                LinkedList<Point> path=new LinkedList<>();
                for(Tile k=t;!k.equals(start);k=prev.get(k))path.addFirst(k.center());
                if(dest==Surface.FLOOR){
                    double dx=max(.36,min(.64,goal.x-t.x)),dz=max(.36,min(.64,goal.z-t.z));
                    boolean open=true;
                    for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
                        if(map.at(t.step(i,j))!=Surface.FLOOR)open=false;
                    if(!path.isEmpty())path.removeLast();
                    path.add(open?goal:new Point(t.x+dx,t.z+dz));
                }else if(path.isEmpty())path.add(t.center());
                return List.copyOf(path);
            }
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                if(i==0&&j==0)continue;
                Tile next=t.step(i,j);
                if(abs(next.x-start.x)>64||abs(next.z-start.z)>64||map.at(next)!=Surface.FLOOR)continue;
                boolean diagonal=i!=0&&j!=0;
                if(diagonal&&(map.at(t.step(i,0))!=Surface.FLOOR||map.at(t.step(0,j))!=Surface.FLOOR))continue;
                double g=current.cost+(diagonal?sqrt(2):1);
                if(g>=costs.getOrDefault(next,Double.POSITIVE_INFINITY))continue;
                costs.put(next,g);prev.put(next,t);
                queue.add(new Node(next,g,g+estimate(next,end)));
            }
        }
        return List.of();
    }
    /** Convert a desired world direction to player input while the character faces a foe. */
    public static Point controls(double x,double z,float yaw){
        double a=toRadians(yaw);
        return new Point(-sin(a)*x+cos(a)*z,cos(a)*x+sin(a)*z);
    }
}
