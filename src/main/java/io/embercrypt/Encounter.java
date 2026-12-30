package io.embercrypt;

import io.embercrypt.Battle.*;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import static java.lang.Math.*;
import static io.embercrypt.Arena.*;

/**
 * One director per shared expedition, advanced once per server level tick.
 * Only numeric IDs and cast snapshots survive between ticks. No pending hit is saved.
 */
final class Encounter {
    private static final ResourceKey<DamageType> MOB_ATTACK=ResourceKey.m_135785_(
        Registries.f_268580_,new ResourceLocation("minecraft","mob_attack"));
    private static final class Actor {
        final Bestiary kind;
        final FoeMotion walk=new FoeMotion();
        int phase=1,index,casts,rest,wait,delay,remaining,strafe;
        int chilled,frozen;
        List<Cast> zones=List.of();
        Actor(Bestiary kind,int delay){this.kind=kind;this.delay=delay;}
    }
    private final Map<Integer,Actor> actors=new HashMap<>();
    private int room=-1,location,spacing;
    private Battle previous;
    private long lastTick=Long.MIN_VALUE;
    boolean exposed(Mob m){
        Actor actor=actors.get(m.m_19879_());
        return actor!=null&&actor.kind.leader()&&actor.rest>0&&m.m_6084_()
            &&m.m_19880_().contains("ec_guard_"+room)&&Bestiary.identify(m.m_19880_())==actor.kind;
    }
    void chill(Mob mob,int duration,boolean root){
        Actor actor=actors.get(mob.m_19879_());
        if(actor==null)return;
        actor.chilled=max(duration,actor.chilled);
        if(root&&!actor.kind.leader())actor.frozen=max(actor.frozen,12);
    }
    void reset(){
        actors.clear();room=-1;location=0;spacing=0;previous=null;lastTick=Long.MIN_VALUE;
    }
    static boolean onDeck(int room,boolean city,double x,double z){
        return city?abs(x)<9.5&&abs(z)<9.5:Arena.inCourt(room,x,z);
    }
    static boolean inCourt(Journey r,ServerPlayer p){
        if(r.inEndless()&&Passage.travelling(p))return false;
        double dy=p.m_20186_()-height(r.id())-1;
        return dy> -3.05&&dy<5.05
            &&onDeck(r.id(),Moon.city(r.atlas()),p.m_20185_()-r.x()-.5,p.m_20189_()-r.origin-r.z()-.5);
    }
    static boolean tagged(Mob m,Journey r){
        var tags=m.m_19880_();
        return tags.contains("ec_guard_"+r.id())&&tags.contains("ec_run_"+r.origin)
            &&(!Moon.city(r.atlas())||tags.contains("ec_node_"+r.node()));
    }
    void tick(ServerLevel level,Journey r,VaultWorld port){
        if(r.phase()!=Journey.Phase.COMBAT||r.pending()||!r.role().fight()||!EmberCrypt.vault(level)){
            if(room!=-1)reset();
            return;
        }
        if(room!=r.id()||location!=Battle.location(r)){reset();room=r.id();location=Battle.location(r);}
        long now=level.m_46467_();
        if(now==lastTick)return;
        if(lastTick!=Long.MIN_VALUE&&now!=lastTick+1){actors.clear();spacing=0;}
        lastTick=now;
        List<ServerPlayer> players=new ArrayList<>();
        for(var p:level.m_6907_()){
            if(p.m_284548_()==level&&Raid.valid(p)&&inCourt(r,p)&&!p.m_7500_())players.add(p);
        }
        // A lone creative player may rehearse the patterns. They never intercept a
        // survival player's targeting or receive any scripted hit.
        if(players.isEmpty())for(var p:level.m_6907_()){
            if(p.m_284548_()==level&&Raid.valid(p)&&inCourt(r,p)&&p.m_7500_())players.add(p);
        }
        if(players.isEmpty()){
            actors.clear();spacing=0;
            publish(level,new Battle(room,r.origin,location,-1,0,0,1,0,List.of()));
            return;
        }
        int x=r.x(),y=height(room)+1,z=r.origin+r.z();
        List<Mob> foes=new ArrayList<>();
        for(var m:level.m_45976_(Mob.class,new AABB(x-32,y-32,z-32,x+33,y+33,z+33))){
            if(m.m_9236_()==level&&m.m_6084_()&&tagged(m,r)&&Bestiary.identify(m.m_19880_())!=null)foes.add(m);
        }
        foes.sort(Comparator.comparingInt(Mob::m_19879_));
        // Older saves keep their vanilla combatants. Never summon another wave on load.
        if(foes.isEmpty()&&actors.isEmpty()&&previous==null)return;
        Set<Integer> present=new HashSet<>();
        List<Cast> warnings=new ArrayList<>(3);
        int leader=-1,hp=0,maxHp=0,phase=1,rest=0;
        if(spacing>0)spacing--;
        int order=0;
        for(var m:foes){
            int id=m.m_19879_();
            Bestiary kind=Bestiary.identify(m.m_19880_());
            int grace=12+order++*15;
            Actor a=actors.computeIfAbsent(id,key->new Actor(kind,grace));
            present.add(id);
            ServerPlayer nearest=null;
            double distance=Double.MAX_VALUE;
            boolean visible=false;
            for(var p:players){
                if(!p.m_6084_())continue;
                double d=m.m_20280_(p);
                boolean sight=m.m_142582_(p);
                if(nearest==null||sight&&!visible||sight==visible&&d<distance){
                    nearest=p;distance=d;visible=sight;
                }
            }
            if(nearest==null)continue;
            // Hall enemies stagger their attacks and never hide a third overlapping warning.
            step(level,r,port,m,a,nearest,players,visible);
            if(r.phase()!=Journey.Phase.COMBAT)return;
            if(!m.m_6084_())continue;
            for(Cast c:a.zones)warnings.add(c.countdown(a.remaining));
            if(kind.leader()){
                leader=kind.ordinal();hp=Endless.display(r,m,m.m_21223_());maxHp=Endless.display(r,m,m.m_21233_());
                phase=a.phase;rest=a.rest;
            }
        }
        actors.keySet().retainAll(present);
        publish(level,new Battle(room,r.origin,location,leader,hp,maxHp,phase,rest,warnings));
    }
    private void publish(ServerLevel level,Battle next){
        if(!next.equals(previous)||lastTick%12==0)
            for(var player:level.m_6907_())VaultNet.warn(player,next);
        previous=next;
    }
    Battle view(){return previous;}

    private void step(ServerLevel level,Journey r,VaultWorld port,Mob m,Actor a,ServerPlayer p,
                      List<ServerPlayer> players,boolean visible){
        Bestiary kind=a.kind;
        boolean locked=!a.zones.isEmpty();
        double speed=locked||a.rest>0?0:kind.speed*(1+.09*(a.phase-1));
        if(a.frozen>0){speed=0;a.frozen--;}
        if(a.chilled>0){speed*=kind.leader()?.78:.58;a.chilled--;}
        // Skirmishers take a short lateral step only after the full punish window.
        boolean reposition=a.strafe>0&&!locked&&a.rest==0;
        int direction=reposition?((a.index&1)==0?1:-1):0;
        a.walk.tick(level,r,m,p,speed,kind.stop,kind.wide(),direction);
        if(locked){
            if(--a.remaining>0){
                if(a.remaining%7==0||a.remaining==3)outline(level,a.zones,height(room)+1,false);
                return;
            }
            strike(level,r,port,m,a,players);
            a.rest=a.zones.get(0).move().rest-2*(a.phase-1);
            if(kind.skirmish())a.strafe=9;
            a.zones=List.of();
            return;
        }
        int next=kind.phase(m.m_21223_(),m.m_21233_());
        if(next>a.phase){
            a.phase=next;a.index=0;a.wait=0;
            a.delay=max(a.delay,8);
            port.cue(m,"block.beacon.activate",.78);
        }
        double dx=p.m_20185_()-m.m_20185_(),dz=p.m_20189_()-m.m_20189_(),d=hypot(dx,dz);
        float yaw=(float)toDegrees(atan2(-dx,dz));
        m.m_146922_(yaw);m.m_5616_(yaw);
        if(a.rest>0){a.rest--;return;}
        if(reposition){a.strafe--;return;}
        if(a.delay>0){a.delay--;return;}
        if(!visible||!m.m_142582_(p)||spacing>0)return;
        // Count committed attacks, not attempts. A phase change must not postpone the third cast.
        boolean surge=(kind==Bestiary.LUNAR||r.modern()&&kind.rank==Bestiary.Rank.BOSS&&r.node()==Moon.BOSS)&&Moon.city(r.atlas())&&Moon.gates(r.visited())==1&&a.casts%3==2;
        Move move=surge?Move.SURGE:kind.pattern(a.phase,a.index,false);
        boolean selfArea=move==Move.QUAKE||move==Move.HAMMER||move==Move.WARD;
        boolean far=d>move.reach-.2;
        boolean placedOnTarget=switch(move){
            case CINDERS,RIPPLE,BRINE,LOOM,PRISM,SURGE -> true;
            default -> false;
        };
        if(!placedOnTarget&&far&&(move.shape==Shape.CONE||move.shape==Shape.LANE||selfArea||move.shape==Shape.RING)){
            // Walk in first. Keep a ranged answer for tight corners a large body cannot enter.
            if(++a.wait<14)return;
            move=kind.pursuit();
            if(move.shape==Shape.LANE&&d>move.reach-.2)move=Move.BOLT;
        }
        int active=0,footprints=0;
        for(var b:actors.values())if(!b.zones.isEmpty()){
            if(kind.leader()||b.kind.leader()||++active>=2)return;
            footprints+=b.zones.size();
        }
        double x=m.m_20185_(),z=m.m_20189_(),tx=p.m_20185_(),tz=p.m_20189_();
        if(move==Move.SURGE){
            // The unopened gate sends water across the court. The lane follows the masonry,
            // even if the boss or the nearest player is off-centre.
            var gate=r.atlas().node(Moon.first(r.visited())==Moon.WEST?Moon.EAST:Moon.WEST);
            x=gate.x()+.5;z=r.origin+gate.z()+.5;
            tx=r.x()+.5;tz=r.origin+r.z()+.5;
        }
        var planned=Patterns.lock(m.m_19879_(),move,x,z,tx,tz,a.phase,a.index);
        if(footprints+planned.size()>3)return;
        a.wait=0;a.index++;a.casts++;
        a.zones=planned;
        a.remaining=a.zones.get(0).total();
        spacing=15;
        port.cue(m,"block.note_block.bell",a.phase==1?.8:1.12);
        outline(level,a.zones,height(room)+1,false);
    }
    private static void strike(ServerLevel level,Journey r,VaultWorld port,Mob m,Actor a,List<ServerPlayer> players){
        if(!m.m_6084_()||!tagged(m,r)||r.phase()!=Journey.Phase.COMBAT)return;
        m.m_21011_(InteractionHand.MAIN_HAND,true);
        port.cue(m,"entity.player.attack.sweep",a.kind.leader()?.72:1.12);
        outline(level,a.zones,height(r.id())+1,true);
        float amount=a.zones.get(0).move().damage+r.id()/3*.38f+(a.phase-1)*.35f;
        for(var player:players){
            if(!m.m_6084_()||!Raid.valid(player)||player.m_7500_()||player.m_284548_()!=level||
                !inCourt(r,player)||!m.m_142582_(player))continue;
            // Each attack is a single hit, including the centre of overlapping lanes.
            for(var cast:a.zones)if(cast.contains(player.m_20185_(),player.m_20189_())){
                var source=new DamageSource(level.m_9598_().m_175515_(Registries.f_268580_).m_246971_(MOB_ATTACK),m);
                var style=r.modern()?Raid.of(player).dive.style:null;
                float scaled=style==null?amount:style.defend(amount);
                boolean landed=scaled<=0||player.m_6469_(source,scaled);
                if(r.phase()!=Journey.Phase.COMBAT)return;
                if(landed&&style!=null&&Raid.valid(player))style.retaliate(player,r,m);
                break;
            }
        }
    }

    // A sparse world-space outline also works when the orthographic camera is disabled.
    private static void outline(ServerLevel level,List<Cast> zones,int deck,boolean hit){
        int n=zones.size()==1||zones.get(0).move()==Move.SURGE?24:12;
        for(Cast c:zones){
            Move m=c.move();
            double r=m.reach,w=m.width;
            for(int i=0;i<n;i++){
                double t=(double)i/n,angle=t*2*PI,u,v;
                switch(m.shape){
                    case RING -> {
                        double radius=(i&1)==0?r:w;
                        u=cos(angle)*radius;v=sin(angle)*radius;
                    }
                    case LANE -> {u=(i/2+.5)*2*r/n;v=(i&1)==0?w:-w;}
                    case CROSS -> {
                        double d=((i/4+.5)*8/n-1)*r,side=(i&1)==0?w:-w;
                        u=(i&2)==0?d:side;v=(i&2)==0?side:d;
                    }
                    case CONE -> {
                        double a=i<n/2?2*w*(2*t-.5):(i%2==0?-w:w);
                        double radius=i<n/2?r:(i/2-n/4+.5)*4*r/n;
                        u=cos(a)*radius;v=sin(a)*radius;
                    }
                    default -> {u=cos(angle)*r;v=sin(angle)*r;}
                }
                double x=c.x()+u*c.dx()-v*c.dz(),z=c.z()+u*c.dz()+v*c.dx();
                var floor=Ground.read(level,(int)floor(x),deck-1,(int)floor(z));
                if(floor.walkable())level.m_8767_(hit?ParticleTypes.f_123797_:ParticleTypes.f_123744_,
                    x,deck+floor.rise()+.14,z,1,.01,.01,.01,hit?.06:0);
            }
        }
    }
}
