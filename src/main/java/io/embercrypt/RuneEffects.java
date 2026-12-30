package io.embercrypt;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import static io.embercrypt.Rune.*;
import static java.lang.Math.*;

/** Room-local effects. Store IDs and coordinates, never retain a world or its occupants. */
final class RuneEffects {
    final FormationEffects stars=new FormationEffects();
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
    private int room=-1,origin,node;
    private int count,strikes,core;
    private Skill element;
    private long expiry,nextSiphon;
    private void reset(){
        queue.clear();strikes=core=count=0;element=null;nextSiphon=0;
    }
    private void enter(Journey run){
        if(run.id()!=room||run.origin!=origin||run.node()!=node||run.phase()!=Journey.Phase.COMBAT){
            reset();
            room=run.id();origin=run.origin;node=run.node();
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
    void burst(ServerPlayer p,Journey run,Mob target,float power,Skill element){
        if(!valid(p,run))return;
        enter(run);
        add(new Effect(Kind.PULSE,p.m_284548_().m_46467_()+1,element,-1,power,Point.at(target),4));
    }
    // Shared by both equipped spells (including Iron projectiles) and landed weapon hits.
    // A pulse has no primary marker. Its splash, echoes and chained hits cannot trigger it again.
    private void thunder(long now,Kit k,Mob target){
        int power=4+2*RelicSet.STORM.level(k.relics);
        add(new Effect(Kind.PULSE,now+1,Skill.LIGHTNING,-1,power,Point.at(target),3));
    }
    void weaponHit(ServerPlayer p,Journey run,Kit k,Mob target){
        if(!k.has(Sigil.HUNTER)&&!k.has(Relics.CORE)||k.offer!=0||!valid(p,run))return;
        enter(run);
        if(k.has(Relics.CORE)&&++core>=2){
            core=0;thunder(p.m_284548_().m_46467_(),k,target);
        }
        if(k.has(Sigil.HUNTER)&&++strikes>=3){
            strikes=0;burst(p,run,target,Sigil.HUNTER.power(k),Skill.LIGHTNING);
        }
    }
    void step(ServerPlayer p,Journey run,float power){
        if(!valid(p,run))return;
        enter(run);
        add(new Effect(Kind.REPEAT,p.m_284548_().m_46467_()+4,Skill.SHOCK,-1,power,null,4));
    }
    /** One confirmed primary release. Child bolts never call this entry point. */
    void launch(ServerPlayer p,Journey run,int ranks,Skill skill,int target,float power,double radius){
        if(!valid(p,run)||skill==Skill.HEAL||!(power>0)||!Float.isFinite(power))return;
        enter(run);
        long tick=p.m_284548_().m_46467_();
        Kit k=Raid.of(p).kit;
        stars.release(p,run,k,target);
        boolean prism=k.has(Sigil.PRISM);
        int left=SPLIT.rank(ranks)+(prism?1:0);
        if(left>0){
            for(Mob m:Raid.guards(p,run.id(),Skill.RANGE)){
                if(m.m_19879_()==target||skill==Skill.SHOCK&&p.m_20280_(m)<=radius*radius)continue;
                add(new Effect(Kind.SPLINTER,tick+1,skill,m.m_19879_(),power*(prism?.75f:.55f),null,0));
                if(--left==0)break;
            }
        }
        for(int i=1;i<=ECHO.rank(ranks)+(k.has(Sigil.MIRROR)?1:0);i++)
            add(new Effect(Kind.REPEAT,tick+i*12,skill,target,power*.45f,null,radius));
    }
    /** Once per successful primary hit, not once per victim in the shock radius. */
    void impact(ServerPlayer p,Journey run,int ranks,Skill skill,Mob hit,float power){
        if(!valid(p,run)||skill==Skill.HEAL||!(power>0)||!Float.isFinite(power)
                ||!hit.m_19880_().contains("ec_guard_"+run.id())||hit.m_9236_()!=p.m_284548_()
                ||Moon.city(run.atlas())&&!Encounter.tagged(hit,run))return;
        enter(run);
        long now=p.m_284548_().m_46467_();
        int life=SIPHON.rank(ranks);
        if(life>0&&now>=nextSiphon&&p.m_21223_()<p.m_21233_()){
            p.m_5634_(life);nextSiphon=now+20;
        }
        Kit k=Raid.of(p).kit;
        if(k.has(Relics.THUNDER))thunder(now,k,hit);
        stars.impact(p,run,k,hit);
        stars.spellHit(p,run,k,skill,hit);
        // Chain lightning already spends its extra jumps in the projectile's own victim list.
        if(skill!=Skill.CHAIN)chain(p,run,skill,hit,power,CHAIN.rank(ranks)+(k.has(Sigil.ARC)?1:0));
        boolean star=k.has(Sigil.STAR);
        int rank=RESONANCE.rank(ranks)+(star?1:0);
        if(rank==0)return;
        if(now>=expiry){element=null;count=0;}
        boolean trigger=element!=null&&(star||element!=skill||count>=2);
        if(trigger){
            count=0;element=null;
            var point=Point.at(hit);
            ring(p,point,1.1,12);
            add(new Effect(Kind.PULSE,now+12*(1+ECHO.rank(ranks)+(k.has(Sigil.MIRROR)?1:0)),skill,hit.m_19879_(),
                    power*((30+30*rank)/100f),point,star?5:4));
        }else{
            element=skill;count++;expiry=now+160;
        }
    }
    // Both native formation entities and the standalone fallback enter here on their first real hit.
    void chain(ServerPlayer p,Journey run,Skill skill,Mob hit,float power,int hops){
        if(hops<=0||!valid(p,run)||!(power>0)||!Float.isFinite(power)
                ||!hit.m_19880_().contains("ec_guard_"+run.id())||hit.m_9236_()!=p.m_284548_()
                ||Moon.city(run.atlas())&&!Encounter.tagged(hit,run))return;
        enter(run);
        long now=p.m_284548_().m_46467_();
        int reach=Raid.of(p).kit.has(Sigil.ARC)?8:6;
        var pool=Raid.guards(p,run.id(),Skill.RANGE);
        pool.remove(hit);
        Mob from=hit;
        for(int i=0;i<hops;i++){
            Mob next=null;
            double nearest=reach*reach;
            for(Mob m:pool){
                double d=from.m_20280_(m);
                if(d<=nearest&&from.m_142582_(m)){nearest=d;next=m;}
            }
            if(next==null)break;
            // Leave a short visual gap between hops, even after an area shock.
            long wait=3+i*4;
            add(new Effect(Kind.ARC,now+wait,skill,next.m_19879_(),power*.6f,Point.at(from),reach));
            pool.remove(next);from=next;
        }
    }
    void tick(ServerPlayer p,Journey run,Kit kit,MagicSchool school){
        enter(run);
        stars.tick(p,run,kit,school);
        if(!valid(p,run)||kit.offer!=0){reset();return;}
        if(queue.isEmpty())return;
        long now=p.m_284548_().m_46467_();
        List<Effect> due=new ArrayList<>();
        queue.removeIf(e->{if(e.tick>now)return false;if(e.tick+3>=now)due.add(e);return true;});
        if(due.isEmpty()||p.f_36096_!=p.f_36095_)return;
        // Each impact gets its own damage event, even for the same element and tick.
        var pool=Raid.guards(p,run.id(),Skill.RANGE);
        for(Effect e:due){
            Mob target=null;
            for(Mob m:pool)if(m.m_6084_()&&m.m_19879_()==e.target){target=m;break;}
            if(e.kind==Kind.PULSE||e.kind==Kind.REPEAT&&e.skill==Skill.SHOCK){
                var center=e.kind==Kind.PULSE?(target==null?e.source:Point.at(target)):Point.at(p);
                ring(p,center,e.radius,24);
                for(Mob m:pool)if(m.m_6084_()&&center.distance(m)<=e.radius*e.radius)
                    m.m_6469_(Elements.source(p,e.skill),e.power);
            }else if(e.kind==Kind.ARC){
                if(target==null||e.source.distance(target)>e.radius*e.radius)continue;
                ray(p,e.source,Point.at(target));
                target.m_6469_(Elements.source(p,e.skill),e.power);
            }else{
                if(target==null&&e.kind==Kind.REPEAT)for(Mob m:pool)if(m.m_6084_()){target=m;break;}
                if(target==null)continue;
                if(e.skill.missile()){
                    if(school!=null)school.bolt(p,e.skill,target,e.power,run);
                }else{
                    ray(p,Point.at(p),Point.at(target));
                    target.m_6469_(Elements.source(p,e.skill),e.power);
                }
            }
        }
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
