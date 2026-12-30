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
    record Shot(Missile type,Point from,double vx,double vy,double vz,float damage,boolean copy,int hops){
        Shot(Missile type,Point from,double vx,double vy,double vz,float damage){
            this(type,from,vx,vy,vz,damage,false,0);
        }
    }
    private enum Pattern { NORMAL, DROP, CIRCLE, SPIRAL }
    private enum Kind { ROOT, SPLIT, ECHO }
    private record Order(Missile type,long tick,int target,int lane,Point source,Pattern pattern,
                         int spokes,Kind kind,float power){
        Order copy(Kind kind,int id,long at,float damage){
            return new Order(type,at,id,lane,source,pattern,spokes,kind,damage);
        }
    }
    private static final int ROOT_LIMIT=32,COPY_LIMIT=48,BUDGET=4;
    private final ArrayList<Order> roots=new ArrayList<>(),copies=new ArrayList<>();
    private int room=-1,origin,hits,loadout=-1,nextIndex;
    private long nextLance,nextDawn,nextSlash,nextStar,nextWings,nextHunt,nextFusion,scan;
    private List<Fusion> spells=List.of();
    private void clear(){
        roots.clear();copies.clear();hits=0;room=-1;
        nextLance=nextDawn=nextSlash=nextStar=nextWings=nextHunt=scan=Long.MIN_VALUE;
    }
    private boolean active(ServerPlayer p,Journey run,Kit k){
        if(k.formations==0||k.offer!=0||run.phase()!=Journey.Phase.COMBAT||!Raid.valid(p)){
            if(room!=-1)clear();
            return false;
        }
        if(room!=run.id()||origin!=run.origin){
            if(origin!=run.origin){nextIndex=0;loadout=-1;}
            clear();room=run.id();origin=run.origin;
            nextFusion=p.m_284548_().m_46467_()+12;
        }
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
    private void queue(Missile type,long at,int target,int lane,Point source,Pattern path,int spokes){
        if(roots.size()<ROOT_LIMIT)roots.add(new Order(type,at,target,lane,source,path,spokes,Kind.ROOT,0));
    }
    private void volley(Formation f,Missile type,Kit k,long start,int interval,int target,Point from){
        int rank=f.rank(k.formations);
        if(rank==0)return;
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
        EmberCrypt.tip(p,"§d✦  "+spell.title);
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
        if(hits%2==0)volley(RAIN,Missile.ARROW,k,now+1,2,id,null);
        if(hits%3==0)volley(NEEDLE,Missile.THORN,k,now+1,2,id,null);
    }
    void kill(ServerPlayer p,Journey run,Kit k,Mob mob){
        if(HUNT.rank(k.formations)==0||!active(p,run,k))return;
        long now=p.m_284548_().m_46467_();
        if(now<nextHunt)return;
        nextHunt=now+10;
        volley(HUNT,Missile.SEEKER,k,now+2,2,mob.m_19879_(),Point.center(mob));
    }
    private static Mob target(Order o,List<Mob> pool){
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
        if(o.pattern!=Pattern.NORMAL){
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
            case SEEKER -> {if(o.source!=null){x=o.source.x;y=o.source.y+.3;z=o.source.z;}}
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
        float power=o.kind==Kind.ROOT?o.type.power*(1+.075f*(run.id()/3)+.08f*min(6,k.rankBonus())):o.power;
        int hops=o.kind==Kind.ROOT?Rune.CHAIN.rank(k.runes)+(k.has(Sigil.ARC)?1:0):0;
        return new Shot(o.type,new Point(x,y,z),dx*v,dy*v,dz*v,power,o.kind!=Kind.ROOT,hops);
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
        int lance=LANCE.rank(k.formations);
        boolean spear=lance>0&&now>=nextLance,light=DAWN.rank(k.formations)>0&&now>=nextDawn;
        boolean blade=SLASH.rank(k.formations)>0&&now>=nextSlash;
        boolean fusion=!spells.isEmpty()&&now>=nextFusion;
        boolean seek=(spear||light||blade||fusion)&&now>=scan;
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
        if(seek&&spear){
            nextLance=now+20L*LANCE.amount(lance);
            volley(LANCE,Missile.LANCE_BOLT,k,now,0,pool.get(pool.size()-1).m_19879_(),null);
        }
        if(seek&&blade){
            nextSlash=now+60;
            volley(SLASH,Missile.BLADE,k,now,3,-1,null);
        }
        if(seek&&light){
            nextDawn=now+80;
            int id=pool.stream().min(Comparator.comparingDouble(Mob::m_21223_)).orElseThrow().m_19879_();
            volley(DAWN,Missile.LIGHT,k,now,3,id,null);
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
        if(chain||shot.type==Missile.COMET||shot.type==Missile.SKULL){
            int left=chain?2:4;
            for(Mob other:pool)if(other!=victim&&other.m_6084_()&&victim.m_20280_(other)<=(chain?25:6.25)){
                if(damage(p,other,shot,shot.damage*(chain?1f:.75f))&&landed==null)
                    landed=other;
                if(--left==0)break;
            }
        }
        if(landed!=null&&shot.hops>0)
            Raid.of(p).skills.effects.chain(p,run,shot.type.element,landed,shot.damage,shot.hops);
    }
}
