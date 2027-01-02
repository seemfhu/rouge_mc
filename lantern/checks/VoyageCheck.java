package io.embercrypt;

import java.util.*;
import java.lang.reflect.*;
import net.minecraft.commands.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Offline two-player integration. The map, action/roster checks, tag generation,
 * passage acknowledgement barrier, per-player rewards and save logic are real.
 * The command dispatcher, transport, terrain reads and actors are fixtures. */
@SuppressWarnings("unchecked")
public final class VoyageCheck {
    static Object field(Class<?> c,String name,Object obj)throws Exception {
        var f=c.getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    static Object invoke(Voyage v,String name,Object...args)throws Exception {
        Method m=Arrays.stream(Voyage.class.getDeclaredMethods()).filter(k->k.getName().equals(name)).findFirst().orElseThrow();
        m.setAccessible(true);return m.invoke(v,args);
    }
    static final List<String> summons=new ArrayList<>();
    static final List<VaultNet.PassageCue> travel=new ArrayList<>();
    static class Wire extends SimpleChannel {
        public <M> void send(PacketDistributor.PacketTarget dst,M msg){
            if(msg instanceof VaultNet.PassageCue c)travel.add(c);
        }
    }
    static class World extends ServerLevel {
        ResourceKey<Level> key;
        long time=10;
        List<ServerPlayer> players=new ArrayList<>();
        final MinecraftServer server=new MinecraftServer(){
            public Commands m_129892_(){return new Commands(){
                public int m_230957_(CommandSourceStack ignored,String cmd){
                    if(cmd.contains("ec_corsair"))summons.add(cmd);
                    return 1;
                }
            };}
            public CommandSourceStack m_129893_(){return new CommandSourceStack(){
                public CommandSourceStack m_81327_(ServerLevel l){return this;}
                public CommandSourceStack m_81324_(){return this;}
            };}
        };
        public long m_46467_(){return time;}
        public ResourceKey<Level> m_46472_(){return key;}
        public MinecraftServer m_7654_(){return server;}
        public List<ServerPlayer> m_6907_(){return players;}
        public BlockState m_8055_(BlockPos pos){return new BlockState(){
            public boolean m_60795_(){return pos.m_123342_()>96;}
        };}
    }
    static class Mate extends ServerPlayer {
        final World world;
        double x,z,y=97;
        final CompoundTag save=new CompoundTag();
        Mate(World w){world=w;w.players.add(this);}
        FireBuild book(){return (FireBuild)Raid.of(this).kit.blessings;}
        public CompoundTag getPersistentData(){return save;}
        public double m_20185_(){return x;}
        public double m_20189_(){return z;}
        public double m_20186_(){return y;}
        public ServerLevel m_284548_(){return world;}
        public void m_8999_(ServerLevel l,double a,double b,double c,float f,float g){x=a;y=b;z=c;}
        void at(int[] dock){x=dock[0]+.5;z=dock[1]+.5;}
    }
    static void confirm(Voyage v,Journey j,World world,int count)throws Exception{
        var f=(Privateers)field(Voyage.class,"fight",v);
        assert !f.confirmed();
        // Dispatch the real patched death handler. Leave per-kill XP outside
        // this fixture so that the once-per-person bounty can be asserted exactly.
        var roster=world.players;
        world.players=List.of();
        try{
            for(int i=0;i<count;i++){
                var m=new Mob(){
                    public Level m_9236_(){return world;}
                    public Set<String> m_19880_(){return Set.of("ec_corsair","ec_duel_5","ec_run_"+j.origin,
                        "ec_guard_"+j.id(),"ec_node_"+j.node());}
                };
                var death=new net.minecraftforge.event.entity.living.LivingDeathEvent(){
                    public LivingEntity getEntity(){return m;}
                };
                death.setCanceled(true);Raid.death(death);assert !f.confirmed();
                death.setCanceled(false);Raid.death(death);Raid.death(death);
                assert f.confirmed()==(i==count-1);
            }
        }finally{world.players=roster;}
    }
    static void vote(){
        Sailing s=new Sailing();
        var a=UUID.randomUUID();var b=UUID.randomUUID();var all=Set.of(a,b);
        assert !s.begin(1,b,Set.of(a));
        assert s.begin(1,a,all)&&s.waiting()&&!s.agreed();
        assert !s.answer(a,true)&&!s.answer(UUID.randomUUID(),true);
        assert s.answer(b,false)&&!s.agreed()&&!s.waiting();
        assert s.begin(2,a,all)&&s.answer(b,true)&&s.agreed();
        assert !s.advance(Set.of(a))&&!s.agreed();
        assert s.begin(1,a,all);
        for(int t=0;t<400;t++)s.advance(all);
        assert s.route==0;
        assert s.begin(1,a,Set.of(a))&&s.agreed();
        s.cancel();
    }
    static int[] state(Voyage v,Journey j,Mate p)throws Exception{
        invoke(v,"sync",j,p.world.players);
        return ((Map<UUID,int[]>)field(Voyage.class,"sent",v)).get(p.m_20148_());
    }
    static void act(Voyage v,Journey j,Mate p,int code)throws Exception{
        p.world.time+=5;
        Voyage.action(p,code,state(v,j,p)[1]);
    }
    static void sail(Voyage v,Journey j,Mate a,Mate b,int code)throws Exception{
        var team=a.world.players;
        travel.clear();
        act(v,j,a,code);
        assert state(v,j,b)[5]==code-2&&state(v,j,b)[6]==1;
        invoke(v,"crossing",a.world,j,team);
        assert travel.isEmpty();
        act(v,j,b,5);
        invoke(v,"crossing",a.world,j,team);
        assert travel.size()==2&&travel.get(0).mode()==VaultNet.PassageCue.FLOOR;
        int token=travel.get(0).token();
        Passage.covered(a,token);
        invoke(v,"crossing",a.world,j,team);
        assert travel.size()==2;
        Passage.covered(b,token);
        invoke(v,"crossing",a.world,j,team);
        assert travel.size()==4&&travel.get(3).mode()==VaultNet.PassageCue.ARRIVE;
        assert travel.get(3).z()==(int)Math.floor(b.z)&&travel.get(3).riseHalf()==0;
        assert a.z==b.z&&Passage.revealing(j);
        Passage.covered(a,-token);assert Passage.revealing(j);
        Passage.covered(b,-token);assert !Passage.revealing(j);
    }
    public static void main(String[] args)throws Exception{
        vote();
        BuiltInRegistries.f_256975_=name->new Block();
        var world=new World();
        world.key=(ResourceKey<Level>)field(EmberCrypt.class,"VAULT",null);
        var j=Journey.mapped(-4096,Moon.EXPEDITION|8743,0,4,127,Journey.Phase.OPEN);
        int node=j.node(),visited=j.visited(),x=j.x(),z=j.z(),room=j.id();
        ((Map<ServerLevel,Journey>)field(EmberCrypt.class,"RUNS",null)).put(world,j);
        var link=VaultNet.class.getDeclaredField("channel");link.setAccessible(true);link.set(null,new Wire());
        var w=new VaultWorld(world,j);
        var a=new Mate(world);var b=new Mate(world);
        for(var p:List.of(a,b)){
            p.book().equip(Weapon.SPELL,1);Raid.of(p).kit.offer=0;
        }
        assert !Voyage.tick(world,j,w);
        // All on-disk island batches remain below the placement budget.
        var area=new Landing();
        int before=0,frames=0;
        while(!area.build(w)){
            assert area.next>before&&area.next-before<=1200;
            before=area.next;assert ++frames<150;
        }
        assert area.next>50000;
        System.out.println("PASS "+area.next+" island blocks in "+(frames+1)+" bounded batches");
        var v=((Map<Journey,Voyage>)field(Voyage.class,"RUNS",null)).get(j);
        a.at(PortEvents.pos(j,7));
        int seq=state(v,j,a)[1];
        a.at(PortEvents.pos(j,8));
        Voyage.action(a,1,seq);assert state(v,j,a)[2]==0;
        a.at(PortEvents.pos(j,7));act(v,j,a,1);
        assert a.book().port.bounty&&b.book().port.bounty;
        a.at(PortEvents.pos(j,8));act(v,j,a,3);
        assert state(v,j,b)[5]==0;
        int start=a.book().coins;
        act(v,j,a,2);
        assert j.phase()==Journey.Phase.COMBAT&&Voyage.side(j)==1&&j.role().fight();
        assert j.x()==j.atlas().node(5).x()&&j.z()==j.atlas().node(5).z();
        assert summons.size()==5;
        for(String cmd:summons){
            assert cmd.contains("ec_guard_"+j.id())&&cmd.contains("ec_node_"+node)&&cmd.contains("ec_run_"+j.origin)&&cmd.contains("ec_duel_"):cmd;
        }
        confirm(v,j,world,summons.size()==5?5:1);invoke(v,"win",j,world.players);
        assert j.x()==x&&j.z()==z&&a.book().coins==start+6;
        PortEvents.tick(world,j,w,world.players);
        a.at(PortEvents.pos(j,8));
        var ready=Voyage.class.getDeclaredField("ready");ready.setAccessible(true);ready.setBoolean(v,true);
        sail(v,j,a,b,3);
        assert Voyage.onIsland(j)&&a.z==j.origin+266.5&&j.z()==224&&j.phase()==Journey.Phase.OPEN;
        assert !FireHooks.eligible(j);
        a.at(new int[]{2,j.origin+243});act(v,j,a,7);
        assert j.x()==0&&Voyage.side(j)==2&&summons.size()==6;
        assert summons.get(5).contains("黑帆船长"):summons.get(5);
        assert Privateers.move(Bestiary.SEA,1,0,false,j)==Battle.Move.CLEAVE;
        assert Privateers.move(Bestiary.SEA,2,0,false,j)==Battle.Move.WHIRL;
        confirm(v,j,world,summons.size()==5?5:1);invoke(v,"win",j,world.players);
        for(var p:List.of(a,b)){
            PortEvents.reward(p,j,true);PortEvents.reward(p,j,false);
            assert p.book().coins==start+18&&p.book().port.free==1&&p.book().insights()==1;
            assert state(v,j,p)[12]==1&&state(v,j,p)[2]==2;
        }
        a.at(new int[]{5,j.origin+266});sail(v,j,a,b,4);
        assert !Voyage.detached(j)&&j.x()==x&&j.z()==z&&j.node()==node&&j.visited()==visited&&j.id()==room;
        assert j.phase()==Journey.Phase.OPEN&&Voyage.side(j)==0;
        act(v,j,a,3);assert state(v,j,b)[5]==0;
        // A vanished encounter cannot unlock the boat or pay out.
        var interrupted=Journey.mapped(-8192,Moon.EXPEDITION|33,0,5,127,Journey.Phase.OPEN);
        var trip=new Voyage();
        ((Map<Journey,Voyage>)field(Voyage.class,"RUNS",null)).put(interrupted,trip);
        invoke(trip,"begin",world,interrupted,new VaultWorld(world,interrupted),world.players,1);
        assert Voyage.side(interrupted)==1;
        invoke(trip,"win",interrupted,world.players);
        assert Voyage.side(interrupted)==0&&((int)field(Voyage.class,"pirates",trip))==0;
        System.out.println("PASS server fixtures: two voters, refusal/timeout/roster, stale range, 5 guards + captain, 2 cloud barriers each way, personal loot once, mainland checkpoint");
    }
}

