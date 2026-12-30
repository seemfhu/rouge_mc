package io.embercrypt;

import java.util.*;
import io.embercrypt.Navigation.*;
import net.minecraft.core.BlockPos;
import static io.embercrypt.Moon.*;
import static io.embercrypt.Navigation.Surface.FLOOR;

/** Check real summon coordinates against the generated, sealed court on every floor. */
public final class WaterSquadTest {
    private static final int[] DOCK={3,3,4,4,4,4,5,5},PATROL={3,3,3,4,4,4,4,4};
    private static int checked;
    private static void check(boolean v,String reason){if(!v)throw new AssertionError(reason);}
    private static int verify(Atlas map,int origin,int node,int cleared,int size,MoonTest.Quay world){
        var run=Journey.mapped(origin,map.seed(),map.tier(),node,cleared,Journey.Phase.COMBAT);
        var kinds=Bestiary.party(run);
        check(kinds.size()==size,"unexpected party "+map.tier()+"/"+node+" "+kinds);
        check(kinds.stream().filter(Bestiary::leader).count()==(node==BOSS||gate(node)&&gates(cleared)>0?1:0),"leader count");
        check(kinds.equals(Bestiary.party(run)),"non-deterministic pack");
        var level=new EncounterTest.World(run.id());
        world.y=Arena.height(run.id());world.edits(MoonCity.seal(map,node,true));
        level.terrain=world;level.offset=origin;
        new VaultWorld(level,run).spawn(run.id());
        check(level.commands.size()==size,"wrong summon count");
        var occupied=new HashSet<Tile>();
        for(int i=0;i<size;i++){
            var mob=kinds.get(i);
            var cmd=level.commands.get(i);
            check(cmd.contains("ec_guard_"+run.id()+"\"")&&cmd.contains("ec_run_"+origin+"\"")
                &&cmd.contains("ec_node_"+node+"\"")&&cmd.contains("ec_duel_"+mob.ordinal()+"\""),"wrong run tags");
            var args=cmd.split(" ",6);
            int x=(int)Math.floor(Double.parseDouble(args[2]));
            int z=(int)Math.floor(Double.parseDouble(args[4]))-origin;
            check(Double.parseDouble(args[3])==world.y+1,"floating spawn");
            int r=mob.wide()?1:0;
            for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
                var tile=new Tile(x+dx,z+dz);
                check(occupied.add(tile),"stacked guards");
                check(world.surface(tile)==FLOOR,"not on a flat floor");
                check(world.m_8055_(new BlockPos(x+dx,world.y+3,z+dz)).m_60795_(),"insufficient headroom");
            }
            check(Math.abs(x-run.x())<9&&Math.abs(z-run.z())<9,"spawn outside court");
            check(!Navigation.route(new Point(run.x()+.5,run.z()+.5),new Point(x+.5,z+.5),world::surface).isEmpty(),"guard cut off from arena");
            checked++;
        }
        world.edits(MoonCity.seal(map,node,false));
        return size;
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);
        for(int seed:new int[]{0x82ed0000,0x82ed1794,0x82edffff}){
            int full=0,rush=0,origin=-Atlas.EXPEDITION*(seed&255);
            for(int i=0;i<8;i++){
                var map=Atlas.generate(seed,i);
                var world=new MoonTest.Quay(map);
                int dock=verify(map,origin,SOUTH,0,DOCK[i],world);
                int seen=mark(0,SOUTH);
                for(int first:new int[]{WEST,EAST}){
                    int gate=verify(map,origin,first,seen,PATROL[i],world);
                    int a=mark(seen,first),second=first==WEST?EAST:WEST;
                    int elite=verify(map,origin,second,a,2,world);
                    int boss=verify(map,origin,BOSS,a,i==3||i==5?2:1,world);
                    check(verify(map,origin,BOSS,mark(a,second),boss,world)==boss,"second gate changes boss count");
                    if(first==WEST){full+=dock+gate+elite+boss;rush+=dock+gate+boss;}
                }
            }
            check(full==87&&rush==71,"route count "+full+"/"+rush);
        }
        System.out.println("Pass: "+checked+" generated spawns, 8 floors, both gate orders, headroom, ground, isolation, approach, 87/71 monsters.");
    }
}
