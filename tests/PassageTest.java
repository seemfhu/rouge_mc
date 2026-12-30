package io.embercrypt;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import io.embercrypt.VaultNet.PassageCue;
import static io.embercrypt.VaultNet.PassageCue.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Journey.Phase.*;

/** The world doubles below exercise server authority and packet ordering, not GPU rendering. */
public final class PassageTest {
    static class Level extends RuntimeTest.World {
        List<ServerPlayer> players=new ArrayList<>();
        public List<ServerPlayer> m_6907_(){return players;}
    }
    static class Traveller extends RuntimeTest.Player {
        boolean alive=true,mounted=false,blocked;
        UUID id=UUID.randomUUID();
        Vec3 velocity=new Vec3();
        public UUID m_20148_(){return id;}
        public Vec3 m_20184_(){return velocity;}
        public void m_20334_(double x,double y,double z){velocity=new Vec3(x,y,z);}
        public void m_8999_(ServerLevel l,double x,double y,double z,float yaw,float pitch){
            if(!blocked)super.m_8999_(l,x,y,z,yaw,pitch);
        }
        public boolean m_6084_(){return alive;}
        public boolean m_20159_(){return mounted;}
    }
    static class Link extends SimpleChannel {
        ArrayDeque<PassageCue> sent=new ArrayDeque<>();
        public <M> void send(PacketDistributor.PacketTarget t,M msg){
            if(msg instanceof PassageCue cue)sent.add(cue);
        }
        PassageCue read(int mode){
            var cue=sent.removeFirst();
            check(cue.mode()==mode);
            return cue;
        }
    }
    static final Link net=new Link();
    static final Level home=new Level();
    static void check(boolean test){if(!test)throw new AssertionError();}
    static void tick(){
        var e=new TickEvent.LevelTickEvent();
        e.phase=TickEvent.Phase.END;e.level=home;
        EmberCrypt.levelTick(e);
    }
    static int enter()throws Exception{
        check(RuntimeTest.invoke("enter")==1);
        return net.read(ENTRY).token();
    }
    static void entry()throws Exception{
        home.id=RuntimeTest.over.id;RuntimeTest.over=home;
        var p=new Traveller();var other=new Traveller();
        RuntimeTest.player=p;home.players.add(p);
        int token=enter();
        check(RuntimeTest.invoke("enter")==0&&net.sent.isEmpty());
        Passage.covered(other,token);Passage.covered(p,token+1);
        tick();
        check(p.place==home&&p.data.v.isEmpty());
        p.x=421.75;Passage.covered(p,token);tick();
        var arrived=net.read(ARRIVE);
        check(arrived.token()==token&&arrived.room()==0&&arrived.origin()==0&&p.place==RuntimeTest.vault);
        check(arrived.x()==0&&arrived.z()==5&&arrived.riseHalf()==0);
        var run=EmberCrypt.current(p.place);
        check(Passage.revealing(run));
        Passage.covered(p,token);Passage.covered(other,-token);
        check(Passage.revealing(run));
        Passage.covered(p,-token);
        check(!Passage.revealing(run));
        check(RuntimeTest.invoke("rescue")==1&&net.sent.isEmpty());
        check(RuntimeTest.invoke("leave")==1&&p.place==home&&p.x==421.75&&p.data.v.isEmpty());
        token=enter();
        for(int i=0;i<31;i++)tick();
        check(p.place==home);
        tick();check(net.read(ARRIVE).token()==token&&p.place==RuntimeTest.vault);
        // A stalled client must not hold a shared expedition forever.
        run=EmberCrypt.current(p.place);
        for(int i=1;i<Passage.REVEAL_TICKS;i++)Passage.tickTravel(RuntimeTest.vault);
        check(Passage.revealing(run));
        Passage.tickTravel(RuntimeTest.vault);
        check(!Passage.revealing(run)&&net.read(CANCEL).token()==token);
        check(RuntimeTest.invoke("leave")==1);
        token=enter();
        p.alive=false;tick();check(net.read(CANCEL).token()==token);p.alive=true;
        token=enter();p.mounted=true;tick();p.mounted=false;
        check(net.read(CANCEL).token()==token);
        token=enter();
        Passage.hit(new LivingDamageEvent(p,new DamageSource(),1));
        check(net.read(CANCEL).token()==token);
        token=enter();check(RuntimeTest.invoke("leave")==1&&net.read(CANCEL).token()==token);
        token=enter();Passage.changed(new PlayerEvent.PlayerChangedDimensionEvent(){
            public Player getEntity(){return p;}
        });check(net.read(CANCEL).token()==token);
        token=enter();
        Passage.logout(new PlayerEvent.PlayerLoggedOutEvent(){public Player getEntity(){return p;}});
        Passage.covered(p,token);for(int i=0;i<70;i++)tick();
        check(net.sent.isEmpty()&&p.data.v.isEmpty()&&p.place==home);
    }
    static void floor(){
        var key=RuntimeTest.vault.id;
        ReplayTest.load(6,2,-1024,OPEN,0);
        var savedServer=RuntimeTest.vault.m_7654_();
        var level=new Level(){
            public net.minecraft.server.MinecraftServer m_7654_(){return savedServer;}
        };
        level.id=key;RuntimeTest.vault=level;
        var a=new Traveller();var b=new Traveller();var other=new Traveller();
        level.players.add(a);level.players.add(b);a.place=b.place=other.place=level;
        check(Passage.gate(level,new Journey(0,OPEN),true));
        check(Passage.gate(level,new Journey(1,OPEN),true));
        check(Passage.gate(level,new Journey(COUNT-1,COMPLETE),true));
        var run=EmberCrypt.session(level);
        check(!Passage.gate(level,run,false)&&net.sent.isEmpty());
        check(!Passage.gate(level,run,true));
        var first=net.read(FLOOR);
        check(first.room()==3&&first.origin()==-1024&&net.read(FLOOR).equals(first));
        Passage.covered(other,first.token());Passage.covered(a,first.token());
        check(!Passage.gate(level,run,true)&&net.sent.isEmpty());
        Passage.covered(b,first.token());
        other.place=level;level.players.add(other);
        check(!Passage.gate(level,run,true)&&net.read(FLOOR).equals(first));
        level.players.remove(other);other.place=home;
        Passage.covered(b,-first.token()); // premature, before arrival
        check(Passage.gate(level,run,true)&&net.read(CANCEL).token()==first.token());
        run.tick(new VaultWorld(level,run.origin),true,true);
        a.velocity=new Vec3(.08,-.4,-.12);
        b.velocity=new Vec3(-3,7,4);
        Passage.landGroup(level,run);
        for(Traveller p:new Traveller[]{a,b}){
            var arrival=net.read(ARRIVE);
            check(arrival.token()==first.token()&&arrival.room()==3&&arrival.origin()==-1024);
            check(arrival.x()==0&&arrival.z()==-1024+center(3)+5&&arrival.riseHalf()==0);
            check(p.y==height(3)+1.08&&p.z==-1024+center(3)+5.5);
            check(p.yaw==20&&p.pitch==-7&&p.f_19864_&&p.velocity.f_82480_==0);
        }
        check(a.velocity.f_82479_==0&&a.velocity.f_82481_==0);
        check(b.velocity.f_82479_==0&&b.velocity.f_82481_==0);
        // Only a matching reveal from each actual viewer may release the party.
        check(Passage.revealing(run));
        Passage.covered(a,-first.token());Passage.covered(a,-first.token());
        Passage.covered(other,-first.token());Passage.covered(b,-first.token()-1);
        Passage.covered(b,first.token());
        check(Passage.revealing(run));
        Passage.logout(new PlayerEvent.PlayerLoggedOutEvent(){public Player getEntity(){return b;}});
        check(!Passage.revealing(run)&&net.sent.isEmpty());
        b.velocity=new Vec3(Double.NaN,0,1);
        EmberCrypt.ascend(b,level,run);
        check(b.velocity.f_82479_==0&&b.velocity.f_82481_==0);
        var next=new Journey(5,OPEN,-1024);
        check(!Passage.gate(level,next,true));
        var t=net.read(FLOOR).token();net.read(FLOOR);
        check(!Passage.gate(level,next,false)&&net.read(CANCEL).token()==t&&net.read(CANCEL).token()==t);
        check(!Passage.gate(level,next,true));
        int last=net.read(FLOOR).token();net.read(FLOOR);
        Passage.covered(a,t);Passage.covered(b,t);
        for(int i=0;i<31;i++)check(!Passage.gate(level,next,true));
        check(Passage.gate(level,next,true));
        Passage.cancelFloor(next);
        check(net.read(CANCEL).token()==last&&net.read(CANCEL).token()==last&&net.sent.isEmpty());
    }
    static void codec(){
        var buf=new FriendlyByteBuf(){
            final ArrayDeque<Integer> ints=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int n){ints.add(n);return this;}
            public int m_130242_(){return ints.remove();}
        };
        for(int i=CANCEL;i<=FAILURE;i++){
            var cue=new PassageCue(8,i,21,-2048,-36,-3788,3);cue.encode(buf);
            check(cue.equals(PassageCue.read(buf))&&buf.ints.isEmpty());
        }
    }
    static void allAscents(boolean water)throws Exception{
        var key=RuntimeTest.vault.id;
        var age=Journey.class.getDeclaredField("age");age.setAccessible(true);
        for(int k=2;k<COUNT-1;k+=3){
            int seed=water?0x82ed72af:9876543,origin=-Atlas.EXPEDITION;
            var map=Atlas.generate(seed,k/3);
            ReplayTest.load(water?9:7,k,origin,OPEN,0);
            ReplayTest.current.m_128405_("seed",seed);
            ReplayTest.current.m_128405_("node",map.nodes().size()-1);
            ReplayTest.current.m_128405_("visited",water?0x7f7f:1);
            var saved=RuntimeTest.vault.m_7654_();
            var level=new Level(){
                public net.minecraft.server.MinecraftServer m_7654_(){return saved;}
            };
            level.id=key;RuntimeTest.vault=level;
            var p=new Traveller();
            var run=EmberCrypt.session(level);
            check(run.id()==k&&run.seed()==seed&&run.current().role()==Branch.BOSS);
            level.players.add(p);p.place=level;p.x=run.x()+.5;p.y=height(k)+1;p.z=origin+run.z()-6.5;
            check(!Passage.gate(level,run,true));
            var cue=net.read(FLOOR);
            check(cue.room()==k+1&&net.sent.isEmpty());
            for(int i=0;i<5;i++)check(!Passage.gate(level,run,true)&&run.id()==k);
            Passage.covered(p,cue.token());
            check(Passage.gate(level,run,true));
            run.tick(new VaultWorld(level,run),true,true);
            Passage.landGroup(level,run);
            var landing=net.read(ARRIVE);
            var dest=Atlas.generate(run.seed(),k/3+1).node(0);
            check(run.id()==k+1&&landing.token()==cue.token()&&net.sent.isEmpty());
            check(run.node()==0&&run.visited()==1&&run.current().equals(dest));
            if(water)check(run.seed()==seed);
            check(landing.x()==dest.x()&&landing.z()==origin+dest.z()+5&&landing.riseHalf()==0);
            check(p.x==landing.x()+.5&&p.z==landing.z()+.5&&p.y==height(k+1)+1.08);
            // Simulate a player already touching the trigger while the picture is still hidden.
            p.z=origin+dest.z()+.5;
            var e=new TickEvent.LevelTickEvent();e.phase=TickEvent.Phase.END;e.level=level;
            int before=age.getInt(run);
            for(int i=0;i<30;i++){
                EmberCrypt.levelTick(e);
                check(Passage.revealing(run)&&run.phase()==READY&&age.getInt(run)==before);
            }
            Passage.covered(p,-cue.token());
            check(!Passage.revealing(run));
            run.tick(new VaultWorld(level,run),true,false);
            check(run.phase()==COMBAT);
        }
    }
    /** A saved service chamber may be off-centre and share a room id with a different row.
     * Probe a custom slab at its pad to distinguish the saved blocks from predicted terrain. */
    static void terrace()throws Exception{
        var key=RuntimeTest.vault.id;
        int seed=1467,origin=-Atlas.EXPEDITION*2;
        var node=Atlas.generate(seed,2).node(1);
        ReplayTest.load(7,node.room(),origin,READY,0);
        ReplayTest.current.m_128405_("seed",seed);
        ReplayTest.current.m_128405_("node",node.index());
        var saved=RuntimeTest.vault.m_7654_();
        var cells=new TierTest.Floor();
        var level=new Level(){
            public net.minecraft.server.MinecraftServer m_7654_(){return saved;}
            public net.minecraft.world.level.block.state.BlockState m_8055_(net.minecraft.core.BlockPos pos){
                if(pos.m_123341_()!=node.x()||pos.m_123343_()!=origin+node.z()+5)return cells.state("air");
                return cells.state(switch(pos.m_123342_()-height(node.room())){
                    case 0 -> Terraces.RISER;
                    case 1 -> "stone_bricks";
                    case 2 -> Terraces.SLABS[2];
                    default -> "air";
                });
            }
        };
        level.id=key;RuntimeTest.vault=level;
        var p=new Traveller();RuntimeTest.player=p;
        int token=enter();Passage.covered(p,token);tick();
        var cue=net.read(ARRIVE);
        check(cue.token()==token&&cue.room()==node.room()&&cue.origin()==origin);
        check(cue.x()==node.x()&&cue.z()==origin+node.z()+5&&cue.riseHalf()==3);
        check(p.x==cue.x()+.5&&p.z==cue.z()+.5&&p.y==height(node.room())+1.08+1.5);
        check(Passage.revealing(EmberCrypt.current(level)));
        check(RuntimeTest.invoke("leave")==1&&net.read(CANCEL).token()==token&&net.sent.isEmpty());
        check(!Passage.revealing(EmberCrypt.current(level)));
    }
    static void victory()throws Exception{
        var key=RuntimeTest.vault.id;
        ReplayTest.load(6,COUNT-1,-1024,COMPLETE,0);
        var saved=RuntimeTest.vault.m_7654_();
        var level=new Level(){public net.minecraft.server.MinecraftServer m_7654_(){return saved;}};
        level.id=key;RuntimeTest.vault=level;
        var p=new Traveller();RuntimeTest.player=p;
        home.players.clear();home.players.add(p);
        var run=EmberCrypt.session(level);
        var stack=p.bag.items[0];stack.count=17;
        Passage.covered(p,enter());tick();
        check(net.read(ARRIVE).room()==COUNT-1&&p.place==level);
        level.players.add(p);home.players.clear();
        check(RuntimeTest.invoke("leave")==1);
        var cue=net.read(VICTORY);
        check(cue.room()==COUNT-1&&cue.origin()==-1024&&p.data.v.size()==5);
        check(RuntimeTest.invoke("leave")==0&&RuntimeTest.invoke("again")==0);
        Passage.covered(new Traveller(),cue.token());Passage.tickTravel(level);
        check(p.place==level&&net.sent.isEmpty());
        // A mod vetoes travel. Keep the return address and allow a retry.
        p.blocked=true;Passage.covered(p,cue.token());Passage.tickTravel(level);
        check(net.read(CANCEL).token()==cue.token()&&p.data.v.size()==5&&p.place==level);
        p.blocked=false;
        check(RuntimeTest.invoke("leave")==1);
        cue=net.read(VICTORY);
        Passage.covered(p,cue.token());Passage.tickTravel(level);
        check(net.read(ARRIVE).token()==cue.token()&&p.place==home&&p.data.v.isEmpty());
        check(p.x==641.75&&p.y==71.3&&p.z==-130.42&&p.yaw==20&&p.pitch==-7);
        check(p.bag.items[0]==stack&&stack.count==17&&run.phase()==COMPLETE&&run.id()==COUNT-1);
        // Never hang a completed run waiting for a missing renderer.
        home.players.add(p);
        Passage.covered(p,enter());tick();net.read(ARRIVE);
        home.players.clear();
        check(RuntimeTest.invoke("leave")==1);cue=net.read(VICTORY);
        for(int i=0;i<64;i++)Passage.tickTravel(level);
        check(p.place==level&&net.sent.isEmpty());
        Passage.tickTravel(level);
        check(net.read(ARRIVE).token()==cue.token()&&p.place==home&&net.sent.isEmpty());
    }
    static void legacyReplay()throws Exception{
        var key=RuntimeTest.vault.id;
        ReplayTest.load(6,COUNT-1,-1024,COMPLETE,0);
        var saved=RuntimeTest.vault.m_7654_();
        var level=new Level(){public net.minecraft.server.MinecraftServer m_7654_(){return saved;}};
        level.id=key;RuntimeTest.vault=level;
        var p=new Traveller();RuntimeTest.player=p;p.place=level;level.players.add(p);
        var old=EmberCrypt.session(level);
        check(RuntimeTest.invoke("again")==1&&RuntimeTest.invoke("again")==0);
        var cue=net.read(FLOOR);
        check(cue.room()==0&&cue.origin()==old.origin-Atlas.EXPEDITION);
        check(Departure.tryReplay(level)&&EmberCrypt.current(level)==old);
        Passage.covered(p,cue.token());
        check(Departure.tryReplay(level));
        var next=EmberCrypt.current(level);
        check(next!=old&&!next.modern()&&next.origin==cue.origin()&&next.id()==0);
        check(net.read(ARRIVE).token()==cue.token()&&Passage.revealing(next));
        Passage.covered(p,-cue.token());
        check(!Passage.revealing(next)&&net.sent.isEmpty());
    }
    static void deaths(){
        var p=new Traveller();
        var death=new LivingDeathEvent(){public ServerPlayer getEntity(){return p;}};
        Passage.death(death);check(net.sent.isEmpty()); // Overworld never triggers the film.
        var vault=new Level();vault.id=RuntimeTest.vault.id;
        p.place=vault;
        var run=EmberCrypt.session(vault);
        p.alive=false;
        death.setCanceled(true);Passage.death(death);
        check(death.isCanceled()&&net.sent.isEmpty());
        death.setCanceled(false);
        var clone=new Traveller();clone.id=p.id;
        var changed=new PlayerEvent.PlayerChangedDimensionEvent(){public Player getEntity(){return clone;}};
        var respawn=new PlayerEvent.PlayerRespawnEvent(){public Player getEntity(){return clone;}};
        for(boolean immediate:new boolean[]{true,false}){
            Passage.death(death);
            var cue=net.read(FAILURE);
            check(cue.room()==run.id()&&cue.origin()==run.origin&&!death.isCanceled()&&p.place==vault);
            Passage.death(death); // duplicate event
            if(!immediate){
                Passage.changed(changed);
                Passage.covered(p,cue.token());
                for(int i=0;i<900;i++)Passage.tickTravel(vault);
            }
            check(net.sent.isEmpty()&&p.place==vault&&!p.alive&&p.data.v.isEmpty());
            Passage.respawn(respawn);
            if(immediate)Passage.changed(changed);
            check(net.read(ARRIVE).token()==cue.token()&&clone.place==home);
            Passage.respawn(respawn);check(net.sent.isEmpty());
        }
        Passage.death(death);net.read(FAILURE);
        Passage.logout(new PlayerEvent.PlayerLoggedOutEvent(){public Player getEntity(){return p;}});
        Passage.respawn(respawn);
        check(net.sent.isEmpty()&&run.phase()==READY);
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);
        var f=VaultNet.class.getDeclaredField("channel");f.setAccessible(true);f.set(null,net);
        codec();entry();floor();allAscents(false);allAscents(true);victory();deaths();terrace();legacyReplay();
        System.out.println("Pass: server travel handshake, stale/foreign ACK, entry and group timeouts, cancellation, return point, no room/recovery effects, 7 legacy + 7 water ascents awaiting full reveal, saved terrace and legacy pad, velocity, victory, actual respawn, logout and covered legacy replay.");
    }
}
