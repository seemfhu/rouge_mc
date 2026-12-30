package io.embercrypt;

import static io.embercrypt.Arena.*;
import static io.embercrypt.Journey.Phase.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Floor invariants plus an actual save/load cycle on every visited room of a run. */
public final class AtlasTest {
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static void maps(){
        Set<Integer> sizes=new TreeSet<>(),widths=new TreeSet<>();
        int count=0;
        for(int seed=1;seed<=12;seed++){
            var elites=EnumSet.noneOf(Bestiary.class);
            for(int t=0;t<TIERS;t++){
                Atlas a=Atlas.generate(seed,t);
                var elite=Bestiary.mapParty(a,0,Branch.HUNT).get(0);
                check(elites.add(elite)&&(!elite.wide()||Bestiary.wideHunt(t)),"hunter placement");
                check(Bestiary.mapBoss(a,0,true)==Bestiary.mapBoss(a,-Atlas.EXPEDITION,false),"replay rivals");
            }
        }
        for(int seed=1;seed<=1000;seed++)for(int t=0;t<TIERS;t++){
            Atlas a=Atlas.generate(seed,t);
            boolean[] reachable=new boolean[a.nodes().size()];reachable[0]=true;
            sizes.add(reachable.length);
            int[] paths=new int[reachable.length];paths[0]=1;
            Set<Branch> roles=EnumSet.noneOf(Branch.class);
            int last=-1,hunts=0,z=0;
            for(var n:a.nodes()){
                check(n.index()>=0&&reachable[n.index()],"disconnected "+n);
                check(n.room()/3==t&&Math.abs(n.x())<=40&&n.z()<=-t*Atlas.STRIDE&&n.z()>-(t+1)*Atlas.STRIDE,"band");
                if(n.row()!=last){
                    roles.clear();last=n.row();z=n.z();
                }else check(n.x()-a.node(n.index()-1).x()>=31&&n.z()==z,"separation");
                check(roles.add(n.role()),"duplicate row");
                if(n.role()==Branch.HUNT)hunts++;
                int prior=-100;
                if(n.role()==Branch.BOSS)check(n.exits().isEmpty()&&n.row()==a.rows()-1,"boss");
                else check(!n.exits().isEmpty()&&n.exits().size()<=3,"dead end");
                widths.add(n.exits().size());
                for(int i:n.exits()){
                    var dest=a.node(i);
                    check(dest.row()==n.row()+1&&dest.x()>prior,"row order");
                    check(Math.abs(dest.x()-n.x())<=42&&n.z()-dest.z()>=42&&n.z()-dest.z()<=46,"span");
                    prior=dest.x();reachable[i]=true;paths[i]+=paths[n.index()];
                }
            }
            check(hunts==1&&paths[paths.length-1]>=3,"limited map "+seed+"/"+t);
            count++;
        }
        check(sizes.equals(Set.of(6,7,8,9,10,11))&&widths.equals(Set.of(0,1,2,3)),"diversity");
        System.out.println("Pass: "+count+" random floors, 6 to 11 rooms, no overlapping rows, stranded nodes or dead ends, every path reaches its boss.");
    }
    static void packet(Journey run){
        var frame=TierTest.frame(run.id(),run.phase(),0,0).route(run.seed(),run.node(),run.visited());
        var data=new FriendlyByteBuf(){
            final ArrayDeque<Integer> q=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int v){q.add(v);return this;}
            public int m_130242_(){return q.remove();}
        };
        frame.encode(data);
        var decoded=VaultNet.Frame.read(data);
        check(frame.equals(decoded)&&decoded.atlas().equals(run.atlas())&&data.q.isEmpty(),"route sync");
    }
    static void persistence(){
        ReplayTest.load(6,2,-1024,OPEN,0);
        var level=RuntimeTest.vault;
        BuiltInRegistries.f_256975_=id->new Block(){public BlockState m_49966_(){return new BlockState();}};
        Journey legacy=new VaultWorld(level).restore();
        check(legacy.atlas()==null&&ReplayTest.rows.isEmpty(),"legacy tier rewritten");
        legacy.tick(new VaultWorld(level,legacy),true,true);
        check(legacy.atlas()!=null&&legacy.id()==3&&legacy.node()==0&&legacy.phase()==READY,"legacy lift");
        Journey run=Journey.mapped(-4096,5295,0,0,1,READY);
        new VaultWorld(level,run).floor(0);
        int rooms=0,mobs=0,services=0;
        var ledger=new RaidTest.Data();
        var rng=new Random(12);
        for(int t=0;t<TIERS;t++){
            check(run.id()==3*t&&run.node()==0&&run.visited()==1,"lift reset");
            // Layout 7 saves already on the third tier must retain their old rows.
            // The new layout's branch and reload matrix lives in MoonTest.
            if(t==Moon.TIER){
                check(Moon.city(run.atlas()),"new third floor");
                run=Journey.mapped(run.origin,Math.abs(run.seed()),t,0,1,READY);
                var old=new VaultWorld(level,run);
                old.floor(run.id());old.save(run.id(),READY);
                run=new VaultWorld(level).restore();
                check(!Moon.city(run.atlas()),"existing third floor replaced");
            }
            while(true){
                var port=new VaultWorld(level,run);
                var n=run.current();
                check(run.phase()==READY,"arrival");
                run.tick(port,true,false);
                if(n.role().fight()){
                    check(run.phase()==COMBAT&&!Bestiary.party(run).isEmpty(),"combat");
                    mobs++;
                    for(int i=0;i<15&&run.phase()==COMBAT;i++)run.tick(port,true,false);
                }
                rooms++;
                var k=new Kit(ledger);k.bind(run);
                check(k.chest(run.node())&&!k.chest(run.node()),"chest ledger");
                if(n.role()!=Branch.HALL&&n.role()!=Branch.BOSS){
                    check(k.service(run.id(),run.role(),rng),"service lost");
                    services++;
                    k.offer=0;k.save();
                    if(n.row()==1)check(k.offerFormation(run.id(),rng),"missing passive");
                    else check(!k.offerFormation(run.id(),rng),"duplicate passive");
                    k.offer=0;k.save();
                }
                check(run.phase()==(run.id()==COUNT-1?COMPLETE:OPEN),"clear");
                packet(run);
                var a=run.atlas();int seen=run.visited();
                ReplayTest.rows.clear();
                for(int i=0;i<32;i++)Atlas.generate(788+i,t); // evict the generator cache
                run=new VaultWorld(level).restore();
                check(ReplayTest.rows.isEmpty()&&run.atlas().equals(a)&&run.current().equals(n)&&run.visited()==seen,"reload");
                var saved=new Kit(ledger);saved.bind(run);
                check(!saved.chest(n.index())&&!saved.service(n.room(),n.role(),rng),"reward replay");
                port=new VaultWorld(level,run);
                if(n.exits().isEmpty()){
                    run.tick(port,true,true);
                    break;
                }
                check(!run.arrive(port,n.x(),n.z()),"self-select");
                for(var candidate:a.nodes())if(!n.exits().contains(candidate.index()))
                    check(!run.arrive(port,candidate.x(),candidate.z()),"skipped a gate");
                var next=a.node(n.exits().get(n.exits().size()-1));
                check(run.arrive(port,next.x(),next.z()+7)&&run.phase()==READY&&run.current().equals(next),"fork");
                check(!run.arrive(port,next.x(),next.z()),"double commit");
            }
        }
        check(run.phase()==COMPLETE&&rooms==services+16&&mobs>=16,"final");
        System.out.println("Pass (server doubles): "+rooms+" visits with cache eviction, "+services+" distinct services, saved routes, packets, lift migration, blocked skips and one passive per floor.");
    }
    public static void main(String[] args){maps();persistence();}
}
