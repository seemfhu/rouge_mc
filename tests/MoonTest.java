package io.embercrypt;

import io.embercrypt.Navigation.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
import static io.embercrypt.Moon.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Journey.Phase.*;

/** A* over the real voxel output, never just the proposed graph. */
public final class MoonTest {
    private static int roads,steps;
    static void check(boolean v,String what){if(!v)throw new AssertionError(what);}
    static final class Quay extends TierTest.Floor {
        final String[] voxels=new String[120*120*10];
        final int zero;
        Quay(Atlas a){
            zero=a.node(BOSS).z();y=height(TIER*3);
            edits(MoonCity.build(a));
        }
        int idx(int x,int dy,int z){return (dy*120+z-zero+60)*120+x+60;}
        void edits(List<Cell> changes){
            for(var b:changes)if(b.y()>=Y&&b.y()<Y+10)
                voxels[idx(b.x(),b.y()-Y,b.z())]=b.block();
        }
        @Override public BlockState m_8055_(BlockPos pos){
            int x=pos.m_123341_(),z=pos.m_123343_(),dy=pos.m_123342_()-y;
            if(Math.abs(x)>58||Math.abs(z-zero)>58||dy<0||dy>=10)return state("air");
            var name=voxels[idx(x,dy,z)];
            return state(name==null?"air":name);
        }
        void lift(Atlas a,int gate){
            var n=a.node(gate);
            var start=new Tile(n.x()+(gate==WEST?11:-11),n.z());
            var end=new Tile(gate==WEST?-11:11,n.z());
            int count=MoonCity.span(a,gate);
            for(int i=0;i<count;i++){
                check(surface(start)==Surface.BLOCKED&&surface(end)==Surface.BLOCKED,"unfinished ramp unguarded");
                edits(MoonCity.segment(a,gate,i));
            }
            check(surface(start)==Surface.FLOOR&&surface(end)==Surface.FLOOR,"lift still blocked");
        }
        void shores(Atlas a){
            Set<Tile> seen=new HashSet<>();
            Deque<Tile> queue=new ArrayDeque<>();
            for(var n:a.nodes()){
                for(int i=-9;i<=9;i++)for(int j=-9;j<=9;j++){
                    var tile=surface(new Tile(n.x()+i,n.z()+j));
                    check(!tile.walkable()||tile==Surface.FLOOR,"uneven plaza");
                }
                queue.add(new Tile(n.x(),n.z()));
            }
            while(!queue.isEmpty()){
                var t=queue.remove();
                if(!seen.add(t))continue;
                for(int d:new int[]{-1,1})for(var k:new Tile[]{t.step(d,0),t.step(0,d)}){
                    var s=surface(k);
                    check(s!=Surface.VOID,"unguarded bank "+t+" -> "+k);
                    if(s.walkable()&&!seen.contains(k))queue.add(k);
                }
            }
        }
        void walk(Atlas a,int from,int to){
            var points=way(a,from,to);
            check(points.size()>=2,"waypoints");
            var rev=new ArrayList<>(way(a,to,from));Collections.reverse(rev);
            check(points.equals(rev),"return path");
            for(int i=1;i<points.size();i++){
                Point prev=points.get(i-1),target=points.get(i);
                var path=Navigation.route(prev,target,this::surface);
                check(!path.isEmpty(),"no route "+a.seed()+" "+from+" to "+to+" "+prev+" "+target);
                for(Point pt:path){
                    check(Navigation.permitted(prev.tile(),pt.tile(),this::surface),"corner");
                    prev=pt;steps++;
                }
                check(prev.distance(target)<.01,"blocked endpoint "+a.seed()+" "+prev+" vs "+target);
            }
            roads++;
        }
    }
    private static void verify(int seed){
        var a=Atlas.generate(seed(seed),TIER);
        var w=new Quay(a);
        int s=mark(1,0);
        check(city(a)&&!city(Atlas.generate(seed,TIER)),"separate legacy map");
        check(route(a,SOUTH,MARKET,s).isEmpty()&&route(a,SOUTH,BOSS,s).isEmpty(),"skip gate");
        var middle=a.node(BOSS);
        for(var n:a.nodes()){
            for(int dz:new int[]{0,5})check(w.surface(new Tile(n.x(),n.z()+dz)).walkable(),"pad "+n);
            if(n.role().fight()){
                w.edits(MoonCity.seal(a,n.index(),true));
                for(var to:n.exits()){
                    var q=way(a,n.index(),to);
                    check(Navigation.route(q.get(0),q.get(1),w::surface).isEmpty(),"leak "+n);
                }
                w.edits(MoonCity.seal(a,n.index(),false));
            }
        }
        w.edits(MoonCity.shutters(a,true));
        for(int g:new int[]{WEST,EAST}){
            var path=way(a,g,MARKET);
            check(Navigation.route(path.get(0),path.get(1),w::surface).isEmpty(),"market leak");
        }
        w.edits(MoonCity.shutters(a,false));
        for(int i=0;i<6;i++){
            w.walk(a,i,(i+1)%6);w.walk(a,(i+1)%6,i);
        }
        w.shores(a);
        // No physical path from the quay to the palace before the first lift.
        check(Navigation.route(new Point(.5,middle.z()+.5),new Point(.5,a.node(SOUTH).z()+.5),w::surface).isEmpty(),"wet shortcut");
        for(int g:new int[]{WEST,EAST}){
            int done=mark(s,g);
            check(first(done)==g&&gates(done)==1,"first");
            check(!route(a,SOUTH,BOSS,done).isEmpty()&&!route(a,MARKET,WALK_E,done).isEmpty(),"backtrack");
            check(!exits(a,g==WEST?EAST:WEST,done).contains(BOSS),"other sluice still shut");
            w.lift(a,g);w.walk(a,g,BOSS);w.walk(a,BOSS,g);w.shores(a);
            int both=mark(done,g==WEST?EAST:WEST);
            check(first(both)==g&&gates(both)==2,"first remembered");
            check(route(a,WEST,EAST,both).equals(List.of(WEST,MARKET,EAST)),"short loop");
        }
    }
    private static void landing(){
        for(int seed:new int[]{0x82ed0000,0x82ed0418,0x82edffff}){
            Atlas a=Atlas.generate(seed,0);
            var world=new Quay(a);
            world.y=height(0);
            var pad=new Point(.5,MoonCity.ENTRY_Z+.5);
            var centre=new Point(.5,.5);
            check(MoonCity.hasEntry(a)&&!within(a.node(SOUTH),0,MoonCity.ENTRY_Z),"arrival outside combat");
            for(int z=7;z<=MoonCity.ENTRY_Z+1;z++)for(int x=-2;x<=2;x++)
                check(world.surface(new Tile(x,z))==Surface.FLOOR,"five unobstructed lanes");
            world.shores(a);
            world.edits(MoonCity.seal(a,SOUTH,true));
            check(!Navigation.route(pad,centre,world::surface).isEmpty(),"arrival must reach court");
            for(int side:new int[]{WALK_E,WALK_W}){
                var outside=way(a,SOUTH,side).get(1);
                check(Navigation.route(pad,outside,world::surface).isEmpty(),"no first-fight bypass");
            }
            world.edits(MoonCity.entrySeal(a,true));
            check(Navigation.route(centre,pad,world::surface).isEmpty(),"closed rear gate");
            world.edits(MoonCity.entrySeal(a,false));
            check(!Navigation.route(centre,pad,world::surface).isEmpty(),"return to landing");
            var patch=MoonCity.entry(a);
            check(!patch.isEmpty()&&new HashSet<>(MoonCity.build(a)).containsAll(patch),"same retrofit and new quay");
            var old=Atlas.generate(seed,TIER);
            check(!MoonCity.hasEntry(old)&&MoonCity.entry(old).isEmpty()&&MoonCity.entrySeal(old,true).isEmpty(),"later floors unchanged");
        }
    }
    private static Journey saved(Journey old){
        var port=new VaultWorld(RuntimeTest.vault,old);
        port.save(old.id(),old.phase());
        check(ReplayTest.current.m_128451_("layout")==8,"layout");
        var r=new VaultWorld(RuntimeTest.vault).restore();
        check(r.phase()==old.phase()&&r.current().equals(old.current())&&r.visited()==old.visited(),"restore");
        AtlasTest.packet(r);
        return r;
    }
    private static void play(int first,boolean both){
        ReplayTest.load(7,5,-Atlas.EXPEDITION,OPEN,0);
        int other=first==WEST?EAST:WEST;
        var r=Journey.mapped(-Atlas.EXPEDITION,seed(131),TIER,SOUTH,1,READY);
        var port=new VaultWorld(RuntimeTest.vault,r);port.floor(6);
        for(int i=0;i<14;i++)r.tick(port,true,false);
        check(r.phase()==OPEN&&cleared(r.visited(),SOUTH),"dock open");
        check(!r.arrive(port,r.atlas().node(BOSS).x(),r.atlas().node(BOSS).z()),"palace skip");
        int walk=first==WEST?WALK_W:WALK_E;
        int[] plan=both?new int[]{walk,SOUTH,walk,first,MARKET,other,MARKET,first,BOSS}:
                new int[]{walk,first,walk,SOUTH,walk,first,BOSS};
        int battles=0;
        for(int site:plan){
            var n=r.atlas().node(site);
            boolean repeat=cleared(r.visited(),site);
            check(r.arrive(port,n.x(),n.z()),"cannot enter "+site);
            if(n.role().fight()&&!repeat){
                battles++;check(r.phase()==READY,"no encounter");
                r.tick(port,true,false);check(r.phase()==COMBAT,"no combat");
                r=saved(r);port=new VaultWorld(RuntimeTest.vault,r);
                for(int i=0;i<14;i++)r.tick(port,true,false);
            }
            check(r.phase()==OPEN&&cleared(r.visited(),site),"no replay");
            if(gate(site)&&!repeat){
                check(r.lifting==site,"lift");
                if(both)for(int i=0;i<10;i++)port.lift();
                else port.lift(); // save midway and recover
            }
            r=saved(r);port=new VaultWorld(RuntimeTest.vault,r);
        }
        check(first(r.visited())==first&&gates(r.visited())==(both?2:1)&&battles==(both?3:2),"wrong count");
        r.tick(port,true,true);
        check(r.id()==9&&r.node()==0&&r.seed()==131&&!city(r.atlas())&&r.visited()==1,"floor reset");
    }
    public static void main(String[] args){
        landing();
        int cycles=Integer.getInteger("moon.seeds",16);
        for(int i=1;i<=cycles;i++)verify(i);
        for(int first:new int[]{WEST,EAST})for(boolean both:new boolean[]{true,false})play(first,both);
        System.out.println("Pass: four lake routes, "+cycles+" real city grids, "+roads+" directed crossings, "+steps+
            " navigation steps, sealed level courts, protected banks, rescue pads, two lift states, co-op ledger packets and floor 4.");
    }
}
