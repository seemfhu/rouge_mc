package io.embercrypt;

import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.PacketDistributor;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Journey.Phase.*;

/** Exercises the same summon, death, persistence and party paths as a live run. */
public final class EndlessTest {
    private static Journey run;
    private static VaultWorld port;
    private static PassageTest.Level level;
    private static final List<String> spawns=new ArrayList<>();
    private static final class Host extends WaterRunTest.Host {
        public Commands m_129892_(){return new Commands(){
            public int m_230957_(CommandSourceStack source,String cmd){
                if(cmd.startsWith("summon "))spawns.add(cmd);
                return cmd.contains(" if entity ")?0:1;
            }
        };}
    }
    private static final class Data extends RaidTest.Data {
        final Map<String,Tag> children=new HashMap<>();
        public boolean m_128441_(String key){return children.containsKey(key)||super.m_128441_(key);}
        public Tag m_128365_(String key,Tag value){return children.put(key,value);}
        public CompoundTag m_128469_(String key){return (CompoundTag)children.getOrDefault(key,new Data());}
        public void m_128473_(String key){children.remove(key);v.remove(key);}
    }
    private static final class Hero extends PassageTest.Traveller {
        private final CompoundTag root=new Data();
        public CompoundTag getPersistentData(){return root;}
        float hp=18;
        public float m_21223_(){return hp;}
        public void m_21153_(float value){hp=value;}
    }
    private static final class Link extends PassageTest.Link {
        int earnings,waits;
        final Deque<Tactics.Sheet> receipts=new ArrayDeque<>();
        public <M> void send(PacketDistributor.PacketTarget target,M packet){
            if(packet instanceof VaultNet.HarvestCue)earnings++;
            if(packet instanceof Tactics.Sheet sheet){
                if(sheet.mode()==Tactics.WAIT)waits++;
                else receipts.addLast(sheet);
            }
            super.send(target,packet);
        }
    }
    private static Hero join(int n){
        var p=new Hero();p.place=level;
        p.x=.5;p.y=Arena.height(run.id())+1;p.z=run.origin+run.z()+.5;
        level.players.add(p);
        p.bag.items[0]=SpellGearTest.book(n,10,SpellGearTest.slot("fire",4));
        var raid=Raid.of(p);
        int id=raid.dive.gear.choices(p).get(0).id();
        raid.dive.action(p,new VaultNet.Action(VaultNet.EQUIP,id));
        check(raid.dive.gear.weapon()==Weapon.SPELL,"live book");
        var b=raid.kit.blessings;
        b.add(Blessings.Card.CHANCE);
        for(int i=0;i<5;i++)b.kill();
        return p;
    }
    private static LivingDeathEvent death(LivingEntity who){
        return new LivingDeathEvent(){public LivingEntity getEntity(){return who;}};
    }
    private static Mob enemy(Bestiary kind){
        return new Mob(){
            public Level m_9236_(){return level;}
            public Set<String> m_19880_(){return Set.of("ec_guard_"+run.id(),"ec_run_"+run.origin,
                "ec_node_"+run.node(),"ec_duel_"+kind.ordinal(),"ec_endless");}
        };
    }
    private static void nextPack(){
        spawns.clear();
        for(int i=0;i<40&&run.phase()==READY;i++)run.tick(port,true,false);
        check(run.phase()==COMBAT&&spawns.size()<=Endless.PACK&&!spawns.isEmpty(),"bounded combat");
        check(spawns.size()==Bestiary.party(run).size(),"pack size");
        for(String c:spawns)check(c.contains("ec_endless")&&c.contains("ec_run_"+run.origin),"run tag");
    }
    private static void clearPack(){
        for(int i=0;i<15&&run.phase()==COMBAT;i++)run.tick(port,true,false);
    }
    private static void floors(Hero diver,Link net){
        var raid=Raid.of(diver);
        var b=raid.kit.blessings;
        var ranks=b.ranks();
        double max=0;
        for(int f=1;f<=12;f++){
            int count=0;
            while(run.endless()==f&&run.inEndless()){
                check(raid.dive.prepare(diver,run)&&raid.kit.offer==0&&b.token()==0,"no pending draft");
                nextPack();
                var party=Bestiary.party(run);
                count+=party.size();
                var leader=party.get(0);
                check(leader.leader(),"elite or boss");
                if(leader.rank==Bestiary.Rank.BOSS){
                    double hp=run.endurance.health(leader);
                    check(hp>max,"increasing boss HP");
                    max=hp;
                    var mob=enemy(leader);
                    var damage=new LivingDamageEvent(mob,new DamageSource(),100);
                    Endless.damage(damage);
                    int nativeHp=run.endurance.base(leader);
                    check(nativeHp<=1024&&Math.abs(nativeHp*100/damage.getAmount()-hp)<.01,"effective HP");
                    check(Endless.display(run,mob,nativeHp)==hp,"HUD HP");
                }
                for(var kind:party)Raid.death(death(enemy(kind)));
                if(f==2){
                    var saved=new VaultWorld(level).restore();
                    check(saved.phase()==COMBAT&&saved.endless()==f&&Bestiary.party(saved).equals(party),"save mid-wave");
                    // The restored pack was already slain. It may finish, never pay twice.
                    var shadow=new Journey.Port(){
                        public void floor(int x){throw new AssertionError();}
                        public void spawn(int x){throw new AssertionError();}
                        public boolean alive(int x){return false;}
                        public void seal(int x,boolean y){}
                        public void message(String s){}
                        public void save(int x,Journey.Phase y){}
                        public void chime(int x){}
                    };
                    for(int i=0;i<11;i++)saved.tick(shadow,true,false);
                    check(saved.phase()==READY,"persisted death credit");
                }
                clearPack();
            }
            check(count==5+2*f&&run.endlessCleared()==f,"increasing floor size");
            check(b.coins()==10&&b.xp()==5&&b.level()==1&&b.ranks().equals(ranks)&&net.earnings==0,"frozen build");
        }
        check(max>1024,"beyond vanilla health");
    }
    private static void withdraw(Hero p){
        var event=death(p);p.hp=0;
        Passage.death(event);
        Raid.defeat(event);
        check(event.isCanceled()&&p.hp>0&&!run.defeated&&Passage.travelling(p),"successful extraction");
        var incoming=new LivingAttackEvent(p,new DamageSource(),2);
        Endless.protect(incoming);
        check(incoming.isCanceled()&&!Encounter.inCourt(run,p),"no target or damage in flight");
    }
    private static void disconnect(Hero p){
        Passage.logout(new PlayerEvent.PlayerLoggedOutEvent(){
            public net.minecraft.world.entity.player.Player getEntity(){return p;}
        });
        level.players.remove(p);
    }
    private static void ordinaryDefeat(Link net){
        var p=join(902);p.hp=0;p.alive=false;
        var loss=death(p);
        Passage.death(loss);
        Raid.defeat(loss);
        var cue=net.read(VaultNet.PassageCue.FAILURE);
        check(!loss.isCanceled()&&run.defeated&&!Passage.travelling(p),"ordinary loss still resets on empty");
        level.players.remove(p);
        clearPack();
        check(!run.defeated&&!new VaultWorld(level).restore().defeated,"survivors clear the restart flag");
        p.alive=true;p.place=RuntimeTest.over;
        Passage.respawn(new PlayerEvent.PlayerRespawnEvent(){
            public net.minecraft.world.entity.player.Player getEntity(){return p;}
        });
        check(net.read(VaultNet.PassageCue.ARRIVE).token()==cue.token()&&
            net.receipts.removeFirst().mode()==Tactics.FALLEN&&caskets(p)==0,"fallen diver cannot inherit team victory");
    }
    private static void vote(Hero p,int origin){
        Departure.decide(p,new Tactics.Decision(Tactics.ENDLESS,origin,0));
    }
    private static int caskets(Hero p){
        int item=MoonKey.CASKET.get().m_7968_().type;
        return Arrays.stream(p.bag.items).filter(s->s.type==item).mapToInt(s->s.count).sum();
    }
    private static void receipt(Hero p,Link net,int token,int count,boolean full){
        if(full)for(int i=1;i<36;i++)p.bag.items[i]=new ItemStack(400+i,1,1);
        check(caskets(p)==0&&net.receipts.isEmpty(),"no early prize");
        Passage.covered(p,token);
        Passage.tickTravel(level);
        check(net.read(VaultNet.PassageCue.ARRIVE).token()==token&&p.place==RuntimeTest.over&&
            !Passage.returning(p,run)&&TidePrize.pending(p),"home arrival awaits reveal");
        level.players.remove(p);
        Passage.covered(p,-token-100);
        check(caskets(p)==0&&net.receipts.isEmpty()&&TidePrize.pending(p),"stale reveal ignored");
        Passage.covered(p,-token);
        var result=net.receipts.removeFirst();
        check(result.mode()==Tactics.END_WIN&&result.origin()==run.origin&&result.token()==count&&result.flags()==(full?count:0)&&
            result.gear().get(0).m_41720_()==MoonKey.CASKET.get(),"base + floors completed before this diver left");
        check(caskets(p)==(full?0:count)&&!TidePrize.pending(p),"inventory or outstanding credit");
        var tick=new TickEvent.PlayerTickEvent();tick.phase=TickEvent.Phase.END;tick.player=p;
        if(full){
            TidePrize.tick(tick);check(caskets(p)==0,"no forced insertion");
            p.bag.items[9]=ItemStack.f_41583_;
            TidePrize.tick(tick);check(caskets(p)==count,"partial inventory recovers deferred reward");
        }
        Passage.covered(p,-token);TidePrize.home(p,run,token,999);TidePrize.tick(tick);
        check(caskets(p)==count&&net.receipts.isEmpty()&&!TidePrize.pending(p),"no repeated reward or receipt");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);
        BuiltInRegistries.f_257033_=new DefaultedRegistry<Item>(){
            public Item m_7745_(ResourceLocation id){return null;}
            public ResourceLocation m_7981_(Item item){return new ResourceLocation("test","book");}
        };
        RuntimeTest.server=new Host();
        var oldWorld=RuntimeTest.over;
        RuntimeTest.over=new RuntimeTest.World(){public BlockPos m_220360_(){return new BlockPos(0,70,0);}};
        RuntimeTest.over.id=oldWorld.id;
        level=new PassageTest.Level();level.id=RuntimeTest.vault.id;RuntimeTest.vault=level;
        var initial=Journey.mapped(-2048,0x82ed0418,7,Moon.BOSS,Moon.mark(1,Moon.WEST),COMBAT);
        new VaultWorld(level,initial).save(initial.id(),COMBAT);
        run=EmberCrypt.session(level);port=new VaultWorld(level,run);
        var channel=VaultNet.class.getDeclaredField("channel");channel.setAccessible(true);
        var net=new Link();channel.set(null,net);
        var a=join(900);var b=join(901);var c=join(903);
        vote(b,run.origin);
        check(run.phase()==COMBAT&&run.endless()==0&&net.waits==0,"early button denied");
        ordinaryDefeat(net);
        check(run.phase()==COMPLETE&&run.endless()==0&&run.endlessCleared()==0,"water ending");
        vote(b,run.origin-Atlas.EXPEDITION);
        check(net.waits==0,"foreign run ignored");
        vote(a,run.origin);vote(a,run.origin);
        check(run.phase()==COMPLETE&&run.endless()==0&&net.waits>0&&!Departure.tryReplay(level),"one vote per member");
        vote(c,run.origin);
        vote(b,run.origin);
        check(run.phase()==READY&&run.endless()==1,"unanimous continuation");
        vote(a,run.origin);vote(b,run.origin);
        check(run.phase()==READY&&run.endless()==1,"ignore replayed votes");
        floors(b,net);
        nextPack();
        disconnect(c);
        level.players.add(c);
        Passage.tickTravel(level);
        check(!Passage.travelling(c)&&Raid.valid(c),"same-stage disconnect can rejoin");
        disconnect(c);
        withdraw(a);
        check(net.read(VaultNet.PassageCue.VICTORY).origin()==run.origin,"initial victory");
        disconnect(a);
        check(!Passage.travelling(a)&&Passage.returning(a,run),"persist interrupted return");
        while(run.endless()==13&&run.inEndless()){
            if(run.phase()==READY)nextPack();
            for(var kind:Bestiary.party(run))Raid.death(death(enemy(kind)));
            clearPack();
        }
        check(run.endlessCleared()==13,"surviving teammate advances alone");
        level.players.add(a);
        Passage.tickTravel(level);
        run.travel.tick(level,run,port);
        check(Passage.travelling(a)&&run.inEndless()&&Encounter.inCourt(run,b),"resume one victory without interrupting team");
        withdraw(b);
        run.travel.tick(level,run,port);
        check(run.phase()==COMPLETE&&run.endlessCleared()==13&&!run.defeated&&
                !Endless.start(level,run),"last exit completes party");
        var after=new VaultWorld(level).restore();
        check(after.endlessCleared()==13&&after.phase()==COMPLETE&&!after.defeated,"save ending");
        int first=net.read(VaultNet.PassageCue.VICTORY).token();
        int second=net.read(VaultNet.PassageCue.VICTORY).token();
        check(first!=second&&net.sent.isEmpty(),"one victory per player");
        receipt(a,net,first,13,true);
        receipt(b,net,second,14,false);
        var next=new Hero();next.place=RuntimeTest.over;
        var replacement=EmberCrypt.finishEntry(next);
        check(replacement!=null&&replacement.origin!=run.origin,"replacement session opens");
        level.players.add(next);level.players.add(c);
        Passage.tickTravel(level);
        var overdue=net.read(VaultNet.PassageCue.VICTORY);
        check(overdue.origin()==run.origin&&!Raid.valid(c)&&Raid.valid(next),"late return cannot participate in replacement run");
        receipt(c,net,overdue.token(),13,false);
        check(!replacement.defeated&&replacement.phase()==READY,"new party is untouched");
        System.out.println("Pass: mixed outcomes, vote, 13 floors, capped packs, frozen build, effective HP, save/rejoin, cross-run returns, individual and deferred 13/14-casket receipts.");
    }
}
