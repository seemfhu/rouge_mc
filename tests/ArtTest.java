package io.embercrypt;

import static io.embercrypt.Arena.*;
import io.embercrypt.client.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;

import java.util.*;

public class ArtTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void masonry(){
        VaultBlocks.register();
        var keys=new HashSet<String>();
        var families=new HashSet<String>();
        var emblems=new EnumMap<Branch,String>(Branch.class);
        for(int seed=0;seed<5;seed++)for(int i=0;i<COUNT;i++){
            int origin=-1024*seed;
            var cells=new ArrayList<>(room(i,origin));
            if(i%3!=2)cells.addAll(bridge(i));
            int seals=0;
            for(var c:cells)for(var b:c.blocks()){
                String key=b.block();
                if(!key.startsWith("embercrypt:"))continue;
                keys.add(key);
                String name=key.split("#")[0];
                families.add(name);
                var state=VaultBlocks.state(key);
                if(key.contains("#")){
                    seals++;
                    int id=Integer.parseInt(key.split("#")[1]);
                    check(state.light==9&&state.panel==id&&b.y()==c.top().y()&&c.halfSteps()%2==0,"panel state");
                    int x=b.x(),z=b.z()-center(i);
                    if(i%3==1){
                        int side=Integer.signum(x);
                        check(id==25+(z+1)*3+x-side*ISLE+1,"misaligned service tile");
                        Branch branch=Branch.at(i,side,origin);
                        var old=emblems.put(branch,name);
                        check(old==null||old.equals(name),"role changed in reroll");
                    }else check(id==(z+2)*5+x+2&&name.endsWith("_"+(i/3)),"misaligned main tile");
                }else check(state.light==(key.contains("lamp_")?15:key.contains("gem_")?12:0),"light "+name);
            }
            check(seals==(i%3==1?18:25),"incomplete mosaic in "+i);
        }
        check(keys.size()==304&&families.size()==40,"missing materials");
        check(emblems.size()==8&&new HashSet<>(emblems.values()).size()==8,"ambiguous service crests");
        System.out.println("Pass (registry doubles): 40 blocks, 304 used states, oriented 5x5 and 3x3 inlays, 8 service symbols across 160 rooms.");
    }
    static final class Restored extends RuntimeTest.World {
        Map<BlockPos,BlockState> deck=new HashMap<>();
        BlockPos special;
        boolean seed;
        int writes;
        public BlockState m_8055_(BlockPos pos){return deck.getOrDefault(pos,new BlockState());}
        public boolean m_7731_(BlockPos pos,BlockState state,int flag){
            if(!seed)check(deck.containsKey(pos)&&pos.m_123342_()==special.m_123342_(),"off deck write");
            writes++;deck.put(pos,state);return true;
        }
        public BlockEntity m_7702_(BlockPos pos){return pos.equals(special)?new BlockEntity():null;}
    }
    static void retrofit(){
        BuiltInRegistries.f_256975_=id->new Block();
        for(int first=0;first<COUNT;first+=3){
            Restored world=new Restored();int base=-2048;
            var adapter=new VaultWorld(world,base);
            world.seed=true;
            for(int i=first;i<first+3;i++)for(int dir:i%3==1?new int[]{-1,1}:new int[]{0}){
                for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
                    int ax=dir*ISLE+x,az=center(i)+z;
                    String s=originalCourt(i,Branch.at(i,dir,base),x,z);
                    adapter.settle(new Column(ax,az,List.of(new Cell(ax,Y,az,s))));
                }
            }
            world.seed=false;world.writes=0;
            int y=height(first),z=base+center(first);
            world.special=new BlockPos(0,y,z);
            var untouched=world.m_8055_(world.special);
            var edited=new BlockPos(1,y,z);
            var other=new BlockState();world.deck.put(edited,other);
            var hole=new BlockPos(-1,y,z);world.deck.remove(hole);
            int n=adapter.relight(first+1);
            check(n>100&&n==world.writes,"legacy deck did not update");
            check(world.m_8055_(world.special)==untouched&&world.m_8055_(edited)==other&&!world.deck.containsKey(hole),"protected spot");
            check(adapter.relight(first+2)==0&&n==world.writes,"retrofit repeated");
        }
        System.out.println("Pass (world doubles): opt-in renewal on 8 old tiers, 0 off-deck writes, edited cells, inventories and holes skipped, second pass inert.");
    }
    static final class Sky extends ClientLevel{
        boolean vault=true;
        long time;
        int emitted;
        public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(null,vault?
            new ResourceLocation("embercrypt","vault"):new ResourceLocation("minecraft","overworld"));}
        public long m_46467_(){return time;}
        public void m_7106_(ParticleOptions type,double x,double y,double z,double a,double b,double c){
            check(type!=null&&Double.isFinite(y),"bad mote");emitted++;
        }
    }
    static void environment()throws Exception{
        var mc=Minecraft.m_91087_();
        Sky world=new Sky();mc.f_91073_=world;mc.f_91074_=new LocalPlayer();
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        var field=VaultNet.class.getDeclaredField("latest");field.setAccessible(true);
        var colors=new HashSet<List<Float>>();
        for(int t=0;t<TIERS;t++){
            field.set(null,TierTest.frame(t*3,Journey.Phase.READY,0,0));
            var fog=new ViewportEvent.ComputeFogColor();VaultAir.fog(fog);
            colors.add(List.of(fog.getRed(),fog.getGreen(),fog.getBlue()));
            for(int k=0;k<20;k++){world.time++;VaultView.tick(tick);VaultView.tick(tick);}
        }
        check(colors.size()==8&&world.emitted==32,"colors="+colors.size()+" emitted="+world.emitted);
        var f8=new InputEvent.Key(){public int getKey(){return 297;}public int getAction(){return 1;}};
        VaultView.key(f8);
        var fog=new ViewportEvent.ComputeFogColor();
        world.time+=5;VaultAir.fog(fog);VaultView.tick(tick);
        check(fog.getRed()==0&&world.emitted==32,"f8 toggle");
        VaultView.key(f8);
        world.vault=false;world.time+=5;VaultAir.fog(fog);VaultView.tick(tick);
        check(fog.getBlue()==0&&world.emitted==32,"leak outside the vault");
        System.out.println("Pass (client doubles): 8 tier fog colors, 4 motes/sec at 20 TPS, no duplicate emissions, F8 and overworld bypass.");
    }
    public static void main(String[] args)throws Exception{masonry();retrofit();environment();}
}
