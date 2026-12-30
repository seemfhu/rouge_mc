package io.embercrypt;

import java.util.ArrayList;
import java.util.Arrays;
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
        ORB("ball_lightning",Skill.LIGHTNING,.85,2.5f),
        VENOM("poison_arrow",Skill.POISON,1.95,8),
        FLAME("fire_arrow",Skill.FIRE,2,10),
        FALL("ice_block",Skill.ICE,0,14),
        SPARK("firebolt",Skill.FIRE,1.7,8);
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
    record Shot(Missile type,Point from,double vx,double vy,double vz,float damage,boolean copy,int hops,
                float radius,boolean tracking,int connections,float reach,Skill primary){
        Shot(Missile type,Point from,double vx,double vy,double vz,float damage,boolean copy,int hops){
            this(type,from,vx,vy,vz,damage,copy,hops,0,false,0,0,null);
        }
        Shot(Missile type,Point from,double vx,double vy,double vz,float damage){
            this(type,from,vx,vy,vz,damage,false,0);
        }
    }
    private enum Pattern { NORMAL, DROP, CIRCLE, SPIRAL, FAN, SCATTER }
    private enum Kind { ROOT, SPLIT, ECHO }
    private record Order(Missile type,long tick,int target,int lane,Point source,Pattern pattern,
                         int spokes,Kind kind,float power,Skill cast,boolean tracking,float radius){
        Order copy(Kind kind,int id,long at,float damage){
            return new Order(type,at,id,lane,source,pattern,spokes,kind,damage,cast,tracking,radius);
        }
    }
    private static final int ROOT_LIMIT=32,COPY_LIMIT=48,BUDGET=4;
    // Existing timed attacks stay first. The five conditional passives gain a timer in auto battle.
    private static final Formation[] TIMED={LANCE,SLASH,DAWN};
    private static final Formation[] CONDITIONAL={STAR,RAIN,NEEDLE,HUNT,WINGS};
    private final ArrayList<Order> roots=new ArrayList<>(),copies=new ArrayList<>();
    private final long[] nextAuto=new long[Formation.values().length],nextTrigger=new long[nextAuto.length];
    private int room=-1,origin,node,hits,loadout=-1,nextIndex;
    private long nextFusion,scan,nextLink,nextSeeker;
    private int weaponHits,natureHits;
    // Three bits per path. Both the UI and the combat loop use the same transient counters.
    private int progress;
    int charges(){return progress;}
    private List<Fusion> spells=List.of();
    private void clear(){
        roots.clear();copies.clear();hits=weaponHits=natureHits=progress=0;room=-1;
        nextLink=nextSeeker=Long.MIN_VALUE;
        Arrays.fill(nextAuto,0);
        Arrays.fill(nextTrigger,0);
        scan=Long.MIN_VALUE;
    }
    private boolean active(ServerPlayer p,Journey run,Kit k){
        if((k.formations==0&&k.path==Discipline.NONE)||k.offer!=0||run.phase()!=Journey.Phase.COMBAT||!Raid.valid(p)){
            if(room!=-1)clear();
            return false;
        }
        if(room!=run.id()||origin!=run.origin||node!=run.node()){
            if(origin!=run.origin){nextIndex=0;loadout=-1;}
            clear();room=run.id();origin=run.origin;node=run.node();
            long now=p.m_284548_().m_46467_();
            nextFusion=now+12;
            for(int i=0;i<CONDITIONAL.length;i++)nextAuto[CONDITIONAL[i].ordinal()]=now+20+6*i;
        }
        // The combat rules block hits from the bridge. Wait without refreshing any timers.
        if(!Encounter.inCourt(run,p)){roots.clear();copies.clear();return false;}
        if(loadout!=k.formations){
            loadout=k.formations;
            var previous=spells;
            spells=Fusion.TRIPLES.stream().filter(f->f.active(loadout)).toList();
            // Show a newly completed spell in the next fight. Otherwise keep rotating across rooms.
            for(int i=0;i<spells.size();i++)if(!previous.contains(spells.get(i))){nextIndex=i;break;}
        }
        return true;
    }
    int pending(){return roots.size()+copies.size();}
    int remaining(Formation star,Kit k,long now){
        if(room<0||star.rank(k.formations)==0)return 0;
        return (int)max(0,(k.hunt?nextAuto:nextTrigger)[star.ordinal()]-now);
    }
    int fusionRemaining(long now){
        return room<0||spells.isEmpty()?0:(int)max(0,nextFusion-now);
    }
    private void queue(Missile type,long at,int target,int lane,Point source,Pattern path,int spokes){
        if(roots.size()<ROOT_LIMIT)roots.add(new Order(type,at,target,lane,source,path,spokes,Kind.ROOT,0,null,false,0));
    }
    // A qualifying event can beat the automatic timer, but both paths restart the same cooldown.
    // Store both deadlines even in manual mode so switching B cannot grant an extra attack.
    private void volley(Formation f,Kit k,long now,boolean automatic,int target,Point from){
        int rank=f.rank(k.formations);
        int id=f.ordinal();
        if(rank==0||roots.size()>=ROOT_LIMIT||now<(automatic?nextAuto[id]:nextTrigger[id]))return;
        nextAuto[id]=now+f.cooldown(rank);
        nextTrigger[id]=now+f.minimum(rank);
        Missile type=switch(f){
            case STAR -> Missile.COMET;
            case RAIN -> Missile.ARROW;
            case LANCE -> Missile.LANCE_BOLT;
            case SLASH -> Missile.BLADE;
            case NEEDLE -> Missile.THORN;
            case HUNT -> Missile.SEEKER;
            case WINGS -> Missile.ICE;
            case DAWN -> Missile.LIGHT;
        };
        long start=automatic?now:now+(f==HUNT?2:1);
        int interval=switch(f){
            case STAR -> 4;
            case SLASH,DAWN -> 3;
            case WINGS -> 1;
            default -> 2;
        };
        int n=f==LANCE?1:f.amount(rank);
        for(int i=0;i<n;i++)queue(type,start+i*interval,target,i,from,Pattern.NORMAL,1);
        // Pairs fire once per volley. Bonus missiles cannot trigger another pair.
        for(Fusion combo:Fusion.forStar(f)){
            if(combo.triple()||combo.parts.get(0)!=f||!combo.active(k.formations))continue;
            for(int j=0;j<combo.count;j++)queue(combo.bonus,start+4+2*j,target,j,from,
                    combo==Fusion.BOLT?Pattern.DROP:Pattern.NORMAL,1);
        }
    }
    private void wave(Missile missile,long start,int target,Pattern pattern,int count,int spacing){
        for(int i=0;i<count;i++)queue(missile,start+i*spacing,target,i,null,pattern,count);
    }
    // Only the leading projectile of an equipped cast can start talent, siphon or link effects.
    private boolean emit(Missile type,long at,int id,Pattern pattern,int count,int spacing,Skill cast,boolean tracking,float radius){
        if(roots.size()+count>ROOT_LIMIT)return false;
        for(int i=0;i<count;i++)roots.add(new Order(type,at+i*spacing,id,i,null,pattern,count,Kind.ROOT,0,cast,tracking,radius));
        return true;
    }
    boolean cast(ServerPlayer p,Journey run,Kit k,Skill skill,Mob target){
        if(k.path==Discipline.NONE||target==null||!target.m_6084_()||!active(p,run,k)
                ||(k.learned&skill.bit())==0||(skill!=k.skill&&skill!=k.reserve))return false;
        if(skill.exclusive()&&Spec.of(skill)!=k.major&&Spec.of(skill)!=k.minor)return false;
        int id=target.m_19879_();
        long t=p.m_284548_().m_46467_()+1;
        return switch(skill){
            case BRAND -> emit(Missile.FLAME,t,id,Pattern.FAN,2,0,skill,false,2.25f);
            case PYRE -> emit(Missile.FLAME,t,id,Pattern.SPIRAL,3,4,skill,false,2.6f);
            case RIFT -> emit(Missile.SEEKER,t,id,Pattern.CIRCLE,4,1,skill,true,0);
            case ORBIT -> emit(Missile.COMET,t,id,Pattern.SPIRAL,3,4,skill,false,2.75f);
            case THORN -> emit(Missile.VENOM,t,id,Pattern.SCATTER,3,1,skill,false,0);
            case GROVE -> emit(Missile.VENOM,t,id,Pattern.SPIRAL,4,2,skill,true,0);
            case RIME -> emit(Missile.ICE,t,id,Pattern.FAN,5,1,skill,false,0);
            case HAIL -> emit(Missile.FALL,t,id,Pattern.SCATTER,3,5,skill,false,3.5f);
            case POISON -> emit(Missile.VENOM,t,id,Pattern.NORMAL,1,0,skill,false,0);
            case FLARE -> emit(Missile.FLAME,t,id,Pattern.NORMAL,1,0,skill,false,3);
            case COMET -> emit(Missile.COMET,t,id,Pattern.DROP,2,4,skill,false,2.5f);
            case GLACIER -> emit(Missile.FALL,t,id,Pattern.NORMAL,1,0,skill,false,3.5f);
            case BLOOM -> emit(Missile.VENOM,t,id,Pattern.CIRCLE,4,1,skill,false,0);
            case CHAIN -> emit(Missile.CHAIN,t,id,Pattern.NORMAL,1,0,skill,false,0);
            case FIRE -> emit(Missile.SPARK,t,id,Pattern.NORMAL,1,0,skill,false,0);
            case ARCANE -> emit(Missile.SEEKER,t,id,Pattern.NORMAL,1,0,skill,true,0);
            case ICE -> emit(Missile.ICE,t,id,Pattern.NORMAL,1,0,skill,false,0);
            default -> false;
        };
    }
    private enum Event { MELEE, RANGED, SPELL, LINK }
    private void pulse(ServerPlayer p,Kit k,Mob hit,Event event){
        if(k.major==Spec.NONE)return;
        activate(p,k,k.major,event,hit.m_19879_());
        if(k.minor!=Spec.NONE)activate(p,k,k.minor,event,hit.m_19879_());
    }
    private void activate(ServerPlayer p,Kit k,Spec s,Event event,int id){
        boolean accepted=switch(s){
            case BRAND,RIME -> event==Event.MELEE;
            case THORN,RIFT -> event==Event.MELEE||event==Event.RANGED;
            case PYRE,GROVE,HAIL -> event==Event.SPELL;
            case ORBIT -> event==Event.LINK;
            default -> false;
        };
        if(!accepted)return;
        int shift=3*(s.ordinal()-1);
        int count=1+((progress>>>shift)&7);
        progress&=~(7<<shift);
        if(count<s.goal){progress|=count<<shift;return;}
        long t=p.m_284548_().m_46467_()+1;
        boolean awake=k.awakened&&k.major==s,match=s.aligned(k.formations,k.relics);
        // Secondary projectiles share the normal capacity, splits and echoes, but have no primary marker.
        switch(s){
            case BRAND -> {
                emit(Missile.FLAME,t,id,Pattern.NORMAL,1,0,null,false,match?4:3);
                if(awake)emit(Missile.SPARK,t+2,id,Pattern.FAN,3,2,null,true,0);
            }
            case PYRE -> {
                emit(Missile.SPARK,t,id,Pattern.FAN,2,2,null,match,0);
                if(awake)wave(Missile.FLAME,t+3,id,Pattern.DROP,2,4);
            }
            case RIFT -> {
                emit(Missile.SEEKER,t,id,Pattern.FAN,match?3:2,1,null,true,0);
                if(awake)wave(Missile.SKULL,t+4,id,Pattern.CIRCLE,2,3);
            }
            case ORBIT -> {
                emit(Missile.COMET,t,id,Pattern.DROP,1,0,null,false,3.5f);
                if(match)wave(Missile.ARROW,t+3,id,Pattern.SPIRAL,3,2);
            }
            case THORN -> {
                wave(Missile.VENOM,t,id,Pattern.SCATTER,3,1);
                if(match)p.m_5634_(1);
                if(awake)emit(Missile.VENOM,t+4,id,Pattern.FAN,2,1,null,true,0);
            }
            case GROVE -> {
                p.m_5634_(match?3:2);
                emit(Missile.VENOM,t,id,Pattern.FAN,2,1,null,true,0);
                if(awake)wave(Missile.VENOM,t+4,id,Pattern.CIRCLE,3,2);
            }
            case RIME -> {
                wave(Missile.ICE,t,id,Pattern.CIRCLE,match?5:3,1);
                if(awake)wave(Missile.FALL,t+3,id,Pattern.NORMAL,1,0);
            }
            case HAIL -> {
                wave(Missile.FALL,t,id,Pattern.NORMAL,1,0);
                if(match)wave(Missile.ICE,t+2,id,Pattern.FAN,2,1);
                if(awake)wave(Missile.ICE,t+4,id,Pattern.SPIRAL,6,1);
            }
            default -> {}
        }
    }
    void weaponHit(ServerPlayer p,Journey run,Kit k,Mob hit,Weapon weapon){
        if(weapon==null||!weapon.enabled()||!active(p,run,k))return;
        pulse(p,k,hit,weapon==Weapon.BOW?Event.RANGED:Event.MELEE);
        if(k.talent==0)return;
        if(k.path==Discipline.ICE&&++weaponHits>=3){
            weaponHits=0;
            wave(Missile.ICE,p.m_284548_().m_46467_()+1,hit.m_19879_(),Pattern.CIRCLE,k.talent+1,1);
        }
        if(k.path!=Discipline.FIRE||weapon!=Weapon.SWORD||++weaponHits<2)return;
        weaponHits=0;
        double x=p.m_20185_(),z=p.m_20189_(),angle=atan2(hit.m_20189_()-z,hit.m_20185_()-x);
        double r=3+k.talent;
        for(int i=-10;i<=10;i++){
            double a=angle+i*PI/30;
            p.m_284548_().m_8767_(ParticleTypes.f_123744_,x+r*cos(a),p.m_20186_()+1+.035*i,
                    z+r*sin(a),3,.09,.11,.09,.015);
        }
        for(Mob m:Raid.guards(p,room,r)){
            double dx=m.m_20185_()-x,dz=m.m_20189_()-z;
            if(dx*cos(angle)+dz*sin(angle)>=.5*hypot(dx,dz))
                m.m_6469_(Elements.source(p,Skill.FIRE),4+2*k.talent);
        }
    }
    void spellHit(ServerPlayer p,Journey run,Kit k,Skill skill,Mob hit){
        if(k.path==Discipline.NONE||!active(p,run,k)||skill==Skill.HEAL)return;
        long now=p.m_284548_().m_46467_(),t=now+1;
        int id=hit.m_19879_();
        if(skill==Skill.GROVE)p.m_5634_(1);
        pulse(p,k,hit,Event.SPELL);
        if(k.path==Discipline.ENDER&&k.talent>0&&now>=nextSeeker){
            if(emit(Missile.SEEKER,t,id,Pattern.NORMAL,k.talent,2,null,true,0))nextSeeker=now+40;
        }
        if(k.path==Discipline.NATURE&&k.talent>0&&++natureHits>=3){
            natureHits=0;
            p.m_5634_(k.talent);
            wave(Missile.VENOM,t,id,Pattern.CIRCLE,k.talent,2);
        }
        if(now<nextLink||(skill!=k.skill&&skill!=k.reserve))return;
        var link=Discipline.pair(k.skill,k.reserve);
        if(link==Discipline.Link.NONE)return;
        nextLink=now+(k.major==Spec.ORBIT&&k.awakened?40:60);
        pulse(p,k,hit,Event.LINK);
        switch(link){
            case INFERNO -> wave(Missile.FLAME,t,id,Pattern.NORMAL,2,3);
            case VOID -> emit(Missile.COMET,t,id,Pattern.DROP,1,0,null,false,3.5f);
            case GARDEN -> {wave(Missile.VENOM,t,id,Pattern.CIRCLE,3,2);p.m_5634_(2);}
            case WINTER -> wave(Missile.FALL,t,id,Pattern.NORMAL,1,0);
            case NOVA -> emit(Missile.FLAME,t,id,Pattern.NORMAL,1,0,null,true,2.75f);
            case SPORES -> wave(Missile.VENOM,t,id,Pattern.CIRCLE,4,1);
            case MELT -> {
                wave(Missile.ICE,t,id,Pattern.NORMAL,1,0);
                wave(Missile.FLAME,t+2,id,Pattern.NORMAL,1,0);
            }
            case SEED -> emit(Missile.VENOM,t,id,Pattern.NORMAL,2,2,null,true,0);
            case HAIL -> {
                wave(Missile.COMET,t,id,Pattern.DROP,1,0);
                wave(Missile.ICE,t+2,id,Pattern.NORMAL,1,0);
            }
            case BRIAR -> {
                emit(Missile.ICE,t,id,Pattern.CIRCLE,1,0,null,false,0);
                wave(Missile.VENOM,t+2,id,Pattern.NORMAL,1,0);
            }
            case STORM -> wave(Missile.CHAIN,t,id,Pattern.NORMAL,1,0);
            default -> {}
        }
    }
    private void castFusion(ServerPlayer p,Fusion spell,long t,Mob target){
        int id=target.m_19879_();
        switch(spell){
            case TEMPEST -> {
                wave(Missile.COMET,t,id,Pattern.DROP,2,3);
                wave(Missile.CHAIN,t+7,id,Pattern.NORMAL,1,0);
            }
            case GALE -> {
                wave(Missile.BLADE,t,id,Pattern.CIRCLE,2,1);
                wave(Missile.LANCE_BOLT,t+4,id,Pattern.DROP,3,2);
            }
            case CAGE -> {
                wave(Missile.THORN,t,id,Pattern.CIRCLE,4,1);
                wave(Missile.ORB,t+5,id,Pattern.NORMAL,1,0);
            }
            case MOON -> {
                wave(Missile.BLADE,t,id,Pattern.CIRCLE,3,2);
                wave(Missile.SKULL,t+6,id,Pattern.NORMAL,1,0);
            }
            case TOMB -> {
                wave(Missile.ICE,t,id,Pattern.CIRCLE,4,1);
                wave(Missile.SKULL,t+6,id,Pattern.DROP,1,0);
            }
            case BOW -> {
                wave(Missile.SEEKER,t,id,Pattern.CIRCLE,3,1);
                wave(Missile.LIGHT,t+4,id,Pattern.NORMAL,2,2);
            }
            case HALO -> {
                wave(Missile.LIGHT,t,id,Pattern.CIRCLE,3,2);
                wave(Missile.COMET,t+5,id,Pattern.DROP,2,3);
            }
            case CORONA -> {
                wave(Missile.ARROW,t,id,Pattern.SPIRAL,6,2);
                wave(Missile.LIGHT,t+10,id,Pattern.DROP,1,0);
            }
            default -> throw new IllegalArgumentException("Not a fusion spell");
        }
        // A short triangular tell at the target's feet, rotated for each three-star spell.
        double a=spell.ordinal()*PI/4;
        for(int i=0;i<3;i++,a+=2*PI/3){
            double b=a+2*PI/3;
            for(int j=0;j<6;j++){
                double u=j/6d;
                p.m_284548_().m_8767_(ParticleTypes.f_175830_,
                    target.m_20185_()+2*((1-u)*cos(a)+u*cos(b)),target.m_20186_()+.15,
                    target.m_20189_()+2*((1-u)*sin(a)+u*sin(b)),2,.035,.04,.035,.01);
            }
        }
    }
    void release(ServerPlayer p,Journey run,Kit k,int target){
        if(WINGS.rank(k.formations)==0||!active(p,run,k))return;
        volley(WINGS,k,p.m_284548_().m_46467_(),false,target,null);
    }
    void impact(ServerPlayer p,Journey run,Kit k,Mob mob){
        if(STAR.rank(k.formations)==0||!active(p,run,k))return;
        volley(STAR,k,p.m_284548_().m_46467_(),false,mob.m_19879_(),null);
    }
    void strike(ServerPlayer p,Journey run,Kit k,Mob mob){
        if((NEEDLE.rank(k.formations)==0&&RAIN.rank(k.formations)==0)||!active(p,run,k))return;
        long now=p.m_284548_().m_46467_();
        int id=mob.m_19879_();
        hits=hits%6+1;
        if(hits%2==0)volley(RAIN,k,now,false,id,null);
        if(hits%3==0)volley(NEEDLE,k,now,false,id,null);
    }
    void kill(ServerPlayer p,Journey run,Kit k,Mob mob){
        if(HUNT.rank(k.formations)==0||!active(p,run,k))return;
        volley(HUNT,k,p.m_284548_().m_46467_(),false,mob.m_19879_(),Point.center(mob));
    }
    private static Mob target(Order o,List<Mob> pool){
        if(o.kind==Kind.ROOT&&o.pattern==Pattern.SCATTER&&o.lane>0){
            // Spend each extra shot on a different visible guard first. Focus the boss when alone.
            int slot=o.lane;
            for(Mob m:pool)if(m.m_6084_()&&m.m_19879_()!=o.target&&--slot==0)return m;
        }
        if(o.kind==Kind.ROOT&&(o.source!=null||o.target<0)){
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
        return o.kind==Kind.SPLIT?null:nearest;
    }
    private static Shot aim(ServerPlayer p,Journey run,Kit k,Order o,Mob mob){
        Point to=Point.center(mob);
        double x=p.m_20185_(),y=p.m_20188_()-.14,z=p.m_20189_();
        int i=o.lane;
        double dx=to.x-x,dz=to.z-z,r=max(.01,hypot(dx,dz));
        double side=(i%2==0?1:-1)*(.7+.32*(i/2));
        if(o.pattern==Pattern.FAN||o.pattern==Pattern.SCATTER&&o.type!=Missile.FALL){
            // Arc around the caster, converging on the aimed point. Even counts straddle the centre.
            double offset=(i-(o.spokes-1)*.5)*(o.spokes<=2?2.15:.83);
            x-=dz/r*offset;z+=dx/r*offset;
            y+=.15+.58*(1-Math.abs(offset)/2);
        }else if(o.pattern!=Pattern.NORMAL&&o.pattern!=Pattern.SCATTER){
            double angle=2*PI*i/o.spokes+PI/4;
            boolean circle=o.pattern==Pattern.CIRCLE;
            double spread=circle?3.35:o.pattern==Pattern.SPIRAL?2.4:1.6;
            x=to.x+spread*cos(angle);z=to.z+spread*sin(angle);
            y=to.y+(circle?(o.type==Missile.BLADE?.15:1.2):o.pattern==Pattern.SPIRAL?5.5-.32*i:6);
        }else switch(o.type){
            case COMET,ARROW -> {
                boolean star=o.type==Missile.COMET;
                double a=i*2.4+(star?1.3:0),spread=star?1.85:1.1;
                x=to.x+cos(a)*spread;z=to.z+sin(a)*spread;
                y=to.y+(star?6:4.5);
            }
            case FALL -> {x=to.x;y=mob.m_20186_()+3.5;z=to.z;}
            case SEEKER -> {
                if(o.source!=null){x=o.source.x;y=o.source.y+.3;z=o.source.z;}
                else if(o.tracking){x-=dz/r*side;z+=dx/r*side;y+=.4;}
            }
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
        int rank=max(0,k.rankBonus()),bonus=min(6,rank);
        double v=o.type.speed*(o.cast==null?1:1+.04*bonus)/length;
        float base=o.cast==null?o.type.power:switch(o.cast){
            case BRAND -> 7;
            case PYRE,ORBIT -> 6;
            case RIFT,GROVE -> 4;
            case THORN -> 5;
            case RIME -> 3.5f;
            case HAIL -> 7.5f;
            case ICE,ARCANE,CHAIN,COMET -> 8;
            case BLOOM -> 4;
            default -> o.type.power;
        };
        boolean root=o.kind==Kind.ROOT;
        // Beyond six ranks, keep a smaller damage gain without inflating speed or area.
        float gain=.08f*bonus+.04f*(min(14,rank)-bonus);
        float power=root?base*(1+.075f*(run.id()/3)+gain):o.power;
        int links=Rune.CHAIN.rank(k.runes);
        int hops=root?links+(k.has(Sigil.ARC)?1:0):0;
        boolean chain=o.type==Missile.CHAIN&&k.path!=Discipline.NONE;
        float radius=o.radius;
        if(o.type==Missile.FLAME||o.type==Missile.COMET){
            if(radius==0)radius=o.type==Missile.FLAME?3:2.5f;
            if(o.cast!=null)radius+=.15f*bonus;
        }
        return new Shot(o.type,new Point(x,y,z),dx*v,dy*v,dz*v,power,!root,hops,radius,o.tracking,
                chain?min(7,3+hops):0,chain?(k.has(Sigil.ARC)?8:5+links):0,root&&i==0?o.cast:null);
    }
    private void copies(Kit k,Order o,Mob victim,List<Mob> pool,long now,float power){
        boolean prism=k.has(Sigil.PRISM);
        int splits=Rune.SPLIT.rank(k.runes)+(prism?1:0);
        int echoes=Rune.ECHO.rank(k.runes)+(k.has(Sigil.MIRROR)?1:0);
        if(splits>0)for(Mob other:pool){
            if(copies.size()>=COPY_LIMIT)break;
            int id=other.m_19879_();
            if(other==victim||!other.m_6084_()||o.source!=null&&id==o.target)continue;
            copies.add(o.copy(Kind.SPLIT,id,now+1,power*(prism?.75f:.55f)));
            if(--splits==0)break;
        }
        for(int i=1;i<=echoes&&copies.size()<COPY_LIMIT;i++)
            copies.add(o.copy(Kind.ECHO,victim.m_19879_(),now+i*12,power*.45f));
    }
    private static boolean due(List<Order> jobs,long now){
        for(Order job:jobs)if(job.tick<=now)return true;
        return false;
    }
    private boolean ready(Formation[] group,Kit k,long now){
        for(Formation f:group)if(f.rank(k.formations)>0&&now>=nextAuto[f.ordinal()])return true;
        return false;
    }
    private void automatic(Formation[] group,Kit k,long now,List<Mob> pool){
        for(Formation f:group){
            if(f.rank(k.formations)==0||now<nextAuto[f.ordinal()])continue;
            int target=switch(f){
                case LANCE -> pool.get(pool.size()-1).m_19879_();
                case DAWN -> pool.stream().min(Comparator.comparingDouble(Mob::m_21223_)).orElseThrow().m_19879_();
                case SLASH,HUNT -> -1; // Spread across visible guards, firing from the player.
                default -> pool.get(0).m_19879_();
            };
            volley(f,k,now,true,target,null);
        }
    }
    private static void drain(List<Order> jobs,List<Order> ready,long now){
        jobs.removeIf(o->{
            if(o.tick>now)return false;
            if(o.tick+8<now)return true;
            if(ready.size()>=BUDGET)return false;
            ready.add(o);return true;
        });
    }
    void tick(ServerPlayer p,Journey run,Kit k,MagicSchool school){
        if(!active(p,run,k))return;
        if(p.f_36096_!=p.f_36095_){roots.clear();copies.clear();return;}
        long now=p.m_284548_().m_46467_();
        boolean fusion=!spells.isEmpty()&&now>=nextFusion;
        boolean seek=now>=scan&&(fusion||ready(TIMED,k,now)||k.hunt&&ready(CONDITIONAL,k,now));
        if(!seek&&!due(roots,now)&&!due(copies,now))return;
        var pool=Raid.guards(p,room,Skill.RANGE);
        if(pool.isEmpty()){
            roots.removeIf(o->o.tick<=now);copies.removeIf(o->o.tick<=now);scan=now+5;return;
        }
        if(seek&&fusion){
            Fusion spell=spells.get(nextIndex%spells.size());
            nextIndex=(nextIndex+1)%spells.size();nextFusion=now+100;
            castFusion(p,spell,now,pool.get(0));
        }
        if(seek){
            automatic(TIMED,k,now,pool);
            if(k.hunt)automatic(CONDITIONAL,k,now,pool);
        }
        // A kill can enqueue another volley. Drain first and keep root attacks ahead of copies.
        var ready=new ArrayList<Order>(BUDGET);
        drain(roots,ready,now);drain(copies,ready,now);
        for(Order o:ready){
            Mob victim=target(o,pool);
            if(victim==null)continue;
            Shot shot=aim(p,run,k,o,victim);
            var result=school==null?MagicSchool.Dispatch.FALLBACK:school.conjure(p,run,victim,shot);
            if(result==MagicSchool.Dispatch.REJECTED)continue;
            if(shot.primary!=null)release(p,run,k,victim.m_19879_());
            if(!shot.copy)copies(k,o,victim,pool,now,shot.damage);
            if(result==MagicSchool.Dispatch.FALLBACK)fallback(p,run,pool,victim,shot);
        }
    }
    // Forge can accept hurt() even if a shield or another damage listener absorbs every point.
    private static boolean damage(ServerPlayer p,Mob victim,Shot shot,float amount){
        float before=victim.m_21223_();
        boolean accepted=victim.m_6469_(Elements.source(p,shot.type.element),amount);
        return accepted&&victim.m_21223_()<before;
    }
    private static void fallback(ServerPlayer p,Journey run,List<Mob> pool,Mob victim,Shot shot){
        Point a=shot.from,b=Point.center(victim);
        for(int i=0;i<9;i++){
            double t=(i+1)/9d;
            p.m_284548_().m_8767_(shot.type.element==Skill.BLOOD?ParticleTypes.f_123797_:ParticleTypes.f_175830_,
                a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.z+(b.z-a.z)*t,2,.05,.05,.05,.01);
        }
        Mob landed=damage(p,victim,shot,shot.damage)?victim:null;
        boolean chain=shot.type==Missile.CHAIN;
        if(chain||shot.type==Missile.COMET||shot.type==Missile.SKULL||shot.type==Missile.FLAME||shot.type==Missile.FALL){
            int left=chain?(shot.connections>0?shot.connections-1:2):4;
            double reach=chain?(shot.reach>0?shot.reach:5):shot.radius>0?shot.radius:shot.type==Missile.FALL?3.5:2.5;
            var candidates=new ArrayList<>(pool);
            candidates.remove(victim);
            Mob from=victim;
            while(left-->0){
                Mob next=null;
                double limit=reach*reach;
                for(Mob m:candidates)if(m.m_6084_()&&from.m_20280_(m)<=limit&&from.m_142582_(m)){
                    next=m;limit=from.m_20280_(m);
                }
                if(next==null)break;
                if(damage(p,next,shot,shot.damage*(chain?1f:shot.type==Missile.FLAME?.5f:.75f))&&landed==null)
                    landed=next;
                candidates.remove(next);
                if(chain)from=next;
            }
        }
        if(landed!=null&&shot.primary!=null)
            Raid.of(p).skills.effects.impact(p,run,Raid.of(p).kit.runes,shot.primary,landed,shot.damage);
        else if(landed!=null&&shot.hops>0&&shot.connections==0)
            Raid.of(p).skills.effects.chain(p,run,shot.type.element,landed,shot.damage,shot.hops);
    }
}
