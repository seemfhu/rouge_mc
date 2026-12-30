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
    public record Choice(int id,Weapon weapon,ItemStack icon){
        // SPELL + no physical stack is an expedition-only basic book.
        public boolean loan(){return weapon==Weapon.SPELL&&icon.m_41619_();}
        public Weapon.BookView view(){return loan()?BASIC:Weapon.book(icon);}
    }
    private static final Weapon.BookView BASIC=new Weapon.BookView(1,Skill.ARCANE,0);
    public static final int MAX_CHOICES=38;
    private record Candidate(int slot,ItemStack stack,Choice choice){}
    private static final int OFFHAND=40,WORN=41;
    static final int LOAN=42;
    private static final String KEY="embercrypt_gear_";
    private static final Map<ServerPlayer,Loadout> ACTIVE=new WeakHashMap<>();
    private static final AtomicInteger NEXT=new AtomicInteger();
    private List<Candidate> offered=List.of();
    // Keep the existing lock/restore logic for pre-2.6 saves. New city
    // drafts restrict both the candidate set and final server acceptance.
    private final boolean onlyBooks;
    public Loadout(){this(false);}
    private Loadout(boolean restricted){onlyBooks=restricted;}
    static Loadout spells(){return new Loadout(true);}
    private boolean selectable(Weapon w){return onlyBooks?w==Weapon.SPELL:permitted(w);}
    private Weapon mode=Weapon.OTHER;
    private int origin,source=-1,hand=-1,previous=-1,park=-1;
    private Weapon.BookView book=Weapon.NO_BOOK;
    private float power=1;
    private String key="";
    private ItemStack live,displaced;
    public Weapon weapon(){return mode;}
    public int bookSlots(){return book.slots();}
    public Skill affinity(){return book.affinity();}
    public float spellPower(){return power;}

    private static boolean bar(int slot){return slot>=0&&slot<9;}
    private static boolean usable(int slot){return slot>=0&&slot<36||slot==OFFHAND;}
    private static boolean permitted(Weapon w){return w.enabled()||w==Weapon.SPELL;}
    private static ItemStack stack(ServerPlayer p,int slot){
        return slot==WORN?Weapon.Books.worn(p):p.m_150109_().m_8020_(slot);
    }
    // A worn book stays in Curios. Never park a weapon in the offhand, where its
    // modifiers might activate. Prefer selecting a free hotbar slot without a swap.
    private static int free(Inventory bag){
        if(bar(bag.f_35977_)&&bag.m_8020_(bag.f_35977_).m_41619_())return bag.f_35977_;
        for(int i=0;i<36;i++)if(bag.m_8020_(i).m_41619_())return i;
        return -1;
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
            if(slot==WORN&&(empty<0||empty==OFFHAND))continue;
            ItemStack item=stack(p,slot);
            if(item==null||item.m_41619_()){
                if(slot!=WORN&&empty<0)empty=slot;
                continue;
            }
            Weapon w=Weapon.of(item);
            if(selectable(w)&&w!=Weapon.FIST)add(picks,slot,item,w);
        }
        // No item is created. Leave the inventory intact even when completely full.
        if(onlyBooks&&picks.isEmpty())add(picks,LOAN,ItemStack.f_41583_,Weapon.SPELL);
        // An empty hand must be a genuinely empty slot, never overwrite a stack.
        if(!onlyBooks&&picks.isEmpty()&&empty>=0)add(picks,empty,stack(p,empty),Weapon.FIST);
        offered=List.copyOf(picks);
        return offered.stream().map(Candidate::choice).toList();
    }
    // Departure remembers the server-side source of an offer. It can be
    // checked again after the entry animation without moving anything early.
    int slotFor(int id){
        for(var c:offered)if(c.choice.id==id)return c.slot;
        return -1;
    }
    boolean matches(ServerPlayer p,int id){
        for(var c:offered)if(c.choice.id==id){
            if(c.slot==LOAN)return onlyBooks&&c.choice.loan();
            var item=stack(p,c.slot);
            return selectable(c.choice.weapon)&&item==c.stack&&Weapon.of(item)==c.choice.weapon&&item.m_41613_()==c.choice.icon.m_41613_()
                &&ItemStack.m_150942_(c.choice.icon,item)&&(c.slot!=WORN||free(p.m_150109_())>=0);
        }
        return false;
    }
    boolean accept(ServerPlayer p,Loadout draft,int id){
        if(hand>=0||!draft.matches(p,id))return false;
        offered=draft.offered;
        return choose(p,id);
    }
    Choice current(ServerPlayer p){
        return hand<0?null:new Choice(0,mode,source==LOAN?ItemStack.f_41583_:stack(p,source==WORN?WORN:hand).m_41777_());
    }
    public boolean choose(ServerPlayer p,int id){
        if(hand>=0||p.f_36096_!=p.f_36095_||!p.m_6084_()||p.m_6117_())return false;
        for(Candidate c:offered)if(c.choice.id==id){
            if(!matches(p,id))return false;
            ItemStack item=c.stack;
            Inventory bag=p.m_150109_();
            if(!bar(bag.f_35977_))return false;
            int from=c.slot==WORN||c.slot==LOAN?free(bag):c.slot;
            if(c.slot==LOAN&&from<0)from=bag.f_35977_;
            if(from<0)return false; // Inventory changed since the offer.
            previous=bag.f_35977_;source=c.slot;hand=bar(from)?from:previous;
            park=hand==from?-1:from;
            if(park>=0){
                displaced=bag.m_8020_(hand);
                swap(bag,park,hand);
            }
            sync(p,hand,park>=0);
            track(p,item);
            remember(p);
            return true;
        }
        return false;
    }
    private void track(ServerPlayer p,ItemStack item){
        live=item;
        mode=source==LOAN?Weapon.SPELL:Weapon.of(item);
        key=source==LOAN?"embercrypt:loan":Weapon.key(item);
        book=source==LOAN?BASIC:mode==Weapon.SPELL?Weapon.book(item):Weapon.NO_BOOK;
        power=mode==Weapon.SPELL?Weapon.Power.multiplier(p,book):1;
        offered=List.of();ACTIVE.put(p,this);
    }
    private void remember(ServerPlayer p){
        var t=p.getPersistentData();
        if(t==null)return;
        t.m_128405_(KEY+"active",1);t.m_128405_(KEY+"origin",origin);
        t.m_128405_(KEY+"source",source);t.m_128405_(KEY+"hand",hand);
        t.m_128405_(KEY+"previous",previous);
        t.m_128405_(KEY+"park",park+1);
        t.m_128359_(KEY+"item",key);
        t.m_128359_(KEY+"swap",displaced==null?"":Weapon.key(displaced));
    }
    /** Reattach after logout only if both the run and the saved live slot still match. */
    public void bind(ServerPlayer p,int expedition){
        origin=expedition;
        var t=p.getPersistentData();
        if(hand>=0||t==null||t.m_128451_(KEY+"active")!=1||t.m_128451_(KEY+"origin")!=origin)return;
        int h=t.m_128451_(KEY+"hand"),src=t.m_128451_(KEY+"source"),old=t.m_128451_(KEY+"previous");
        if(!bar(h)||!bar(old)||(!usable(src)&&src!=WORN&&src!=LOAN)||bar(src)&&src!=h)return;
        ItemStack item=src==LOAN?ItemStack.f_41583_:stack(p,src==WORN?WORN:h);
        if(src==LOAN){
            if(!onlyBooks||!"embercrypt:loan".equals(t.m_128461_(KEY+"item")))return;
        }else if(!permitted(Weapon.of(item))||!Weapon.key(item).equals(t.m_128461_(KEY+"item")))return;
        if(src==WORN&&(Weapon.of(item)!=Weapon.SPELL||!stack(p,h).m_41619_()))return;
        source=src;hand=h;previous=old;
        // Before 2.1 carried stacks used their source as the swap destination.
        int saved=src==WORN||src==LOAN?t.m_128451_(KEY+"park")-1:src;
        if(((saved>=9&&saved<36)||(saved==OFFHAND&&src==OFFHAND))&&
                t.m_128461_(KEY+"swap").equals(Weapon.key(stack(p,saved)))){
            park=saved;displaced=stack(p,saved);
        }
        sync(p,hand,false);track(p,item);
    }
    /** Called before any targeting or attack. Stop if the weapon broke or left the inventory. */
    public boolean maintain(ServerPlayer p){
        if(hand<0)return false;
        if(source==LOAN){
            sync(p,hand,false);
            power=Weapon.Power.multiplier(p,book);
            return true;
        }
        ItemStack current=stack(p,source==WORN?WORN:hand);
        boolean occupied=source==WORN&&!stack(p,hand).m_41619_();
        if(occupied||(current!=live&&mode!=Weapon.FIST)||Weapon.of(current)!=mode){
            // Don't fight a player dragging an item in an open menu. Once closed,
            // an actual move inside the bag can be reversed without cloning the item.
            if(p.f_36096_!=p.f_36095_)return false;
            if(source!=WORN&&mode!=Weapon.FIST&&Weapon.of(live)==mode){
                for(int i=0;i<=OFFHAND;i++)if(usable(i)&&i!=hand&&stack(p,i)==live){
                    swap(p.m_150109_(),i,hand);
                    sync(p,hand,true);
                    if(mode==Weapon.SPELL)power=Weapon.Power.multiplier(p,book);
                    return true;
                }
            }
            release(p);return false;
        }
        sync(p,hand,false);
        if(mode==Weapon.SPELL)power=Weapon.Power.multiplier(p,book);
        return true;
    }
    /** Undo our own swap only if no other item would be displaced by doing so. */
    public void release(ServerPlayer p){
        ACTIVE.remove(p,this);offered=List.of();
        if(hand<0)return;
        boolean undo=park>=0&&displaced!=null&&stack(p,park)==displaced&&
                (stack(p,hand).m_41619_()||source!=WORN&&stack(p,hand)==live);
        if(undo)swap(p.m_150109_(),park,hand);
        sync(p,previous,undo);
        var t=p.getPersistentData();
        if(t!=null)t.m_128405_(KEY+"active",0);
        hand=source=previous=park=-1;book=Weapon.NO_BOOK;power=1;
        mode=Weapon.OTHER;live=displaced=null;key="";
    }
    /** Forge already detached the stack before ItemTossEvent. Cancellation alone would delete it. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void toss(ItemTossEvent e){
        if(!(e.getPlayer() instanceof ServerPlayer p)||!EmberCrypt.vault(p.m_284548_()))return;
        var lock=ACTIVE.get(p);
        if(lock==null||lock.source==LOAN||lock.source==WORN||lock.mode==Weapon.FIST||lock.hand<0||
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
