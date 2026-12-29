package io.embercrypt;

import java.util.Map;
import java.util.WeakHashMap;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Loaded only after Forge confirms the optional mod. No third-party classes in the core API. */
public final class IronSchool implements MagicSchool {
    private record Aim(int id,int room,int origin,long time,String spell,Skill skill){}
    private record Flight(int room,int origin,long time,Skill skill,int ranks,float power,boolean primary){}
    private final Map<ServerPlayer,Aim> releasing=new WeakHashMap<>();
    private final Map<AbstractMagicProjectile,Flight> flights=new WeakHashMap<>();
    private final Map<ServerPlayer,Aim> pending=new WeakHashMap<>();
    IronSchool(){MinecraftForge.EVENT_BUS.register(this);}
    private AbstractSpell spell(Skill skill){
        if(skill==Skill.SHOCK)return null;
        var key=new ResourceLocation("irons_spellbooks",skill.path);
        var spell=SpellRegistry.getSpell(key);
        if(spell==null||!key.toString().equals(spell.getSpellId())||!spell.isEnabled()
              ||spell.getCastType()!=CastType.INSTANT||spell.getMaxLevel()<1)return null;
        return spell;
    }
    public boolean enabled(Skill s){return spell(s)!=null;}
    private int level(AbstractSpell spell,int base){
        return Math.min(spell.getMaxLevel(),Math.max(spell.getMinLevel(),base));
    }
    public Info inspect(ServerPlayer p,Skill skill,int base){
        AbstractSpell spell=spell(skill);
        if(spell==null)return null;
        var data=MagicData.getPlayerMagicData(p);
        var cd=data.getPlayerCooldowns().getSpellCooldowns().get(spell.getSpellId());
        int rank=level(spell,base);
        return new Info(rank,Math.max(0,(int)data.getMana()),Math.max(0,spell.getManaCost(rank)),
            cd==null?0:Math.max(1,cd.getCooldownRemaining()),data.isCasting());
    }
    public boolean start(ServerPlayer p,Skill skill,int base,Mob target,Journey run){
        AbstractSpell spell=spell(skill);
        if(spell==null||skill.missile()&&target==null)return false;
        var data=MagicData.getPlayerMagicData(p);
        // attemptInitiateCast cancels an existing cast if called while busy.
        if(data.isCasting()||data.getPlayerCooldowns().isOnCooldown(spell))return false;
        int rank=spell.getLevelFor(level(spell,base),p);
        if(rank<1||!p.m_7500_()&&data.getMana()<spell.getManaCost(rank))return false;
        if(target!=null)Combat.face(p,target);
        pending.remove(p);releasing.remove(p);
        if(target!=null)pending.put(p,new Aim(target.m_19879_(),run.id(),run.origin,
                p.m_284548_().m_46467_(),spell.getSpellId(),skill));
        boolean started=false;
        try{
            started=spell.attemptInitiateCast(ItemStack.f_41583_,rank,p.m_284548_(),p,
                    CastSource.SPELLBOOK,true,"mainhand");
            return started;
        }finally{
            if(!started){pending.remove(p);releasing.remove(p);}
        }
    }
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
        if(a.room!=run.id()||a.origin!=run.origin||run.phase()!=Journey.Phase.COMBAT)return;
        var targets=Raid.guards(p,run.id(),Skill.RANGE);
        if(targets.isEmpty())return;
        Mob target=targets.get(0);
        for(var m:targets)if(m.m_19879_()==a.id){target=m;break;}
        Combat.face(p,target);
        releasing.put(p,new Aim(target.m_19879_(),a.room,a.origin,world.m_46467_(),a.spell,a.skill));
    }
    private static boolean matches(Skill s,AbstractMagicProjectile q){
        return switch(s){
            case FIRE -> q instanceof FireboltProjectile;
            case ICE -> q instanceof IcicleProjectile;
            case ARCANE -> q instanceof MagicMissileProjectile;
            default -> false;
        };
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
        if(a.room!=run.id()||a.origin!=run.origin||run.phase()!=Journey.Phase.COMBAT)return;
        var raid=Raid.of(p);
        int ranks=raid.kit.runes;
        float power=q.getDamage();
        flights.put(q,new Flight(a.room,a.origin,a.time,a.skill,ranks,power,true));
        raid.skills.effects.launch(p,run,ranks,a.skill,a.id,power,0);
    }
    private static boolean current(Flight f,ServerPlayer p,Mob mob){
        if(!Raid.valid(p)||mob.m_9236_()!=p.m_284548_()||!mob.m_19880_().contains("ec_guard_"+f.room))return false;
        var run=EmberCrypt.session(p.m_284548_());
        long age=p.m_284548_().m_46467_()-f.time;
        return age>=0&&age<=60&&run.id()==f.room&&run.origin==f.origin&&run.phase()==Journey.Phase.COMBAT;
    }
    @SubscribeEvent public void protect(LivingAttackEvent event){
        if(!(event.getSource().m_7640_() instanceof AbstractMagicProjectile q)
                ||!(event.getEntity().m_9236_() instanceof ServerLevel))return;
        Flight f=flights.get(q);
        if(f!=null&&(!(q.m_19749_() instanceof ServerPlayer p)||!(event.getEntity() instanceof Mob mob)
                ||!current(f,p,mob)))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void impact(LivingDamageEvent event){
        if(!(event.getAmount()>0)||!(event.getSource().m_7640_() instanceof AbstractMagicProjectile q)
                ||!(q.m_19749_() instanceof ServerPlayer p)||!(event.getEntity() instanceof Mob mob))return;
        Flight f=flights.get(q);
        if(f==null||!f.primary||!current(f,p,mob))return;
        flights.put(q,new Flight(f.room,f.origin,f.time,f.skill,0,f.power,false));
        Raid.of(p).skills.effects.impact(p,EmberCrypt.session(p.m_284548_()),f.ranks,f.skill,mob,f.power);
    }
    public void bolt(ServerPlayer p,Skill skill,Mob target,float damage,Journey run){
        var world=p.m_284548_();
        AbstractMagicProjectile q=switch(skill){
            case FIRE -> new FireboltProjectile(world,p);
            case ICE -> new IcicleProjectile(world,p);
            case ARCANE -> new MagicMissileProjectile(world,p);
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
        flights.put(q,new Flight(run.id(),run.origin,world.m_46467_(),skill,0,damage,false));
        if(!world.m_7967_(q))flights.remove(q);
    }
}
