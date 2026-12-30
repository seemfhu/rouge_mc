package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import java.util.List;
import static java.lang.Math.*;

/** Walk over loaded blocks. A choice only steers the player, never changes server state. */
public final class Crossing {
    private final int target,origin,side,seed,source,sourceRoom;
    final int choice;
    private Point landing;
    private Point[] approach;
    private int leg;
    private int via=-1;
    private boolean lift,guided;
    private double[] remaining;
    private final double initial;
    private int ticks,waiting;
    private Point last;
    public static int next(VaultNet.Frame f){
        if(f==null||f.offer()!=0||f.room()<0||f.room()>=Arena.COUNT)return -1;
        if(f.atlas()!=null){
            if(f.phase()!=Journey.Phase.OPEN.ordinal())return -1;
            if(Moon.city(f.atlas())){
                if(f.node()==Moon.BOSS)return f.room()+1<Arena.COUNT?f.room()+1:-1;
                var open=Moon.exits(f.atlas(),f.node(),f.visited());
                return open.isEmpty()?-1:f.atlas().node(open.get(0)).room();
            }
            var exits=f.atlas().node(f.node()).exits();
            if(!exits.isEmpty())return f.atlas().node(exits.get(0)).room();
            return f.room()+1<Arena.COUNT?f.room()+1:-1;
        }
        if(f.phase()==Journey.Phase.READY.ordinal()&&f.room()>0)return f.room();
        if(f.phase()==Journey.Phase.OPEN.ordinal()&&f.room()+1<Arena.COUNT)return f.room()+1;
        return -1;
    }
    public static boolean fork(VaultNet.Frame f){
        if(next(f)<0)return false;
        if(Moon.city(f.atlas()))return Moon.exits(f.atlas(),f.node(),f.visited()).size()>1;
        return (f.atlas()!=null?f.atlas().node(f.node()).exits().size()>1:next(f)%3==1&&f.side()==0);
    }
    /** Only forward decisions appear on the right rail. Returning along a
     * cleared shore is still available from the city chart. */
    static List<Integer> options(VaultNet.Frame f){
        if(next(f)<0)return List.of();
        if(f.atlas()==null)return fork(f)?List.of(0,1):List.of(0);
        if(Moon.city(f.atlas()))return MoonTravel.options(f,VaultView.localNode(f));
        var exits=f.atlas().node(f.node()).exits();
        return exits.isEmpty()?List.of(0):exits;
    }
    static int automatic(VaultNet.Frame f){
        if(f==null||f.offer()!=0||f.hunt()<0||f.phase()!=Journey.Phase.OPEN.ordinal())return -1;
        if(Moon.series(f.seed()))return MoonTravel.tour(f);
        if(Moon.city(f.atlas())&&VaultView.localNode(f)!=f.node())return -1;
        var exits=options(f);
        return exits.size()==1?exits.get(0):-1;
    }

    public Crossing(VaultNet.Frame f,Point start,int choice){
        int next=next(f);
        if(next<0)throw new IllegalArgumentException("Not cleared");
        boolean city=Moon.city(f.atlas());
        target=city&&choice!=MoonTravel.LIFT?f.atlas().node(choice).room():next;
        this.choice=choice;
        origin=f.origin();seed=f.seed();source=f.node();sourceRoom=f.room();
        if(seed!=0){
            side=0;
            var plan=f.atlas();
            var from=plan.node(source);
            if(city&&source!=Moon.BOSS){
                guided=Moon.series(seed)&&f.hunt()>=0&&choice==MoonTravel.tour(f);
                var road=MoonTravel.steps(f,start,choice);
                via=road.via();approach=road.points();
                landing=approach[approach.length-1];
                remaining=new double[approach.length];
                for(int i=remaining.length-2;i>=0;i--)
                    remaining[i]=remaining[i+1]+approach[i].distance(approach[i+1]);
            }else if(city||from.exits().isEmpty()){
                if(choice!=(city?MoonTravel.LIFT:0))throw new IllegalArgumentException("Invalid lift");
                lift=true;
                int nextSeed=Moon.series(seed)?seed:target/3==Moon.TIER?Moon.seed(seed):abs(seed);
                landing=pad(Atlas.generate(nextSeed,target/3).node(0));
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
        initial=max(1,distance(start));
    }
    private Point pad(Atlas.Node n){return new Point(n.x()+.5,origin+n.z()+2.5);}
    private double distance(Point at){
        return remaining!=null&&leg<approach.length?at.distance(approach[leg])+remaining[leg]:at.distance(landing);
    }
    public double progress(Point at){return min(1,max(0,1-distance(at)/initial));}
    boolean pendingAtSource(VaultNet.Frame f){
        return f!=null&&f.offer()!=0&&f.phase()==Journey.Phase.OPEN.ordinal()
                &&f.origin()==origin&&f.seed()==seed&&f.node()==source&&f.room()==sourceRoom;
    }
    MoonTravel.Resume resume(VaultNet.Frame f,Point at){
        // A fresh city shares the same seed, but never the previous floor's itinerary.
        if(Moon.series(seed)||via<0||via==choice||f==null||f.seed()!=seed||f.origin()!=origin
                ||!Moon.city(f.atlas())||at.distance(landing)>12)return null;
        return new MoonTravel.Resume(origin,seed,via,choice);
    }
    public boolean running(VaultNet.Frame f,Point at){
        if(f==null||f.origin()!=origin||f.offer()!=0)return false;
        if(via>=0){
            if(Moon.series(seed)&&(f.room()/3!=sourceRoom/3||f.phase()!=Journey.Phase.OPEN.ordinal()
                    ||guided&&(f.hunt()<0||MoonTravel.tour(f)!=choice)))return false;
            if(f.seed()!=seed||!Moon.city(f.atlas())||f.phase()>Journey.Phase.OPEN.ordinal()
                    ||f.phase()==Journey.Phase.COMBAT.ordinal())return false;
        }else if(seed!=0){
            // Only a legacy lift may change the seed sign at the former city tier.
            if(f.seed()!=seed){
                boolean legacyLift=!Moon.series(seed)&&lift&&f.room()==target&&f.node()==0
                    &&abs(f.seed())==abs(seed)&&(sourceRoom/3==Moon.TIER||Moon.city(f.atlas()));
                if(!legacyLift)return false;
            }
            boolean onWay=f.room()==sourceRoom&&f.node()==source&&f.phase()==Journey.Phase.OPEN.ordinal();
            boolean arrived=f.room()==target&&f.node()==(lift?0:choice)&&f.phase()==Journey.Phase.READY.ordinal();
            if(!onWay&&!arrived)return false;
            if(arrived&&lift)landing=pad(f.atlas().node(0));
        }else if(f.seed()!=0){
            // A pre-atlas save switches to the new generator at the next lift.
            if(f.room()!=target||f.phase()!=Journey.Phase.READY.ordinal())return false;
            landing=pad(f.atlas().node(0));
        }else if(next(f)!=target||f.room()==target&&f.side()!=0&&side!=f.side())return false;
        if(at.distance(landing)<.25)return false;
        if(last==null||last.distance(at)>.24){last=at;waiting=0;}
        else waiting++;
        return ++ticks<(via>=0?1800:900)&&waiting<165;
    }
    public Point destination(VaultNet.Frame f,Point at,Grid grid){
        if(via>=0){
            while(leg<approach.length-1&&at.distance(approach[leg])<.75)leg++;
            return approach[leg];
        }
        if(seed!=0){
            if(f.room()!=sourceRoom||f.node()!=source)return landing;
            while(leg<approach.length&&at.distance(approach[leg])<.55)leg++;
            if(leg==approach.length&&lift)return approach[0];
            return leg<approach.length?approach[leg]:landing;
        }
        if(f.room()==target)return landing;
        int x=f.side()*Arena.ISLE,z=origin+Arena.center(target-1);
        return new Point(x+.5,z-6.5);
    }
}
