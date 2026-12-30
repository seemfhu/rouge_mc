package io.embercrypt;

import java.util.EnumMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/** The native projectiles keep their own damage types. Only dungeon pulses use these keys. */
final class Elements extends DamageSource {
    private Elements(ServerPlayer p,Skill skill){
        super(p.m_284548_().m_9598_().m_175515_(Registries.f_268580_).m_246971_(TYPES.get(skill)),p);
    }
    private static final EnumMap<Skill,ResourceKey<DamageType>> TYPES=new EnumMap<>(Skill.class);
    private static void add(Skill s,String id){
        TYPES.put(s,ResourceKey.m_135785_(Registries.f_268580_,new ResourceLocation("embercrypt",id)));
    }
    static{
        add(Skill.SHOCK,"shock");add(Skill.FIRE,"flame");add(Skill.ICE,"frost");add(Skill.ARCANE,"arcane");
        add(Skill.BLOOD,"blood");add(Skill.HOLY,"holy");add(Skill.LIGHTNING,"shock");
        add(Skill.POISON,"nature");add(Skill.BLOOM,"nature");add(Skill.FLARE,"flame");
        add(Skill.BRAND,"flame");add(Skill.PYRE,"flame");
        add(Skill.RIFT,"arcane");add(Skill.ORBIT,"arcane");
        add(Skill.THORN,"nature");add(Skill.GROVE,"nature");
        add(Skill.RIME,"frost");add(Skill.HAIL,"frost");
        add(Skill.COMET,"arcane");add(Skill.GLACIER,"frost");add(Skill.CHAIN,"shock");
    }
    static DamageSource source(ServerPlayer p,Skill s){
        return new Elements(p,s);
    }
}
