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

/** Check a v0.1 save without an origin, then reconstruct the next run from storage. */
public final class ReplayTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[]args)throws Exception{
        BuiltInRegistries.f_256975_=id->new Block(){public BlockState m_49966_(){return new BlockState();}};
        RuntimeTest.over.id=ResourceKey.m_135785_(null,new ResourceLocation("minecraft","overworld"));
        Set<Integer> rows=new HashSet<>();
        var legacy=new RaidTest.Data();
        legacy.m_128405_("phase",Journey.Phase.COMPLETE.ordinal());
        legacy.m_128405_("room",14);
        var storage=new CommandStorage(){
            CompoundTag current=legacy;
            public CompoundTag m_78044_(ResourceLocation k){return current;}
            public void m_78046_(ResourceLocation k,CompoundTag t){current=t;}
        };
        var saved=new RuntimeTest.Server(){public CommandStorage m_129897_(){return storage;}};
        RuntimeTest.vault=new RuntimeTest.World(){
            public MinecraftServer m_7654_(){return saved;}
            public List<ServerPlayer> m_6907_(){return List.of(RuntimeTest.player);}
            public boolean m_7731_(BlockPos pos,BlockState state,int flags){rows.add(pos.m_123343_());return true;}
        };
        check(RuntimeTest.invoke("enter")==1&&RuntimeTest.player.z==-512+Arena.center(14)+5.5&&RuntimeTest.player.y>144);
        rows.clear();
        check(RuntimeTest.invoke("again")==1&&RuntimeTest.player.z==-1018.5);
        check(Collections.max(rows)==-1015&&Collections.min(rows)==-1024+Arena.center(2)-9);
        check(RuntimeTest.invoke("again")==0);
        var port=new VaultWorld(RuntimeTest.vault,-1024);
        port.save(2,Journey.Phase.RISE);
        Journey restored=new VaultWorld(RuntimeTest.vault).restore();
        check(restored.id()==3&&restored.origin==-1024&&restored.phase()==Journey.Phase.READY);
        check(Collections.min(rows)==-1024+Arena.center(5)-9&&Collections.max(rows)==-1015);
        rows.clear();
        new VaultWorld(RuntimeTest.vault).restore();
        check(rows.isEmpty());
        var v4=new RaidTest.Data();v4.m_128405_("layout",4);v4.m_128405_("room",1);
        v4.m_128405_("phase",Journey.Phase.OPEN.ordinal());v4.m_128405_("side",1);storage.current=v4;
        var upgraded=new VaultWorld(RuntimeTest.vault).restore();
        check(upgraded.side()==1&&upgraded.phase()==Journey.Phase.OPEN);
        check(!rows.isEmpty()&&!rows.contains(Arena.center(1)+5)&&rows.contains(Arena.center(2)+5));
        rows.clear();new VaultWorld(RuntimeTest.vault).restore();check(rows.isEmpty());
        check(RuntimeTest.invoke("leave")==1&&RuntimeTest.player.place==RuntimeTest.over);
        System.out.println("Pass (test doubles): read legacy progress, restart on separate terrain, recover interrupted rise, original return point.");
    }
}
