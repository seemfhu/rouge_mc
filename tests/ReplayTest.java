package io.embercrypt;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.world.level.storage.CommandStorage;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Journey.Phase.*;

/** A new level instance on each reload prevents cached Journey instances from hiding migration bugs. */
public final class ReplayTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static final Set<Integer> rows=new HashSet<>();
    static CompoundTag current;
    static final CommandStorage storage=new CommandStorage(){
        public CompoundTag m_78044_(ResourceLocation key){return current;}
        public void m_78046_(ResourceLocation key,CompoundTag data){
            if(key.toString().equals("embercrypt:expedition"))current=data;
        }
    };
    static void load(int layout,int room,int origin,Journey.Phase phase,int side){
        rows.clear();
        current=new RaidTest.Data();
        if(layout>0){
            current.m_128405_("layout",layout);
            current.m_128405_("origin",origin);
            current.m_128405_("side",side);
        }
        current.m_128405_("room",room);
        current.m_128405_("phase",phase.ordinal());
        var saved=new RuntimeTest.Server(){public CommandStorage m_129897_(){return storage;}};
        RuntimeTest.vault=new RuntimeTest.World(){
            public MinecraftServer m_7654_(){return saved;}
            public List<ServerPlayer> m_6907_(){return List.of(RuntimeTest.player);}
            public boolean m_7731_(BlockPos pos,BlockState state,int flags){rows.add(pos.m_123343_());return true;}
        };
    }
    static void checkTier(int origin,int first){
        Set<Integer> expected=new HashSet<>();
        for(int id=first;id<first+3;id++){
            for(Column c:room(id,origin))expected.add(origin+c.z());
            for(Column c:bridge(id))expected.add(origin+c.z());
        }
        check(rows.equals(expected));
    }
    static void leave()throws Exception{
        check(RuntimeTest.invoke("leave")==1&&RuntimeTest.player.place==RuntimeTest.over);
        check(RuntimeTest.player.x==641.75&&RuntimeTest.player.z==-130.42);
    }
    public static void main(String[]args)throws Exception{
        BuiltInRegistries.f_256975_=id->new Block(){public BlockState m_49966_(){return new BlockState();}};
        RuntimeTest.over.id=ResourceKey.m_135785_(null,new ResourceLocation("minecraft","overworld"));

        // Very old saves had no origin. They get a fresh stretch of terrain.
        load(0,14,0,COMPLETE,0);
        check(RuntimeTest.invoke("enter")==1&&RuntimeTest.player.z==-512+center(14)+5.5);
        check(RuntimeTest.player.y>height(14));checkTier(-512,12);leave();

        load(4,1,0,OPEN,1);
        var upgraded=new VaultWorld(RuntimeTest.vault).restore();
        check(upgraded.side()==1&&upgraded.phase()==OPEN);
        check(!rows.isEmpty()&&!rows.contains(center(1)+5)&&rows.contains(center(2)+5));
        rows.clear();new VaultWorld(RuntimeTest.vault).restore();check(rows.isEmpty());

        // The previous ending unlocks the sixth tier without refreshing old chests.
        load(5,14,-512,COMPLETE,0);
        check(RuntimeTest.invoke("enter")==1);
        var level=RuntimeTest.vault;
        Journey continued=EmberCrypt.session(level);
        check(continued.id()==14&&continued.phase()==OPEN&&continued.origin==-512&&rows.isEmpty());
        check(RuntimeTest.invoke("again")==0);
        continued.tick(new VaultWorld(level,continued.origin),true,true);
        check(continued.id()==15&&continued.phase()==READY);checkTier(-512,15);
        rows.clear();
        check(new VaultWorld(level).restore().id()==15&&rows.isEmpty());
        leave();

        load(6,COUNT-1,-512,COMPLETE,0);
        check(RuntimeTest.invoke("enter")==1&&RuntimeTest.player.z==-512+center(COUNT-1)+5.5);
        check(RuntimeTest.player.y>height(COUNT-1)&&rows.isEmpty());
        check(RuntimeTest.invoke("again")==1);
        int origin=EmberCrypt.session(RuntimeTest.vault).origin;
        check(origin==-512-Atlas.EXPEDITION&&RuntimeTest.player.z==origin+5.5);
        var run=EmberCrypt.session(RuntimeTest.vault);
        check(run.seed()!=0&&run.node()==0&&run.visited()==1);
        Set<Integer> expected=new HashSet<>();
        for(var node:run.atlas().nodes())for(Column c:Arena.chamber(node))expected.add(origin+c.z());
        for(var c:Causeways.build(run.atlas()))expected.add(origin+c.z());
        check(rows.equals(expected));
        var reload=new VaultWorld(RuntimeTest.vault).restore();
        check(reload.atlas().equals(run.atlas())&&reload.node()==0&&reload.phase()==READY);
        check(Collections.max(rows)<-512+center(COUNT-1)-GAP/2);
        check(RuntimeTest.invoke("again")==0);
        rows.clear();
        var port=new VaultWorld(RuntimeTest.vault,origin);
        port.save(2,RISE);
        Journey restored=new VaultWorld(RuntimeTest.vault).restore();
        check(restored.id()==3&&restored.origin==origin&&restored.phase()==READY);
        checkTier(origin,3);
        rows.clear();new VaultWorld(RuntimeTest.vault).restore();check(rows.isEmpty());
        // Exercise all material and encounter tables, including the final boss.
        for(int id=0;id<COUNT;id+=3){
            if(id>=6)port.floor(id);
            port.spawn(id);port.spawn(id+2);
            for(int side:new int[]{-1,1})if(Branch.at(id+1,side,origin).fight())
                new VaultWorld(RuntimeTest.vault,origin,side).spawn(id+1);
        }
        leave();
        System.out.println("Pass (test doubles): legacy migration, fifth-tier continuation, final restart on separate terrain, interrupted rise, encounter tables and return point.");
    }
}
