package io.embercrypt;

import java.util.*;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.item.ItemTossEvent;

public class LoadoutTest {
    private static final Map<Item,ResourceLocation> ids=new IdentityHashMap<>();
    private static ItemStack stack(Item item,String mod,String id){
        ids.put(item,new ResourceLocation(mod,id));
        return new ItemStack(ids.size(),1,1){public Item m_41720_(){return item;}};
    }
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static final class Hero extends ServerPlayer {
        final CompoundTag tag=new CompoundTag();
        ServerLevel level;
        Hero(){f_8906_=new ServerGamePacketListenerImpl();f_36096_=f_36095_=new InventoryMenu();}
        public CompoundTag getPersistentData(){return tag;}
        public ServerLevel m_284548_(){return level;}
    }
    private static ItemTossEvent toss(Hero p,ItemStack dropped){
        var event=new ItemTossEvent(){
            public Player getPlayer(){return p;}
            public ItemEntity getEntity(){return new ItemEntity(p.level,0,0,0,dropped,0,0,0){public ItemStack m_32055_(){return dropped;}};}
        };
        Loadout.toss(event);return event;
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        BuiltInRegistries.f_257033_=new DefaultedRegistry<Item>(){
            public Item m_7745_(ResourceLocation id){return null;}
            public ResourceLocation m_7981_(Item item){return ids.get(item);}
        };
        Hero p=new Hero();
        var field=EmberCrypt.class.getDeclaredField("VAULT");field.setAccessible(true);
        ResourceKey<Level> vault=(ResourceKey<Level>)field.get(null);
        var dungeon=new ServerLevel(){public ResourceKey<Level> m_46472_(){return vault;}};
        p.level=dungeon;
        var bag=p.m_150109_();var gear=new Loadout();gear.bind(p,55);
        ItemStack sword=stack(new SwordItem(){},"mod","cutlass");
        ItemStack axe=stack(new AxeItem(){},"mod","halberd");
        ItemStack bow=stack(new BowItem(){},"mod","longbow");
        ItemStack tool=stack(new Item(),"irons_spellbooks","staff");
        bag.f_35977_=6;
        bag.items[6]=sword;bag.items[7]=tool;bag.items[25]=bow;bag.items[40]=axe;
        bag.items[38]=stack(new SwordItem(),"mod","armor_slot");
        var list=gear.choices(p);
        check(list.stream().map(Loadout.Choice::weapon).toList().equals(List.of(Weapon.SWORD,Weapon.BOW,Weapon.AXE)),
            "main hand, backpack and offhand, excluding armor and non-books");
        check(gear.choices(p).equals(list)&&list.get(1).icon()!=bow,"stable id and snapshot");
        check(!gear.choose(p,-1),"reject unknown id");
        bag.items[25]=stack(new BowItem(),"mod","longbow");
        check(!gear.choose(p,list.get(1).id()),"replaced stack");
        bag.items[25]=bow;
        check(gear.choose(p,list.get(1).id())&&bag.items[6]==bow&&bag.items[25]==sword,"live swap");
        check(!gear.choose(p,list.get(0).id())&&gear.choices(p).isEmpty(),"one selection");
        bag.f_35977_=1;
        check(gear.maintain(p)&&bag.f_35977_==6&&((ClientboundSetCarriedItemPacket)p.f_8906_.last).slot==6,
            "server and client hotbar correction");
        bag.items[6]=tool;bag.items[7]=bow;
        check(gear.maintain(p)&&bag.items[6]==bow&&bag.items[7]==tool,"recover moved stack");
        var fresh=new Loadout();fresh.bind(p,56);
        check(!fresh.maintain(p),"other expedition");
        gear=new Loadout();gear.bind(p,55);
        check(gear.maintain(p)&&gear.weapon()==Weapon.BOW,"reconnect");
        bag.items[6]=new ItemStack();p.level=null;
        check(!toss(p,bow).isCanceled()&&bag.items[6].m_41619_(),"outside unaffected");
        p.level=dungeon;
        check(toss(p,bow).isCanceled()&&bag.items[6]==bow&&p.f_36096_.fullUpdates==1,"return dropped stack");
        gear.release(p);
        check(!gear.maintain(p)&&bag.items[25]==bow&&bag.items[6]==sword,"restore after reconnect");
        check(gear.choose(p,gear.choices(p).get(2).id())&&bag.items[6]==axe&&bag.items[40]==sword,"offhand");
        axe.count=0;
        check(!gear.maintain(p)&&gear.weapon()==Weapon.OTHER&&bag.items[6]==sword&&bag.items[40].m_41619_(),
            "break without duplication");
        check(gear.choices(p).size()==2,"rescan");
        check(gear.choose(p,gear.choices(p).get(1).id()),"reselect");
        bag.items[25]=tool;bag.items[7]=sword;
        gear.release(p);
        check(bag.items[6]==bow&&bag.items[7]==sword&&bag.items[25]==tool,"leave external moves intact");
        var empty=new Hero();gear=new Loadout();
        empty.bag.items[0]=tool;
        var fist=gear.choices(empty).get(0);
        check(fist.weapon()==Weapon.FIST&&gear.choose(empty,fist.id())&&empty.bag.f_35977_==1,"empty hand");
        gear.release(empty);
        check(empty.bag.f_35977_==0&&empty.bag.items[0]==tool,"restore original selection");
        Arrays.fill(empty.bag.items,tool);
        check(gear.choices(empty).isEmpty(),"never overwrite full bag");
        for(int space:new int[]{-1,2,26}){
            Arrays.fill(empty.bag.items,tool);
            empty.bag.items[0]=sword;empty.bag.items[3]=bow;
            if(space>=0)empty.bag.items[space]=ItemStack.f_41583_;
            var before=empty.bag.items.clone();var loan=Loadout.spells();loan.bind(empty,1201);
            var picks=loan.choices(empty);
            check(picks.size()==1&&picks.get(0).loan()&&picks.get(0).view().slots()==1,"no bow or sword in a new city");
            check(!loan.choose(empty,-80)&&loan.choose(empty,picks.get(0).id()),"server loan id only");
            check(loan.current(empty).loan()&&loan.maintain(empty)&&loan.affinity()==Skill.ARCANE,"usable loan");
            var resumed=Loadout.spells();resumed.bind(empty,1201);
            check(resumed.maintain(empty)&&resumed.bookSlots()==1,"reconnect with a loan");
            resumed.release(empty);
            check(Arrays.equals(before,empty.bag.items)&&empty.bag.f_35977_==0,"preserve physical bag exactly");
        }
        System.out.println("Loadout OK: candidates, stale requests, lock, reconnect, toss, break, release, fists");
    }
}
