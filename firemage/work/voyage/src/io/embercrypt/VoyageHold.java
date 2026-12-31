package io.embercrypt;

import net.minecraft.server.level.ServerPlayer;

/**
 * Both kinds of successful exit already have a server-frozen, per-player ticket.
 * Start the ship only after the player has chosen to leave, or fallen in endless.
 */
final class VoyageHold {
    private VoyageHold(){}
    private static final int LEASE=20*60;
    static void send(ServerPlayer player,VaultNet.PassageCue cue,Passage.Wait wait){
        if(wait.mode==VaultNet.PassageCue.VICTORY&&wait.exit!=null){
            // Return travel does not use the entry/floor landing coordinates.
            // Encode only the server-frozen score, never a client amount.
            cue=new VaultNet.PassageCue(cue.token(),cue.mode(),cue.room(),cue.origin(),
                wait.exit.cleared(),wait.exit.endless()?1:0,-3003);
            FireLedger.finalReport(player,cue.origin());
            wait.remaining=LEASE;
        }
        VaultNet.cue(player,cue);
    }
    static void keep(ServerPlayer player,Tactics.Decision d){
        if(d.action()!=Tactics.AGAIN||d.value()!=-3003)return;
        var own=Passage.trips.get(player);
        if(own!=null&&own.token==d.token()&&own.mode==VaultNet.PassageCue.VICTORY&&
                own.exit!=null&&Boolean.FALSE.equals(own.viewers.get(player)))own.remaining=LEASE;
    }
}
