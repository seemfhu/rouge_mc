package io.embercrypt;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;

/** The lit gate advertises the attack it can seal. These are previews only,
 * never casts: no damage, AI hooks, temporary blocks or entities. */
final class GateLesson {
    private static final String TEAL="0.04 0.90 1.0", VIOLET="0.73 0.24 1.0";
    private static final int PERIOD=12;
    private int clock;
    private final Trial west=new Trial(),east=new Trial();
    record Viewer(double x,double z,Consumer<String> tip){}

    void reset(){clock=0;west.clear();east.clear();}

    void tick(Journey j,List<ServerPlayer> team,VaultWorld world){
        var a=j.atlas();
        if(a==null||a.tier()!=3||!Moon.expedition(a.seed()))return;
        if(j.phase()!=Journey.Phase.OPEN||j.inEndless()||Moon.gates(j.visited())==2
                ||Moon.cleared(j.visited(),Moon.BOSS)||Passage.revealing(j)){
            reset();
            return;
        }
        int t=clock;
        clock=(t+1)%PERIOD;
        if(t!=0&&t!=3&&t%6!=1&&t%6!=4)return;
        var near=new ArrayList<Viewer>();
        for(var p:team){
            if(!Raid.valid(p)||Passage.travelling(p)||Math.abs(p.m_20186_()-MarketPlan.level(a))>1.6)continue;
            FireBuild b=(FireBuild)Raid.of(p).kit.blessings;
            if(!b.fighting&&!b.shopping&&b.mode==0&&b.market.practice==null)
                near.add(new Viewer(p.m_20185_(),p.m_20189_(),s->EmberCrypt.tip(p,s)));
        }
        draw(a,j.origin,j.visited(),t,near,world::run);
    }

    // Split the four effects across different ticks. One audience per space,
    // so even a party spread across the entire city shares the same budget.
    void draw(Atlas a,int origin,int seen,int t,List<Viewer> near,Consumer<String> emit){
        boolean blue=t==0||t%6==1;
        if(Moon.cleared(seen,blue?Moon.WEST:Moon.EAST))return;
        boolean pier=t==0||t==3;
        var node=a.node(pier?Moon.SOUTH:blue?Moon.WALK_W:Moon.WALK_E);
        double x=node.x()+.5,z=origin+node.z()+.5,y=MarketPlan.level(a)+.12;
        if(pier){
            x+=blue?-8:8; // existing floor lanterns flank each arch
            if(closest(near,x,z,13)==null)return;
            if(blue)lanes(emit,x,y,z,.85,.68);
            else ring(emit,x,y,z,1.2,0);
        }else if(t%6==1||t%6==4){
            (blue?west:east).step(blue,x,y,z,near,emit);
        }
    }

    private static Viewer closest(List<Viewer> party,double x,double z,double radius){
        Viewer answer=null;
        double best=radius*radius;
        for(var p:party){
            double dx=p.x-x,dz=p.z-z,d=dx*dx+dz*dz;
            if(d<best){answer=p;best=d;}
        }
        return answer;
    }

    private static final class Trial {
        int frame;
        double px,pz;
        void clear(){frame=0;}
        void step(boolean blue,double x,double y,double z,List<Viewer> party,Consumer<String> emit){
            var who=closest(party,x,z,frame==0?6:10);
            if(who==null){clear();return;}
            if(frame>5)return; // repeat only on a fresh approach
            if(frame==0){
                px=who.x;pz=who.z;
                who.tip.accept(blue?"无伤演示 · 走双带中间，开西闸封印双带":"无伤演示 · 离开紫圈，开东闸封印追身涡");
            }
            if(blue){
                // The tower is on the west side. Sweep outwards across the open stone path.
                lanes(emit,x-2+frame*1.2,y,z,2,.82);
            }else if(frame<5){
                ring(emit,px,y,pz,Battle.Move.WHIRL.reach,frame*Math.PI/12);
            }else{
                // Pulse at the original position exactly 30 ticks after the lock.
                dust(emit,VIOLET,px,y+.42,pz,.65,.48,.65,24);
            }
            frame++;
        }
    }

    private static void lanes(Consumer<String> emit,double x,double y,double z,double gap,double width){
        dust(emit,TEAL,x,y,z-gap,width,.025,.065,12);
        dust(emit,TEAL,x,y,z+gap,width,.025,.065,12);
    }
    private static void ring(Consumer<String> emit,double x,double y,double z,double radius,double spin){
        for(int i=0;i<8;i++){
            double angle=spin+i*Math.PI/4;
            dust(emit,VIOLET,x+radius*Math.cos(angle),y,z+radius*Math.sin(angle),.055,.025,.055,2);
        }
    }
    private static String coord(double n){
        return BigDecimal.valueOf(Math.round(n*1000),3).toPlainString();
    }
    private static void dust(Consumer<String> emit,String color,double x,double y,double z,
                             double dx,double dy,double dz,int count){
        emit.accept("particle minecraft:dust "+color+" 1.45 "+coord(x)+" "+coord(y)+" "+coord(z)
                +" "+dx+" "+dy+" "+dz+" 0 "+count+" normal");
    }
}
