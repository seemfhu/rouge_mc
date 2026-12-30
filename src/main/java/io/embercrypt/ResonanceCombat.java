package io.embercrypt;

import io.embercrypt.api.ActionFXBridge;
import io.embercrypt.api.ActionFXBridge.Kind;
import io.embercrypt.FormationEffects.Missile;
import io.embercrypt.FormationEffects.Point;
import io.embercrypt.FormationEffects.Shot;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import static io.embercrypt.Resonance.*;
import static java.lang.Math.*;

/** One instance per diver. Reactions are terminal. Delayed areas hold the old
 * coordinates and re-test the current victims rather than following a marked mob. */
final class ResonanceCombat {
    private final Blessings build;
    private final Awakening attacks;
    private int clock,visuals,room=-1,origin,node;
    private Weapon weapon;
    private final EnumMap<Kind,Integer> nextVisual=new EnumMap<>(Kind.class);
    private final EnumMap<Resonance,Integer> ready=new EnumMap<>(Resonance.class);
    private final EnumMap<Resonance,Integer> triggers=new EnumMap<>(Resonance.class);
    private final ArrayDeque<Wave> pending=new ArrayDeque<>();
    private final Map<Mob,Marks> marks=new IdentityHashMap<>();
    private static final class Marks {
        int fire=-100,ice=-100,thunder=-100;
    }
    private int nextNova;
    private record Wave(int due,Kind kind,Zone zone,Skill element,float power,Mob target){}
    record Zone(double x,double y,double z,double dx,double dz,double radius,double width){
        static Zone aim(Entity from,Entity to,double radius,double width){
            double dx=to.m_20185_()-from.m_20185_(),dz=to.m_20189_()-from.m_20189_();
            double len=hypot(dx,dz);
            return new Zone(from.m_20185_(),from.m_20186_(),from.m_20189_(),
                    len<.001?1:dx/len,len<.001?0:dz/len,radius,width);
        }
        static Zone at(Entity m,double radius){return aim(m,m,radius,0);}
        boolean contains(Mob m){
            double u=m.m_20185_()-x,v=m.m_20189_()-z,h=m.m_20186_()-y;
            if(width==0)return u*u+v*v+h*h<=radius*radius;
            double f=u*dx+v*dz;
            return abs(h)<=3&&f>=0&&f<=radius&&abs(u*dz-v*dx)<width;
        }
    }
    ResonanceCombat(Blessings b,Awakening attacks){build=b;this.attacks=attacks;}
    void reset(){
        marks.clear();ready.clear();pending.clear();nextVisual.clear();
        clock=nextNova=visuals=0;room=-1;
    }
    boolean stale(Journey r){
        return room!=-1&&(room!=r.id()||origin!=r.origin||node!=r.node()||weapon!=build.weapon());
    }
    void tick(ServerPlayer p,Journey r){
        room=r.id();origin=r.origin;node=r.node();weapon=build.weapon();
        clock++;visuals=0;
        marks.entrySet().removeIf(e->{
            var v=e.getValue();
            return !e.getKey().m_6084_()||clock-max(v.fire,max(v.ice,v.thunder))>12;
        });
        for(int i=pending.size();i>0;i--){
            var wave=pending.removeFirst();
            if(wave.due>clock){pending.addLast(wave);continue;}
            if(!Encounter.inCourt(r,p))continue;
            if(wave.target!=null){
                if(Awakening.valid(p,r,wave.target))
                    shoot(p,r,wave.target,Missile.FLAME,wave.power,2.75f);
                continue;
            }
            paint(p,wave.kind,wave.zone);
            for(var m:Raid.guards(p,r.id(),18)){
                if(!wave.zone.contains(m)||!attacks.hit(p,r,m,wave.element,wave.power))continue;
                if(wave.kind==Kind.STEAM||wave.kind==Kind.FROST_STORM)
                    r.encounter.chill(m,30,wave.kind==Kind.FROST_STORM);
            }
        }
    }
    String report(){
        var pairs=new StringJoiner("、");
        for(var pair:Resonance.values())if(pair.active(build))
            pairs.add(pair.title+" "+triggers.getOrDefault(pair,0));
        return "本局共鸣触发 · "+(pairs.length()==0?"尚未配对":pairs);
    }
    boolean trigger(Resonance pair,int cooldown){
        if(!pair.active(build)||clock<ready.getOrDefault(pair,0))return false;
        ready.put(pair,clock+cooldown);
        triggers.merge(pair,1,Integer::sum);
        return true;
    }
    // Budget only visual accents. Do not affect the server's strike, cooldown or crit.
    void paint(ServerPlayer p,Kind kind,Zone a){
        if(visuals>=5||clock<nextVisual.getOrDefault(kind,0))return;
        visuals++;
        int gap=switch(kind){
            case SIPHON,SUNDER,VOLLEY,NOVA,SWEEP -> 6;
            case BLAST,PYRE -> 3;
            default -> 1;
        };
        nextVisual.put(kind,clock+gap);
        SpellFlash.resonance(p,kind,a);
        ResonanceFX.play(p,kind,a.x,a.y,a.z,a.dx,a.dz,a.radius);
        ActionFXBridge.emit(kind,p.m_19879_(),a.x,a.y,a.z,a.dx,0,a.dz,a.radius);
    }
    void later(int delay,Kind kind,Zone zone,Skill element,float power){
        if(pending.size()<24)pending.addLast(new Wave(clock+delay,kind,zone,element,power,null));
    }
    // Each pair needs two actual hits on this victim, in either order. Neither
    // an attempted cast nor a secondary area/bolt supplies another ingredient.
    void landed(Mob m,Skill element){
        if(element==Skill.ARCANE){
            if(build.rank(Blessings.Card.NOVA)>0&&clock>=nextNova){
                nextNova=clock+8;
                later(1,Kind.NOVA,Zone.at(m,2.5),Skill.ARCANE,3);
            }
            return;
        }
        if(element!=Skill.ICE&&element!=Skill.FIRE&&element!=Skill.LIGHTNING)return;
        var a=marks.computeIfAbsent(m,k->new Marks());
        if(element==Skill.FIRE)a.fire=clock;
        if(element==Skill.ICE)a.ice=clock;
        if(element==Skill.LIGHTNING)a.thunder=clock;
        if(element!=Skill.LIGHTNING&&clock-min(a.fire,a.ice)<=12&&trigger(STEAM,20))
            later(1,Kind.STEAM,Zone.at(m,3),Skill.FIRE,5);
        if(element!=Skill.FIRE&&clock-min(a.ice,a.thunder)<=12&&trigger(WHITEOUT,20))
            later(2,Kind.FROST_STORM,Zone.at(m,3.5),Skill.ICE,4);
        if(element!=Skill.ICE&&clock-min(a.fire,a.thunder)<=12&&trigger(OVERLOAD,20)&&pending.size()<24)
            pending.addLast(new Wave(clock+1,Kind.OVERLOAD,Zone.at(m,2.75),Skill.FIRE,6,m));
    }
    void shoot(ServerPlayer p,Journey r,Mob m,Missile missile,float damage,float radius){
        if(!Awakening.valid(p,r,m))return;
        boolean drop=missile==Missile.FLAME||missile==Missile.COMET||missile==Missile.ARROW;
        Point aim=Point.center(m);
        Point from=drop?new Point(aim.x()-1.25,aim.y()+5.5,aim.z()+.8):Point.center(p);
        double dx=aim.x()-from.x(),dy=aim.y()-from.y(),dz=aim.z()-from.z();
        if(dx*dx+dy*dy+dz*dz<1e-6)dy=-.1;
        double speed=missile.speed/sqrt(dx*dx+dy*dy+dz*dz);
        var s=new Shot(missile,from,dx*speed,dy*speed,dz*speed,damage,true,0,radius,
            drop||missile==Missile.SEEKER,0,0,null);
        if(attacks.support(p,r,m,s))return;
        // An unavailable optional spell has one local substitute. A refused
        // insertion, including the projectile budget, may never be replayed.
        if(drop&&radius>0){
            later(3,missile==Missile.FLAME?Kind.OVERLOAD:Kind.NOVA,Zone.at(m,radius),missile.element,damage);
        }else if(missile==Missile.BLADE){
            later(2,Kind.RETURN,Zone.aim(p,m,7,1.6),Skill.BLOOD,damage);
        }else{
            Kind impact=switch(missile){
                case LANCE_BOLT -> Kind.FROST_STORM;
                case THORN -> Kind.SIPHON;
                case LIGHT -> Kind.PULSE;
                default -> Kind.NOVA;
            };
            paint(p,impact,Zone.at(m,1));
            attacks.hit(p,r,m,missile.element,damage);
        }
    }
}
