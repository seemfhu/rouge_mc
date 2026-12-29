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
