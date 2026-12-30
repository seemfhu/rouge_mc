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
 * Server barriers cover both ends of travel. Covered and revealed are distinct acknowledgements.
 * A client may release its own wait, never request a destination or advance a run.
 * All mutations run on the server thread. Only a victory entitlement survives logout.
 */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class Passage {
    private Passage(){}
    private static final int ENTRY_TICKS=32,VICTORY_TICKS=65;
    // FloorTide gives up after twelve seconds. Allow for its final packet on
    // slow connections, then force the viewport open and resume the party.
    static final int REVEAL_TICKS=300;
    private static final Map<ServerPlayer,Reveal> reveals=new WeakHashMap<>();
    private static final class Reveal {
        final Journey run;
        final int token,room;
        int remaining=REVEAL_TICKS;
        Reveal(Journey run,int token){this.run=run;this.token=token;this.room=run.id();}
    }
    static boolean revealing(Journey run){
        for(var pending:reveals.values())
            if(pending.run==run&&pending.room==run.id())return true;
        return false;
    }
    private static void abortReveal(ServerPlayer p){
        var pending=reveals.remove(p);
        if(pending!=null)VaultNet.cue(p,new PassageCue(pending.token,CANCEL,pending.room,pending.run.origin));
    }
    private static void tickReveals(ServerLevel level){
        if(reveals.isEmpty()||!EmberCrypt.vault(level))return;
        var run=EmberCrypt.current(level);
        for(var p:List.copyOf(reveals.keySet())){
            var pending=reveals.get(p);
            if(pending==null)continue;
            if(p.m_284548_()!=level){
                if(run==pending.run)abortReveal(p);
                continue;
            }
            if(!Raid.valid(p)||run!=pending.run||pending.room!=pending.run.id()||
                    --pending.remaining<=0)abortReveal(p);
        }
    }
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
        Exit exit;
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
                // A party waits for all participating viewers. A late joiner
                // cannot freeze an existing fight by repeatedly entering.
                if(mode==FLOOR||result.phase()==Journey.Phase.READY)
                    reveals.put(p,new Reveal(result,token));
                VaultNet.cue(p,new PassageCue(token,ARRIVE,result.id(),result.origin,x,z,
                    Math.max(0,Math.min(4,half))));
            }else VaultNet.cue(p,new PassageCue(token,ARRIVE,room,origin));
        }
        boolean ready(){return !viewers.containsValue(false)||--remaining<=0;}
    }
    // Positive tokens acknowledge initial coverage. A negative token can
    // acknowledge only the matching recipient's already-issued ARRIVE.
    static void covered(ServerPlayer p,int token){
        if(token<0){
            TidePrize.reveal(p,-token);
            var pending=reveals.get(p);
            if(pending!=null&&pending.token==-token&&pending.room==pending.run.id()&&
                EmberCrypt.current(p.m_284548_())==pending.run)reveals.remove(p);
            return;
        }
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
    private static final String RETURN="embercrypt.endlessExit.";
    record Exit(int origin,int room,int cleared,boolean endless){}
    private static Exit saved(ServerPlayer p){
        var tag=p.getPersistentData();
        if(!tag.m_128441_(RETURN+"run"))return null;
        return new Exit(tag.m_128451_(RETURN+"run"),tag.m_128451_(RETURN+"room"),
            tag.m_128451_(RETURN+"cleared"),tag.m_128451_(RETURN+"endless")==1);
    }
    private static void forget(ServerPlayer p){
        var tag=p.getPersistentData();
        for(String key:List.of("run","room","cleared","endless","paused"))tag.m_128473_(RETURN+key);
    }
    private static Exit freeze(ServerPlayer p,Journey run,boolean paused){
        var tag=p.getPersistentData();
        var old=saved(p);
        if(old!=null)return old;
        tag.m_128405_(RETURN+"run",run.origin);
        tag.m_128405_(RETURN+"room",run.id());
        tag.m_128405_(RETURN+"cleared",run.endlessCleared());
        tag.m_128405_(RETURN+"endless",run.endless()>0?1:0);
        if(paused)tag.m_128405_(RETURN+"paused",1);
        return new Exit(run.origin,run.id(),run.endlessCleared(),run.endless()>0);
    }
    static boolean returning(ServerPlayer p,Journey run){
        var tag=p.getPersistentData();
        return tag.m_128441_(RETURN+"run")&&tag.m_128451_(RETURN+"run")==run.origin&&tag.m_128451_(RETURN+"paused")==0;
    }
    static boolean extracting(ServerPlayer p){
        var trip=trips.get(p);
        return trip!=null&&trip.exit!=null;
    }
    static boolean foreignReturn(ServerPlayer p){
        var trip=trips.get(p);
        if(trip==null||trip.exit==null)return false;
        var run=EmberCrypt.current(p.m_284548_());
        return run==null||run.origin!=trip.origin;
    }
    private static boolean extract(ServerPlayer p,Exit exit){
        p.getPersistentData().m_128473_(RETURN+"paused");
        var wait=new Wait(VICTORY,exit.room,exit.origin,VICTORY_TICKS);
        wait.exit=exit;
        return start(p,wait);
    }
    private static void resume(ServerLevel level){
        var players=level.m_6907_();
        if(players==null)return;
        for(var p:players){
            if(travelling(p)||!p.m_6084_())continue;
            var exit=saved(p);
            if(exit==null)continue;
            var run=EmberCrypt.session(level);
            // A disconnect without a leave decision can resume the same stage.
            // Never join a replacement expedition or earn floors cleared offline.
            if(p.getPersistentData().m_128451_(RETURN+"paused")==1&&run.origin==exit.origin&&
                    (run.endless()>0)==exit.endless&&run.endlessCleared()==exit.cleared)forget(p);
            else extract(p,exit);
        }
    }
    static boolean victory(ServerPlayer p,Journey current){
        if((current.phase()!=Journey.Phase.COMPLETE&&!current.inEndless())||!EmberCrypt.vault(p.m_284548_()))return false;
        if(current.modern())return !current.defeated&&extract(p,freeze(p,current,false));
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
        if(trip!=null){Departure.clear(p);trip.end(p,null);}
    }
    static void tickTravel(ServerLevel level){
        tickReveals(level);
        boolean vault=EmberCrypt.vault(level);
        if(vault)resume(level);
        if(trips.isEmpty())return;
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
            if(trip.mode==ENTRY)trip.end(p,Departure.travel(p));
            else{
                var run=EmberCrypt.current(level);
                // The server already froze the personal award when starting this trip.
                boolean valid=run!=null&&(trip.exit!=null||
                    run.phase()==Journey.Phase.COMPLETE&&run.id()==trip.room&&run.origin==trip.origin);
                boolean returned=valid&&EmberCrypt.finishExit(p);
                if(returned&&trip.exit!=null){
                    TidePrize.home(p,trip.exit,trip.token);
                    forget(p);
                }
                trip.end(p,returned?run:null);
            }
        }
    }
    static boolean gate(ServerLevel level,Journey run,boolean atDoor){
        if(!atDoor||run.phase()!=Journey.Phase.OPEN||run.id()%3!=2
                ||run.id()+1>=Arena.COUNT||!VaultNet.online()){
            cancelFloor(run);
            return atDoor;
        }
        // Keep checking the actual door until commit. Clients cannot grant access.
        return group(run,level.m_6907_().stream().filter(Raid::valid).toList(),run.id()+1,run.origin);
    }
    static boolean replaying(Journey run){
        var wait=floors.get(run);
        return wait!=null&&wait.room==0;
    }
    static boolean replayGate(Journey old,List<ServerPlayer> team){
        // The restart stays in this dimension, just like a lift. Its target
        // is room zero in a new region, never room zero in the cleared city.
        return group(old,team,0,old.origin-Atlas.EXPEDITION);
    }
    private static boolean group(Journey run,List<ServerPlayer> team,int room,int origin){
        var wait=floors.get(run);
        if(wait==null){
            wait=new Wait(FLOOR,room,origin,ENTRY_TICKS);
            floors.put(run,wait);
            for(var p:team)wait.join(p);
            return false;
        }
        for(var p:List.copyOf(wait.viewers.keySet()))if(!team.contains(p))wait.end(p,null);
        // A player joining after the first cue still needs their own reveal and
        // acknowledgement. They share the original deadline with the party.
        for(var p:team)wait.join(p);
        return wait.ready();
    }
    static void cancelFloor(Journey run){finishGroup(run,null);}
    static void finishGroup(Journey source,Journey destination){
        var wait=floors.remove(source);
        if(wait!=null)for(var p:List.copyOf(wait.viewers.keySet()))
            wait.end(p,destination!=null&&Raid.valid(p)?destination:null);
    }
    static void landGroup(ServerLevel level,Journey run){
        var wait=floors.remove(run);
        for(ServerPlayer p:List.copyOf(level.m_6907_())){
            if(!Raid.valid(p))continue;
            EmberCrypt.ascend(p,level,run);
            if(wait!=null){
                // A sprint across the old threshold must not push the player
                // into the next encounter while the clouds are still clearing.
                p.m_20334_(0,0,0);p.f_19864_=true;
                wait.end(p,run);
            }
        }
        if(wait!=null)for(var p:List.copyOf(wait.viewers.keySet()))wait.end(p,null);
    }
    static void cancel(ServerPlayer p){
        abortReveal(p);
        cancelTravel(p);
        for(var wait:floors.values())wait.end(p,null);
    }
    // Do not keep the player blind while something is attacking in the source world.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void hit(LivingDamageEvent e){
        if(!e.isCanceled()&&e.getAmount()>0&&e.getEntity() instanceof ServerPlayer p&&!extracting(p))cancelTravel(p);
    }
    // A failure is observational. No teleport, respawn request, NBT or inventory
    // edits and no ACK barrier. The server emits ARRIVE only after actual respawn.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent e){
        if(e.isCanceled()||!(e.getEntity() instanceof ServerPlayer p))return;
        var level=p.m_284548_();
        var run=EmberCrypt.current(level);
        if(extracting(p)||run!=null&&run.modern()&&(run.endless()>0||run.phase()==Journey.Phase.COMPLETE))return;
        Departure.clear(p);cancel(p);
        if(!VaultNet.online()||!EmberCrypt.vault(level))return;
        var pending=deaths.computeIfAbsent(level.m_7654_(),s->new HashMap<>());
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
        if(cue!=null){
            VaultNet.cue(p,new PassageCue(cue.token(),ARRIVE,cue.room(),cue.origin()));
            EmberCrypt.afterRespawn(p,cue);
        }
    }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent e){
        // Respawn may also change the dimension. Its token belongs to the new
        // player and survives this notification in either event order.
        if(e.getEntity() instanceof ServerPlayer p){Departure.clear(p);cancel(p);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var run=EmberCrypt.current(p.m_284548_());
            if(run!=null&&run.modern()&&!run.defeated&&Raid.valid(p)&&
                    (run.phase()==Journey.Phase.COMPLETE||run.inEndless()))freeze(p,run,true);
            Departure.clear(p);
            forgetDeath(p);
            reveals.remove(p);
            trips.remove(p);
            for(var wait:floors.values())wait.viewers.remove(p);
        }
    }
}
