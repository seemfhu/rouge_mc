package io.embercrypt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class FireFoodRule {
    private FireFoodRule(){}
    public static boolean inVault(Player p){
        return p instanceof ServerPlayer server && EmberCrypt.vault(server.m_284548_());
    }
}
