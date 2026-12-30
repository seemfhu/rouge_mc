package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import static java.lang.Math.*;

/** Walk over loaded blocks. A choice only steers the player, never changes server state. */
public final class Crossing {
    private final int target,origin,side,seed,source,sourceRoom;
    final int choice;
    private Point landing;
    private Point[] approach;
    private int leg;
    private final double initial;
    private int ticks,waiting;
    private Point last;
    public static int next(VaultNet.Frame f){
        if(f==null||f.offer()!=0||f.room()<0||f.room()>=Arena.COUNT)return -1;
        if(f.atlas()!=null){
            if(f.phase()!=Journey.Phase.OPEN.ordinal())return -1;
            var exits=f.atlas().node(f.node()).exits();
            if(!exits.isEmpty())return f.atlas().node(exits.get(0)).room();
            return f.room()+1<Arena.COUNT?f.room()+1:-1;
        }
        if(f.phase()==Journey.Phase.READY.ordinal()&&f.room()>0)return f.room();
        if(f.phase()==Journey.Phase.OPEN.ordinal()&&f.room()+1<Arena.COUNT)return f.room()+1;
        return -1;
    }
    public static boolean fork(VaultNet.Frame f){
        return next(f)>=0&&(f.atlas()!=null?f.atlas().node(f.node()).exits().size()>1:next(f)%3==1&&f.side()==0);
    }
    public Crossing(VaultNet.Frame f,Point start,int choice){
        target=next(f);
        if(target<0)throw new IllegalArgumentException("Not cleared");
        this.choice=choice;
        origin=f.origin();seed=f.seed();source=f.node();sourceRoom=f.room();
        if(seed!=0){
            side=0;
            var plan=f.atlas();
            var from=plan.node(source);
            if(from.exits().isEmpty()){
                if(choice!=0)throw new IllegalArgumentException("Invalid lift");
                landing=pad(Atlas.generate(seed,target/3).node(0));
                approach=new Point[]{new Point(from.x()+.5,origin+from.z()-6.5)};
            }else{
                if(!from.exits().contains(choice))throw new IllegalArgumentException("Not connected");
                var to=plan.node(choice);landing=pad(to);
                Point via=Causeways.via(plan,from,to);
                // The old navigation radius is 62 blocks. Progressively load the bridge
                // and pin the route to the correct lane even after a three-way split.
                approach=new Point[]{new Point(from.x()+.5,origin+from.z()-9.5),
                        new Point(from.x()+.5,origin+from.z()-19.5),
                        new Point(via.x(),origin+via.z()),new Point(to.x()+.5,origin+to.z()+10.5)};
                double d=origin+from.z()+.5-start.z();
                if(d>=10)leg=1;
                if(d>=20)leg=2;
                if(d>=from.z()-to.z()-12&&abs(start.x()-to.x()-.5)<3)leg=3;
            }
        }else{
            side=target%3==1?(f.side()!=0?f.side():choice<0?-1:1):0;
            landing=new Point(.5+side*Arena.ISLE,origin+Arena.center(target)+2.5);
        }
        initial=max(1,start.distance(landing));
    }
    private Point pad(Atlas.Node n){return new Point(n.x()+.5,origin+n.z()+2.5);}
    public double progress(Point at){return min(1,max(0,1-at.distance(landing)/initial));}
    public boolean running(VaultNet.Frame f,Point at){
        if(f==null||f.origin()!=origin||f.offer()!=0)return false;
        if(seed!=0){
            if(f.seed()!=seed)return false;
            boolean onWay=f.room()==sourceRoom&&f.node()==source&&f.phase()==Journey.Phase.OPEN.ordinal();
            boolean arrived=f.room()==target&&f.node()==choice&&f.phase()==Journey.Phase.READY.ordinal();
            if(!onWay&&!arrived)return false;
        }else if(f.seed()!=0){
            // A pre-atlas save switches to the new generator at the next lift.
            if(f.room()!=target||f.phase()!=Journey.Phase.READY.ordinal())return false;
            landing=pad(f.atlas().node(0));
        }else if(next(f)!=target||f.room()==target&&f.side()!=0&&side!=f.side())return false;
        if(at.distance(landing)<.25)return false;
        if(last==null||last.distance(at)>.24){last=at;waiting=0;}
        else waiting++;
        return ++ticks<900&&waiting<165;
    }
    public Point destination(VaultNet.Frame f,Point at,Grid grid){
        if(seed!=0){
            if(f.room()!=sourceRoom||f.node()!=source)return landing;
            while(leg<approach.length&&at.distance(approach[leg])<.55)leg++;
            if(leg==approach.length&&choice==0)return approach[0];
            return leg<approach.length?approach[leg]:landing;
        }
        if(f.room()==target)return landing;
        int x=f.side()*Arena.ISLE,z=origin+Arena.center(target-1);
        return new Point(x+.5,z-6.5);
    }
}
