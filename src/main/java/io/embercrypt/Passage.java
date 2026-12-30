package io.embercrypt;

import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import io.embercrypt.VaultNet.PassageCue;
import static io.embercrypt.VaultNet.PassageCue.*;

/**
 * Short server-side barriers for dimension travel and a one-frame floor capture.
 * A client may release its own wait, never request a destination or advance a run.
 * All mutations run on the server thread. No pending transition is persisted.
 */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class Passage {
    private Passage(){}
    private static final int ENTRY_TICKS=32,VICTORY_TICKS=65,FLOOR_TICKS=8;
    private static int serial;
    private static final Map<ServerPlayer,Wait> trips=new WeakHashMap<>();
    private static final Map<Journey,Wait> floors=new WeakHashMap<>();
    // Respawn replaces the ServerPlayer. Do not retain either instance while
    // the death screen is open, and never let a different world inherit a cue.
    private static final Map<MinecraftServer,Map<UUID,PassageCue>> deaths=new WeakHashMap<>();
    private static int token(){return serial=serial==Integer.MAX_VALUE?1:serial+1;}
    private static final class Wait {
        final int token,mode,room,origin;
        final Map<ServerPlayer,Boolean> viewers=new WeakHashMap<>();
        int remaining;
        Wait(int mode,int room,int origin,int limit){
            token=token();
            this.mode=mode;this.room=room;this.origin=origin;remaining=limit;
        }
        void join(ServerPlayer p){
            if(viewers.putIfAbsent(p,false)==null)
                VaultNet.cue(p,new PassageCue(token,mode,room,origin));
        }
        void end(ServerPlayer p,Journey result){
            if(viewers.remove(p)==null)return;
            if(result==null){
                VaultNet.cue(p,new PassageCue(token,CANCEL,room,origin));
            }else if(mode==ENTRY||mode==FLOOR){
                // Atlas rows can share a template id. Send the actual pad after
                // server teleport, including its terrace, before the next HUD frame.
                int x=(int)Math.floor(p.m_20185_()),z=(int)Math.floor(p.m_20189_());
                int half=(int)Math.round(2*(p.m_20186_()-Arena.height(result.id())-1));
                VaultNet.cue(p,new PassageCue(token,ARRIVE,result.id(),result.origin,x,z,
                    Math.max(0,Math.min(4,half))));
            }else VaultNet.cue(p,new PassageCue(token,ARRIVE,result.id(),result.origin));
        }
        boolean ready(){return !viewers.containsValue(false)||--remaining<=0;}
    }
    static void covered(ServerPlayer p,int token){
        Wait trip=trips.get(p);
        if(trip!=null&&trip.token==token)trip.viewers.replace(p,true);
        for(Wait floor:floors.values())if(floor.token==token)floor.viewers.replace(p,true);
    }
    static boolean travelling(ServerPlayer p){return trips.containsKey(p);}
    private static boolean start(ServerPlayer p,Wait trip){
        if(trips.putIfAbsent(p,trip)!=null)return false;
        trip.join(p);
        return true;
    }
    static boolean begin(ServerPlayer p,Journey current){
        return start(p,new Wait(ENTRY,current==null?-1:current.id(),current==null?0:current.origin,ENTRY_TICKS));
    }
    static boolean victory(ServerPlayer p,Journey current){
        if(current.phase()!=Journey.Phase.COMPLETE||!EmberCrypt.vault(p.m_284548_()))return false;
        return start(p,new Wait(VICTORY,current.id(),current.origin,VICTORY_TICKS));
    }
    static boolean cancelEntry(ServerPlayer p){
        Wait trip=trips.get(p);
        if(trip==null||trip.mode!=ENTRY)return false;
        cancelTravel(p);
        return true;
    }
    private static void cancelTravel(ServerPlayer p){
        Wait trip=trips.remove(p);
        if(trip!=null)trip.end(p,null);
    }
    static void tickTravel(ServerLevel level){
        if(trips.isEmpty())return;
        boolean vault=EmberCrypt.vault(level);
        if(!vault&&level!=level.m_7654_().m_129783_())return;
        // A single traveler must not force a full online-player scan for 65 ticks.
        for(ServerPlayer p:List.copyOf(trips.keySet())){
            if(p.m_284548_()!=level)continue;
            var trip=trips.get(p);
            if(trip==null)continue;
            if(!p.m_6084_()||vault!=(trip.mode==VICTORY)||(!vault&&p.m_20159_())){
                cancelTravel(p);
                continue;
            }
            if(!trip.ready())continue;
            // Remove first: teleport itself fires PlayerChangedDimensionEvent.
            trips.remove(p);
            if(trip.mode==ENTRY)trip.end(p,EmberCrypt.finishEntry(p));
            else{
                var run=EmberCrypt.current(level);
                boolean valid=run!=null&&run.phase()==Journey.Phase.COMPLETE
                    &&run.id()==trip.room&&run.origin==trip.origin;
                trip.end(p,valid&&EmberCrypt.finishExit(p)?run:null);
            }
        }
    }
    static boolean gate(ServerLevel level,Journey run,boolean atDoor){
        if(!atDoor||run.phase()!=Journey.Phase.OPEN||run.id()%3!=2
                ||run.id()+1>=Arena.COUNT||!VaultNet.online()){
            cancelFloor(run);
            return atDoor;
        }
        var wait=floors.get(run);
        if(wait==null){
            wait=new Wait(FLOOR,run.id()+1,run.origin,FLOOR_TICKS);
            floors.put(run,wait);
            for(ServerPlayer p:level.m_6907_())if(Raid.valid(p))wait.join(p);
            return false;
        }
        // Keep checking the actual door until commit. No client can hold the
        // party here indefinitely or advance without first clearing the room.
        for(ServerPlayer p:List.copyOf(wait.viewers.keySet()))
            if(!Raid.valid(p)||p.m_284548_()!=level)wait.end(p,null);
        return wait.ready();
    }
    static void cancelFloor(Journey run){
        var wait=floors.remove(run);
        if(wait!=null)for(var p:List.copyOf(wait.viewers.keySet()))wait.end(p,null);
    }
    static void landGroup(ServerLevel level,Journey run){
        var wait=floors.remove(run);
        for(ServerPlayer p:List.copyOf(level.m_6907_())){
            if(!Raid.valid(p))continue;
            EmberCrypt.ascend(p,level,run);
            if(wait!=null)wait.end(p,run);
        }
        if(wait!=null)for(var p:List.copyOf(wait.viewers.keySet()))wait.end(p,null);
    }
    static void cancel(ServerPlayer p){
        cancelTravel(p);
        for(var wait:floors.values())wait.end(p,null);
    }
    // Do not keep the player blind while something is attacking in the source world.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void hit(LivingDamageEvent e){
        if(e.getAmount()>0&&e.getEntity() instanceof ServerPlayer p)cancelTravel(p);
    }
    // A failure is observational. No teleport, respawn request, NBT or inventory
    // edits and no ACK barrier. The server emits ARRIVE only after actual respawn.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof ServerPlayer p))return;
        cancel(p);
        var level=p.m_284548_();
        if(!VaultNet.online()||!EmberCrypt.vault(level))return;
        var pending=deaths.computeIfAbsent(level.m_7654_(),s->new HashMap<>());
        var run=EmberCrypt.current(level);
        var cue=new PassageCue(token(),FAILURE,run==null?-1:run.id(),run==null?0:run.origin);
        if(pending.putIfAbsent(p.m_20148_(),cue)==null)VaultNet.cue(p,cue);
    }
    private static PassageCue forgetDeath(ServerPlayer p){
        var pending=deaths.get(p.m_284548_().m_7654_());
        return pending==null?null:pending.remove(p.m_20148_());
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var cue=forgetDeath(p);
        if(cue!=null)VaultNet.cue(p,new PassageCue(cue.token(),ARRIVE,cue.room(),cue.origin()));
    }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e){
        // Respawn may also change the dimension. Its token belongs to the new
        // player and survives this notification in either event order.
        if(e.getEntity() instanceof ServerPlayer p)cancel(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            forgetDeath(p);
            trips.remove(p);
            for(var wait:floors.values())wait.viewers.remove(p);
        }
    }
}
