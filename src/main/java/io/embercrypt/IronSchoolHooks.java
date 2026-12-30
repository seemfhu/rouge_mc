package io.embercrypt;

import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.WeakHashMap;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile;
import io.redspace.ironsspellbooks.entity.spells.blood_slash.BloodSlashProjectile;
import io.redspace.ironsspellbooks.entity.spells.guiding_bolt.GuidingBoltProjectile;
import io.redspace.ironsspellbooks.entity.spells.ball_lightning.BallLightning;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Optional projectile listeners. Basic spell discovery and casting can run without these. */
public final class IronSchoolHooks {
    private record Aim(int id,int room,int origin,int node,long time,String spell,Skill skill){}
    private enum Trigger { BOOK, ACCENT, LIGHTNING, SUPPORT }
    // Only IDs are retained. A weak flight ledger must never retain the entity through its world.
    private record WaterHit(Trigger kind,Weapon weapon,int target,Set<Integer> contacts,Set<Integer> landed){
        WaterHit(Trigger kind,Weapon weapon,int target){this(kind,weapon,target,new HashSet<>(),new HashSet<>());}
    }
    private record Flight(int room,int origin,int node,long time,Skill skill,int ranks,float power,boolean primary,boolean conjured,int owner,int hops,WaterHit water){
        Flight consumed(){return new Flight(room,origin,node,time,skill,0,power,false,conjured,owner,0,water);}
    }
    private static final String MARK="embercrypt:formation";
    private static final int MAX_ACTIVE=24;
    private final Map<ServerPlayer,Aim> releasing=new WeakHashMap<>();
    private final Map<AbstractMagicProjectile,Flight> flights=new WeakHashMap<>();
    private final Map<ServerPlayer,Aim> pending=new WeakHashMap<>();
    IronSchoolHooks(){MinecraftForge.EVENT_BUS.register(this);}
    void prepare(ServerPlayer p,Mob target,Journey run,Skill skill,String id){
        cancel(p);
        if(target!=null)pending.put(p,new Aim(target.m_19879_(),run.id(),run.origin,run.node(),
                p.m_284548_().m_46467_(),id,skill));
    }
    void cancel(ServerPlayer p){pending.remove(p);releasing.remove(p);}
    // Movement packets can rotate a strafing player between initiation and projectile spawn.
    @SubscribeEvent public void aimAtRelease(SpellOnCastEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||event.getCastSource()!=CastSource.SPELLBOOK)return;
        var a=pending.get(p);
        if(a==null||!a.spell.equals(event.getSpellId()))return;
        pending.remove(p);
        if(!Raid.valid(p))return;
        var world=p.m_284548_();long elapsed=world.m_46467_()-a.time;
        if(elapsed<0||elapsed>5)return;
        var run=EmberCrypt.session(world);
        if(a.room!=run.id()||a.origin!=run.origin||a.node!=run.node()||run.phase()!=Journey.Phase.COMBAT)return;
        var targets=Raid.guards(p,run.id(),Skill.RANGE);
        if(targets.isEmpty())return;
        Mob target=targets.get(0);
        for(var m:targets)if(m.m_19879_()==a.id){target=m;break;}
        Combat.face(p,target);
        releasing.put(p,new Aim(target.m_19879_(),a.room,a.origin,a.node,world.m_46467_(),a.spell,a.skill));
    }
    private static boolean matches(Skill s,AbstractMagicProjectile q){
        return switch(s){
            case FIRE -> q instanceof FireboltProjectile;
            case ICE -> q instanceof IcicleProjectile;
            case ARCANE -> q instanceof MagicMissileProjectile;
            case BLOOD -> q instanceof BloodSlashProjectile;
            case HOLY -> q instanceof GuidingBoltProjectile;
            case LIGHTNING -> q instanceof BallLightning;
            default -> false;
        };
    }
    boolean accent(ServerPlayer p,Journey run,AbstractMagicProjectile q,Skill element,Mob target){
        return supplement(p,run,q,element,Trigger.ACCENT,target.m_19879_());
    }
    boolean support(ServerPlayer p,Journey run,AbstractMagicProjectile q,Skill element){
        return supplement(p,run,q,element,Trigger.SUPPORT,-1);
    }
    boolean lightning(ServerPlayer p,Journey run,AbstractMagicProjectile q,boolean resonance){
        return supplement(p,run,q,resonance?Skill.CHAIN:Skill.LIGHTNING,Trigger.LIGHTNING,-1);
    }
    private boolean supplement(ServerPlayer p,Journey run,AbstractMagicProjectile q,Skill element,Trigger kind,int target){
        if(q.m_19749_()!=p||q.m_9236_()!=p.m_284548_()||!run.modern())return false;
        var source=new WaterHit(kind,Raid.of(p).kit.blessings.weapon(),target);
        return insert(p,q,true,new Flight(run.id(),run.origin,run.node(),p.m_284548_().m_46467_(),
                element,0,q.getDamage(),false,true,p.m_19879_(),0,source));
    }
    boolean insert(ServerPlayer p,Journey run,AbstractMagicProjectile q,Awakening.Shot shot){
        int owner=p.m_19879_();
        return insert(p,q,!shot.primary(),new Flight(run.id(),run.origin,run.node(),p.m_284548_().m_46467_(),
                Skill.ARCANE,0,shot.damage(),shot.primary(),true,owner,0,new WaterHit(Trigger.BOOK,Weapon.SPELL,-1)));
    }
    boolean insert(ServerPlayer p,Journey run,AbstractMagicProjectile q,FormationEffects.Shot shot){
        boolean primary=shot.primary()!=null;
        return insert(p,q,shot.copy(),new Flight(run.id(),run.origin,run.node(),p.m_284548_().m_46467_(),
                primary?shot.primary():shot.type().element,primary?Raid.of(p).kit.runes:0,shot.damage(),
                primary,true,p.m_19879_(),shot.connections()>0?0:shot.hops(),null));
    }
    private boolean insert(ServerPlayer p,AbstractMagicProjectile q,boolean copy,Flight flight){
        int count=0;
        for(Flight f:flights.values())if(f.conjured&&f.owner==flight.owner&&++count>=(copy?MAX_ACTIVE-6:MAX_ACTIVE))return false;
        q.getPersistentData().m_128405_(MARK,1);
        flights.put(q,flight);
        if(p.m_284548_().m_7967_(q))return true;
        flights.remove(q);return false;
    }
    // Never let a saved, disconnected formation resume with no room or owner information.
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void reload(EntityJoinLevelEvent event){
        if(event.getEntity() instanceof AbstractMagicProjectile q&&q.m_9236_() instanceof ServerLevel
             &&q.getPersistentData().m_128441_(MARK)){
            Flight f=flights.get(q);
            if(f==null||!f.conjured||!EmberCrypt.vault(q.m_9236_()))event.setCanceled(true);
        }
    }
    @SubscribeEvent public void expire(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel level)
                ||flights.isEmpty()||!EmberCrypt.vault(level))return;
        Journey run=EmberCrypt.session(level);
        long now=level.m_46467_();
        var it=flights.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            Flight f=entry.getValue();
            if(!f.conjured())continue;
            var q=entry.getKey();
            if(q==null||!q.m_6084_()){it.remove();continue;}
            if(q.m_9236_()!=level)continue;
            if(now<f.time||now-f.time>lifetime(f)||run.id()!=f.room||run.origin!=f.origin||run.node()!=f.node||
                run.phase()!=Journey.Phase.COMBAT||!(q.m_19749_() instanceof ServerPlayer p)
                ||p.m_19879_()!=f.owner||p.m_284548_()!=level||!Raid.valid(p)){
                it.remove();q.m_146870_();
            }
        }
    }
    private static int lifetime(Flight f){
        if(f.water!=null)return switch(f.water.kind){
            case BOOK -> 12;
            case ACCENT,SUPPORT -> 18;
            case LIGHTNING -> 34; // Up to four jumps at six ticks each, plus one cleanup wave.
        };
        if(f.conjured())return f.skill==Skill.LIGHTNING||f.skill==Skill.CHAIN?55:30;
        return f.skill==Skill.LIGHTNING?100:60;
    }
    // Only the matching native projectile in this release tick can open a new sequence.
    @SubscribeEvent(priority=EventPriority.LOWEST) public void spawned(EntityJoinLevelEvent event){
        if(!(event.getEntity() instanceof AbstractMagicProjectile q)
                ||!(q.m_19749_() instanceof ServerPlayer p)||flights.containsKey(q))return;
        Aim a=releasing.get(p);
        if(a==null||!matches(a.skill,q))return;
        releasing.remove(p);
        if(!Raid.valid(p)||a.time!=p.m_284548_().m_46467_())return;
        Journey run=EmberCrypt.session(p.m_284548_());
        if(a.room!=run.id()||a.origin!=run.origin||a.node!=run.node()||run.phase()!=Journey.Phase.COMBAT){
            event.setCanceled(true);return;
        }
        var raid=Raid.of(p);
        int ranks=raid.kit.runes;
        float power=q.getDamage();
        if(Moon.city(run.atlas()))q.getPersistentData().m_128405_(MARK,1);
        flights.put(q,new Flight(a.room,a.origin,a.node,a.time,a.skill,ranks,power,true,false,0,0,null));
        raid.skills.effects.launch(p,run,ranks,a.skill,a.id,power,0);
    }
    private static boolean current(Flight f,ServerPlayer p,Mob mob){
        if(!Raid.valid(p)||mob.m_9236_()!=p.m_284548_()||!mob.m_19880_().contains("ec_guard_"+f.room))return false;
        var run=EmberCrypt.session(p.m_284548_());
        if(f.water!=null&&(!run.modern()||Raid.of(p).kit.blessings.weapon()!=f.water.weapon
                ||f.water.kind==Trigger.ACCENT&&f.water.target!=mob.m_19879_()
                ||!Encounter.inCourt(run,p)||p.m_20280_(mob)>18*18||!p.m_142582_(mob)))return false;
        long age=p.m_284548_().m_46467_()-f.time;
        return (!f.conjured()||p.m_19879_()==f.owner)&&age>=0&&age<=lifetime(f)&&run.id()==f.room
                &&run.origin==f.origin&&run.node()==f.node&&run.phase()==Journey.Phase.COMBAT
                &&(!Moon.city(run.atlas())||Encounter.tagged(mob,run));
    }
    @SubscribeEvent public void protect(LivingAttackEvent event){
        if(!(event.getSource().m_7640_() instanceof AbstractMagicProjectile q)
                ||!(event.getEntity().m_9236_() instanceof ServerLevel))return;
        Flight f=flights.get(q);
        if(f==null){if(q.getPersistentData().m_128441_(MARK))event.setCanceled(true);return;}
        boolean ok=q.m_19749_() instanceof ServerPlayer p&&event.getEntity() instanceof Mob mob&&current(f,p,mob);
        // A comet can report entity and floor contacts in the same tick. Book shots
        // have one damage budget per victim, independent of their one shared proc.
        if(ok&&f.water!=null)ok=f.water.contacts.add(event.getEntity().m_19879_());
        DungeonHit.set(event.getSource(),ok);
        if(!ok)event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void impact(LivingDamageEvent event){
        if(!(event.getAmount()>0)||!(event.getSource().m_7640_() instanceof AbstractMagicProjectile q)
                ||!(q.m_19749_() instanceof ServerPlayer p)||!(event.getEntity() instanceof Mob mob))return;
        Flight f=flights.get(q);
        if(f==null||!current(f,p,mob))return;
        if(f.water!=null&&f.water.kind!=Trigger.BOOK){
            // Never count an auxiliary strike as a weapon hit. Only a successful
            // damage event can arm a status, once for each allowed victim.
            if(!f.water.contacts.contains(mob.m_19879_())||!f.water.landed.add(mob.m_19879_()))return;
            var style=Raid.of(p).dive.style;
            if(f.water.kind==Trigger.ACCENT)
                style.accentLanded(p,EmberCrypt.session(p.m_284548_()),mob,f.skill,f.power);
            else if(f.water.kind==Trigger.LIGHTNING&&f.skill==Skill.CHAIN)style.charged(mob);
            return;
        }
        if(!f.primary&&f.hops==0)return;
        // Consume before scheduling so even a piercing or exploding projectile can only start one chain.
        flights.put(q,f.consumed());
        if(f.water!=null){
            Raid.of(p).echo(p,mob,Weapon.SPELL,event.getAmount());
            return;
        }
        var fx=Raid.of(p).skills.effects;
        var run=EmberCrypt.session(p.m_284548_());
        if(f.primary)fx.impact(p,run,f.ranks,f.skill,mob,f.power);
        else fx.chain(p,run,f.skill,mob,f.power,f.hops);
    }
    public void bolt(ServerPlayer p,Skill skill,Mob target,float damage,Journey run){
        var world=p.m_284548_();
        AbstractMagicProjectile q=switch(skill){
            case FIRE -> new FireboltProjectile(world,p);
            case ICE -> new IcicleProjectile(world,p);
            case ARCANE -> new MagicMissileProjectile(world,p);
            case BLOOD -> new BloodSlashProjectile(world,p);
            case HOLY -> new GuidingBoltProjectile(world,p);
            case LIGHTNING -> new BallLightning(world,p);
            default -> null;
        };
        if(q==null)return;
        double x=p.m_20185_(),y=p.m_20188_()-.12,z=p.m_20189_();
        double dx=target.m_20185_()-x,dy=(target.m_20186_()+target.m_20188_())*.5-y,dz=target.m_20189_()-z;
        double length=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(length<.001)return;
        q.m_6034_(x,y,z);
        if(skill==Skill.ICE)q.m_20242_(true);
        q.setDamage(damage);
        q.shoot(new Vec3(dx/length,dy/length,dz/length));
        flights.put(q,new Flight(run.id(),run.origin,run.node(),world.m_46467_(),skill,0,damage,false,false,0,0,null));
        if(!world.m_7967_(q))flights.remove(q);
        else if(Moon.city(run.atlas()))q.getPersistentData().m_128405_(MARK,1);
    }
}
