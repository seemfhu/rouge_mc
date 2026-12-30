package io.embercrypt;

import java.util.*;
import com.google.common.collect.Multimap;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.event.TickEvent;
import static io.embercrypt.Tactics.*;
import static io.embercrypt.VaultNet.PassageCue.*;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Journey.Phase.*;

/** Real server handlers, simulated game. No item is reconstructed from a client reply. */
public class DepartureTest {
    static final class Link extends PassageTest.Link {
        final Deque<Sheet> sheets=new ArrayDeque<>();
        @Override public <M> void send(PacketDistributor.PacketTarget target,M message){
            if(message instanceof Sheet s)sheets.addLast(s);
            super.send(target,message);
        }
        Sheet next(int mode){
            var s=sheets.removeFirst();check(s.mode()==mode,"sheet phase");return s;
        }
    }
    static final class Packet extends FormationBookTest.Wire{
        final Deque<ItemStack> items=new ArrayDeque<>();
        public FriendlyByteBuf m_130055_(ItemStack s){items.add(s);return this;}
        public ItemStack m_130267_(){return items.remove();}
    }
    static final Link link=new Link();
    static final Item sword=new SwordItem(),bow=new BowItem();
    static final UUID EDGE=UUID.fromString("1268a5bd-e28d-4863-bac3-1234870185c5");
    static class Stack extends ItemStack {
        final Item kind;
        Stack(Item kind,int id){super(id,1,1);this.kind=kind;}
        public Item m_41720_(){return kind;}
        public ItemStack m_41777_(){var copy=new Stack(kind,type);copy.wear=wear;return copy;}
        public int m_41776_(){return 100;}
        public Multimap<Attribute,AttributeModifier> m_41638_(EquipmentSlot slot){
            var edge=new AttributeModifier(EDGE,"blade",6,AttributeModifier.Operation.ADDITION);
            return new Multimap<>(){
                public Collection<AttributeModifier> get(Attribute k){return List.of();}
                public Collection<Map.Entry<Attribute,AttributeModifier>> entries(){
                    return kind==sword&&slot==EquipmentSlot.MAINHAND?List.of(Map.entry(Attributes.f_22281_,edge)):List.of();
                }
            };
        }
    }
    static final class Player extends PassageTest.Traveller{
        ItemStack cursor=ItemStack.f_41583_;
        final Stack key=new Stack(MoonKey.KEY.get(),7),blade=new Stack(sword,8),archer=new Stack(bow,9);
        Player(){
            bag.items[0]=key;bag.items[12]=blade;bag.items[16]=archer;
            bag.items[39]=new Stack(new Item(),10);bag.items[39].wear=95;
            f_36096_=f_36095_=new InventoryMenu(){public ItemStack m_142621_(){return cursor;}};
        }
        public ItemStack m_21120_(InteractionHand hand){return bag.items[bag.f_35977_];}
        public AttributeInstance m_21051_(Attribute attr){return attr==Attributes.f_22281_?new AttributeInstance():null;}
    }
    static void decide(Player p,int action,int token,int value){
        Decision msg=new Decision(action,token,value);
        var wire=new Packet();msg.encode(wire);
        var copy=Decision.read(wire);check(copy.equals(msg)&&wire.data.isEmpty(),"decision wire");
        Departure.decide(p,copy);
    }
    static void vote(Player p,Sheet s,int n){
        decide(p,CONFIRM,s.token(),s.choices().get(n).id());
    }
    static Sheet use(Player p){
        MoonKey.KEY.get().m_7203_(p.place,p,InteractionHand.MAIN_HAND);
        check(!Passage.travelling(p)&&p.key.count==1&&p.bag.items[0]==p.key,"preview only");
        return link.next(PREP);
    }
    static void complete(Journey r)throws Exception{
        var f=Journey.class.getDeclaredField("phase");f.setAccessible(true);f.set(r,COMPLETE);
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var net=VaultNet.class.getDeclaredField("channel");net.setAccessible(true);net.set(null,link);
        Attributes.f_22281_=new Attribute();
        BuiltInRegistries.f_257033_=new DefaultedRegistry<>(){
            public Item m_7745_(ResourceLocation id){return null;}
            public ResourceLocation m_7981_(Item i){return new ResourceLocation("fixture",i==sword?"sword":"bow");}
        };
        var host=new WaterRunTest.Host();RuntimeTest.server=host;
        var level=new PassageTest.Level();RuntimeTest.vault=level;
        var field=EmberCrypt.class.getDeclaredField("VAULT");field.setAccessible(true);
        level.id=(net.minecraft.resources.ResourceKey)field.get(null);
        VaultWorld.initialize(level);
        var p=new Player();RuntimeTest.player=p;
        var stranger=new Player();
        p.cursor=p.blade;
        check(RuntimeTest.invoke("enter")==0&&link.sheets.isEmpty(),"no item on cursor");
        p.cursor=ItemStack.f_41583_;
        var s=use(p);var wire=new Packet();s.encode(wire);
        check(Sheet.read(wire).equals(s)&&wire.items.isEmpty()&&wire.data.isEmpty(),"private sheet wire");
        check(s.stats().size()==2&&s.stats().get(0).attack()==700&&s.stats().get(1).attack()==900
              &&(s.flags()&(LOW|UNARMORED))==(LOW|UNARMORED),"preview inherits weapon and equipment warnings "+s);
        check(EmberCrypt.current(level)==null,"no early generation");
        vote(stranger,s,0);decide(p,CONFIRM,s.token()+1,0);
        check(!Passage.travelling(p)&&!Passage.travelling(stranger),"reject stale or foreign confirmation");
        decide(p,Tactics.CANCEL,s.token(),0);vote(p,s,0);
        check(!Passage.travelling(p)&&p.bag.items[12]==p.blade,"no effects on cancel");
        check(RuntimeTest.invoke("enter")==1,"same screen for command");
        s=link.next(PREP);
        p.bag.items[38]=new Stack(new Item(),13);vote(p,s,1);
        var refreshed=link.next(PREP);
        check((refreshed.flags()&CHANGED)!=0&&!Passage.travelling(p),"reconfirm new armor");
        vote(p,refreshed,0);int token=link.read(ENTRY).token();
        check(p.bag.items[0]==p.key&&Passage.travelling(p),"wait for cover");
        p.bag.items[12]=new Stack(sword,8);
        Passage.covered(p,token);Passage.tickTravel(RuntimeTest.over);
        check(link.read(VaultNet.PassageCue.CANCEL).token()==token&&p.place==RuntimeTest.over,"swap during transition aborts entry");
        link.next(PREP);p.bag.items[12]=p.blade;
        var ready=use(p);vote(p,ready,0);vote(p,ready,1);
        token=link.read(ENTRY).token();Passage.covered(p,token);Passage.tickTravel(RuntimeTest.over);
        var arrival=link.read(ARRIVE);level.players.add(p);
        check(arrival.token()==token&&p.place==level&&p.bag.items[0]==p.blade&&p.bag.items[12]==p.key,"real weapon at landing");
        Journey run=EmberCrypt.current(level);var raid=Raid.of(p);
        check(Passage.revealing(run)&&raid.kit.offer==0&&raid.dive.gear.weapon()==Weapon.SWORD,"no second choice");
        Passage.covered(p,-token);
        decide(p,INSPECT,run.origin-1,0);check(link.sheets.isEmpty(),"foreign book");
        decide(p,INSPECT,run.origin,0);var book=link.next(BOOK);
        check(book.choices().size()==1&&book.choices().get(0).weapon()==Weapon.SWORD,"active read-only sheet");
        decide(p,AGAIN,run.origin,0);check(link.sheets.isEmpty(),"replay requires victory");
        complete(run);stranger.place=level;level.players.add(stranger);
        decide(p,AGAIN,run.origin,0);vote(p,link.next(REPLAY),1);
        link.next(WAIT);check(EmberCrypt.current(level)==run&&p.bag.items[0]==p.key,"one vote cannot reset party");
        decide(stranger,AGAIN,run.origin,0);vote(stranger,link.next(REPLAY),0);
        var replay=link.read(FLOOR);
        check(link.read(FLOOR).equals(replay)&&replay.room()==0&&replay.origin()==run.origin-Atlas.EXPEDITION,
              "all voters share the opening clouds and the next region");
        Passage.covered(p,replay.token());
        Passage.covered(stranger,-replay.token()); // too early
        var tick=new TickEvent.LevelTickEvent();
        tick.level=level;tick.phase=TickEvent.Phase.END;
        for(int i=0;i<20;i++)EmberCrypt.levelTick(tick);
        check(EmberCrypt.current(level)==run&&p.bag.items[0]==p.key&&stranger.bag.items[0]==stranger.key&&link.sent.isEmpty(),
              "no generation, reset or equipment swap before every viewer is covered");
        Passage.covered(stranger,replay.token());
        EmberCrypt.levelTick(tick);
        var fresh=EmberCrypt.current(level);
        var first=link.read(ARRIVE);var second=link.read(ARRIVE);
        check(first.token()==replay.token()&&first.equals(second)&&first.origin()==fresh.origin&&first.room()==0,
              "arrival includes the new landing for every member");
        Passage.covered(stranger,-replay.token());
        for(int i=0;i<20;i++)EmberCrypt.levelTick(tick);
        check(Passage.revealing(fresh)&&fresh.phase()==READY,"hold first combat until all clouds have opened");
        Passage.covered(p,-replay.token());
        check(!Passage.revealing(fresh)&&link.sent.isEmpty(),"last reveal releases the party");
        check(fresh.origin==run.origin-Atlas.EXPEDITION&&fresh.phase()==READY&&fresh.id()==0
            &&p.bag.items[0]==p.archer&&stranger.bag.items[0]==stranger.blade,"unanimous replay and independent equipment");
        check(Raid.of(p).kit.offer==0&&Raid.of(p).kit.blessings.level()==1,"fresh roll");
        decide(p,LEAVE,run.origin,0);check(p.place==level,"stale exit");
        level.players.remove(stranger);complete(fresh);
        decide(p,AGAIN,fresh.origin,0);vote(p,link.next(REPLAY),0);
        var aborted=link.read(FLOOR);
        p.bag.items[12]=new Stack(sword,8); // late change while covered
        Passage.covered(p,aborted.token());
        check(!Departure.tryReplay(level)&&EmberCrypt.current(level)==fresh,"changed gear aborts replay");
        check(link.read(VaultNet.PassageCue.CANCEL).token()==aborted.token(),"clouds cleared after abort");
        check((link.next(REPLAY).flags()&CHANGED)!=0,"reconfirm changed gear");
        p.bag.items[12]=p.blade;
        decide(p,AGAIN,fresh.origin,0);vote(p,link.next(REPLAY),0);
        token=link.read(FLOOR).token();Passage.covered(p,aborted.token());
        for(int i=0;i<31;i++)EmberCrypt.levelTick(tick);
        check(EmberCrypt.current(level)==fresh,"stale cover token cannot launch another run");
        EmberCrypt.levelTick(tick);
        var solo=EmberCrypt.current(level);
        check(solo!=fresh&&p.bag.items[0]==p.blade,"solo replay fallback deadline");
        check(link.read(ARRIVE).token()==token&&Passage.revealing(solo),"retain the second barrier after timeout");
        Passage.covered(p,-token);
        complete(solo);decide(p,LEAVE,solo.origin,0);token=link.read(VICTORY).token();
        Passage.covered(p,token);Passage.tickTravel(level);link.read(ARRIVE);
        Raid.change(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(){
            public Player getEntity(){return p;}
        });
        level.players.remove(p);
        check(p.place==RuntimeTest.over&&p.bag.items[0]==p.key&&p.bag.items[12]==p.blade&&p.bag.items[16]==p.archer,
            "original slots after extraction");
        vote(p,use(p),0);token=link.read(ENTRY).token();Passage.covered(p,token);Passage.tickTravel(RuntimeTest.over);
        check(link.read(ARRIVE).origin()!=solo.origin&&EmberCrypt.current(level).phase()==READY,"fresh after victory exit");
        System.out.println("Pass: craftable key use, private sheet, projected modifiers, cancellation, slot recheck, travel, loadout, party vote, covered restart, revalidation, timeout, original inventory and fresh entry after extraction.");
    }
}
