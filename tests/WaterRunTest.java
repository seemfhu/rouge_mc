package io.embercrypt;

import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.storage.CommandStorage;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Journey.Phase.*;

public class WaterRunTest {
    static class Ledger extends CommandStorage {
        final Map<String,CompoundTag> files=new HashMap<>();
        public CompoundTag m_78044_(ResourceLocation key){return files.getOrDefault(key.toString(),new CompoundTag());}
        public void m_78046_(ResourceLocation key,CompoundTag value){files.put(key.toString(),value);}
    }
    static class Host extends RuntimeTest.Server {
        final Ledger saved=new Ledger();
        boolean keep;
        public CommandStorage m_129897_(){return saved;}
        public Commands m_129892_(){return new Commands(){
            public int m_230957_(CommandSourceStack ctx,String command){
                if(command.equals("gamerule keepInventory true"))keep=true;return 1;
            }
        };}
    }
    static final class Hero extends PassageTest.Traveller {
        final CriticalTest.Value speed=new CriticalTest.Value(0);
        public AttributeInstance m_21051_(Attribute a){return a==Attributes.f_22279_?speed:null;}
    }
    static void death()throws Exception{
        var host=new Host();RuntimeTest.server=host;
        var level=new PassageTest.Level();RuntimeTest.vault=level;
        var p=new Hero();RuntimeTest.player=p;p.place=RuntimeTest.over;
        Attributes.f_22279_=new Attribute();
        var old=new CompoundTag();old.m_128405_("room",13);old.m_128405_("origin",-2048);
        host.saved.files.put("embercrypt:expedition",old);
        var startup=new ServerStartedEvent(){public MinecraftServer getServer(){return host;}};
        EmberCrypt.started(startup);
        check(host.keep&&host.saved.files.get("embercrypt:expedition")==old,"server sets global inventory rule and isolates old campaign");
        var run=EmberCrypt.finishEntry(p);level.players.add(p);
        check(run.modern()&&run.id()==0&&run.origin==-4096&&run.phase()==READY,"new arrival");
        var channel=VaultNet.class.getDeclaredField("channel");channel.setAccessible(true);channel.set(null,new PassageTest.Link());
        var plan=Raid.of(p);
        check(!plan.update(p,run,true)&&plan.kit.offer==-1&&plan.kit.hunt,"loadout before combat");
        var offer=plan.dive.gear.choices(p);
        check(offer.size()==1&&offer.get(0).loan(),"only a virtual book with no Iron installed");
        int choice=offer.get(0).id();
        Raid.action(p,new VaultNet.Action(VaultNet.EQUIP,choice));
        check(plan.update(p,run,true)&&plan.kit.offer==0&&plan.dive.gear.weapon()==Weapon.SPELL&&plan.dive.gear.bookSlots()==1&&p.bag.m_7983_(),"loan accepted without inventory items");
        check(Math.abs(p.speed.total()-.32)<.001,"travel boost");
        run.tick(new VaultWorld(level,run),true,false);
        check(run.phase()==COMBAT,"fight after equipment");
        plan.update(p,run,true);check(p.speed.total()==0,"travel boost removed");
        plan.kit.blessings.add(CHANCE);plan.kit.blessings.kill();
        var death=new LivingDeathEvent(){public LivingEntity getEntity(){return p;}};
        death.setCanceled(true);Raid.defeat(death);check(!run.defeated,"vetoed player death");
        death.setCanceled(false);Raid.defeat(death);
        check(run.defeated&&plan.dive.gear.weapon()==Weapon.OTHER&&p.speed.mods.isEmpty(),"failure releases build and gear");
        // Recreate the level as on a server restart. The failure marker must survive the restart.
        var reopened=new PassageTest.Level();RuntimeTest.vault=reopened;EmberCrypt.started(startup);
        var again=new Hero();RuntimeTest.player=again;again.place=RuntimeTest.over;
        var fresh=EmberCrypt.finishEntry(again);
        check(fresh.modern()&&!fresh.defeated&&fresh.origin==run.origin-Atlas.EXPEDITION,"separate new attempt");
        check(fresh.seed()!=run.seed()&&fresh.id()==0&&fresh.node()==Moon.SOUTH&&fresh.visited()==1&&fresh.phase()==READY,"clean map");
        var next=Raid.of(again);
        check(next.kit.blessings.critChance()==0&&next.kit.blessings.xp()==0&&next.kit.offer==-1,"no stale ranks or XP");
        check(host.saved.files.get("embercrypt:expedition")==old&&old.m_128451_("room")==13,"legacy storage untouched");
    }
    static void choices(){
        for(var style:List.of(Weapon.SWORD,Weapon.AXE,Weapon.BOW,Weapon.SPELL)){
            var data=new CompoundTag();var b=new Blessings();b.bind(data);b.activate(style);
            check(b.accepts(CHANCE)&&b.accepts(CRIT)&&b.accepts(POWER),"shared pool");
            check(b.accepts(STAR)==(style==Weapon.SPELL)&&b.accepts(DRAW)==(style==Weapon.BOW),"school filter");
            b.add(CHANCE);b.add(CRIT);
            check(b.clear(0,Moon.WEST,true)&&!b.clear(0,Moon.WEST,true),"no duplicate reward");
            var rng=new Random(18);
            b.draft(rng);int t=b.token();var hand=b.hand();
            check(b.premium()&&hand.contains(ECLIPSE)&&hand.size()==3,"evolution unlocked");
            var save=new Blessings();save.bind(data);save.equip(style,4);
            check(save.hand().equals(hand)&&save.token()==t,"exact hand on relog");
            check(!save.choose(t+1,0)&&!save.choose(t,3),"server refuses stale choices");
            check(save.choose(t,hand.indexOf(ECLIPSE))&&!save.choose(t,0),"one claim");
            check(save.critDamage()==60&&save.critChance()==18,"shared crit upgrade");
            for(int i=0;i<Blessings.GOAL;i++)save.kill();
            save.draft(rng);check(!save.premium()&&save.hand().size()==3&&new HashSet<>(save.hand()).size()==3,"common hand");
            var water=new VaultNet.Water(-2048,save.token(),save.xp(),save.level(),false,List.of(),save.hand(),save.ranks());
            var wire=new FormationBookTest.Wire();water.encode(wire);
            check(VaultNet.Water.read(wire).equals(water)&&wire.data.isEmpty(),"private water packet");
            check(save.choose(save.token(),1)&&save.xp()==0,"spend XP once");
            for(int i=0;i<30;i++){
                int floor=i/4,index=i%4;
                if(!save.clear(floor,new int[]{0,2,4,6}[index],true))continue;
                save.draft(rng);if(save.token()==0)break;
                for(var card:save.hand())check(save.accepts(card),"valid school, rank and evolution");
                check(save.choose(save.token(),0),"high rank");
                for(var c:Blessings.Card.values())check(save.rank(c)<=c.cap,"rank cap");
            }
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);choices();death();
        System.out.println("Pass (water campaign): global keepInventory command, isolated save, starter equipment, sprint modifier, veto, fresh after death and restart, 4 weapon pools, evolution gates, draft persistence and packet.");
    }
}
