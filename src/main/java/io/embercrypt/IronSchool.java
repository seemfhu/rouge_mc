package io.embercrypt;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Only loaded after Forge confirms the optional mod. */
public final class IronSchool implements MagicSchool {
    private IronSchoolHooks hooks;
    IronSchool(){
        IronSchoolHooks listeners=null;
        try{listeners=new IronSchoolHooks();}
        catch(LinkageError|RuntimeException e){
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
                    "Iron projectile listeners unavailable, keeping native casting",e);
        }
        hooks=listeners;
    }
    private final java.util.EnumSet<Skill> unavailable=java.util.EnumSet.noneOf(Skill.class);
    @Override public Dispatch accent(ServerPlayer p,Journey run,Mob target,Skill element,float damage,Mob origin){
        if(hooks==null||unavailable.contains(element))return Dispatch.FALLBACK;
        boolean inserting=false;
        try{
            if(!enabled(element.path))return Dispatch.FALLBACK;
            var q=IronSchoolAccents.make(p,target,element,damage,origin);
            inserting=true;
            return hooks.accent(p,run,q,element,target)?Dispatch.SENT:Dispatch.REJECTED;
        }catch(LinkageError|RuntimeException ex){
            unavailable.add(element);
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Bonus projectile unavailable: "+element,ex);
            return inserting?Dispatch.REJECTED:Dispatch.FALLBACK;
        }
    }
    private boolean sparks=true;
    @Override public boolean impactParticles(ServerPlayer p,Skill element,double x,double y,double z,int count){
        if(!sparks)return false;
        try{return IronSchoolAccents.particles(p,element,x,y,z,count);}
        catch(LinkageError|RuntimeException ignored){sparks=false;return false;}
    }
    private boolean chainBroken;
    @Override public boolean lightningReady(){
        if(hooks==null||chainBroken)return false;
        try{return enabled(Skill.CHAIN.path)&&IronSchoolChain.supported();}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    @Override public Dispatch lightning(ServerPlayer p,Journey run,Mob target,float power,int jumps,Bolt cause){
        if(!lightningReady())return Dispatch.FALLBACK;
        boolean inserting=false;
        try{
            var q=new IronSchoolChain(p,run,target,power,jumps,cause==Bolt.STORM);
            inserting=true;
            return hooks.lightning(p,run,q,cause==Bolt.RESONANCE)?Dispatch.SENT:Dispatch.REJECTED;
        }catch(LinkageError|RuntimeException ex){
            chainBroken=true;
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Chain lightning unavailable",ex);
            return inserting?Dispatch.REJECTED:Dispatch.FALLBACK;
        }
    }
    private final java.util.EnumSet<Blessings.Form> disabled=java.util.EnumSet.noneOf(Blessings.Form.class);
    @Override public Dispatch fire(ServerPlayer p,Journey run,Mob target,Awakening.Shot shot){
        if(hooks==null||disabled.contains(shot.form()))return Dispatch.FALLBACK;
        boolean inserting=false;
        try{
            if(!enabled(shot.form().spell))return Dispatch.FALLBACK;
            var q=IronSchoolEntities.automatic(p,target,shot);
            inserting=true;
            return hooks.insert(p,run,q,shot)?Dispatch.SENT:Dispatch.REJECTED;
        }catch(LinkageError|RuntimeException ex){
            disabled.add(shot.form());
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Book projectile failed: "+shot.form(),ex);
            return inserting?Dispatch.REJECTED:Dispatch.FALLBACK;
        }
    }
    private final java.util.EnumSet<FormationEffects.Missile> broken=java.util.EnumSet.noneOf(FormationEffects.Missile.class);
    private boolean enabled(FormationEffects.Missile type){
        return enabled(type.path);
    }
    private boolean enabled(String path){
        var id=new ResourceLocation("irons_spellbooks",path);
        var s=SpellRegistry.getSpell(id);
        return s!=null&&id.toString().equals(s.getSpellId())&&s.isEnabled();
    }
    public String formations(){
        if(hooks==null)return "地牢元素";
        int count=0;
        for(var type:FormationEffects.Missile.values()){
            try{if(!broken.contains(type)&&enabled(type))count++;}
            catch(LinkageError|RuntimeException ignored){}
        }
        int total=FormationEffects.Missile.values().length;
        return "铁魔法实体 "+count+"/"+total+(count<total?" · 其余用地牢元素":"");
    }
    @Override public Dispatch support(ServerPlayer p,Journey run,Mob target,FormationEffects.Shot shot){
        if(hooks==null||broken.contains(shot.type()))return Dispatch.FALLBACK;
        boolean inserting=false;
        try{
            if(!enabled(shot.type()))return Dispatch.FALLBACK;
            var q=IronSchoolEntities.create(p,target,shot);
            inserting=true;
            return hooks.support(p,run,q,shot.type().element)?Dispatch.SENT:Dispatch.REJECTED;
        }catch(LinkageError|RuntimeException failure){
            broken.add(shot.type());
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Resonance unavailable: "+shot.type(),failure);
            return inserting?Dispatch.REJECTED:Dispatch.FALLBACK;
        }
    }
    public Dispatch conjure(ServerPlayer p,Journey run,Mob target,FormationEffects.Shot shot){
        if(hooks==null||broken.contains(shot.type()))return Dispatch.FALLBACK;
        boolean inserting=false;
        try{
            if(!enabled(shot.type()))return Dispatch.FALLBACK;
            var q=IronSchoolEntities.create(p,target,shot);
            inserting=true;
            return hooks.insert(p,run,q,shot)?Dispatch.SENT:Dispatch.REJECTED;
        }catch(LinkageError|RuntimeException ex){
            broken.add(shot.type());
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Formation entity failed: "+shot.type(),ex);
            return inserting?Dispatch.REJECTED:Dispatch.FALLBACK;
        }
    }
    private boolean visual=true;
    public boolean tremor(ServerPlayer p,double radius){
        if(!visual)return false;
        try{
            IronSchoolTremor.play(p,radius);
            return true;
        }catch(LinkageError|RuntimeException e){
            visual=false;
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,"Native tremor visuals unavailable",e);
            return false;
        }
    }
    public boolean projectiles(){return hooks!=null;}
    public void bolt(ServerPlayer p,Skill skill,Mob target,float damage,Journey run){
        if(hooks==null)return;
        try{hooks.bolt(p,skill,target,damage,run);}
        catch(LinkageError|RuntimeException ex){
            hooks=null;
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
                    "Iron projectile creation failed, keeping native casting",ex);
        }
    }
    private AbstractSpell find(Skill s,ResourceLocation key){
        try{
            var result=SpellRegistry.getSpell(key);
            if(result!=null&&key.toString().equals(result.getSpellId()))return result;
        }catch(NoSuchMethodError ignored){
            // Some versions expose only the registry handles.
        }
        var ref=switch(s){
            case FIRE -> SpellRegistry.FIREBOLT_SPELL;
            case ICE -> SpellRegistry.ICICLE_SPELL;
            case ARCANE -> SpellRegistry.MAGIC_MISSILE_SPELL;
            case BLOOD -> SpellRegistry.BLOOD_SLASH_SPELL;
            case HOLY -> SpellRegistry.GUIDING_BOLT_SPELL;
            case LIGHTNING -> SpellRegistry.BALL_LIGHTNING_SPELL;
            case HEAL -> SpellRegistry.HEAL_SPELL;
            default -> null;
        };
        return ref!=null&&ref.isPresent()?ref.get():null;
    }
    private String reason(Skill skill,AbstractSpell spell){
        if(spell==null||!("irons_spellbooks:"+skill.path).equals(spell.getSpellId()))return "未注册";
        if(!spell.isEnabled())return "配置禁用";
        if(spell.getCastType()!=CastType.INSTANT)return "非瞬发";
        if(spell.getMaxLevel()<1)return "等级上限无效";
        return null;
    }
    private AbstractSpell lookup(Skill skill){
        return find(skill,new ResourceLocation("irons_spellbooks",skill.path));
    }
    private AbstractSpell spell(Skill skill){
        if(skill==Skill.SHOCK)return null;
        var result=lookup(skill);
        return reason(skill,result)==null?result:null;
    }
    public String unavailable(Skill skill){return reason(skill,lookup(skill));}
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
        if(hooks!=null)hooks.prepare(p,target,run,skill,spell.getSpellId());
        boolean started=false;
        try{
            started=spell.attemptInitiateCast(ItemStack.f_41583_,rank,p.m_284548_(),p,
                    CastSource.SPELLBOOK,true,"mainhand");
            return started;
        }finally{
            if(!started&&hooks!=null)hooks.cancel(p);
        }
    }
}
