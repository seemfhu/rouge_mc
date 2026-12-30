package io.embercrypt;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.registries.ForgeRegistries;
import static io.embercrypt.Relics.*;

/** Apothic Attributes owns the roll, multiplier and particles when both attributes exist. */
final class Criticals {
    private static final UUID CHANCE_ID=UUID.fromString("dfa242fa-2ed1-42a4-8a61-d9c764bcc871");
    private static final UUID DAMAGE_ID=UUID.fromString("311c90c8-eac5-47ac-844e-a56202669bdf");
    private static final Attribute CHANCE=lookup("crit_chance"),DAMAGE=lookup("crit_damage");
    private static Attribute lookup(String path){
        return ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("attributeslib",path));
    }
    static boolean present(ServerPlayer p){
        return CHANCE!=null&&DAMAGE!=null&&p.m_21051_(CHANCE)!=null&&p.m_21051_(DAMAGE)!=null;
    }
    static int chanceBonus(Kit kit){
        if(kit.blessings.active())return kit.blessings.critChance();
        return (kit.style==Doctrine.HAWK?20:0)+(kit.has(FOCUS)?15:0)+(kit.has(FANG)?5:0);
    }
    static int damageBonus(Kit kit){
        if(kit.blessings.active())return kit.blessings.critDamage();
        return (kit.style==Doctrine.HAWK?50:0)+(kit.has(FANG)?50:0);
    }
    // Only used without AttributesLib. A single roll covers the fractional part
    // above any guaranteed crits. Additional tiers decay like the native bonus.
    static float fallback(int chance,int damage,int roll){
        float total=1,step=1.5f+damage/100f;
        while(chance>roll&&step>1){
            total*=step;
            chance-=100;
            step*=.85f;
        }
        return total;
    }
    private static void update(AttributeInstance attr,UUID id,double bonus){
        if(attr==null)return;
        AttributeModifier current=attr.m_22111_(id);
        if(current!=null){
            if(current.m_22218_()==bonus)return;
            attr.m_22120_(id);
        }
        if(bonus!=0)attr.m_22118_(new AttributeModifier(id,"EmberCrypt",bonus,AttributeModifier.Operation.ADDITION));
    }
    static void apply(ServerPlayer p,Kit kit,boolean active){
        if(CHANCE==null||DAMAGE==null)return;
        var chance=p.m_21051_(CHANCE);
        var damage=p.m_21051_(DAMAGE);
        boolean enable=active&&chance!=null&&damage!=null;
        update(chance,CHANCE_ID,enable?chanceBonus(kit)/100d:0d);
        update(damage,DAMAGE_ID,enable?damageBonus(kit)/100d:0d);
    }
    static CombatStats totals(ServerPlayer p,CombatStats stats){
        if(!present(p))return stats;
        return stats.nativeTotals(Math.round(p.m_21133_(CHANCE)*10000)/100d,
                (int)Math.round(p.m_21133_(DAMAGE)*100));
    }
}
