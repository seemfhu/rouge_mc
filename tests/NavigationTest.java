package io.embercrypt;
import io.embercrypt.Navigation.*;
import static io.embercrypt.Navigation.Surface.*;
import static io.embercrypt.Arena.*;
import static java.lang.Math.*;
import java.util.*;

public class NavigationTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void projection(){
        Random r=new Random(437);
        for(int i=0;i<10000;i++){
            int room=r.nextInt(COUNT),floor=height(room);
            var c=new Camera(.5+r.nextDouble(),floor+2+r.nextDouble(),center(room)+r.nextDouble()*GAP,4.5+r.nextDouble()*10,.7+r.nextDouble()*2.4);
            double u=r.nextDouble()*2-1,v=r.nextDouble()*2-1,h=floor+1+r.nextDouble()*4;
            var p=c.ray(u,v,h);var projected=c.project(p.x(),h,p.z());
            check(hypot(projected.x()-u,projected.z()-v)<1e-12);
            float yaw=(float)(r.nextDouble()*360);
            var axes=Navigation.controls(u,v,yaw);
            double a=toRadians(yaw);
            check(abs(u-(-sin(a)*axes.x()+cos(a)*axes.z()))<1e-9);
            check(abs(v-(cos(a)*axes.x()+sin(a)*axes.z()))<1e-9);
        }
        var cam=new Camera(0,97,0,5,1.5);
        var north=cam.project(0,97,-5);
        check(north.x()>0&&north.z()<0);
        check(cam.ray(0,0,97).distance(new Point(0,0))==0);
        check(cam.project(0,98,0).z()<0);
    }
    static Map<Tile,Surface> tiles=new HashMap<>();
    static Grid map=t->tiles.getOrDefault(t,VOID);
    // Both the feet and head must clear the floor, as in VaultView.terrain.
    static boolean blocked(Column c){
        return c.blocks().stream().anyMatch(b->b.y()==Y+2||b.y()==Y+1&&!b.block().equals("moss_carpet"));
    }
    static void install(List<Column> cols){
        for(var c:cols)tiles.put(new Tile(c.x(),c.z()),blocked(c)?BLOCKED:FLOOR);
    }
    static void checkPath(Point a,Point b){
        var path=Navigation.route(a,b,map);
        if(path.isEmpty())throw new AssertionError("no route from "+a+" to "+b+" surface "+map.at(b.tile()));
        for(Point q:path){
            check(map.at(q.tile())==FLOOR&&q.distance(a)<2.3);
            if(q.tile().x()!=a.tile().x()&&q.tile().z()!=a.tile().z()){
                check(map.at(new Tile(a.tile().x(),q.tile().z()))==FLOOR);
                check(map.at(new Tile(q.tile().x(),a.tile().z()))==FLOOR);
            }
            a=q;
        }
        check(a.distance(b)<(map.at(b.tile())==FLOOR?.51:1.51));
    }
    public static void main(String[] args){
        projection();
        check(Navigation.route(new Point(.5,.5),new Point(1.5,1.5),t->t.x()==t.z()?FLOOR:BLOCKED).isEmpty());
        int paths=0;
        for(int tier=0;tier<TIERS;tier++){
            tiles.clear();
            int id=tier*3;
            for(int j=0;j<3;j++)install(room(id+j));
            install(bridge(id));install(bridge(id+1));
            var a=new Point(.5,center(id)+5.5);
            var b=new Point(.5,center(id+2)+2.5);
            check(map.at(a.tile())==FLOOR&&map.at(b.tile())==FLOOR);
            checkPath(a,new Point(-2.5,center(id)+5.5));
            checkPath(b,new Point(-2.5,center(id+2)+5.5));
            checkPath(a,new Point(.5,center(id)-7.5));
            checkPath(a,new Point(.5,center(id)-8.5));
            for(int dir:new int[]{-1,1})check(Navigation.route(a,new Point(dir*ISLE+.5,center(id+1)+2.5),map).isEmpty());
            for(int k=-1;k<=1;k++){
                tiles.put(new Tile(k,center(id)-9),FLOOR);
                for(int dir:new int[]{-1,1})tiles.put(new Tile(dir*9,center(id)-4+k),FLOOR);
            }
            for(int dir:new int[]{-1,1}){
                var mid=new Point(dir*ISLE+.5,center(id+1)+2.5);
                check(map.at(mid.tile())==FLOOR);
                checkPath(a,mid);
                checkPath(mid,new Point(dir*ISLE-2.5,center(id+1)+5.5));
                checkPath(a,new Point(dir*ISLE+.5,center(id)-GAP/2+.5));
                checkPath(b,new Point(dir*ISLE+.5,center(id+1)-GAP/2+.5));
                check(Navigation.route(mid,b,map).isEmpty());
                for(int k=-1;k<=1;k++)tiles.put(new Tile(dir*ISLE+k,center(id+1)-9),FLOOR);
                checkPath(mid,b);
                for(int k=-1;k<=1;k++)tiles.put(new Tile(dir*ISLE+k,center(id+1)-9),BLOCKED);
                for(int j=-8;j<=8;j+=2)for(int x=-8;x<=8;x+=2){
                    for(var start:List.of(a,mid,b)){
                        var target=new Point((start==mid?dir*ISLE:0)+x+.5,center(id+(start==a?0:start==mid?1:2))+j+.5);
                        if(map.at(target.tile())==FLOOR){checkPath(start,target);paths++;}
                    }
                }
            }
        }
        System.out.println("Pass: 10000 projection and strafe samples, "+paths+" paths, both second rooms per tier, gates and route convergence.");
    }
}
