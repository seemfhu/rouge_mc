package io.embercrypt;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import static io.embercrypt.Rune.*;
import static java.lang.Math.*;

/** Room-local effects. Store IDs and coordinates, never retain a world or its occupants. */
final class RuneEffects {
    private enum Kind { SPLINTER, REPEAT, ARC, PULSE }
    private record Point(double x,double y,double z){
        static Point at(Entity e){return new Point(e.m_20185_(),(e.m_20186_()+e.m_20188_())*.5,e.m_20189_());}
        double distance(Mob m){
            var b=at(m);double dx=x-b.x,dy=y-b.y,dz=z-b.z;
            return dx*dx+dy*dy+dz*dz;
        }
    }
    private record Effect(Kind kind,long tick,Skill skill,int target,float power,Point source,double radius){}
    private final List<Effect> queue=new ArrayList<>();
    private int room=-1,origin;
    private int count;
    private Skill element;
    private long expiry;
    private void enter(Journey run){
        if(run.id()!=room||run.origin!=origin||run.phase()!=Journey.Phase.COMBAT){
            queue.clear();count=0;element=null;
            room=run.id();origin=run.origin;
        }
    }
    int meter(long now){
        if(element==null||now>=expiry)return 0;
        return (element.ordinal()+1)*100+count*10+(int)((expiry-now+19)/20);
    }
    int pending(){return queue.size();}
    private void add(Effect e){if(queue.size()<36)queue.add(e);}
    private static boolean valid(ServerPlayer p,Journey run){
        return run.phase()==Journey.Phase.COMBAT&&Raid.valid(p);
    }
    /** One confirmed primary release. Child bolts never call this entry point. */
    void launch(ServerPlayer p,Journey run,int ranks,Skill skill,int target,float power,double radius){
        if(!valid(p,run)||skill==Skill.HEAL||!(power>0)||!Float.isFinite(power))return;
        enter(run);
        long tick=p.m_284548_().m_46467_();
        int left=SPLIT.rank(ranks);
        if(left>0){
            for(Mob m:Raid.guards(p,run.id(),Skill.RANGE)){
                if(m.m_19879_()==target||skill==Skill.SHOCK&&p.m_20280_(m)<=radius*radius)continue;
                add(new Effect(Kind.SPLINTER,tick+1,skill,m.m_19879_(),power*.55f,null,0));
                if(--left==0)break;
            }
        }
        for(int i=1;i<=ECHO.rank(ranks);i++)
            add(new Effect(Kind.REPEAT,tick+i*12,skill,target,power*.45f,null,radius));
    }
    /** Once per successful primary hit, not once per victim in the shock radius. */
    void impact(ServerPlayer p,Journey run,int ranks,Skill skill,Mob hit,float power){
        if(!valid(p,run)||skill==Skill.HEAL||!(power>0)||!Float.isFinite(power)
                ||!hit.m_19880_().contains("ec_guard_"+run.id())||hit.m_9236_()!=p.m_284548_())return;
        enter(run);
        long now=p.m_284548_().m_46467_();
        int life=SIPHON.rank(ranks);
        if(life>0&&p.m_21223_()<p.m_21233_())p.m_5634_(life);
        int hops=CHAIN.rank(ranks);
        if(hops>0){
            var pool=Raid.guards(p,run.id(),Skill.RANGE);
            pool.remove(hit);
            Mob from=hit;
            for(int i=0;i<hops;i++){
                Mob next=null;
                double nearest=36;
                for(Mob m:pool){
                    double d=from.m_20280_(m);
                    if(d<=nearest&&from.m_142582_(m)){nearest=d;next=m;}
                }
                if(next==null)break;
                // A shock may have already damaged the same guard. Let its hurt window expire.
                long wait=(skill==Skill.SHOCK?12:3)+i*4;
                add(new Effect(Kind.ARC,now+wait,skill,next.m_19879_(),power*.6f,Point.at(from),6));
                pool.remove(next);from=next;
            }
        }
        int rank=RESONANCE.rank(ranks);
        if(rank==0)return;
        if(now>=expiry){element=null;count=0;}
        boolean trigger=element!=null&&(element!=skill||count>=2);
        if(trigger){
            count=0;element=null;
            var point=Point.at(hit);
            ring(p,point,1.1,12);
            add(new Effect(Kind.PULSE,now+12*(1+ECHO.rank(ranks)),skill,hit.m_19879_(),
                    power*((30+30*rank)/100f),point,4));
        }else{
            element=skill;count++;expiry=now+160;
        }
    }
    void tick(ServerPlayer p,Journey run,Kit kit,MagicSchool school){
        enter(run);
        if(!valid(p,run)||kit.offer!=0){queue.clear();count=0;element=null;return;}
        if(queue.isEmpty())return;
        long now=p.m_284548_().m_46467_();
        List<Effect> due=new ArrayList<>();
        queue.removeIf(e->{if(e.tick>now)return false;if(e.tick+3>=now)due.add(e);return true;});
        if(due.isEmpty()||p.f_36096_!=p.f_36095_)return;
        // Same-tick area effects share a single damage call to respect vanilla invulnerability.
        record Hit(Mob mob,Skill element){}
        Map<Hit,Float> damage=new LinkedHashMap<>();
        var pool=Raid.guards(p,run.id(),Skill.RANGE);
        for(Effect e:due){
            Mob target=null;
            for(Mob m:pool)if(m.m_19879_()==e.target){target=m;break;}
            if(e.kind==Kind.PULSE||e.kind==Kind.REPEAT&&e.skill==Skill.SHOCK){
                var center=e.kind==Kind.PULSE?(target==null?e.source:Point.at(target)):Point.at(p);
                ring(p,center,e.radius,24);
                for(Mob m:pool)if(center.distance(m)<=e.radius*e.radius)damage.merge(new Hit(m,e.skill),e.power,Float::sum);
            }else if(e.kind==Kind.ARC){
                if(target==null||e.source.distance(target)>e.radius*e.radius)continue;
                ray(p,e.source,Point.at(target));damage.merge(new Hit(target,e.skill),e.power,Float::sum);
            }else{
                if(target==null&&e.kind==Kind.REPEAT&&!pool.isEmpty())target=pool.get(0);
                if(target==null)continue;
                if(e.skill.missile()){
                    if(school!=null)school.bolt(p,e.skill,target,e.power,run);
                }else{
                    ray(p,Point.at(p),Point.at(target));damage.merge(new Hit(target,e.skill),e.power,Float::sum);
                }
            }
        }
        damage.forEach((hit,amount)->{
            if(hit.mob.m_6084_())hit.mob.m_6469_(Elements.source(p,hit.element),amount);
        });
    }
    private static void ray(ServerPlayer p,Point a,Point b){
        for(int i=1;i<=12;i++){
            double t=i/12d;
            p.m_284548_().m_8767_(ParticleTypes.f_175830_,a.x+(b.x-a.x)*t,
                a.y+(b.y-a.y)*t+.28*sin(PI*t),a.z+(b.z-a.z)*t,2,.05,.08,.05,.01);
        }
    }
    private static void ring(ServerPlayer p,Point q,double r,int n){
        for(int i=0;i<n;i++){
            double t=i*2*PI/n;
            p.m_284548_().m_8767_(ParticleTypes.f_123810_,q.x+cos(t)*r,q.y,q.z+sin(t)*r,2,.04,.18,.04,.025);
        }
    }
}
