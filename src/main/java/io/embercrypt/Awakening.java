package io.embercrypt;

import java.util.*;
import io.embercrypt.api.ActionFXBridge.Kind;
import io.embercrypt.FormationEffects.Missile;
import io.embercrypt.ResonanceCombat.Zone;
import static io.embercrypt.Resonance.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import static io.embercrypt.Blessings.Card.*;
import io.embercrypt.Blessings.Form;
import static java.lang.Math.*;

/**
 * One attack chain per diver. Only the original swing, leading arrow or primary
 * missile advances the shared counter. Extra hits go through the normal hurt and
 * crit events but never recursively schedule a fresh volley.
 */
final class Awakening {
    private static final Set<Class<?>> WARNED=new HashSet<>();
    private final Blessings b;
    final ResonanceCombat combos;
    private final EnumMap<Missile,Integer> supports=new EnumMap<>(Missile.class);
    boolean support(ServerPlayer p,Journey r,Mob target,FormationEffects.Shot shot){
        var provider=SkillBook.provider();
        var outcome=provider==null?MagicSchool.Dispatch.FALLBACK:provider.support(p,r,target,shot);
        if(outcome==MagicSchool.Dispatch.SENT){
            nativeCasts++;
            supports.merge(shot.type(),1,Integer::sum);
            var from=shot.from();
            SpellFlash.cast(p,r,target,shot.type().element,from.x(),from.y(),from.z(),shot.type().speed);
        }else track(shot.type().element,outcome);
        return outcome!=MagicSchool.Dispatch.FALLBACK;
    }

    private int strikes,rounds,blocks,impactBursts;
    // Count successful world insertions, not damage ticks. Room resets preserve the diagnostic.
    private int nativeCasts,fallbacks,rejected;
    private final EnumMap<Skill,Integer> launches=new EnumMap<>(Skill.class);
    private MagicSchool.Dispatch track(Skill element,MagicSchool.Dispatch outcome){
        switch(outcome){
            case SENT -> {nativeCasts++;launches.merge(element,1,Integer::sum);}
            case FALLBACK -> fallbacks++;
            case REJECTED -> rejected++;
        }
        return outcome;
    }
    String spellReport(){
        var detail=new StringJoiner("、");
        launches.forEach((kind,count)->detail.add(switch(kind){
            case LIGHTNING -> "连锁闪电";
            case RIFT -> "魔法箭";
            case COMET -> "彗星";
            default -> kind.title;
        }+" "+count));
        supports.forEach((type,count)->detail.add(switch(type){
            case BLADE -> "血刃";
            case LANCE_BOLT -> "闪电长矛";
            case SEEKER -> "追星箭";
            case COMET -> "星坠";
            case FLAME -> "爆炎矢";
            case THORN -> "血针";
            case ARROW -> "天矢";
            case LIGHT -> "辉星";
            default -> type.path;
        }+" "+count));
        return "铁魔法发射 "+nativeCasts+(detail.length()==0?"":"（"+detail+"）")+" · 地牢替代 "+fallbacks+" · 拦截 "+rejected;
    }
    private Mob marked;
    private record Impact(Mob target,Weapon weapon,boolean fragment){}
    private final Deque<Impact> hits=new ArrayDeque<>();
    private final List<Bolt> bolts=new ArrayList<>();
    private final Deque<Rain> rain=new ArrayDeque<>();
    private final Map<Mob,Debuff> effects=new IdentityHashMap<>();
    private static final class Debuff {
        int broken,shock,ice,heat,burn;
        boolean active(){return broken+shock+ice+heat>0;}
    }
    Awakening(Blessings build){b=build;combos=new ResonanceCombat(b,this);}
    void reset(){
        strikes=rounds=blocks=impactBursts=0;marked=null;hits.clear();bolts.clear();rain.clear();effects.clear();combos.reset();
    }
    private boolean blade(){
        return switch(b.weapon()){case FIST,SWORD,AXE -> true;default -> false;};
    }
    static boolean valid(ServerPlayer p,Journey r,Mob m){
        return r.phase()==Journey.Phase.COMBAT&&Raid.valid(p)&&m.m_6084_()
            &&m.m_9236_()==p.m_284548_()&&p.m_20280_(m)<=18*18&&Encounter.tagged(m,r)
            &&Encounter.inCourt(r,p)&&p.m_142582_(m);
    }
    private Debuff status(Mob m){return effects.computeIfAbsent(m,k->new Debuff());}

    /** All candidates are visible guards in this encounter. Don't pass up a reachable swing. */
    static Mob target(ServerPlayer p,List<Mob> visible,double reach,Weapon weapon){
        Mob first=visible.get(0);
        if(weapon!=Weapon.AXE||visible.size()<2)return first;
        boolean ready=p.m_20280_(first)<=reach*reach;
        Mob best=first;double value=-Double.MAX_VALUE;
        for(Mob m:visible){
            double d=sqrt(p.m_20280_(m));
            if(ready&&d>reach)continue;
            double score=-d*.3;
            for(Mob other:visible)if(other!=m&&m.m_20280_(other)<=12.25)score++;
            if(score>value){value=score;best=m;}
        }
        return best;
    }
    // Native weapon, enchantment and affix math is already present in the event amount.
    float scale(ServerPlayer p,Mob m,boolean melee,boolean firstArrow){
        var debuff=effects.get(m);
        float scale=1;
        if(debuff!=null){
            if(debuff.broken>0)scale+=.08f*b.rank(SUNDER);
            if(debuff.shock>0)scale+=.18f;
        }
        if(melee&&blade()){
            if(p.m_21223_()<p.m_21233_()*.5f)scale+=.18f*b.rank(FURY);
            if(m.m_21223_()<m.m_21233_()*.3f)scale+=.16f*b.rank(REAP);
            if(b.weapon()==Weapon.AXE&&m.m_21223_()>=.8*m.m_21233_())scale+=.35f;
        }
        if(firstArrow&&b.weapon()==Weapon.BOW&&marked==m)scale+=.12f*b.rank(MARK);
        return scale;
    }
    float defend(float raw){
        if(!blade())return raw;
        if(b.rank(AEGIS)>0&&++blocks%3==0)return 0;
        return raw*(.88f-.06f*b.rank(PARRY));
    }
    void retaliate(ServerPlayer p,Journey r,Mob m){
        if(!blade()||b.rank(RIPOSTE)==0||!valid(p,r,m))return;
        accent(p,r,m,Skill.HOLY,4*b.rank(RIPOSTE));
        if(combos.trigger(RETORT,10)){
            combos.paint(p,Kind.SWEEP,Zone.aim(p,m,4,0));
            for(var other:Raid.guards(p,r.id(),4))
                if(hit(p,r,other,Skill.HOLY,2+b.rank(SWEEP)))r.encounter.chill(other,20,false);
        }
    }
    void echo(Mob m,Weapon weapon){
        if(weapon==b.weapon()&&hits.size()<24)hits.addLast(new Impact(m,weapon,false));
    }
    void fragment(Mob m){
        if(b.weapon()==Weapon.BOW&&hits.size()<24)hits.addLast(new Impact(m,Weapon.BOW,true));
    }
    void tick(ServerPlayer p,Journey r){
        if(r.phase()!=Journey.Phase.COMBAT||!Raid.valid(p)){reset();return;}
        if(combos.stale(r))reset();
        impactBursts=0;
        combos.tick(p,r);
        decay(p,r);
        fly(p,r);
        while(!hits.isEmpty()){
            Impact x=hits.removeFirst();
            if(Encounter.inCourt(r,p)&&x.weapon==b.weapon()&&Encounter.tagged(x.target,r)&&x.target.m_9236_()==p.m_284548_()){
                if(x.fragment)blast(p,r,x.target);
                else proc(p,r,x.target);
            }
        }
    }
    private void proc(ServerPlayer p,Journey r,Mob target){
        if(b.weapon()==Weapon.SPELL)SpellFlash.impact(p,r,target,Skill.ARCANE);
        int n=++strikes;
        if(b.rank(SPARK)>0&&n%(b.rank(STORM)>0?2:3)==0){
            int power=3*b.rank(SPARK);
            boolean storm=b.rank(STORM)>0;
            if(!lightning(p,r,target,power,0,storm)){
                hit(p,r,target,Skill.LIGHTNING,power);
                if(storm)area(p,r,target,4,Skill.LIGHTNING,power);
            }
        }
        if(b.rank(RING)>0&&n%(b.rank(TIDE)>0?2:4)==0){
            var zone=Zone.at(target,4);
            int power=4*b.rank(RING);
            boolean electric=combos.trigger(THUNDER_TIDE,0);
            combos.paint(p,electric?Kind.OVERLOAD:Kind.PULSE,zone);
            // One shared damage budget, even when the optional mod vetoes the discharge.
            if(!electric||!lightning(p,r,target,power,0,true)){
                var element=electric?Skill.LIGHTNING:Skill.HOLY;
                hit(p,r,target,element,power);
                area(p,r,target,4,element,power);
            }
            if(combos.trigger(UNDERTOW,0))combos.later(4,Kind.ECHO,zone,Skill.HOLY,power*.5f);
        }
        if(blade())slash(p,r,target,n);
        else if(b.weapon()==Weapon.BOW){
            if(marked==target&&valid(p,r,target)&&combos.trigger(HUNTER,6))
                combos.shoot(p,r,target,Missile.SEEKER,3+b.rank(MARK),0);
            marked=target;
            blast(p,r,target);
            if(n%3==0&&valid(p,r,target)&&combos.trigger(FIREWORK,0))
                combos.shoot(p,r,target,Missile.FLAME,5,2.75f);
        }else if(b.weapon()==Weapon.SPELL)resonate(p,r,target,n);
    }
    private void slash(ServerPlayer p,Journey r,Mob m,int n){
        int heal=n%3==0?b.rank(LEECH):0;
        if(b.rank(FRENZY)>0&&p.m_21223_()<p.m_21233_()*.5)heal++;
        if(heal>0){
            p.m_5634_(heal);
            combos.paint(p,Kind.SIPHON,Zone.at(m,1));
        }
        if((p.m_21223_()<p.m_21233_()*.5f||m.m_21223_()<m.m_21233_()*.3f)
                &&valid(p,r,m)&&combos.trigger(BLOOD_HUNT,20))
            combos.shoot(p,r,m,Missile.THORN,3+b.rank(REAP),0);
        var old=effects.get(m);
        if(old!=null&&old.broken>0&&valid(p,r,m)&&combos.trigger(BREAKER,20)
                &&!lightning(p,r,m,5,1,false)){
            hit(p,r,m,Skill.LIGHTNING,5);
            chain(p,r,m,Skill.LIGHTNING,1,5);
        }
        boolean axe=b.weapon()==Weapon.AXE;
        boolean heavy=n%((axe?2:3)-b.rank(TEMPEST))==0;
        int sweep=b.rank(SWEEP);
        if(!heavy&&sweep==0)return;
        double reach=(axe?3.5:6)+b.rank(EDGE);
        var zone=axe?Zone.at(m,reach):Zone.aim(p,m,reach,1.6+.4*b.rank(EDGE));
        if(heavy){
            combos.paint(p,axe?Kind.CLEAVE:Kind.SLASH,zone);
            if(b.rank(BLADESTORM)>0)combos.later(3,axe?Kind.CLEAVE:Kind.RETURN,zone,Skill.HOLY,6);
            if(valid(p,r,m)&&combos.trigger(BLOOD_EDGE,0))
                combos.shoot(p,r,m,Missile.BLADE,3+b.rank(LEECH),0);
            if(hit(p,r,m,Skill.HOLY,(axe?7:5)+5*b.rank(HEAVY))&&b.rank(SUNDER)>0){
                status(m).broken=60;
                combos.paint(p,Kind.SUNDER,Zone.at(m,1));
            }
        }
        if(sweep>0)combos.paint(p,Kind.SWEEP,Zone.aim(p,m,4,0));
        boolean swept=false;
        for(Mob other:Raid.guards(p,r.id(),12)){
            if(other==m)continue;
            if(sweep>0&&p.m_20280_(other)<=16)swept|=hit(p,r,other,Skill.HOLY,3*sweep);
            if(!heavy||!zone.contains(other))continue;
            if(hit(p,r,other,Skill.HOLY,axe?8:6)&&b.rank(SUNDER)>0)status(other).broken=60;
        }
        if(!swept&&sweep>0)hit(p,r,m,Skill.HOLY,sweep);
    }

    // Keep the actual bow's Forge arrow customization. Only the primary arrow
    // advances the attack chain. Extra arrows can converge on an isolated boss.
    boolean volley(ServerPlayer p,List<Mob> guards,Mob target,ItemStack bow,DamageRules.Hit event,
                   int power,int punch,boolean flame){
        double base=CombatStats.arrowDamage(b,power);
        double damage=base*(1+.06*b.rank(PIERCE));
        if(p.m_20280_(target)>=49)damage*=1.2+.15*b.rank(SIGHT);
        boolean charged=b.rank(CHARGE)>0&&(rounds+1)%(3-b.rank(SNIPER))==0;
        if(charged)damage*=1+.4*b.rank(CHARGE);
        if(!arrow(p,target,bow,event,damage,punch,flame,true))return false;
        rounds++;
        boolean salvo=b.rank(VOLLEY)>0&&rounds%(2-b.rank(SALVO))==0;
        if(charged||salvo){
            combos.paint(p,Kind.VOLLEY,Zone.aim(p,target,3,0));
            var run=EmberCrypt.current(p.m_284548_());
            if(run!=null&&run.id()==event.room()&&run.origin==event.origin()&&run.node()==event.node()
                    &&valid(p,run,target)){
                if(charged&&combos.trigger(LANCE,0))
                    combos.shoot(p,run,target,Missile.LANCE_BOLT,5+b.rank(CHARGE),0);
                if(salvo&&p.m_20280_(target)>=49&&combos.trigger(HIGH_ARC,0))
                    combos.shoot(p,run,target,Missile.ARROW,4+b.rank(SIGHT),0);
            }
        }
        int count=b.rank(SPLIT)+(salvo?b.rank(VOLLEY):0);
        int cursor=0;
        for(int i=0;i<count;i++){
            while(cursor<guards.size()&&guards.get(cursor)==target)cursor++;
            Mob victim=cursor<guards.size()?guards.get(cursor++):target;
            double rate=victim==target?.19:.42;
            arrow(p,victim,bow,event,base*rate*(1+.5*b.rank(RAIN)),0,false,false);
        }
        Combat.release(p);return true;
    }
    private boolean arrow(ServerPlayer p,Mob m,ItemStack bow,DamageRules.Hit event,
                          double damage,int punch,boolean flame,boolean primary){
        var world=p.m_284548_();
        var plain=new Arrow(world,p);
        plain.m_36781_(2);
        AbstractArrow shot=plain;
        if(bow.m_41720_() instanceof BowItem item){
            try{
                var custom=item.customArrow(plain);
                if(custom!=null)shot=custom;
            }catch(RuntimeException|LinkageError ex){
                if(WARNED.add(item.getClass()))
                    System.getLogger("embercrypt.bow").log(System.Logger.Level.WARNING,"Using a standard arrow for "+item.getClass().getName(),ex);
                shot=new Arrow(world,p);
                shot.m_36781_(2);
            }
        }
        if(shot!=plain)shot.m_5602_(p);
        // Modded replacement arrows inherit the same volley, distance and charge scaling.
        // Limit exceptional mod multipliers; the secondary damage budget stays proportional.
        double customBase=shot.m_36789_();
        double weight=Double.isFinite(customBase)&&customBase>0?max(.5,min(1.6,customBase/2)):1;
        shot.m_36781_(damage*weight);
        if(punch>0)shot.m_36735_(punch);
        if(flame)shot.m_20254_(100);
        if(primary&&b.rank(PIERCE)>0)shot.m_36767_((byte)max(shot.m_36796_(),b.rank(PIERCE)));
        Combat.aim(shot,p,m,event,primary);
        return world.m_7967_(shot);
    }
    private void blast(ServerPlayer p,Journey r,Mob m){
        if(b.rank(BLAST)==0)return;
        int force=3*b.rank(BLAST)+2*b.rank(FRAG);
        combos.paint(p,Kind.BLAST,Zone.at(m,3+b.rank(FRAG)));
        hit(p,r,m,Skill.FIRE,force);
        area(p,r,m,3+b.rank(FRAG),Skill.FIRE,force);
    }

    // One dispatch path for book attacks, including the two delayed drops. A rejected
    // Forge spawn cannot spend a round, create copies, or replay as dungeon damage.
    record Shot(Form form,float damage,boolean primary,double x,double y,double z){
        static final float RADIUS=3.25f;
    }
    private record Rain(Mob target,float damage,double side,int delay){}
    private static final class Bolt {
        Mob target;
        final Shot shot;
        double x,y,z;
        int age;
        Bolt(Mob m,Shot s){target=m;shot=s;x=s.x;y=s.y;z=s.z;}
    }
    private boolean release(ServerPlayer p,Journey r,Mob m,Form form,float damage,boolean primary,double side){
        boolean sky=form==Form.CASCADE;
        double x=sky?m.m_20185_()-1.6+side:p.m_20185_()+side;
        double y=sky?m.m_20186_()+8+abs(side):p.m_20188_()-.24+abs(side);
        double z=sky?m.m_20189_()-1.6-side:p.m_20189_()-side*.45;
        var shot=new Shot(form,damage,primary,x,y,z);
        var provider=SkillBook.provider();
        Skill spell=switch(form){case MISSILE->Skill.ARCANE;case ARROW->Skill.RIFT;case CASCADE->Skill.COMET;};
        switch(track(spell,provider==null?MagicSchool.Dispatch.FALLBACK:provider.fire(p,r,m,shot))){
            case SENT -> {}
            case REJECTED -> {return false;}
            case FALLBACK -> {
                if(bolts.size()>=(primary?12:11))return false;
                bolts.add(new Bolt(m,shot));
            }
        }
        SpellFlash.cast(p,r,m,spell,x,y,z,form.speed);
        return true;
    }
    boolean launch(ServerPlayer p,Journey r,Mob target){
        if(b.weapon()!=Weapon.SPELL||!valid(p,r,target))return false;
        Form form=b.form();
        float base=b.arcane();
        if(!release(p,r,target,form,base*form.power,true,0))return false;
        p.m_21011_(InteractionHand.MAIN_HAND,true);
        if(form==Form.CASCADE&&rain.size()<=4){
            rain.add(new Rain(target,base*.20f,-1.35,2));
            rain.add(new Rain(target,base*.20f,1.35,4));
        }
        if(++rounds%2==0&&b.rank(DOUBLE)>0)
            release(p,r,target,form==Form.MISSILE?form:Form.ARROW,base*.25f*b.rank(DOUBLE),false,-.6);
        return true;
    }
    private static Mob retarget(ServerPlayer p,Journey r,Mob target){
        if(valid(p,r,target))return target;
        for(var m:Raid.guards(p,r.id(),14))if(valid(p,r,m))return m;
        return null;
    }
    private void fly(ServerPlayer p,Journey r){
        for(int i=rain.size();i>0;i--){
            var drop=rain.removeFirst();
            if(drop.delay>1)rain.addLast(new Rain(drop.target,drop.damage,drop.side,drop.delay-1));
            else{
                var m=retarget(p,r,drop.target);
                if(m!=null)release(p,r,m,Form.CASCADE,drop.damage,false,drop.side);
            }
        }
        for(var it=bolts.iterator();it.hasNext();){
            Bolt bolt=it.next();var s=bolt.shot;
            if(++bolt.age>20){it.remove();continue;}
            Mob m=bolt.target=retarget(p,r,bolt.target);
            if(m==null){it.remove();continue;}
            double dx=m.m_20185_()-bolt.x,dy=(m.m_20186_()+m.m_20188_())*.5-bolt.y,dz=m.m_20189_()-bolt.z;
            double step=min(1,s.form.speed/max(.001,sqrt(dx*dx+dy*dy+dz*dz)));
            for(int i=0;i<3;i++){
                bolt.x+=dx*step/3;bolt.y+=dy*step/3;bolt.z+=dz*step/3;
                p.m_284548_().m_8767_(s.form==Form.MISSILE?ParticleTypes.f_175830_:ParticleTypes.f_123810_,
                    bolt.x,bolt.y+.12*sin(bolt.age+i*2),bolt.z,2,.04,.04,.04,.01);
            }
            if(step<1)continue;
            it.remove();
            if(m.m_6469_(Elements.source(p,Skill.ARCANE),s.damage)&&s.primary)echo(m,Weapon.SPELL);
            if(s.form==Form.CASCADE){
                p.m_284548_().m_8767_(ParticleTypes.f_175830_,bolt.x,bolt.y,bolt.z,14,.7,.26,.7,.09);
                area(p,r,m,Shot.RADIUS,Skill.ARCANE,s.damage);
            }else if(s.form==Form.ARROW)pierce(p,r,m,s);
        }
    }
    private void pierce(ServerPlayer p,Journey r,Mob target,Shot shot){
        double dx=target.m_20185_()-shot.x,dz=target.m_20189_()-shot.z;
        double length=hypot(dx,dz);
        if(length<.01)return;
        double ux=dx/length,uz=dz/length;
        for(Mob other:Raid.guards(p,r.id(),18)){
            if(other==target)continue;
            double x=other.m_20185_()-shot.x,z=other.m_20189_()-shot.z;
            double along=x*ux+z*uz;
            if(along>0&&along<=18&&abs(x*uz-z*ux)<.75)hit(p,r,other,Skill.ARCANE,shot.damage);
        }
    }
    private void resonate(ServerPlayer p,Journey r,Mob m,int n){
        var previous=effects.get(m);
        if(previous!=null&&previous.ice>0&&b.rank(SHATTER)>0){
            previous.ice=0;
            combos.paint(p,Kind.SHATTER,Zone.at(m,3));
            hit(p,r,m,Skill.ICE,8);area(p,r,m,3,Skill.ICE,8);
        }
        if(b.rank(BOUNCE)>0)
            chain(p,r,m,Skill.ARCANE,b.rank(BOUNCE),b.arcane()*.42f*(1+b.rank(NOVA)));
        if(n%4==0&&valid(p,r,m)&&combos.trigger(GLINT,0))
            combos.shoot(p,r,m,Missile.LIGHT,3+b.rank(STAR),0);
        if(n%(3-b.rank(CHORUS))!=0)return;
        int stars=b.rank(ORBIT)+(b.affinity()==Skill.ARCANE?1:0);
        Mob next=stars>0?retarget(p,r,m):null;
        if(next!=null)for(int i=0;i<stars;i++)
            release(p,r,next,Form.MISSILE,b.arcane()*.45f,false,(i%2==0?1:-1)*(.48+.28*i));
        if(METEOR.active(b)){
            Mob star=retarget(p,r,m);
            for(var other:Raid.guards(p,r.id(),14))if(other!=m&&valid(p,r,other)){star=other;break;}
            if(star!=null&&combos.trigger(METEOR,0))combos.shoot(p,r,star,Missile.COMET,b.arcane()*.6f,2.75f);
        }
        int thunder=b.rank(CHAIN)+(b.affinity()==Skill.LIGHTNING?1:0);
        if(thunder>0&&!lightning(p,r,m,4,thunder,false)){
            if(hit(p,r,m,Skill.LIGHTNING,4))charged(m);
            chain(p,r,m,Skill.LIGHTNING,thunder,5);
        }
        int fire=b.rank(EMBER)+(b.affinity()==Skill.FIRE?1:0);
        int frost=b.rank(RIME)+(b.affinity()==Skill.ICE?1:0);
        if(fire>0)accent(p,r,m,Skill.FIRE,2*fire);
        if(frost>0)accent(p,r,m,Skill.ICE,3*frost);
    }
    private boolean dispatched(ServerPlayer p,Journey r,Mob target,Skill kind,float damage,Mob origin){
        var provider=SkillBook.provider();
        return track(kind,provider==null?MagicSchool.Dispatch.FALLBACK:provider.accent(p,r,target,kind,damage,origin))
                !=MagicSchool.Dispatch.FALLBACK;
    }
    private void accent(ServerPlayer p,Journey r,Mob target,Skill kind,float damage){
        if(valid(p,r,target)&&!dispatched(p,r,target,kind,damage,null)&&hit(p,r,target,kind,damage))
            accentLanded(p,r,target,kind,damage);
    }
    // Native impacts arrive via LivingDamageEvent. Neither a miss nor a veto arms a debuff.
    void accentLanded(ServerPlayer p,Journey r,Mob m,Skill kind,float damage){
        SpellFlash.impact(p,r,m,kind);
        combos.landed(m,kind);
        if(kind==Skill.FIRE){
            Debuff effect=status(m);effect.burn=(int)damage;effect.heat=12;
        }else if(kind==Skill.ICE){
            status(m).ice=60;r.encounter.chill(m,30,b.rank(SHATTER)>0);
        }
    }
    void charged(Mob target){
        combos.landed(target,Skill.LIGHTNING);
        if(b.rank(ARC)>0)status(target).shock=60;
    }
    private boolean lightning(ServerPlayer p,Journey r,Mob target,float power,int jumps,boolean storm){
        var cause=jumps>0?MagicSchool.Bolt.RESONANCE:storm?MagicSchool.Bolt.STORM:MagicSchool.Bolt.SPARK;
        var provider=SkillBook.provider();
        if(provider==null){track(Skill.LIGHTNING,MagicSchool.Dispatch.FALLBACK);return false;}
        if(!valid(p,r,target)){
            // A queued killing blow can leave only the surrounding guards alive.
            // Do not spawn a chain on a corpse. Keep the same initial radius.
            if(!storm&&jumps==0)return false;
            if(!provider.lightningReady())return false;
            if(storm){
                for(var other:Raid.guards(p,r.id(),18))
                    if(other!=target&&other.m_20280_(target)<=16&&target.m_142582_(other)&&valid(p,r,other)
                            &&!lightning(p,r,other,power,0,false))
                        hit(p,r,other,Skill.LIGHTNING,power);
                return true;
            }
            Mob next=null;double best=100;
            for(var other:Raid.guards(p,r.id(),18)){
                double d=target.m_20280_(other);
                if(d<=best&&target.m_142582_(other)&&valid(p,r,other)){next=other;best=d;}
            }
            if(next==null)return true;
            target=next;power=5;jumps--;
        }
        var result=track(Skill.LIGHTNING,provider.lightning(p,r,target,power,jumps,cause));
        if(result==MagicSchool.Dispatch.SENT)SpellFlash.impact(p,r,target,Skill.LIGHTNING);
        return result!=MagicSchool.Dispatch.FALLBACK;
    }
    private void chain(ServerPlayer p,Journey r,Mob start,Skill element,int hops,float strength){
        var pool=new ArrayList<>(Raid.guards(p,r.id(),18));
        pool.remove(start);
        Mob from=start;
        for(int i=0;i<hops;i++){
            Mob next=null;double best=100;
            for(Mob m:pool){
                double dist=from.m_20280_(m);
                if(dist<=best&&from.m_142582_(m)&&valid(p,r,m)){best=dist;next=m;}
            }
            if(next==null){
                // Never lose every bounce on a single enemy. Return unused energy once.
                if(valid(p,r,start)){
                    float refund=strength*.4f*(hops-i);
                    if(element!=Skill.ARCANE||!dispatched(p,r,start,element,refund,from==start?null:from)){
                        if(hit(p,r,start,element,refund)&&element==Skill.ARCANE)combos.landed(start,element);
                    }
                }
                break;
            }
            pool.remove(next);
            if(element==Skill.ARCANE&&dispatched(p,r,next,element,strength,from)){from=next;continue;}
            for(int j=1;j<=5;j++){
                double t=j/6d;
                p.m_284548_().m_8767_(element==Skill.LIGHTNING?ParticleTypes.f_175830_:ParticleTypes.f_123810_,
                    from.m_20185_()*(1-t)+next.m_20185_()*t,from.m_20186_()+1,
                    from.m_20189_()*(1-t)+next.m_20189_()*t,2,.06,.08,.06,.02);
            }
            if(hit(p,r,next,element,strength)){
                if(element==Skill.LIGHTNING)charged(next);
                else if(element==Skill.ARCANE)combos.landed(next,element);
            }
            from=next;
        }
    }
    private void decay(ServerPlayer p,Journey r){
        for(var it=effects.entrySet().iterator();it.hasNext();){
            var e=it.next();var effect=e.getValue();var m=e.getKey();
            if(!m.m_6084_()||!Encounter.tagged(m,r)){it.remove();continue;}
            if(effect.broken>0)effect.broken--;
            if(effect.shock>0)effect.shock--;
            if(effect.ice>0)effect.ice--;
            if(effect.heat>0&&--effect.heat%6==0){
                if(b.rank(PYRE)>0){
                    combos.paint(p,Kind.PYRE,Zone.at(m,3.5));
                    hit(p,r,m,Skill.FIRE,effect.burn+3);
                    area(p,r,m,3.5,Skill.FIRE,effect.burn+3);
                }else hit(p,r,m,Skill.FIRE,effect.burn);
            }
            if(!effect.active())it.remove();
        }
    }
    private void area(ServerPlayer p,Journey r,Mob center,double radius,Skill element,float amount){
        for(Mob other:Raid.guards(p,r.id(),18))
            if(other!=center&&other.m_20280_(center)<=radius*radius&&center.m_142582_(other))
                hit(p,r,other,element,amount);
    }
    boolean hit(ServerPlayer p,Journey r,Mob m,Skill element,float amount){
        if(!(amount>0)||!valid(p,r,m)||!m.m_6469_(Elements.source(p,element),amount))return false;
        // A pack struck by several overlapping areas needs at most eight small
        // impact bursts per tick. The damage above is never gated by this cap.
        if(impactBursts++>=8)return true;
        SpellFlash.impact(p,r,m,element);
        var provider=SkillBook.provider();
        if(provider==null||!provider.impactParticles(p,element,m.m_20185_(),m.m_20186_()+1,m.m_20189_(),5)){
            var particle=switch(element){
                case FIRE->ParticleTypes.f_123744_;case ICE->ParticleTypes.f_175821_;
                case LIGHTNING->ParticleTypes.f_175830_;case HOLY->ParticleTypes.f_123810_;
                default->ParticleTypes.f_123745_;
            };
            p.m_284548_().m_8767_(particle,m.m_20185_(),m.m_20186_()+1,m.m_20189_(),5,.2,.18,.2,.04);
        }
        return true;
    }
}
