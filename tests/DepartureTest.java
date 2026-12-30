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
    static final Item firstBook=new io.redspace.ironsspellbooks.item.SpellBook(),spareBook=new io.redspace.ironsspellbooks.item.SpellBook();
    static final UUID EDGE=UUID.fromString("1268a5bd-e28d-4863-bac3-1234870185c5");
    static class Stack extends ItemStack {
        final Item kind;
        Stack(Item kind,int id){super(id,1,1);this.kind=kind;}
        public Item m_41720_(){return kind;}
        public ItemStack m_41777_(){var copy=new Stack(kind,type);copy.wear=wear;return copy;}
        public int m_41776_(){return 100;}
        public Multimap<Attribute,AttributeModifier> m_41638_(EquipmentSlot slot){
            var edge=new AttributeModifier(EDGE,"firstStack",6,AttributeModifier.Operation.ADDITION);
            return new Multimap<>(){
                public Collection<AttributeModifier> get(Attribute k){return List.of();}
                public Collection<Map.Entry<Attribute,AttributeModifier>> entries(){
                    return kind==firstBook&&slot==EquipmentSlot.MAINHAND?List.of(Map.entry(Attributes.f_22281_,edge)):List.of();
                }
            };
        }
    }
    static final class Player extends PassageTest.Traveller{
        ItemStack cursor=ItemStack.f_41583_;
        final Stack key=new Stack(MoonKey.KEY.get(),7),firstStack=new Stack(firstBook,8),spareStack=new Stack(spareBook,9);
        Player(){
            bag.items[0]=key;bag.items[12]=firstStack;bag.items[16]=spareStack;
            bag.items[1]=new Stack(new SwordItem(),11);bag.items[2]=new Stack(new BowItem(),12);bag.items[3]=new Stack(new AxeItem(),15);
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
            public ResourceLocation m_7981_(Item i){return new ResourceLocation("fixture",i==firstBook?"first_book":"spare_book");}
        };
        var host=new WaterRunTest.Host();RuntimeTest.server=host;
        var level=new PassageTest.Level();RuntimeTest.vault=level;
        var field=EmberCrypt.class.getDeclaredField("VAULT");field.setAccessible(true);
        level.id=(net.minecraft.resources.ResourceKey)field.get(null);
        VaultWorld.initialize(level);
        var p=new Player();RuntimeTest.player=p;
        var stranger=new Player();
        p.cursor=p.firstStack;
        check(RuntimeTest.invoke("enter")==0&&link.sheets.isEmpty(),"no item on cursor");
        p.cursor=ItemStack.f_41583_;
        var s=use(p);var wire=new Packet();s.encode(wire);
        check(Sheet.read(wire).equals(s)&&wire.items.isEmpty()&&wire.data.isEmpty(),"private sheet wire");
        check(s.stats().size()==2&&s.choices().stream().allMatch(c->c.weapon()==Weapon.SPELL)
              &&(s.flags()&(LOW|UNARMORED))==(LOW|UNARMORED),"preview inherits weapon and equipment warnings "+s);
        check(EmberCrypt.current(level)==null,"no early generation");
        vote(stranger,s,0);decide(p,CONFIRM,s.token()+1,0);
        check(!Passage.travelling(p)&&!Passage.travelling(stranger),"reject stale or foreign confirmation");
        decide(p,Tactics.CANCEL,s.token(),0);vote(p,s,0);
        check(!Passage.travelling(p)&&p.bag.items[12]==p.firstStack,"no effects on cancel");
        check(RuntimeTest.invoke("enter")==1,"same screen for command");
        s=link.next(PREP);
        p.bag.items[38]=new Stack(new Item(),13);vote(p,s,1);
        var refreshed=link.next(PREP);
        check((refreshed.flags()&CHANGED)!=0&&!Passage.travelling(p),"reconfirm new armor");
        vote(p,refreshed,0);int token=link.read(ENTRY).token();
        check(p.bag.items[0]==p.key&&Passage.travelling(p),"wait for cover");
        p.bag.items[12]=new Stack(firstBook,8);
        Passage.covered(p,token);Passage.tickTravel(RuntimeTest.over);
        check(link.read(VaultNet.PassageCue.CANCEL).token()==token&&p.place==RuntimeTest.over,"swap during transition aborts entry");
        link.next(PREP);p.bag.items[12]=p.firstStack;
        var ready=use(p);vote(p,ready,0);vote(p,ready,1);
        token=link.read(ENTRY).token();Passage.covered(p,token);Passage.tickTravel(RuntimeTest.over);
        var arrival=link.read(ARRIVE);level.players.add(p);
        check(arrival.token()==token&&p.place==level&&p.bag.items[0]==p.firstStack&&p.bag.items[12]==p.key,"real weapon at landing");
        Journey run=EmberCrypt.current(level);var raid=Raid.of(p);
        check(Passage.revealing(run)&&raid.kit.offer==0&&raid.dive.gear.weapon()==Weapon.SPELL,"no second choice");
        Passage.covered(p,-token);
        decide(p,INSPECT,run.origin-1,0);check(link.sheets.isEmpty(),"foreign book");
        decide(p,INSPECT,run.origin,0);var book=link.next(BOOK);
        check(book.choices().size()==1&&book.choices().get(0).weapon()==Weapon.SPELL,"active read-only sheet");
        decide(p,AGAIN,run.origin,0);check(link.sheets.isEmpty(),"replay requires victory");
        decide(p,ENDLESS,run.origin,0);
        check(run.endless()==0,"cannot start before victory");
        complete(run);
        decide(p,LEAVE,run.origin,0);token=link.read(VICTORY).token();
        check(link.sheets.isEmpty(),"no reward before transport");
        Passage.covered(p,token);Passage.tickTravel(level);link.read(ARRIVE);
        Raid.change(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(){
            public Player getEntity(){return p;}
        });
        level.players.remove(p);
        check(p.place==RuntimeTest.over&&p.bag.items[0]==p.key&&p.bag.items[12]==p.firstStack&&p.bag.items[16]==p.spareStack,
            "original slots after extraction");
        check(link.sheets.isEmpty()&&TidePrize.pending(p),"wait for return film");
        Passage.covered(p,-token-1);check(link.sheets.isEmpty(),"ignore wrong receipt token");
        Passage.covered(p,-token);
        var receipt=link.next(WON);
        check(receipt.token()==1&&receipt.flags()==0&&p.bag.items[4].count==1,"one casket on normal clear");
        Passage.covered(p,-token);TidePrize.home(p,run,token,999);
        check(!TidePrize.pending(p)&&link.sheets.isEmpty(),"no duplicate receipt");
        decide(p,REENTER,run.origin,0);
        vote(p,link.next(PREP),0);token=link.read(ENTRY).token();Passage.covered(p,token);Passage.tickTravel(RuntimeTest.over);
        check(link.read(ARRIVE).origin()!=run.origin&&EmberCrypt.current(level).phase()==READY,"fresh after victory exit");
        System.out.println("Pass: spellbook-only tickets, key use, cancellation, real slot recheck, receipt after victory reveal, replay and no duplicate.");
    }
}
