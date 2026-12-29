package io.embercrypt;

import java.util.Map;
import java.util.WeakHashMap;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Loaded only after Forge confirms the optional mod. No third-party classes in the core API. */
public final class IronSchool implements MagicSchool {
    private record Aim(int id,int room,int origin,long time,String spell){}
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
        boolean started=spell.attemptInitiateCast(ItemStack.f_41583_,rank,p.m_284548_(),p,
                CastSource.SPELLBOOK,true,"mainhand");
        pending.remove(p);
        if(started&&target!=null)pending.put(p,new Aim(target.m_19879_(),run.id(),run.origin,
                p.m_284548_().m_46467_(),spell.getSpellId()));
        return started;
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
        for(var m:targets)if(m.m_19879_()==a.id){Combat.face(p,m);return;}
        if(!targets.isEmpty())Combat.face(p,targets.get(0));
    }
}
