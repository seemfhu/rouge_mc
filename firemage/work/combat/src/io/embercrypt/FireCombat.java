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
        int age,streak,heatLock,shotCount,trailAt,casting;
        float breathYaw;
        double delay=1,windup;
        Mob anchor;
        double ax,az;
        State(ServerPlayer p,Journey r,FireBuild b){
            UUID uid=p.m_20148_();
            armorId=new UUID(uid.getMostSignificantBits()^0x32fd7f1f9470e517L,uid.getLeastSignificantBits()^0x1370aa45a33bc07aL);
            room=r.id();origin=r.origin;node=r.node();form=b.form;
        }
        boolean matches(Journey r,FireBuild b){return room==r.id()&&origin==r.origin&&node==r.node()&&form==b.form;}
    }

    private static final class Mark {
        int stacks,burning,nextBurn,baked,roast,armorHeat,armorWave,penalty,hot,bonus;
        void burn(int n){
            if(burning==0)nextBurn=20;
            stacks=min(10,stacks+n);
            burning=80;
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

    private enum KindOf { SPARK, BURST, EXTRA, SPLINTER, ORB, DROP, ALSO, METEOR }
    private static final class Flight {
        final KindOf type;
        final int visual=FireTrails.nextId();
        final double speed;
        final float damage;
        double x,y,z,tx,ty,tz;
        Mob target;
        int age;
        Flight(KindOf type,double x,double y,double z,double tx,double ty,double tz,double speed,Mob target,float damage){
            this.type=type;this.x=x;this.y=y;this.z=z;
            this.tx=tx;this.ty=ty;this.tz=tz;
            this.speed=speed;this.target=target;this.damage=damage;
        }
        boolean fall(){return type==KindOf.DROP||type==KindOf.ALSO||type==KindOf.METEOR;}
        boolean heavy(){return type==KindOf.ORB||type==KindOf.METEOR;}
    }
    private record Zone(double x,double y,double z,double radius,int until,int damage){}
    private record Blast(double x,double y,double z,double radius,int due,float amount){}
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
        final double x,y,z;
        final boolean rage;
        final FireTrails visuals;
        final ThreadLocalRandom random=ThreadLocalRandom.current();
        int particles=22,flashes=5,bursts=2;
        Frame(ServerPlayer p,Journey r,FireBuild b,FireMana mp,State s,List<Mob> guards){
            player=p;run=r;build=b;mana=mp;state=s;this.guards=guards;
            x=p.m_20185_();y=p.m_20186_();z=p.m_20189_();
            rage=b.lv(20)>0;
            visuals=new FireTrails(x,y,z);
        }
        int rank(int id){return build.lv(id);}
        Mark mark(Mob m){return state.marks.computeIfAbsent(m,key->new Mark());}
        double jitter(){
            if(!rage)return 0;
            int angle=build.form==1&&!build.recovering?12-3*rank(11):12;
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
            if(state.heatLock>0)state.heatLock--;
            for(int i=0;i<build.timers.length;i++)if(build.timers[i]>0)build.timers[i]--;
            decay();
            floor();
            for(var it=state.blasts.iterator();it.hasNext();){
                Blast hit=it.next();
                if(state.age>=hit.due){
                    it.remove();
                    nova(hit.x,hit.z,hit.radius,hit.amount,false);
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
            FireRates rates=FireRates.of(form,build.levels,cast,state.streak+1);
            float cost=rates.debit();
            if(form==0||form==2)build.recovering=available+1e-5<cost;
            else if(available+1e-5<cost)build.recovering=true;
            else if(available+1e-5>=mana.max()*.3)build.recovering=false;
            if(build.recovering){
                form=0;
                rates=FireRates.of(0,build.levels,cast,0);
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
            if(form==1)state.streak++;
            if(form==1&&build.awake){
                double a=atan2(target.m_20189_()-z,target.m_20185_()-x);
                for(int side=-1;side<=1;side+=2)spark(x-cos(a)-side*sin(a)*.9,y+1.5+side*sin(state.age*.25)*.45,z-sin(a)+side*cos(a)*.9,2,.08);
            }
            if(form==3||form==4){
                if(!mana.spend(cost)){state.streak=0;build.recovering=true;return 0;}
                state.streak++;
            }
            // Breath/rain have already paid this tick. Barrage holds the pose
            // between paid shots, but not during the last free bolt's delay.
            if(state.delay>1e-5)return form==3||form==4||form==1&&state.casting==1?form:0;
            if(form==2||form==4){
                target=cluster(reach,null);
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
                    if(rank(9)>0)launch(KindOf.EXTRA,target,rank(9),.52);
                    if(build.awake&&state.shotCount%4==0){
                        launch(KindOf.EXTRA,target,4,-1.1);
                        launch(KindOf.EXTRA,target,4,1.1);
                    }
                    state.delay+=20/rates.rate();
                }while(state.delay<=1e-6);
            }else if(form==2){
                state.delay=0;
                if(state.windup==0)FireIronEffects.charge(player);
                state.windup+=1./rates.windupTicks();
                build.charge=(int)min(100,100*state.windup+1e-6);
                if((state.age&1)==0)ring(x,y+.13,z,.5+build.charge*.009,7);
                spark(x,y+1.85,z,3,.1+build.charge*.002);
                if(state.windup+1e-6>=1){
                    boolean released=mana.spend(cost);
                    if(released)launch(KindOf.ORB,target,FireRates.primary(2,build.levels),0);
                    else build.recovering=true;
                    build.charge=0;state.windup=0;
                    return released?ORB_RELEASE:0;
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

        void launch(KindOf kind,Mob target,double damage,double side){
            double a=atan2(target.m_20189_()-z,target.m_20185_()-x);
            double startX=x-side*sin(a),startZ=z+side*cos(a),startY=y+1.28;
            if(abs(side)>1){startX-=cos(a);startZ-=sin(a);startY+=.25;}
            double dx=target.m_20185_()-startX,dz=target.m_20189_()-startZ;
            double theta=jitter(),v=kind==KindOf.ORB?1.4:1.85;
            state.shots.add(new Flight(kind,startX,startY,startZ,startX+dx*cos(theta)-dz*sin(theta),mid(target),
                    startZ+dz*cos(theta)+dx*sin(theta),v,rage?null:target,(float)damage));
            if(kind!=KindOf.EXTRA&&!rage)SpellFlash.cast(player,run,target,Skill.FIRE,startX,startY,startZ,v);

        }

        boolean move(Flight f){
            if(++f.age>28)return true;
            if(f.target!=null){
                if(!visible(f.target)){
                    boolean seeker=build.form==1&&rank(11)>0&&!alive(f.target)
                            &&(f.type==KindOf.BURST||f.type==KindOf.EXTRA);
                    f.target=seeker?near(f.x,f.z,4+rank(11)*2,null):null;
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
                case ORB,METEOR -> FireTrails.LARGE;
                case BURST,EXTRA,SPLINTER -> FireTrails.SMALL;
                default -> FireTrails.ARROW;
            };
            visuals.add(f.visual,model,ox,oy,oz,f.x,f.y,f.z);
            if(t<1)return false;
            Mob m=f.target!=null?f.target:near(f.x,f.z,f.fall()?.8:.68,null);
            if(f.type==KindOf.ORB){
                double radius=4+rank(9);
                visuals.add((int)radius,FireTrails.BLAST,f.x,f.y,f.z,f.x,f.y-.6,f.z);
                burst(Kind.BLAST,f.x,f.y-.6,f.z,radius);
                nova(f.x,f.z,radius,f.damage,true);
                if(rank(10)>0)state.blasts.add(new Blast(f.x,f.y-.8,f.z,radius,state.age+10,f.damage*.2f*rank(10)));
                if(rank(12)>0)field(f.x,f.y-.8,f.z,3,60,2+rank(12));
                if(build.awake)for(int i=0;i<6;i++){
                    double theta=i*PI/3+state.age;
                    state.blasts.add(new Blast(f.x+cos(theta)*2.95,f.y-.8,f.z+sin(theta)*2.95,2,state.age+8+i%3,12));
                }
            }else if(f.type==KindOf.METEOR){
                visuals.add(4,FireTrails.BLAST,f.x,f.y,f.z,f.x,f.y-.6,f.z);
                burst(Kind.BLAST,f.x,f.y-.6,f.z,4);
                nova(f.x,f.z,4,30,false);
            }else if(f.type==KindOf.DROP){
                if(m!=null)hit(m,f.damage,true);
                if(rank(11)>0)nova(f.x,f.z,2,rank(11),false);
            }else if(m!=null){
                boolean primary=f.type==KindOf.SPARK||f.type==KindOf.BURST;
                if(hit(m,f.damage,primary,f.type==KindOf.BURST)&&f.type==KindOf.BURST&&rank(12)>0){
                    int left=2;
                    for(Mob other:guards)if(other!=m&&alive(other)&&other.m_20280_(m)<=36){
                        state.shots.add(new Flight(KindOf.SPLINTER,f.x,f.y,f.z,other.m_20185_(),mid(other),other.m_20189_(),
                                1.4,rage?null:other,1+rank(12)));
                        if(--left==0)break;
                    }
                }
            }
            return true;
        }

        void nova(double cx,double cz,double radius,float amount,boolean orb){
            for(Mob m:guards)if(alive(m)){
                double d=d2(m,cx,cz);
                if(d<=sq(radius))hit(m,orb&&d<=4?amount*(1+.25f*rank(11)):amount,orb);
            }
        }

        int breathRange(){return FireRates.reach(3,build.levels);}
        int halfAngle(){return 30+10*rank(9)+(build.awake?15:0);}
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
            if(rank(13)>0&&state.age>=state.trailAt){
                state.trailAt=state.age+20;
                for(double d=1.5;d<=reach;d+=2)
                    field(x+cos(best)*d,y,z+sin(best)*d,1.65,40,2+rank(13));
            }
            for(Mob m:guards)if(alive(m)&&d2(m,x,z)<=sq(reach)
                    &&abs(turn(atan2(m.m_20189_()-z,m.m_20185_()-x)-best))<=half){
                Mark e=mark(m);
                if(hit(m,FireRates.primary(3,build.levels)*(1+.05f*rank(11)*e.baked),true)){
                    e.baked=min(5,e.baked+1);e.roast=20;
                    if(rank(12)>0&&alive(m)){
                        e.armorHeat=60;
                        e.setArmor(m,state.armorId,max(10*rank(12),e.armorWave>0?20:0));
                    }
                    if(wave)hit(m,15,false);
                }
            }
        }

        void shower(Mob target){
            if(!visible(state.anchor)||player.m_20280_(state.anchor)>18*18||state.shotCount%10==0){
                state.anchor=target;
                state.ax=target.m_20185_();state.az=target.m_20189_();
            }
            if(rank(10)>0){state.ax=state.anchor.m_20185_();state.az=state.anchor.m_20189_();}
            boolean locked=(state.shotCount*3)%10<6+rank(10);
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
                for(int i=0;i<rank(13);i++)drop(KindOf.ALSO,other.m_20185_()+random.nextDouble(-.4,.4),mid(other),
                        other.m_20189_()+random.nextDouble(-.4,.4),rank(10)>0?other:null);
            }
            if(rank(12)>0&&state.shotCount%10==0)field(state.ax,mid(victim)-.8,state.az,3,60,2+rank(12));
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
        boolean hit(Mob m,float base,boolean primary){
            return hit(m,base,primary,false);
        }
        boolean hit(Mob m,float base,boolean primary,boolean barrage){
            if(!alive(m))return false;
            Mark e=state.marks.get(m);
            float factor=mana.power()*(e!=null&&e.hot>0?1+e.bonus*.01f:1);
            boolean check=barrage&&rank(13)>0&&state.heatLock==0;
            CritTrace.Meter meter=check?Raid.of(player).feedback:null;
            int before=check?meter.crits:0;
            if(!(base*factor>0)||!m.m_6469_(Elements.source(player,Skill.FIRE),base*factor))return false;
            if(primary&&flashes-->0){
                SpellFlash.impact(player,run,m,Skill.FIRE);
                var school=SkillBook.provider();
                if(school==null||!school.impactParticles(player,Skill.FIRE,m.m_20185_(),mid(m),m.m_20189_(),4))
                    spark(m.m_20185_(),mid(m),m.m_20189_(),4,.22);
            }
            if(primary){
                if(check&&meter.crits>before){state.heatLock=10;mana.give(2*rank(13));}
                mark(m).burn(1);
                resonate(m);
            }
            return true;
        }

        void resonate(Mob center){
            double a=center.m_20185_(),b=center.m_20186_()+.09,c=center.m_20189_();
            for(int i=0;i<6;i++){
                int id=14+i,n=rank(id);
                if(n<=0||build.timers[i]>0)continue;
                build.timers[i]=FireRates.cooldownTicks(id,mana.cdr());
                switch(id){
                    case 14 -> chain(center,n);
                    case 15 -> {
                        burst(Kind.PYRE,a,b,c,4);
                        for(Mob m:guards)if(alive(m)&&d2(m,a,c)<=16&&hit(m,4+4*n,false)&&alive(m)){
                            var e=mark(m);
                            e.armorWave=100;
                            e.setArmor(m,state.armorId,max(20,e.penalty));
                        }
                    }
                    case 16 -> {
                        var e=mark(center);
                        int amount=4+4*n+3*e.stacks;
                        e.stacks=e.burning=0;
                        burst(Kind.BLAST,a,b,c,3);
                        nova(a,c,3,amount,false);
                    }
                    case 17 -> {
                        field(a,b,c,3,80,2+n);
                        burst(Kind.PYRE,a,b,c,3);
                    }
                    case 18 -> {
                        for(Mob m:guards)if(alive(m)&&d2(m,a,c)<=9)mark(m).burn(2*n);
                        ring(a,b,c,3,7);
                    }
                    case 19 -> {
                        for(Mob m:guards)if(alive(m)&&d2(m,a,c)<=16){
                            var e=mark(m);e.hot=80;e.bonus=5+10*n;
                        }
                        ring(a,b,c,4,9);
                    }
                }
            }
        }
        void chain(Mob center,int n){
            var seen=new ArrayList<Mob>(4);
            Mob from=null,to=alive(center)?center:near(center.m_20185_(),center.m_20189_(),6,null);
            for(int i=0;i<4&&to!=null;i++){
                seen.add(to);
                float damage=(3+3*n)*mana.power();
                if(damage>0&&to.m_6469_(Elements.source(player,Skill.LIGHTNING),damage)){
                    if(!FireIronEffects.lightning(player,from,to,i)){
                        ArcPacket.landed(player,run,from,to,i);
                        player.m_284548_().m_8767_(ParticleTypes.f_175830_,to.m_20185_(),mid(to),to.m_20189_(),5,.27,.4,.27,.03);
                    }
                    SpellFlash.impact(player,run,to,Skill.LIGHTNING);
                }
                from=to;to=null;
                double best=7*7;
                for(Mob m:guards)if(alive(m)&&!seen.contains(m)&&from.m_20280_(m)<=best&&from.m_142582_(m)){
                    best=from.m_20280_(m);
                    to=m;
                }
            }
        }

        void field(double a,double b,double c,double radius,int life,int damage){
            // The longest fire path creates eight zones per second. This budget
            // also covers all concurrent market talents and resonance fields.
            if(state.fields.size()>=36)state.fields.remove(0);
            state.fields.add(new Zone(a,b,c,radius,state.age+life,damage));
        }
        void floor(){
            state.fields.removeIf(zone->zone.until<state.age);
            if(state.fields.isEmpty())return;
            int k=0;
            for(Zone field:state.fields){
                if((state.age+k++)%4==0){
                    double angle=state.age*.77+k;
                    spark(field.x+cos(angle)*field.radius,field.y,field.z+sin(angle)*field.radius,3,.15);
                    spark(field.x,field.y,field.z,3,.23*field.radius);
                }
            }
            if(state.age%10!=0)return;
            for(Mob m:guards)if(alive(m)){
                int damage=0;
                for(Zone field:state.fields)if(d2(m,field.x,field.z)<=sq(field.radius))
                    damage=max(damage,field.damage);
                if(damage>0)hit(m,damage,false);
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
                e.setArmor(m,state.armorId,max(e.armorWave>0?20:0,e.armorHeat>0?10*rank(12):0));
                if(e.hot>0)e.hot--;
                if(e.roast>0&&--e.roast==0)e.baked=0;
                if(e.burning>0){
                    if(--e.nextBurn==0){
                        if(visible(m)){
                            hit(m,e.stacks,false);
                            spark(m.m_20185_(),mid(m),m.m_20189_(),min(6,e.stacks),.21);
                        }
                        e.nextBurn=20;
                    }
                    if(--e.burning==0)e.stacks=0;
                }
                if(e.armorWave+e.armorHeat+e.burning+e.hot+e.roast==0)it.remove();
            }
        }
    }
}
