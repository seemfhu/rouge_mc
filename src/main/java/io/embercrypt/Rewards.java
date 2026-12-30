package io.embercrypt;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/** A snapshot around one successful mutation. Never infer pickups from HUD syncs,
 * a restored ledger, or the balance after multiple kills and purchases. */
record Rewards(int gold,int potions,int smith,int magic,int relics) {
    static Rewards before(Kit k){
        return new Rewards(k.gold,k.potions,k.smith,k.magic,k.relics);
    }

    void send(ServerPlayer player,Journey run,Kit k,Entity source){
        send(player,run,k,source.m_20185_(),source.m_20186_(),source.m_20189_(),List.of());
    }
    void send(ServerPlayer player,Journey run,Kit k,double x,double y,double z,List<ItemStack> moved){
        int coins=Math.max(0,k.gold-gold),bottles=Math.max(0,k.potions-potions);
        int forge=Math.max(0,k.smith-smith),spells=Math.max(0,k.magic-magic);
        int added=k.relics&~relics;
        if((coins|bottles|forge|spells|added)==0&&moved.isEmpty())return;
        // A successful draft grants exactly one relic. Zero is reserved for no relic.
        int relic=added==0?0:Integer.numberOfTrailingZeros(added)+1;
        VaultNet.burst(player,new VaultNet.Burst(x,y,z,moved,run.origin,run.seed(),run.id()/3,
                coins,bottles,forge,spells,relic));
    }
}
