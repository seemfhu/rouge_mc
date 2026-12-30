package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;
import static io.embercrypt.Arena.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.state.BlockState;

/** Simulates the same air, deck and obstacle checks used on the server. */
public final class FoeMotionTest {
    private static void check(boolean ok,String text){if (!ok) throw new AssertionError(text);}
    private static final BlockState SOLID=new BlockState();
    private static final BlockState AIR=new BlockState(){public boolean m_60795_(){return true;}};
    private static final class World extends ServerLevel {
        final Set<BlockPos> blocks=new HashSet<>();
        int reads;
        World(Journey run){
            for (var c:room(run.id(),run.origin)) for (var b:c.blocks())
                blocks.add(new BlockPos(b.x(),b.y()-Y+height(run.id()),b.z()+run.origin));
        }
        public BlockState m_8055_(BlockPos pos){reads++; return blocks.contains(pos)?SOLID:AIR;}
        boolean supports(double x,double y,double z,double r){
            for(int i=(int)floor(x-r);i<=floor(x+r);i++) for(int j=(int)floor(z-r);j<=floor(z+r);j++){
                if (!blocks.contains(new BlockPos(i,(int)y-1,j))) return false;
                for(int h=0;h<3;h++) if (blocks.contains(new BlockPos(i,(int)y+h,j))) return false;
            }
            return true;
        }
    }
    private static final class Hero extends ServerPlayer {
        double x,y,z;
        World level;
        Hero(World level,double y){this.level=level;this.y=y;}
        public ServerLevel m_284548_(){return level;}
        public double m_20185_(){return x;}
        public double m_20186_(){return y;}
        public double m_20189_(){return z;}
    }
    private static final class Guard extends Mob {
        final World level;
        double x,y,z;
        Guard(World level,double x,double y,double z){this.level=level;m_6034_(x,y,z);}
        public void m_6034_(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
        public double m_20185_(){return x;}
        public double m_20186_(){return y;}
        public double m_20189_(){return z;}
        public boolean m_142582_(Entity e){
            double dx=e.m_20185_()-x,dz=e.m_20189_()-z;
            int n=(int)ceil(hypot(dx,dz)*8);
            for(int i=1;i<n;i++) if(level.blocks.contains(new BlockPos((int)floor(x+dx*i/n),(int)y+1,(int)floor(z+dz*i/n)))) return false;
            return true;
        }
        double distance(Hero h){return hypot(x-h.x,z-h.z);}
    }
    private static int simulations;
    private static void chase(World level,Journey run,Guard m,Hero p,boolean wide,double stop){
        double stride=.182,r=wide?.975:.35;
        FoeMotion ai=new FoeMotion();
        for(int tick=0;tick<250;tick++){
            double x=m.x,z=m.z;
            boolean stopNow=m.distance(p)<=stop&&m.m_142582_(p);
            ai.tick(level,run,m,p,stride,stop,wide);
            check(hypot(m.x-x,m.z-z)<=stride+1e-8,"speed cap");
            for (int sub=1;sub<=4;sub++) check(level.supports(x+(m.x-x)*sub/4,m.y,z+(m.z-z)*sub/4,r),"swept collision");
            if(stopNow){
                check(x==m.x&&z==m.z,"hold when in range");
                simulations++;
                return;
            }
        }
        throw new AssertionError("blocked in room "+run.id()+" wide="+wide+" at "+m.x+","+m.z+" to "+p.x+","+p.z);
    }
    private static void chamber(Journey run){
        World w=new World(run);
        double x=run.x()+.5,y=height(run.id())+1,z=run.origin+center(run.id())+.5;
        Hero p=new Hero(w,y);
        int[][] pads=run.id()%3==0 ? new int[][]{{-3,-3},{3,-3},{0,-6}} : new int[][]{{0,-2}};
        for (var pad:pads) for(boolean wide:new boolean[]{false,true}){
            if (wide && run.id()%3!=2) continue;
            double a=x+pad[0], b=z+pad[1];
            check(w.supports(a,y,b,wide?.975:.35),"clear spawn");
            // Check every single boss floor tile for 1.95-wide mobs, including
            // corners where the centre of the targeted tile is unreachable.
            int step=wide?1:4, edge=wide?9:8;
            for (int i=-edge;i<=edge;i+=step) for (int j=-edge;j<=edge;j+=step) {
                p.x=x+i;p.z=z+j;
                if(!w.supports(p.x,y,p.z,.3))continue;
                chase(w,run,new Guard(w,a,y,b),p,wide,wide?4.5:1.7);
            }
        }
    }
    static void movingTarget(){
        Journey run=new Journey(0,Journey.Phase.COMBAT);
        World w=new World(run);
        Hero p=new Hero(w,Y+1);
        Guard m=new Guard(w,.5,Y+1,.5);
        FoeMotion ai=new FoeMotion();
        p.x=7.5;p.z=.5;
        ai.tick(w,run,m,p,.15,1,false);
        double step=m.x;
        w.reads=0;
        for(int j=0;j<4;j++)ai.tick(w,run,m,p,.15,1,false);
        check(step>.5 && m.x>step && w.reads<100,"route cache and heading");
        p.x=-6.5;
        for(int j=0;j<12;j++)ai.tick(w,run,m,p,.15,1,false);
        check(m.x<.5,"changes course after player crosses the room");
        w.blocks.add(new BlockPos(-3,Y+1,0));
        for(int j=0;j<100;j++){
            ai.tick(w,run,m,p,.15,1,false);
            check(w.supports(m.x,m.y,m.z,.35),"new obstacle on old route");
        }
        check(m.distance(p)<=1,"reroute around new obstacle");
    }
    public static void main(String[] args){
        movingTarget();
        for(int id=0;id<COUNT;id++){
            if(id%3==1) chamber(new Journey(id,Journey.Phase.COMBAT,-1024,-1));
            chamber(new Journey(id,Journey.Phase.COMBAT,-1024,1));
        }
        Journey run=new Journey(0,Journey.Phase.COMBAT);
        World w=new World(run);
        Hero p=new Hero(w,Y+1);
        Guard m=new Guard(w,.5,Y+1,-1.5);
        p.x=.5;p.z=1.5;
        // Close enough to attack through a wall but no line of sight.
        w.blocks.add(new BlockPos(0,Y+2,0));
        chase(w,run,m,p,false,4);
        FoeMotion ai=new FoeMotion();
        m.m_6034_(.5,Y+1,-1.5);
        ai.tick(w,run,m,p,0,1,false);
        ai.tick(w,run,m,null,.2,1,false);
        p.z=10.5;
        ai.tick(w,run,m,p,.2,1,false);
        check(m.x==.5&&m.z==-1.5,"wind-up, absent or outside player");
        m.m_6034_(14.5,Y-3,2);
        ai.tick(w,run,m,null,0,1,false);
        check(m.x==.5&&m.z==-1.5&&m.y==Y+1,"return to safe waypoint");
        w.blocks.remove(new BlockPos(0,Y,-2));
        ai.tick(w,run,m,null,0,1,false);
        check(w.supports(m.x,m.y,m.z,.35),"unsafe last waypoint rejected");
        System.out.println("Pass (test doubles): "+simulations+" guard chases across 32 arenas, broad footprints, cover, braking, boundary and void recovery.");
    }
}
