package io.embercrypt;

import io.embercrypt.api.ActionFXBridge.Kind;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import static java.lang.Math.*;

/**
 * One combat clock per player. The room already supplied a bounded set of visible
 * guards. Never sweep the level for targets or spawn a persistent entity for a
 * spark. Flights, pulses and fields have no meaning outside their original court.
 * All damage, including DoTs, travels through the dungeon's player-owned,
 * elemental damage pipeline, which applies the real crit roll and combat rules.
 */
public final class FireCombat {
    private FireCombat(){}
    static int streak(FireBuild b){
        return b.form==1&&b.combatCache instanceof State s&&s.casting==1?s.streak:0;
    }
    public static void tick(ServerPlayer p,FireBuild b,FireMana mana,List<Mob> guards){
        Journey run=EmberCrypt.current(p.m_284548_());
        if(run==null||run.phase()!=Journey.Phase.COMBAT||!Encounter.inCourt(run,p)||!Raid.valid(p)){
            clear(p,b);
            return;
        }
        State state=b.combatCache instanceof State s?s:null;
        if(state==null||!state.matches(run,b)){
            if(state!=null)clear(p,b);
            state=new State(p,run,b);
            b.combatCache=state;
        }
        new Frame(p,run,b,mana,state,guards).step();
    }

    public static void clear(ServerPlayer p,FireBuild b){
        FireCasting.update(p,0);
        if(b.combatCache instanceof State s)s.marks.forEach((m,e)->e.restore(m,s.armorId));
        b.combatCache=null;
        b.charge=0;
        // Low-mana hysteresis belongs to the build, not to a room. It is
        // released by the first tick at or above the threshold.
    }

    private static final class State {
        final UUID armorId;
        final int room,origin,node,form;
        final IdentityHashMap<Mob,Mark> marks=new IdentityHashMap<>();
        final List<Flight> shots=new ArrayList<>();
        final List<Zone> fields=new ArrayList<>();
        final List<Blast> blasts=new ArrayList<>();
        final List<Wave> waves=new ArrayList<>();
        final List<Well> wells=new ArrayList<>();
        final List<Volley> volleys=new ArrayList<>();
        final int[] satellite={FireTrails.nextId(),FireTrails.nextId()};
        Storm storm;
        int age,streak,shotCount,trailAt,casting,coreAt,hearthAt;
        float breathYaw;
        double delay=1,windup;
        Mob anchor;
        double ax,az;
        int orbId;
        double orbX,orbY,orbZ;
        State(ServerPlayer p,Journey r,FireBuild b){
            UUID uid=p.m_20148_();
            armorId=new UUID(uid.getMostSignificantBits()^0x32fd7f1f9470e517L,uid.getLeastSignificantBits()^0x1370aa45a33bc07aL);
            room=r.id();origin=r.origin;node=r.node();form=b.form;
        }
        boolean matches(Journey r,FireBuild b){return room==r.id()&&origin==r.origin&&node==r.node()&&form==b.form;}
    }

    private static final class Mark {
        int stacks,burning,nextBurn,baked,roast,armorHeat,armorWave,penalty;
        void burn(int n,boolean enhanced){
            if(burning==0)nextBurn=20;
            stacks=min(enhanced?15:10,stacks+n);
            burning=enhanced?120:80;
        }
        void setArmor(Mob m,UUID id,int percent){
            if(penalty==percent)return;
            var armor=m.m_21051_(Attributes.f_22284_);
            if(armor==null)return;
            if(armor.m_22111_(id)!=null)armor.m_22120_(id);
            if(percent>0)armor.m_22118_(new AttributeModifier(id,"EmberCrypt molten armor",-percent*.01,AttributeModifier.Operation.MULTIPLY_TOTAL));
            penalty=percent;
        }
        void restore(Mob mob,UUID id){setArmor(mob,id,0);}
    }

    private enum KindOf { SPARK, BURST, EXTRA, SPLINTER, ORB, DROP, ALSO, METEOR, MAGMA, FUSION, ECLIPSE, COMET, SEEKER }
    private static final class Flight {
        final KindOf type;
        int visual=FireTrails.nextId();
        int source;
        final double speed;
        final float damage;
        double x,y,z,tx,ty,tz;
        Mob target;
        int age;
        Flight(KindOf type,double x,double y,double z,double tx,double ty,double tz,double speed,Mob target,float damage){
            source=switch(type){
                case SPARK->-1; case BURST->-2; case ORB->-3; case DROP->-5;
                case EXTRA->9; case SPLINTER->12; case ALSO, FUSION->13;
                case METEOR->21; case MAGMA->18; case ECLIPSE->29;
                case COMET->31; case SEEKER->23;
            };
            this.type=type;this.x=x;this.y=y;this.z=z;
            this.tx=tx;this.ty=ty;this.tz=tz;
            this.speed=speed;this.target=target;this.damage=damage;
        }
        boolean fall(){return type==KindOf.DROP||type==KindOf.ALSO||type==KindOf.METEOR;}
    }
    private record Zone(double x,double z,double radius,int until,int damage,boolean erupt,int source){}
    private record Wave(double x,double z,int due){}
    private record Well(double x,double z,int due,int level){}
    private static final class Volley {
        final int[] ids;
        final int start;
        Volley(int count,int start){
            this.start=start;
            ids=new int[count];
            Arrays.setAll(ids,i->FireTrails.nextId());
        }
    }
    private static final class Storm {
        final double x,z;
        final int count;
        int due,index;
        double tx,tz;
        Mob last;
        Storm(Mob target,int level,int age){
            x=tx=target.m_20185_();z=tz=target.m_20189_();last=target;
            count=level;due=age+5;
        }
    }
    private record Blast(double x,double y,double z,double radius,int due,float amount,int source){}
    private static double sq(double x){return x*x;}
    private static double d2(Mob m,double x,double z){return sq(m.m_20185_()-x)+sq(m.m_20189_()-z);}
    private static double mid(Mob m){return m.m_20186_()+.9;}
    private static double turn(double a){return atan2(sin(a),cos(a));}

    private static final class Frame {
        final ServerPlayer player;
        final Journey run;
        final FireBuild build;
        final FireMana mana;
        final State state;
        final List<Mob> guards;
        final double x,y,z,ground;
        final boolean rage,fused;
        final FireTrails visuals;
        final ThreadLocalRandom random=ThreadLocalRandom.current();
        int particles=22,flashes=5,bursts=2;
        Frame(ServerPlayer p,Journey r,FireBuild b,FireMana mp,State s,List<Mob> guards){
            player=p;run=r;build=b;mana=mp;state=s;this.guards=guards;
            x=p.m_20185_();y=p.m_20186_();z=p.m_20189_();
            // All five water courts have a fixed combat deck. Do not project
            // fields onto the hit entity's Y (e.g. a target in knockback).
            ground=Arena.height(r.id())+1.04;
            rage=b.form==1&&b.lv(20)>0;fused=FireRates.fused(b.form,b.levels);
            visuals=new FireTrails(x,y,z);
        }
        int rank(int id){
            if(fused&&(id>=9&&id<=12||id==21||id==29))return 0;
            return build.lv(id);
        }
        Mark mark(Mob m){return state.marks.computeIfAbsent(m,key->new Mark());}
        double jitter(){
            if(!rage)return 0;
            int angle=build.form==1&&!build.recovering?12-9*rank(11):12;
            return toRadians(random.nextDouble(-angle,angle));
        }
        boolean alive(Mob m){return m!=null&&m.m_6084_()&&m.m_9236_()==player.m_284548_();}
        boolean visible(Mob m){return alive(m)&&guards.contains(m);}
        Mob near(double cx,double cz,double radius,Mob skip){
            Mob best=null;
            double bestD=sq(radius);
            for(Mob m:guards)if(m!=skip&&alive(m)){
                double d=d2(m,cx,cz);
                if(d<=bestD){bestD=d;best=m;}
            }
            return best;
        }
        Mob cluster(double reach,Mob avoid){
            Mob best=null;
            double bonus=-Double.MAX_VALUE;
            for(Mob m:guards)if(alive(m)&&m!=avoid&&player.m_20280_(m)<=sq(reach)){
                double score=-.001*player.m_20280_(m);
                for(Mob o:guards)if(alive(o)&&o!=m&&m.m_20280_(o)<=16)score++;
                if(avoid!=null)score+=min(.9,m.m_20280_(avoid)/100.);
                if(score>bonus){best=m;bonus=score;}
            }
            return best;
        }
        void spark(double a,double b,double c,int count,double width){
            if(particles--<=0||visuals.embers(a,b,c,count,width))return;
            player.m_284548_().m_8767_(ParticleTypes.f_123744_,a,b,c,count,width,width*.65,width,.012);
        }
        void ring(double a,double b,double c,double radius,int points){
            double start=state.age*.21;
            for(int i=0;i<points&&particles>0;i++){
                double t=start+i*PI*2/points;
                spark(a+cos(t)*radius,b,c+sin(t)*radius,1,.02);
            }
        }
        void burst(Kind kind,double a,double b,double c,double radius){
            if(bursts--<=0)return;
            ResonanceFX.play(player,kind,a,b,c,0,1,radius);
            SpellFlash.resonance(player,kind,new ResonanceCombat.Zone(a,b,c,0,1,radius,0));
        }

        void step(){
            ++state.age;
            for(int i=0;i<build.timers.length;i++)if(build.timers[i]>0)build.timers[i]--;
            decay();
            floor();
            weather();
            for(var it=state.waves.iterator();it.hasNext();){
                Wave wave=it.next();
                if(wave.due<=state.age){
                    it.remove();surge(wave.x,wave.z,5);
                }
            }
            gravity();
            pursuit();
            if(rank(19)>0&&build.timers[5]<=0){
                Mob close=near(x,z,4,null);
                if(close!=null){
                    build.timers[5]=FireRates.cooldownTicks(19,mana.cdr());
                    double angle=atan2(close.m_20189_()-z,close.m_20185_()-x);
                    slash(angle,rank(19)==1?100:160);
                    if(rank(19)==3)slash(angle+PI,160);
                }
            }
            for(var it=state.blasts.iterator();it.hasNext();){
                Blast hit=it.next();
                if(state.age>=hit.due){
                    it.remove();
                    nova(hit.x,hit.z,hit.radius,hit.amount,false,hit.source);
                    spark(hit.x,hit.y+.45,hit.z,8,.45);
                    if(hit.radius>=4)burst(Kind.BLAST,hit.x,hit.y,hit.z,hit.radius);
                }else if(hit.radius<4){
                    double t=(hit.due-state.age)*.1;
                    spark(hit.x,hit.y+sin(PI*t)*2,hit.z,2,.12);
                }
            }
            // Move only the flights that were already in the air. On-hit
            // splinters are appended and start moving on the next tick.
            for(int i=state.shots.size()-1;i>=0;i--){
                Flight f=state.shots.get(i);
                if(move(f))state.shots.remove(i);
            }
            // Report the scheduler's state once per tick, never per projectile.
            // A committed orb gets its own finish animation instead of a cancel.
            int next=attack();
            state.casting=max(0,next);
            if(next==ORB_RELEASE)FireCasting.release(player,2);
            else if(next==3)FireCasting.update(player,3,FireCasting.cone(state.breathYaw,halfAngle(),breathRange()));
            else FireCasting.update(player,state.casting);
            visuals.send(player,run);
        }

        private static final int ORB_RELEASE=-1;
        /** An ordinary shot, a channel and a charged cast share a single
         * scheduler. Releasing an orb spends mana atomically, so a lost target
         * never consumes the reservation, and no bolt can slip into a cast. */
        int attack(){
            int form=build.form;
            float cast=mana.speed(),available=mana.mana();
            FireRates rates=FireRates.of(form,build.levels,cast,state.streak+1,mana.cdr());
            float cost=rates.debit();
            if(form==0||form==2)build.recovering=available+1e-5<cost;
            else if(available+1e-5<cost)build.recovering=true;
            else if(available+1e-5>=mana.max()*.3)build.recovering=false;
            if(build.recovering){
                form=0;
                rates=FireRates.active(build.form,build.levels,cast,0,mana.cdr(),true);
            }
            if(form!=2){state.windup=0;build.charge=0;}
            double reach=FireRates.reach(form,build.levels);
            Mob target=null;
            for(Mob m:guards)if(alive(m)&&player.m_20280_(m)<=sq(reach)){target=m;break;}
            state.delay=max(-1,state.delay-1);
            if(target==null){
                state.streak=0;state.windup=0;build.charge=0;state.anchor=null;
                state.delay=max(1,state.delay);
                return 0;
            }
            Combat.face(player,target);
            // A pending free bolt's recovery is not channel time. Do not charge
            // for it or warm up the barrage before the first paid attack.
            if(form!=0&&state.casting==0&&state.delay>1e-5)return 0;
            if(form==3){
                if(state.casting!=3)state.breathYaw=player.m_146908_();
                else{player.m_146922_(state.breathYaw);player.m_5616_(state.breathYaw);}
            }
            if(form==0)state.streak=0;
            if(form==1){
                state.streak++;
                if(state.streak==41&&rank(10)>0)ring(x,y+1,z,1.1,12);
            }
            if(form==1&&build.awake){
                for(int side=0;side<2;side++){
                    double a=state.age*.15+side*PI;
                    visuals.add(state.satellite[side],FireTrails.SMALL,x+1.3*cos(a-.15),y+1.6,z+1.3*sin(a-.15),
                            x+1.3*cos(a),y+1.6,z+1.3*sin(a));
                }
            }
            if(form==3||form==4){
                if(!mana.spend(cost)){state.streak=0;build.recovering=true;return 0;}
                state.streak++;
            }
            // Breath/rain have already paid this tick. Barrage holds the pose
            // between paid shots, but not during the last free bolt's delay.
            if(state.delay>1e-5)return form==3||form==4||form==1&&state.casting==1?form:0;
            if(form==2||form==4){
                // Keep attraction centred on one enemy during windup, even when
                // another group becomes marginally denser as the pack moves.
                if(form==2&&state.windup>0&&visible(state.anchor)&&player.m_20280_(state.anchor)<=sq(reach))
                    target=state.anchor;
                else target=cluster(reach,null);
                if(target==null)return 0;
                Combat.face(player,target);
            }
            if(form==0){
                launch(KindOf.SPARK,target,FireRates.primary(0,build.levels),0);
                state.delay+=20/rates.rate();
            }else if(form==1){
                if(state.streak==1)state.shotCount=0;
                do{
                    if(!mana.spend(cost)){state.streak=0;build.recovering=true;state.delay=1;return 0;}
                    ++state.shotCount;
                    launch(KindOf.BURST,target,FireRates.primary(1,build.levels),0);
                    if(rank(9)>0)launch(KindOf.EXTRA,target,3,.52);
                    if(rank(13)>0&&state.age>=state.coreAt){
                        state.coreAt=state.age+max(1,round(60*(1-mana.cdr())));
                        launch(KindOf.FUSION,target,14,0);
                    }
                    if(build.awake&&state.shotCount%4==0){
                        launch(KindOf.EXTRA,target,4,-1.1);
                        launch(KindOf.EXTRA,target,4,1.1);
                    }
                    state.delay+=20/rates.rate();
                }while(state.delay<=1e-6);
            }else if(form==2){
                state.delay=0;
                if(state.windup==0){
                    FireIronEffects.charge(player);
                    state.orbId=FireTrails.nextId();
                    state.orbX=x;state.orbY=y+2.4;state.orbZ=z;
                }
                state.anchor=target;
                state.windup=min(1,state.windup+1./rates.windupTicks());
                build.charge=(int)min(100,100*state.windup+1e-6);
                boolean full=state.windup+1e-6>=1;
                if(full&&!mana.spend(cost)){
                    build.recovering=true;build.charge=0;state.windup=0;state.anchor=null;
                    return 0;
                }
                double radius=FireRates.radius(build.levels), progress=state.windup;
                double diameter=orbSize(radius,progress);
                double cy=y+2.4+diameter*.55;
                visuals.orb(state.orbId,diameter,state.orbX,state.orbY,state.orbZ,x,cy,z);
                state.orbX=x;state.orbY=cy;state.orbZ=z;
                if(fused){
                    double cx=target.m_20185_(),cz=target.m_20189_();
                    double reachNow=radius*(.4+.6*progress);
                    pull(cx,cz,reachNow,.12+.24*progress);
                    visuals.gather(cx,ground,cz,reachNow,state.age);
                }
                if((state.age&1)==0){
                    ring(x,y+.13,z,.5+progress*.9,7);
                    if(rank(13)>0)ring(x,cy,z,diameter*.5+1.4*(1-progress),9);
                }
                if(full){
                    launch(KindOf.ORB,target,FireRates.primary(2,build.levels),0);
                    state.delay=1+rates.cooldownTicks();
                    build.charge=0;state.windup=0;state.anchor=null;
                    return ORB_RELEASE;
                }
            }else if(form==3){
                breathe(reach,target);
                state.delay+=20/rates.rate();
            }else{
                // At high attack speeds the rain may generate several arrows
                // per tick. Keep the fractional interval instead of rounding.
                do{
                    shower(target);
                    state.delay+=20/rates.rate();
                }while(state.delay<=1e-6);
            }
            return form;
        }

        // The ground radius and the model use the same upgrade calculation.
        // A 4-block explosion yields a 1.12-block orb; a 9-block one yields 2.52.
        double orbSize(double radius,double progress){return .23+(.28*radius-.23)*progress;}
        void launch(KindOf kind,Mob target,double damage,double side){
            double a=atan2(target.m_20189_()-z,target.m_20185_()-x);
            double startX=x-side*sin(a),startZ=z+side*cos(a),startY=y+1.28;
            if(kind==KindOf.ORB)startY=state.orbY;
            if(abs(side)>1){startX-=cos(a);startZ-=sin(a);startY+=.25;}
            double dx=target.m_20185_()-startX,dz=target.m_20189_()-startZ;
            double theta=jitter(),v=kind==KindOf.ORB?1.4:1.85;
            Flight missile=new Flight(kind,startX,startY,startZ,startX+dx*cos(theta)-dz*sin(theta),mid(target),
                    startZ+dz*cos(theta)+dx*sin(theta),v,rage?null:target,(float)damage);
            if(kind==KindOf.ORB)missile.visual=state.orbId;
            if(kind==KindOf.EXTRA&&abs(side)>1)missile.source=21;
            state.shots.add(missile);
            if(kind!=KindOf.EXTRA&&!rage)SpellFlash.cast(player,run,target,Skill.FIRE,startX,startY,startZ,v);

        }

        boolean move(Flight f){
            if(++f.age>28)return true;
            if(f.target!=null){
                if(!visible(f.target)){
                    boolean seeker=build.form==1&&rank(11)>0&&!alive(f.target)
                            &&(f.type==KindOf.BURST||f.type==KindOf.EXTRA);
                    f.target=seeker?near(f.x,f.z,10,null):null;
                    if(f.target!=null)ring(f.x,f.y,f.z,.35,4);
                }
                if(f.target!=null){
                    f.tx=f.target.m_20185_();f.ty=mid(f.target);f.tz=f.target.m_20189_();
                }
            }
            double dx=f.tx-f.x,dy=f.ty-f.y,dz=f.tz-f.z;
            double dist=sqrt(dx*dx+dy*dy+dz*dz);
            double t=dist<=f.speed?1:f.speed/dist;
            double ox=f.x,oy=f.y,oz=f.z;
            f.x+=dx*t;f.y+=dy*t;f.z+=dz*t;
            int model=switch(f.type){
                case ORB,METEOR,FUSION,ECLIPSE,COMET -> FireTrails.LARGE;
                case MAGMA -> FireTrails.MAGMA;
                case BURST,EXTRA,SPLINTER,SEEKER -> FireTrails.SMALL;
                default -> FireTrails.ARROW;
            };
            if(f.type==KindOf.ORB)visuals.orb(f.visual,orbSize(FireRates.radius(build.levels),1),ox,oy,oz,f.x,f.y,f.z);
            else visuals.add(f.visual,model,ox,oy,oz,f.x,f.y,f.z);
            if(t<1)return false;
            Mob m=f.target!=null?f.target:near(f.x,f.z,f.fall()?.8:.68,null);
            if(f.type==KindOf.ORB){
                double radius=FireRates.radius(build.levels);
                visuals.add((int)radius,FireTrails.BLAST,f.x,f.y,f.z,f.x,f.y-.6,f.z);
                burst(Kind.BLAST,f.x,f.y-.6,f.z,radius);
                if(rank(11)>0){
                    visuals.vortex(f.x,ground,f.z,radius,10);
                    pull(f.x,f.z,radius,.65);
                }
                nova(f.x,f.z,radius,f.damage,true,f.source);
                if(rank(10)>0)state.blasts.add(new Blast(f.x,ground,f.z,radius,state.age+10,f.damage*.5f,10));
                if(rank(12)>0)field(f.x,f.z,4,80,5,false,12);
                if(rank(29)>0)state.shots.add(new Flight(KindOf.ECLIPSE,f.x,ground+8,f.z,
                        f.x,ground,f.z,.5,null,.7f*f.damage));
                if(!fused&&build.awake)for(int i=0;i<6;i++){
                    double theta=i*PI/3+state.age;
                    state.blasts.add(new Blast(f.x+cos(theta)*2.95,f.y-.8,f.z+sin(theta)*2.95,2,state.age+8+i%3,12,21));
                }
            }else if(f.type==KindOf.METEOR||f.type==KindOf.MAGMA||f.type==KindOf.FUSION||
                    f.type==KindOf.ECLIPSE||f.type==KindOf.COMET){
                int r=switch(f.type){
                    case ECLIPSE->4+3*rank(9);case MAGMA->rank(18)==1?3:4;
                    case METEOR->4;default->3;
                };
                visuals.add(r,FireTrails.BLAST,f.x,ground,f.z,f.x,ground,f.z);
                burst(Kind.BLAST,f.x,ground,f.z,r);
                nova(f.x,f.z,r,f.type==KindOf.METEOR?30:f.damage,false,f.source);
                if(f.type==KindOf.MAGMA)field(f.x,f.z,2,60,4,false,18);
                if(f.type==KindOf.COMET)for(Mob m2:guards)
                    if(alive(m2)&&d2(m2,f.x,f.z)<=9)mark(m2).burn(2,rank(26)>0);
            }else if(f.type==KindOf.DROP){
                if(m!=null)hit(m,f.damage,true,f.source);
                if(rank(11)>0){
                    nova(f.x,f.z,2,3,false,11);
                    ring(f.x,ground,f.z,2,5);
                }
            }else if(m!=null){
                boolean primary=f.type==KindOf.SPARK||f.type==KindOf.BURST;
                if(hit(m,f.damage,primary,f.source)&&f.type==KindOf.BURST&&rank(12)>0){
                    int left=3;
                    for(Mob other:guards)if(other!=m&&alive(other)&&other.m_20280_(m)<=36){
                        state.shots.add(new Flight(KindOf.SPLINTER,f.x,f.y,f.z,other.m_20185_(),mid(other),other.m_20189_(),
                                1.4,rage?null:other,3));
                        if(--left==0)break;
                    }
                }
            }
            return true;
        }

        void nova(double cx,double cz,double radius,float amount,boolean orb,int source){
            for(Mob m:guards)if(alive(m)){
                double d=d2(m,cx,cz);
                if(d<=sq(radius))hit(m,orb&&d<=4?amount*(1+.6f*rank(11)):amount,orb,source);
            }
        }

        int breathRange(){return FireRates.reach(3,build.levels);}
        int halfAngle(){return 30+30*rank(9)+(build.awake?15:0);}
        void breathe(double reach,Mob first){
            double half=toRadians(halfAngle());
            double best=atan2(first.m_20189_()-z,first.m_20185_()-x);
            // Include cone boundaries as aim candidates. A cone centred on one
            // enemy is often worse than one straddling both flanks.
            int bestCount=0;
            for(Mob candidate:guards)if(alive(candidate)&&d2(candidate,x,z)<=sq(reach)){
                double a=atan2(candidate.m_20189_()-z,candidate.m_20185_()-x);
                for(int i=0;i<=1;i++){
                    double aim=a+i*(half-1e-6);
                    int count=0;
                    for(Mob m:guards)if(alive(m)&&d2(m,x,z)<=sq(reach)
                            &&abs(turn(atan2(m.m_20189_()-z,m.m_20185_()-x)-aim))<=half)count++;
                    if(count>bestCount){best=aim;bestCount=count;}
                }
            }
            best+=jitter();
            float yaw=(float)toDegrees(best)-90;
            state.breathYaw=yaw;
            player.m_146922_(yaw);player.m_5616_(yaw);
            state.shotCount++;
            boolean wave=build.awake&&state.shotCount%4==0;
            if(wave){
                ResonanceFX.play(player,Kind.PYRE,x,y+.1,z,cos(best),sin(best),reach);
                SpellFlash.resonance(player,Kind.PYRE,new ResonanceCombat.Zone(x,y,z,cos(best),sin(best),reach,3));
            }
            if(rank(30)>0&&state.age>=state.hearthAt){
                state.hearthAt=state.age+40;
                field(x,z,2,40,5,false,30);
            }
            if(rank(13)>0&&state.age>=state.trailAt){
                state.trailAt=state.age+20;
                for(double d=1.5;d<=reach;d+=2)
                    field(x+cos(best)*d,z+sin(best)*d,1.65,40,5,false,13);
            }
            for(Mob m:guards)if(alive(m)&&d2(m,x,z)<=sq(reach)
                    &&abs(turn(atan2(m.m_20189_()-z,m.m_20185_()-x)-best))<=half){
                Mark e=mark(m);
                float boost=rank(30)>0&&strongestField(m)!=null?1.5f:1;
                if(hit(m,FireRates.primary(3,build.levels)*(1+.10f*rank(11)*e.baked)*boost,true,-4)){
                    if(rank(11)>0&&e.baked==4)spark(m.m_20185_(),mid(m),m.m_20189_(),12,.4);
                    e.baked=min(5,e.baked+1);e.roast=20;
                    if(rank(12)>0&&alive(m)){
                        if(e.armorHeat==0)ring(m.m_20185_(),mid(m),m.m_20189_(),.65,5);
                        e.armorHeat=60;
                        e.setArmor(m,state.armorId,30);
                    }
                    if(wave)hit(m,15,false,21);
                }
            }
        }

        void shower(Mob target){
            if(!visible(state.anchor)||player.m_20280_(state.anchor)>18*18||state.shotCount%10==0){
                state.anchor=target;
                state.ax=target.m_20185_();state.az=target.m_20189_();
            }
            if(rank(10)>0){state.ax=state.anchor.m_20185_();state.az=state.anchor.m_20189_();}
            boolean locked=(state.shotCount*3)%10<6+3*rank(10);
            ++state.shotCount;
            Mob victim=state.anchor;
            if(locked){
                int k=0;
                for(Mob m:guards)if(alive(m)&&d2(m,state.ax,state.az)<=25&&random.nextInt(++k)==0)victim=m;
                if(k==0)locked=false;
            }
            double a=random.nextDouble()*2*PI,r=5*sqrt(random.nextDouble());
            double cx=locked?victim.m_20185_():state.ax+r*cos(a);
            double cz=locked?victim.m_20189_():state.az+r*sin(a);
            drop(KindOf.DROP,cx,mid(victim),cz,locked&&rank(10)>0?victim:null);
            if(state.shotCount%4==0&&rank(13)>0){
                Mob other=cluster(18,target);
                if(other==null)other=target;
                for(int i=0;i<3;i++)drop(KindOf.ALSO,other.m_20185_()+random.nextDouble(-.4,.4),mid(other),
                        other.m_20189_()+random.nextDouble(-.4,.4),rank(10)>0?other:null);
            }
            if(rank(12)>0&&state.shotCount%10==0)field(state.ax,state.az,3,60,5,false,12);
            if(rank(31)>0&&state.shotCount%12==0)rainBurst(KindOf.COMET,state.ax,state.az,3,12);
            if(build.awake&&state.shotCount%20==0)drop(KindOf.METEOR,state.ax,mid(victim),state.az,null);
        }
        void drop(KindOf type,double cx,double cy,double cz,Mob follow){
            double theta=jitter(),dx=cx-x,dz=cz-z;
            double tx=x+dx*cos(theta)-dz*sin(theta),tz=z+dz*cos(theta)+dx*sin(theta);
            if(type==KindOf.METEOR)ring(tx,cy-.75,tz,4,8);
            state.shots.add(new Flight(type,tx-1,cy+7,tz-.5,tx,cy,tz,1.55,rage?null:follow,FireRates.primary(4,build.levels)));
        }

        /** Damage events, not attempted shots, are the only triggers. No area,
         * lightning, burn, delayed explosion, split or secondary can recurse. */
        boolean hit(Mob m,float base,boolean primary,int source){
            if(!alive(m))return false;
            float damage=base*mana.power();
            if(!(damage>0)||!FireLedger.hit(player,build,m,Elements.source(player,Skill.FIRE),damage,source))return false;
            if(primary&&flashes-->0){
                SpellFlash.impact(player,run,m,Skill.FIRE);
                var school=SkillBook.provider();
                if(school==null||!school.impactParticles(player,Skill.FIRE,m.m_20185_(),mid(m),m.m_20189_(),4))
                    spark(m.m_20185_(),mid(m),m.m_20189_(),4,.22);
            }
            if(primary){
                mark(m).burn(1,rank(26)>0);
                resonate(m);
            }
            return true;
        }
        void resonate(Mob center){
            double a=center.m_20185_(),c=center.m_20189_();
            for(int i=0;i<8;i++){
                if(i==5)continue; // Slash is proximity-triggered and never interrupts a cast.
                int id=i<6?14+i:16+i,n=rank(id);
                if(n<=0||build.timers[i]>0||id==14&&state.storm!=null)continue;
                build.timers[i]=FireRates.cooldownTicks(id,mana.cdr());
                switch(id){
                    case 14 -> {
                        state.storm=new Storm(center,n,state.age);
                        visuals.cloud(a,ground,c,7+(n-1)*10);
                        visuals.warn(a,ground,c,2,5);
                    }
                    case 15 -> {
                        surge(a,c,n==1?4:5);
                        if(n==3)state.waves.add(new Wave(a,c,state.age+10));
                    }
                    case 16 -> {
                        var e=mark(center);
                        int amount=8+(n==1?3:5)*e.stacks;
                        visuals.add(min(7,2+e.stacks/2),FireTrails.BLAST,a,ground,c,a,ground,c);
                        e.stacks=e.burning=0;
                        burst(Kind.BLAST,a,ground,c,3);
                        nova(a,c,3,amount,false,16);
                        if(n==3)for(Mob m:guards)
                            if(m!=center&&alive(m)&&d2(m,a,c)<=9)mark(m).burn(3,rank(26)>0);
                    }
                    case 17 -> field(a,c,n==1?3.5:4.5,n==1?80:120,5,n==3,17);
                    case 18 -> {
                        Mob group=cluster(26,null);
                        rainBurst(KindOf.MAGMA,group==null?a:group.m_20185_(),
                                group==null?c:group.m_20189_(),n==3?3:1,16);
                    }
                    case 22 -> {
                        int time=n==3?30:10;
                        visuals.vortex(a,ground,c,5,time);
                        state.wells.add(new Well(a,c,state.age+time,n));
                    }
                    case 23 -> {
                        state.volleys.add(new Volley(n==1?6:8,state.age));
                        if(n==3)state.volleys.add(new Volley(8,state.age+16));
                    }
                }
            }
        }

        // A storm lasts through exactly 1, 2 or 3 strikes. Its home never
        // follows the player, nor can recasts replace a pending telegraph.
        void weather(){
            Storm s=state.storm;
            if(s==null||state.age<s.due)return;
            if(s.index>0&&s.last==null){
                // Nobody was left when the previous attempt was due.
                if(++s.index>=s.count){state.storm=null;return;}
            }else{
                visuals.strike(s.tx,ground,s.tz);
                float damage=(s.index==0?18:12)*mana.power();
                for(Mob m:guards)if(alive(m)&&d2(m,s.tx,s.tz)<=4&&damage>0
                        &&FireLedger.hit(player,build,m,Elements.source(player,Skill.LIGHTNING),damage,14))
                    SpellFlash.impact(player,run,m,Skill.LIGHTNING);
                if(++s.index>=s.count){state.storm=null;return;}
            }
            Mob next=near(s.x,s.z,4,s.last);
            if(next==null&&visible(s.last)&&d2(s.last,s.x,s.z)<=16)next=s.last;
            s.last=next;
            s.due=state.age+10;
            if(next!=null){
                s.tx=next.m_20185_();s.tz=next.m_20189_();
                visuals.warn(s.tx,ground,s.tz,2,10);
            }
        }
        void surge(double a,double c,double radius){
            visuals.surge(a,ground,c,radius);
            SpellFlash.resonance(player,Kind.PYRE,new ResonanceCombat.Zone(a,ground,c,0,1,radius,0));
            for(Mob m:guards)if(alive(m)&&d2(m,a,c)<=sq(radius)&&hit(m,12,false,15)&&alive(m)){
                var e=mark(m);
                e.armorWave=100;
                e.setArmor(m,state.armorId,max(20,e.penalty));
            }
        }
        void slash(double a,int degrees){
            visuals.slash(x,ground,z,a,4,degrees);
            for(Mob m:guards)if(alive(m)&&d2(m,x,z)<=16
                    &&abs(turn(atan2(m.m_20189_()-z,m.m_20185_()-x)-a))<=toRadians(degrees*.5)
                    &&hit(m,16,false,19)&&alive(m))shift(m,x,z,-.4);
        }
        void rainBurst(KindOf type,double cx,double cz,int count,int damage){
            for(int i=0;i<count;i++){
                double a=state.age+i*PI*2/3;
                double tx=cx+(count==1?0:1.9*cos(a)),tz=cz+(count==1?0:1.9*sin(a));
                ring(tx,ground,tz,1,5);
                state.shots.add(new Flight(type,tx-1,ground+9+i*1.4,tz-1,
                        tx,ground,tz,1.1,null,damage));
            }
        }
        void shift(Mob m,double cx,double cz,double strength){
            var kind=Bestiary.identify(m.m_19880_());
            if(kind!=null){
                if(kind.rank==Bestiary.Rank.BOSS)return;
                if(kind.rank==Bestiary.Rank.ELITE)strength*=.35;
            }
            double d=sqrt(d2(m,cx,cz));
            if(d<.1)return;
            double f=min(strength,d)/d;
            m.m_20334_((cx-m.m_20185_())*f,m.m_20184_().f_82480_,(cz-m.m_20189_())*f);
        }
        void pull(double cx,double cz,double radius,double strength){
            for(Mob m:guards)if(alive(m)&&d2(m,cx,cz)<=sq(radius))shift(m,cx,cz,strength);
        }
        void gravity(){
            for(var it=state.wells.iterator();it.hasNext();){
                Well w=it.next();
                if(w.due<=state.age){
                    it.remove();burst(Kind.BLAST,w.x,ground,w.z,5);
                    nova(w.x,w.z,5,w.level==1?12:18,false,22);
                }else if((w.due-state.age)%2==1)pull(w.x,w.z,5,w.level==1?.4:.6);
            }
        }
        void pursuit(){
            for(var it=state.volleys.iterator();it.hasNext();){
                Volley v=it.next();
                int age=state.age-v.start;
                if(age<0)continue;
                for(int i=0;i<v.ids.length;i++){
                    int launch=7+i*2;
                    if(age>launch)continue;
                    double a=2*PI*i/v.ids.length+age*.07;
                    double px=x+1.75*cos(a),py=y+2.05,pz=z+1.75*sin(a);
                    if(age==launch){
                        Mob m=near(px,pz,26,null);
                        if(m!=null)state.shots.add(new Flight(KindOf.SEEKER,px,py,pz,m.m_20185_(),mid(m),m.m_20189_(),1.45,m,4));
                    }else visuals.add(v.ids[i],FireTrails.SMALL,x+1.75*cos(a-.07),py,z+1.75*sin(a-.07),px,py,pz);
                }
                if(age>=7+2*(v.ids.length-1))it.remove();
            }
        }
        void field(double a,double c,double radius,int life,int damage,boolean erupt,int source){
            if(state.fields.size()>=64)state.fields.remove(0);
            state.fields.add(new Zone(a,c,radius,state.age+life,damage,erupt,source));
            visuals.field(a,ground,c,radius,life);
        }
        Zone strongestField(Mob m){
            Zone best=null;
            for(Zone field:state.fields)if((best==null||field.damage>best.damage)&&d2(m,field.x,field.z)<=sq(field.radius))
                best=field;
            return best;
        }
        void floor(){
            state.fields.removeIf(zone->zone.until<state.age);
            if(state.fields.isEmpty())return;
            for(Zone f:state.fields)if(f.erupt&&((f.until-state.age)%40==0)){
                visuals.surge(f.x,ground,f.z,f.radius);
                nova(f.x,f.z,f.radius,8,false,f.source);
            }
            if(state.age%10!=0)return;
            for(Mob m:guards)if(alive(m)){
                Zone field=strongestField(m);
                if(field!=null)hit(m,field.damage,false,field.source);
            }
        }
        void decay(){
            var it=state.marks.entrySet().iterator();
            while(it.hasNext()){
                var entry=it.next();
                Mob m=entry.getKey();Mark e=entry.getValue();
                if(!alive(m)||!Encounter.tagged(m,run)){
                    e.restore(m,state.armorId);it.remove();continue;
                }
                if(e.armorHeat>0)e.armorHeat--;
                if(e.armorWave>0)e.armorWave--;
                e.setArmor(m,state.armorId,max(e.armorWave>0?20:0,e.armorHeat>0?30:0));
                if(e.roast>0&&--e.roast==0)e.baked=0;
                if(e.burning>0){
                    if(--e.nextBurn==0){
                        if(visible(m)){
                            hit(m,e.stacks,false,-6);
                            spark(m.m_20185_(),mid(m),m.m_20189_(),min(6,e.stacks),.21);
                        }
                        e.nextBurn=20;
                    }
                    if(--e.burning==0)e.stacks=0;
                }
                if(e.armorWave+e.armorHeat+e.burning+e.roast==0)it.remove();
            }
        }
    }
}
