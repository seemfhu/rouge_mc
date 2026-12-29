package io.embercrypt;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/** Per-source permission. Forge evaluates LivingAttackEvent before vanilla's cooldown gate. */
public interface DungeonHit {
    TagKey<DamageType> COOLDOWN=TagKey.m_203882_(Registries.f_268580_,
            new ResourceLocation("minecraft","bypasses_cooldown"));

    void embercrypt$rapid(boolean active);

    static void set(DamageSource source,boolean active){
        if(source instanceof DungeonHit hit)hit.embercrypt$rapid(active);
    }
}
