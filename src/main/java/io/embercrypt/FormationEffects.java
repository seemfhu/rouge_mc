package io.embercrypt;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import static io.embercrypt.Formation.*;
import static java.lang.Math.*;

/** Server-only triggers. Keep positions and IDs in the queue, never world or player references. */
final class FormationEffects {
    enum Missile {
        COMET("starfall",Skill.ARCANE,1.45,6),
        ARROW("arrow_volley",Skill.ARCANE,1.85,1.6f),
        LANCE_BOLT("lightning_lance",Skill.LIGHTNING,2.25,8),
        BLADE("blood_slash",Skill.BLOOD,1.2,4),
        THORN("blood_needles",Skill.BLOOD,1.8,2.5f),
        SEEKER("magic_arrow",Skill.ARCANE,1.65,4),
        ICE("icicle",Skill.ICE,1.45,2.5f),
        LIGHT("guiding_bolt",Skill.HOLY,1.15,4.5f),
        CHAIN("chain_lightning",Skill.LIGHTNING,0,4),
        SKULL("wither_skull",Skill.ARCANE,1.05,5),
        ORB("ball_lightning",Skill.LIGHTNING,.85,2.5f);
        final String path;
        final Skill element;
        final double speed;
        final float power;
        Missile(String path,Skill element,double speed,float power){
            this.path=path;this.element=element;this.speed=speed;this.power=power;
        }
    }
    record Point(double x,double y,double z){
        static Point center(Entity e){
            return new Point(e.m_20185_(),(e.m_20186_()+e.m_20188_())*.5,e.m_20189_());
        }
    }
    record Shot(Missile type,Point from,double vx,double vy,double vz,float damage){}
    private record Order(Missile type,long tick,int target,int lane,Point source){}
    private final ArrayList<Order> queue=new ArrayList<>();
    private int room=-1,origin,hits;
    private long nextLance,nextDawn,nextStar,nextWings,nextHunt,scan;
    private void reset(){
        queue.clear();hits=0;room=-1;
        nextLance=nextDawn=nextStar=nextWings=nextHunt=scan=Long.MIN_VALUE;
    }
    private boolean active(ServerPlayer p,Journey run,Kit k){
        if(k.formations==0||k.offer!=0||run.phase()!=Journey.Phase.COMBAT||!Raid.valid(p)){
            if(room!=-1)reset();
            return false;
        }
        if(room!=run.id()||origin!=run.origin){
            reset();room=run.id();origin=run.origin;
        }
        return true;
    }
    int pending(){return queue.size();}
    private void queue(Missile type,long at,int target,int lane,Point source){
        if(queue.size()<24)queue.add(new Order(type,at,target,lane,source));
    }
    private void volley(Formation f,Missile type,Kit k,long start,int interval,int target,Point from){
        int rank=f.rank(k.formations);
        if(rank==0)return;
        for(int i=0;i<f.amount(rank);i++)queue(type,start+i*interval,target,i,from);
    }
    void release(ServerPlayer p,Journey run,Kit k,int target){
        if(WINGS.rank(k.formations)==0||!active(p,run,k))return;
        long now=p.m_284548_().m_46467_();
        if(now<nextWings)return;
        nextWings=now+40;
        volley(WINGS,Missile.ICE,k,now+1,1,target,null);
    }
    void impact(ServerPlayer p,Journey run,Kit k,Mob mob){
        if(STAR.rank(k.formations)==0||!active(p,run,k))return;
        long now=p.m_284548_().m_46467_();
        if(now<nextStar)return;
        nextStar=now+40;
        volley(STAR,Missile.COMET,k,now+1,4,mob.m_19879_(),null);
    }
    void strike(ServerPlayer p,Journey run,Kit k,Mob mob){
        if((NEEDLE.rank(k.formations)==0&&RAIN.rank(k.formations)==0)||!active(p,run,k))return;
        long now=p.m_284548_().m_46467_();
        int id=mob.m_19879_();
        hits=hits%6+1;
        if(hits%2==0){
            volley(RAIN,Missile.ARROW,k,now+1,2,id,null);
            if(RAIN.linked(k.formations))queue(Missile.COMET,now+5,id,1,null);
        }
        if(hits%3==0){
            volley(NEEDLE,Missile.THORN,k,now+1,2,id,null);
            if(NEEDLE.linked(k.formations))queue(Missile.SKULL,now+5,id,0,null);
        }
    }
    void dash(ServerPlayer p,Journey run,Kit k){
        if(SLASH.rank(k.formations)==0||!active(p,run,k))return;
        long now=p.m_284548_().m_46467_();
        volley(SLASH,Missile.BLADE,k,now+3,3,-1,null);
        if(SLASH.linked(k.formations))queue(Missile.CHAIN,now+4,-1,0,null);
    }
    void kill(ServerPlayer p,Journey run,Kit k,Mob mob){
        if(HUNT.rank(k.formations)==0||!active(p,run,k))return;
        long now=p.m_284548_().m_46467_();
        if(now<nextHunt)return;
        nextHunt=now+10;
        volley(HUNT,Missile.SEEKER,k,now+2,2,mob.m_19879_(),Point.center(mob));
    }
    private static Mob target(Order o,List<Mob> pool){
        if(o.type==Missile.SEEKER||o.type==Missile.BLADE){
            int count=0;
            for(Mob m:pool)if(m.m_6084_()&&m.m_19879_()!=o.target)count++;
            if(count==0)return null;
            int slot=o.lane%count;
            for(Mob m:pool)if(m.m_6084_()&&m.m_19879_()!=o.target&&slot--==0)return m;
            return null;
        }
        Mob nearest=null;
        for(Mob m:pool)if(m.m_6084_()){
            if(m.m_19879_()==o.target)return m;
            if(nearest==null)nearest=m;
        }
        return nearest;
    }
    private static Shot aim(ServerPlayer p,Journey run,Kit k,Order o,Mob mob){
        Point to=Point.center(mob);
        double x=p.m_20185_(),y=p.m_20188_()-.14,z=p.m_20189_();
        int i=o.lane;
        double dx=to.x-x,dz=to.z-z,r=max(.01,hypot(dx,dz));
        double side=(i%2==0?1:-1)*(.7+.32*(i/2));
        switch(o.type){
            case COMET,ARROW -> {
                boolean star=o.type==Missile.COMET;
                double a=i*2.4+(star?1.3:0),spread=star?1.85:1.1;
                x=to.x+cos(a)*spread;z=to.z+sin(a)*spread;
                y=to.y+(star?6:4.5);
            }
            case SEEKER -> {x=o.source.x;y=o.source.y+.3;z=o.source.z;}
            case LIGHT,THORN,ICE -> {
                x-=dz/r*side;z+=dx/r*side;
                y+=o.type==Missile.LIGHT?1.15+.24*i:o.type==Missile.ICE?.5+.2*i:.1;
            }
            case SKULL -> y+=.66;
            case BLADE -> y=p.m_20186_()+.95;
            default -> {}
        }
        dx=to.x-x;dz=to.z-z;
        double dy=to.y-y,length=sqrt(dx*dx+dy*dy+dz*dz);
        if(length<.01){y+=.5;dy=to.y-y;length=sqrt(dx*dx+dy*dy+dz*dz);}
        double v=o.type.speed/length;
        float power=o.type.power*(1+.075f*(run.id()/3)+.08f*min(6,k.rankBonus()));
        return new Shot(o.type,new Point(x,y,z),dx*v,dy*v,dz*v,power);
    }
    void tick(ServerPlayer p,Journey run,Kit k,MagicSchool school){
        if(!active(p,run,k))return;
        if(p.f_36096_!=p.f_36095_){queue.clear();return;}
        long now=p.m_284548_().m_46467_();
        int lance=LANCE.rank(k.formations);
        boolean spear=lance>0&&now>=nextLance,light=DAWN.rank(k.formations)>0&&now>=nextDawn;
        boolean seek=(spear||light)&&now>=scan;
        if(!seek&&(queue.isEmpty()||queue.stream().noneMatch(o->o.tick<=now)))return;
        var pool=Raid.guards(p,room,Skill.RANGE);
        if(pool.isEmpty()){queue.removeIf(o->o.tick<=now);scan=now+5;return;}
        if(seek&&spear){
            nextLance=now+20L*LANCE.amount(lance);
            queue(Missile.LANCE_BOLT,now,pool.get(pool.size()-1).m_19879_(),0,null);
        }
        if(seek&&light){
            nextDawn=now+80;
            int id=pool.stream().min(Comparator.comparingDouble(Mob::m_21223_)).orElseThrow().m_19879_();
            volley(DAWN,Missile.LIGHT,k,now,3,id,null);
            if(DAWN.linked(k.formations))queue(Missile.ORB,now+4,id,0,null);
        }
        // Drain before applying damage. Death hooks are allowed to enqueue a later volley.
        var due=new ArrayList<Order>(4);
        queue.removeIf(o->{
            if(o.tick>now)return false;
            if(o.tick+4<now)return true;
            if(due.size()==4)return false;
            due.add(o);return true;
        });
        for(Order o:due){
            Mob victim=target(o,pool);
            if(victim==null)continue;
            Shot shot=aim(p,run,k,o,victim);
            if(school==null||!school.conjure(p,run,victim,shot))fallback(p,pool,victim,shot);
        }
    }
    private static void fallback(ServerPlayer p,List<Mob> pool,Mob victim,Shot shot){
        Point a=shot.from,b=Point.center(victim);
        for(int i=0;i<9;i++){
            double t=(i+1)/9d;
            p.m_284548_().m_8767_(shot.type.element==Skill.BLOOD?ParticleTypes.f_123797_:ParticleTypes.f_175830_,
                a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t,2,.05,.05,.05,.01);
        }
        victim.m_6469_(Elements.source(p,shot.type.element),shot.damage);
        boolean chain=shot.type==Missile.CHAIN;
        if(!chain&&shot.type!=Missile.COMET&&shot.type!=Missile.SKULL)return;
        int left=chain?2:4;
        for(Mob other:pool)if(other!=victim&&other.m_6084_()&&victim.m_20280_(other)<=(chain?25:6.25)){
            other.m_6469_(Elements.source(p,shot.type.element),shot.damage*(chain?1f:.75f));
            if(--left==0)break;
        }
    }
}
