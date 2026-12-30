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
        final Map<BlockPos,BlockState> blocks=new HashMap<>();
        final Map<Navigation.Tile,Double> feet=new HashMap<>();
        final int deck;
        int reads;
        World(Journey run){this(run,false);}
        World(Journey run,boolean legacy){
            var names=new TierTest.Floor();
            deck=height(run.id());
            for (var c:room(run.id(),run.origin)){
                if(legacy)c=Terraces.raise(c,max(0,4-abs(c.x())),run.id()/3);
                for (var b:c.blocks())
                    blocks.put(new BlockPos(b.x(),b.y()-Y+deck,b.z()+run.origin),names.state(b.block()));
                if(c.walkable())feet.put(new Navigation.Tile(c.x(),c.z()+run.origin),deck+1+c.halfSteps()*.5);
            }
        }
        public BlockState m_8055_(BlockPos pos){reads++; return blocks.getOrDefault(pos,AIR);}
        // Independent oracle based on the authored column heights, including slab tops.
        double support(double x,double z,double r){
            double y=0;
            for(int i=(int)floor(x-r);i<=floor(x+r);i++)for(int j=(int)floor(z-r);j<=floor(z+r);j++){
                var h=feet.get(new Navigation.Tile(i,j));
                if(h==null||!blocks.containsKey(new BlockPos(i,deck,j)))return -1;
                y=max(y,h);
            }
            return y;
        }
        boolean supports(double x,double y,double z,double r){
            if(y<0||support(x,z,r)!=y)return false;
            for(int i=(int)floor(x-r);i<=floor(x+r);i++)for(int j=(int)floor(z-r);j<=floor(z+r);j++)
                for(int h=(int)ceil(y);h<y+2.4;h++)if(blocks.containsKey(new BlockPos(i,h,j)))return false;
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
            for(int i=1;i<n;i++) if(level.blocks.containsKey(new BlockPos((int)floor(x+dx*i/n),(int)floor(y+1.6+(e.m_20186_()-y)*i/n),(int)floor(z+dz*i/n)))) return false;
            return true;
        }
        double distance(Hero h){return hypot(x-h.x,z-h.z);}
    }
    private static int simulations,stairs,balconies;
    // The end of a one-wide balcony may only be in range of a heavy hunter's
    // backup attack. This still requires clear sight and a nearby firing lane.
    private static void chase(World level,Journey run,Guard m,Hero p,boolean wide,double stop){
        double stride=.182,r=wide?.99:.37;
        FoeMotion ai=new FoeMotion();
        for(int tick=0;tick<250;tick++){
            double x=m.x,z=m.z,y=m.y;
            boolean stopNow=m.distance(p)<=stop&&m.m_142582_(p);
            ai.tick(level,run,m,p,stride,stop,wide);
            check(hypot(m.x-x,m.z-z)<=stride+1e-8,"speed cap");
            check(abs(m.y-y)<=.5,"skipped stair");
            if(m.y!=y)stairs++;
            for (int sub=1;sub<=4;sub++) {
                double a=x+(m.x-x)*sub/4,b=z+(m.z-z)*sub/4;
                double top=level.support(a,b,r);
                check(level.supports(a,top,b,r)&&abs(top-y)<=.5,"swept collision");
                if(sub==4)check(top==m.y,"foe not resting on its highest support");
            }
            if(stopNow){
                check(x==m.x&&z==m.z,"hold when in range");
                simulations++;
                return;
            }
        }
        if(wide && stop==4.5 && run.role()==Branch.HUNT && m.distance(p)<=6.5 && m.m_142582_(p)){
            simulations++;balconies++;
            return;
        }
        throw new AssertionError("blocked in room "+run.id()+" wide="+wide+" at "+m.x+","+m.z+" to "+p.x+","+p.z);
    }
    private static void chamber(Journey run){
        World w=new World(run);
        double x=run.x()+.5,y=height(run.id())+1,z=run.origin+center(run.id())+.5;
        Hero p=new Hero(w,y);
        int[][] pads=run.id()%3==0 ? new int[][]{{-3,-3},{3,-3},{0,-6}} : new int[][]{{0,-2}};
        for (var pad:pads) for(boolean wide:new boolean[]{false,true}){
            boolean boss=run.role()==Branch.BOSS,hunt=run.role()==Branch.HUNT;
            int tier=run.id()/3;
            if (wide && !(boss || hunt && Bestiary.wideHunt(tier))) continue;
            double a=x+pad[0], b=z+pad[1];
            double spawn=FoeMotion.spawnY(w,run.id(),(int)floor(a),(int)floor(b),wide);
            check(w.supports(a,spawn,b,wide?.99:.37),"clear spawn");
            // Full boss and hunt floors, including outer balconies and terraces.
            boolean broadBoss=Bestiary.boss(tier,run.origin,false).wide()||Bestiary.boss(tier,run.origin,true).wide();
            int step=boss||hunt?1:4, edge=wide&&boss&&!broadBoss?8:12;
            for (int i=-edge;i<=edge;i+=step) for (int j=-edge;j<=edge;j+=step) {
                p.x=x+i;p.z=z+j;p.y=w.support(p.x,p.z,.3);
                if(!w.supports(p.x,p.y,p.z,.3))continue;
                chase(w,run,new Guard(w,a,spawn,b),p,wide,wide?4.5:1.7);
            }
        }
    }
    static void movingTarget(){
        Journey run=new Journey(0,Journey.Phase.COMBAT);
        World w=new World(run);
        Hero p=new Hero(w,Y+1);
        Guard m=new Guard(w,.5,Y+1,.5);
        FoeMotion ai=new FoeMotion();
        p.x=7.5;p.z=.5;p.y=w.support(p.x,p.z,.3);
        ai.tick(w,run,m,p,.15,1,false);
        double step=m.x;
        w.reads=0;
        for(int j=0;j<4;j++)ai.tick(w,run,m,p,.15,1,false);
        check(step>.5 && m.x>step && w.reads<100,"route cache and heading");
        p.x=-6.5;p.y=w.support(p.x,p.z,.3);
        for(int j=0;j<12;j++)ai.tick(w,run,m,p,.15,1,false);
        check(m.x<.5,"changes course after player crosses the room");
        w.blocks.put(new BlockPos(-3,Y+2,0),SOLID);
        for(int j=0;j<100;j++){
            ai.tick(w,run,m,p,.15,1,false);
            check(w.supports(m.x,m.y,m.z,.35),"new obstacle on old route");
        }
        check(m.distance(p)<=1,"reroute around new obstacle");
    }
    static void hunterClearance(){
        Journey run=new Journey(10,Journey.Phase.COMBAT,-1024,1);
        check(run.role()==Branch.HUNT,"hunt fixture");
        World w=new World(run);
        double x=run.x()+.5,y=height(run.id())+1,z=run.origin+center(run.id())+.5;
        Hero p=new Hero(w,y);
        p.x=x-9;p.z=z+2;p.y=w.support(p.x,p.z,.3);
        chase(w,run,new Guard(w,x,w.support(x,z-2,.99),z-2),p,true,4.5);

        // Force a real 2-block opening with no route around either side.
        int row=(int)floor(z);
        for(int i=-9;i<=9;i++) if(i!=0 && i!=1)
            w.blocks.put(new BlockPos(run.x()+i,(int)y+2,row),SOLID);
        p.x=x;p.z=z+5;p.y=w.support(p.x,p.z,.3);
        chase(w,run,new Guard(w,x,w.support(x,z-3,.99),z-3),p,true,1.7);

        // Strafe uses the same swept footprint and must stop on wind-up.
        Guard m=new Guard(w,x,w.support(x,z-3,.99),z-3);
        p.z=z-1;p.y=w.support(p.x,p.z,.3);
        FoeMotion ai=new FoeMotion();
        ai.tick(w,run,m,p,.15,4,true,1);
        check(m.x>x && m.z<z-3 && w.supports(m.x,m.y,m.z,.975),"clear strafe");
        double mx=m.x,mz=m.z;
        ai.tick(w,run,m,p,0,4,true,1);
        check(m.x==mx && m.z==mz,"brake during strafe");
    }
    public static void main(String[] args){
        hunterClearance();
        movingTarget();
        for(int id=0;id<COUNT;id++){
            if(id%3==1) chamber(new Journey(id,Journey.Phase.COMBAT,-1024,-1));
            chamber(new Journey(id,Journey.Phase.COMBAT,-1024,1));
            // Exercise both possible hunts on all eight tiers, including migrated origins.
            if(id%3==1)for(int side:new int[]{-1,1}){
                boolean found=false;
                for(int k=0;k<40;k++)if(Branch.at(id,side,-512*k)==Branch.HUNT){
                    if(k!=2)chamber(new Journey(id,Journey.Phase.COMBAT,-512*k,side));
                    found=true;break;
                }
                check(found,"hunt seed for "+id+" / "+side);
            }
        }
        Journey run=new Journey(0,Journey.Phase.COMBAT);
        World w=new World(run);
        Hero p=new Hero(w,Y+1);
        Guard m=new Guard(w,.5,Y+1,-1.5);
        p.x=.5;p.z=1.5;p.y=w.support(p.x,p.z,.3);
        // Close enough to attack through a wall but no line of sight.
        w.blocks.put(new BlockPos(0,Y+2,0),SOLID);
        w.blocks.put(new BlockPos(0,Y+3,0),SOLID);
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
        check(stairs==0,"ordinary combat must stay level");
        var old=new World(run,true);
        var target=new Hero(old,Y+1);target.x=6.5;target.z=.5;
        chase(old,run,new Guard(old,-5.5,Y+1,.5),target,false,1.7);
        check(stairs==8,"legacy terrace ascent and descent");
        System.out.println("Pass (test doubles): "+simulations+" guard chases across 32 arenas, "+stairs+" legacy half-block steps, "+balconies+" ranged balcony approaches, broad footprints, cover, braking, boundary and void recovery.");
    }
}
