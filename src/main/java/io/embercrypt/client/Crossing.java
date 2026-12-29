package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import static java.lang.Math.*;

/** Walk only on physically settled blocks. Server entrance detection commits the branch. */
public final class Crossing {
    private final int target,origin,side;
    private final Point landing;
    private final double initial;
    private int ticks,waiting;
    private Point last;
    public static int next(VaultNet.Frame f){
        if(f==null||f.offer()!=0||f.room()<0||f.room()>=Arena.COUNT)return -1;
        if(f.phase()==Journey.Phase.READY.ordinal()&&f.room()>0)return f.room();
        if((f.phase()==Journey.Phase.OPEN.ordinal()||f.phase()==Journey.Phase.RISE.ordinal())
           &&f.room()+1<Arena.COUNT)return f.room()+1;
        return -1;
    }
    public static boolean fork(VaultNet.Frame f){return next(f)%3==1&&f.side()==0;}
    public Crossing(VaultNet.Frame f,Point start,int choice){
        target=next(f);
        if(target<0)throw new IllegalArgumentException("Not cleared");
        origin=f.origin();
        side=target%3==1?(f.side()!=0?f.side():choice<0?-1:1):0;
        landing=new Point(.5+side*Arena.ISLE,origin+Arena.center(target)+2.5);
        initial=max(1,start.distance(landing));
    }
    public double progress(Point at){return min(1,max(0,1-at.distance(landing)/initial));}
    public boolean running(VaultNet.Frame f,Point at){
        if(next(f)!=target||f.origin()!=origin||at.distance(landing)<.25)return false;
        if(f.room()==target&&f.side()!=0&&side!=f.side())return false;
        if(last==null||last.distance(at)>.24){last=at;waiting=0;}
        else waiting++;
        return ++ticks<720&&waiting<165;
    }
    public Point destination(VaultNet.Frame f,Point at,Grid grid){
        if(f.room()==target)return landing;
        int x=f.side()*Arena.ISLE,z=origin+Arena.center(target-1);
        if(f.phase()==Journey.Phase.OPEN.ordinal()||target%3==0)return new Point(x+.5,z-6.5);
        if(at.z()<=z-13||abs(at.x()-.5-x)>10)return landing;
        int end=z-8;
        for(int step=9;step<=15;step++){
            if(grid.at(new Tile(x,z-step))!=Surface.FLOOR)break;
            end=z-step;
        }
        return new Point(x+.5,end+.5);
    }
}
