package io.embercrypt;

import net.minecraft.server.level.ServerPlayer;

/**
 * Endless defeat already freezes the player's score into an individual exit
 * ticket and marks the player as withdrawn. Keep that exact ticket alive on
 * the boat. Other players can keep fighting and earning their own score.
 */
final class VoyageHold {
    private VoyageHold(){}
    private static final int LEASE=20*60;
    static void send(ServerPlayer player,VaultNet.PassageCue cue,Passage.Wait wait){
        if(wait.mode==VaultNet.PassageCue.VICTORY&&wait.exit!=null&&wait.exit.endless()){
            // Return travel does not use the entry/floor landing coordinates.
            // Encode only the server-frozen score, never a client amount.
            cue=new VaultNet.PassageCue(cue.token(),cue.mode(),cue.room(),cue.origin(),wait.exit.cleared(),0,-3001);
            wait.remaining=LEASE;
        }
        VaultNet.cue(player,cue);
    }
    static void keep(ServerPlayer player,Tactics.Decision d){
        if(d.action()!=Tactics.AGAIN||d.value()!=-3001)return;
        var own=Passage.trips.get(player);
        if(own!=null&&own.token==d.token()&&own.mode==VaultNet.PassageCue.VICTORY&&
                own.exit!=null&&own.exit.endless()&&Boolean.FALSE.equals(own.viewers.get(player)))own.remaining=LEASE;
    }
}
