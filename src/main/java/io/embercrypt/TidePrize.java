package io.embercrypt;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only a successful server-side extraction creates credit. A reveal ACK can
 * shorten the display delay, never create credit or select its amount. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class TidePrize {
    private TidePrize(){}
    private static final String KEEP="PlayerPersisted", KEY="embercrypt.prize.";
    private static final Map<ServerPlayer,Timer> timers=new WeakHashMap<>();
    private static final class Timer {
        final int token;
        int left=Passage.REVEAL_TICKS;
        Timer(int token){this.token=token;}
    }
    static void home(ServerPlayer p,Journey run,int token,int cleared){
        if(!run.modern()||(run.phase()!=Journey.Phase.COMPLETE&&!run.inEndless())||run.defeated||!home(p))return;
        home(p,new Passage.Exit(run.origin,run.id(),Math.min(run.endlessCleared(),Math.max(0,cleared)),run.endless()>0),token);
    }
    static void home(ServerPlayer p,Passage.Exit exit,int token){
        if(!home(p))return;
        var root=p.getPersistentData();
        var data=root.m_128469_(KEEP);
        if(data.m_128441_(KEY+"last")&&data.m_128451_(KEY+"last")==exit.origin())return;
        int total=(int)Math.min(Integer.MAX_VALUE,1L+(exit.endless()?Math.max(0,exit.cleared()):0));
        int due=(int)Math.min(Integer.MAX_VALUE,(long)total+Math.max(0,data.m_128451_(KEY+"due")));
        data.m_128405_(KEY+"last",exit.origin());
        data.m_128405_(KEY+"due",due);
        data.m_128405_(KEY+"receipt",total);
        data.m_128405_(KEY+"endless",exit.endless()?1:0);
        root.m_128365_(KEEP,data);
        timers.put(p,new Timer(token));
    }
    private static boolean home(ServerPlayer p){return p.m_284548_()==p.m_284548_().m_7654_().m_129783_();}
    static boolean pending(ServerPlayer p){return timers.containsKey(p);}
    static void reveal(ServerPlayer p,int token){
        var t=timers.get(p);
        if(t==null||t.token!=token||!home(p))return;
        timers.remove(p);
        deliver(p);
    }
    private static void deliver(ServerPlayer p){
        if(!p.m_6084_()||!home(p))return;
        var root=p.getPersistentData();
        if(!root.m_128441_(KEEP))return;
        var data=root.m_128469_(KEEP);
        int due=data.m_128451_(KEY+"due");
        int total=data.m_128451_(KEY+"receipt");
        if(due<=0&&total<=0)return;
        // Avoid world drops and bound work even with a very large credit.
        for(int i=0;i<4&&due>0;i++){
            ItemStack stack=MoonKey.CASKET.get().m_7968_();
            // Inventory.add can discard overflow for creative players. Offer at
            // most what one empty or compatible existing main slot can hold.
            int room=0;
            for(int slot=0;slot<36;slot++){
                var at=p.m_150109_().m_8020_(slot);
                if(at.m_41619_()){room=64;break;}
                if(ItemStack.m_150942_(at,stack))room=Math.max(room,64-at.m_41613_());
            }
            if(room==0)break;
            int n=Math.min(room,due);
            stack.m_41769_(n-1);
            p.m_150109_().m_36054_(stack);
            int left=stack.m_41613_();
            due-=n-left;
            data.m_128405_(KEY+"due",due);
            if(left!=0)break;
        }
        if(total>0&&VaultNet.online()){
            int mode=data.m_128451_(KEY+"endless")==1?Tactics.END_WIN:Tactics.WON;
            var icons=new ArrayList<>(Collections.nCopies(5,ItemStack.f_41583_));
            icons.set(0,MoonKey.CASKET.get().m_7968_());
            VaultNet.present(p,new Tactics.Sheet(total,mode,data.m_128451_(KEY+"last"),
                    List.of(),List.of(),icons,List.of(),due));
            data.m_128405_(KEY+"receipt",0);
        }else if(due==0)EmberCrypt.tip(p,"水城宝匣已补发至背包");
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||!home(p))return;
        var wait=timers.get(p);
        if(wait!=null){
            if(--wait.left>0)return;
            timers.remove(p);
        }else if(p.m_284548_().m_46467_()%20!=0)return;
        // Also pays out after reconnect, respawn or making inventory space.
        deliver(p);
    }
}
