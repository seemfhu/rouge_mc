package io.embercrypt;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One player's weapon for one expedition. The client returns only an offer id.
 * Live stacks are moved by reference, never reconstructed from a packet or a save. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class Loadout {
    public record Choice(int id,Weapon weapon,ItemStack icon){}
    public static final int MAX_CHOICES=38;
    private record Candidate(int slot,ItemStack stack,Choice choice){}
    private static final int OFFHAND=40,WORN=41;
    private static final String KEY="embercrypt_gear_";
    private static final Map<ServerPlayer,Loadout> ACTIVE=new WeakHashMap<>();
    private static final AtomicInteger NEXT=new AtomicInteger();
    private List<Candidate> offered=List.of();
    private Weapon mode=Weapon.OTHER;
    private int origin,source=-1,hand=-1,previous=-1,slots;
    private String key="";
    private ItemStack live,displaced;
    public Weapon weapon(){return mode;}
    public int bookSlots(){return slots;}

    private static boolean bar(int slot){return slot>=0&&slot<9;}
    private static boolean usable(int slot){return slot>=0&&slot<36||slot==OFFHAND;}
    private static boolean permitted(Weapon w){return w.enabled()||w==Weapon.SPELL;}
    private static ItemStack stack(ServerPlayer p,int slot){
        return slot==WORN?Weapon.Books.worn(p):p.m_150109_().m_8020_(slot);
    }
    private static void swap(Inventory bag,int a,int b){
        ItemStack first=bag.m_8020_(a),second=bag.m_8020_(b);
        bag.m_6836_(a,second);bag.m_6836_(b,first);
    }
    private static void sync(ServerPlayer p,int slot,boolean contents){
        Inventory bag=p.m_150109_();
        if(contents){
            bag.m_6596_();
            if(p.f_36095_!=null)p.f_36095_.m_38946_();
        }
        if(bar(slot)&&bag.f_35977_!=slot){
            bag.f_35977_=slot;
            if(p.f_8906_!=null)p.f_8906_.m_9829_(new ClientboundSetCarriedItemPacket(slot));
        }
    }
    private void add(List<Candidate> list,int slot,ItemStack item,Weapon w){
        for(var c:offered)if(c.slot==slot&&c.stack==item&&w==c.choice.weapon&&
                ItemStack.m_150942_(c.choice.icon,item)&&c.choice.icon.m_41613_()==item.m_41613_()){
            list.add(c);return;
        }
        int id=NEXT.updateAndGet(v->v==Integer.MAX_VALUE?1:v+1);
        list.add(new Candidate(slot,item,new Choice(id,w,item.m_41777_())));
    }
    public List<Choice> choices(ServerPlayer p){
        if(hand>=0)return List.of();
        var picks=new ArrayList<Candidate>();
        int selected=p.m_150109_().f_35977_,empty=-1;
        // Selected hand first, then the rest of the hotbar, backpack and offhand. Skip armor.
        for(int i=-1;i<=WORN;i++){
            if(i==selected||i>=0&&!usable(i)&&i!=WORN)continue;
            int slot=i<0?selected:i;
            if(!usable(slot)&&slot!=WORN)continue;
            ItemStack item=stack(p,slot);
            if(item==null||item.m_41619_()){
                if(slot!=WORN&&empty<0)empty=slot;
                continue;
            }
            Weapon w=Weapon.of(item);
            if(permitted(w)&&w!=Weapon.FIST)add(picks,slot,item,w);
        }
        // An empty hand must be a genuinely empty slot, never overwrite a stack.
        if(picks.isEmpty()&&empty>=0)add(picks,empty,stack(p,empty),Weapon.FIST);
        offered=List.copyOf(picks);
        return offered.stream().map(Candidate::choice).toList();
    }
    public boolean choose(ServerPlayer p,int id){
        if(hand>=0||p.f_36096_!=p.f_36095_||!p.m_6084_()||p.m_6117_())return false;
        for(Candidate c:offered)if(c.choice.id==id){
            ItemStack item=stack(p,c.slot);
            if(item!=c.stack||Weapon.of(item)!=c.choice.weapon||item.m_41613_()!=c.choice.icon.m_41613_()||
                    !ItemStack.m_150942_(c.choice.icon,item))return false;
            Inventory bag=p.m_150109_();
            if(!bar(bag.f_35977_))return false;
            previous=bag.f_35977_;source=c.slot;hand=bar(source)?source:previous;
            if(source!=WORN&&hand!=source){
                displaced=bag.m_8020_(hand);
                swap(bag,source,hand);
            }
            track(p,item);
            sync(p,hand,source!=WORN&&source!=hand);
            remember(p);
            return true;
        }
        return false;
    }
    private void track(ServerPlayer p,ItemStack item){
        live=item;mode=Weapon.of(item);key=Weapon.key(item);
        slots=mode==Weapon.SPELL?Weapon.Books.capacity(item):0;
        offered=List.of();ACTIVE.put(p,this);
    }
    private void remember(ServerPlayer p){
        var t=p.getPersistentData();
        if(t==null)return;
        t.m_128405_(KEY+"active",1);t.m_128405_(KEY+"origin",origin);
        t.m_128405_(KEY+"source",source);t.m_128405_(KEY+"hand",hand);
        t.m_128405_(KEY+"previous",previous);
        t.m_128359_(KEY+"item",key);
        t.m_128359_(KEY+"swap",displaced==null?"":Weapon.key(displaced));
    }
    /** Reattach after logout only if both the run and the saved live slot still match. */
    public void bind(ServerPlayer p,int expedition){
        origin=expedition;
        var t=p.getPersistentData();
        if(hand>=0||t==null||t.m_128451_(KEY+"active")!=1||t.m_128451_(KEY+"origin")!=origin)return;
        int h=t.m_128451_(KEY+"hand"),src=t.m_128451_(KEY+"source"),old=t.m_128451_(KEY+"previous");
        if(!bar(h)||!bar(old)||(!usable(src)&&src!=WORN)||bar(src)&&src!=h)return;
        ItemStack item=stack(p,src==WORN?WORN:h);
        if(!permitted(Weapon.of(item))||!Weapon.key(item).equals(t.m_128461_(KEY+"item")))return;
        if(src==WORN&&Weapon.of(item)!=Weapon.SPELL)return;
        source=src;hand=h;previous=old;
        if(source!=WORN&&source!=hand&&t.m_128461_(KEY+"swap").equals(Weapon.key(stack(p,source))))
            displaced=stack(p,source);
        track(p,item);sync(p,hand,false);
    }
    /** Called before any targeting or attack. Stop if the weapon broke or left the inventory. */
    public boolean maintain(ServerPlayer p){
        if(hand<0)return false;
        ItemStack current=stack(p,source==WORN?WORN:hand);
        if((current!=live&&mode!=Weapon.FIST)||Weapon.of(current)!=mode){
            // Don't fight a player dragging an item in an open menu. Once closed,
            // an actual move inside the bag can be reversed without cloning the item.
            if(p.f_36096_!=p.f_36095_)return false;
            if(source!=WORN&&mode!=Weapon.FIST&&Weapon.of(live)==mode){
                for(int i=0;i<=OFFHAND;i++)if(usable(i)&&i!=hand&&stack(p,i)==live){
                    swap(p.m_150109_(),i,hand);
                    sync(p,hand,true);return true;
                }
            }
            release(p);return false;
        }
        sync(p,hand,false);return true;
    }
    /** Undo our own swap only if no other item would be displaced by doing so. */
    public void release(ServerPlayer p){
        ACTIVE.remove(p,this);offered=List.of();
        if(hand<0)return;
        boolean undo=displaced!=null&&stack(p,source)==displaced&&
                (stack(p,hand)==live||stack(p,hand).m_41619_());
        if(undo)swap(p.m_150109_(),source,hand);
        sync(p,previous,undo);
        var t=p.getPersistentData();
        if(t!=null)t.m_128405_(KEY+"active",0);
        hand=source=previous=-1;slots=0;mode=Weapon.OTHER;live=displaced=null;key="";
    }
    /** Forge already detached the stack before ItemTossEvent. Cancellation alone would delete it. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void toss(ItemTossEvent e){
        if(!(e.getPlayer() instanceof ServerPlayer p)||!EmberCrypt.vault(p.m_284548_()))return;
        var lock=ACTIVE.get(p);
        if(lock==null||lock.source==WORN||lock.mode==Weapon.FIST||lock.hand<0||
                p.m_150109_().f_35977_!=lock.hand||!stack(p,lock.hand).m_41619_())return;
        ItemStack dropped=e.getEntity().m_32055_();
        if(dropped==null||dropped.m_41619_()||!lock.key.equals(Weapon.key(dropped))||Weapon.of(dropped)!=lock.mode)return;
        p.m_150109_().m_6836_(lock.hand,dropped);
        lock.live=dropped;e.setCanceled(true);sync(p,lock.hand,true);
        // Restoring the same item can leave no server-side diff, but the client
        // has already predicted an empty slot when Q was pressed.
        if(p.f_36096_!=null)p.f_36096_.m_182423_();
    }
}
