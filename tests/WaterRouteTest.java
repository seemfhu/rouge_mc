package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import java.util.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.Moon.*;

/** Follow actual waypoints over generated decks and rising bridges on all eight tiers. */
public final class WaterRouteTest {
    private static final int ORIGIN=-2*Atlas.EXPEDITION;
    private static final Map<String,Block> blocks=new HashMap<>();
    private static int trips,steps;
    static void check(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
    static final class Streets extends ClientLevel {
        final Atlas map;
        final int deck,center;
        final String[] cells=new String[120*120*6];
        Streets(Atlas map){
            this.map=map;deck=Arena.height(map.tier()*3);center=map.node(BOSS).z();
            apply(MoonCity.build(map));apply(MoonCity.shutters(map,true));
        }
        int index(int x,int y,int z){return (y*120+z-center+60)*120+x+60;}
        void apply(List<Arena.Cell> edit){
            for(var c:edit)if(c.y()>=Arena.Y&&c.y()<Arena.Y+6)
                cells[index(c.x(),c.y()-Arena.Y,c.z())]=c.block();
        }
        void open(int site){
            apply(MoonCity.shutters(map,false));
            for(int i=0;i<MoonCity.span(map,site);i++)apply(MoonCity.segment(map,site,i));
        }
        public BlockState m_8055_(BlockPos pos){
            int x=pos.m_123341_(),y=pos.m_123342_()-deck,z=pos.m_123343_()-ORIGIN;
            var name=Math.abs(x)>=60||Math.abs(z-center)>=60||y<0||y>=6?null:cells[index(x,y,z)];
            var block=blocks.computeIfAbsent("minecraft:"+name,k->new Block());
            return new BlockState(){
                public boolean m_60795_(){return name==null||name.equals("air");}
                public boolean m_60713_(Block other){return other==block;}
            };
        }
        Surface read(Tile t){return Ground.read(this,t.x(),deck,t.z());}
        Point at(int site){
            var n=map.node(site);
            return new Point(n.x()+.5,ORIGIN+n.z()+.5);
        }
        VaultNet.Frame frame(int site,int receipts,Journey.Phase phase,int offer,int hunt){
            int room=map.node(site).room();
            var empty=new VaultNet.Frame(room,phase.ordinal(),0,0,0,0,0,0,0,0,0,0,ORIGIN,0,0);
            return new VaultNet.Frame(room,phase.ordinal(),0,0,0,offer,0,0,0,0,0,0,ORIGIN,0,0,0,0,0,
                empty.stats(),empty.skills(),0,0,hunt).route(map.seed(),site,receipts);
        }
        VaultNet.Frame open(int site,int receipts){return frame(site,receipts,OPEN,0,0);}
        void walk(VaultNet.Frame f,Point start,int target){
            check(Crossing.automatic(f)==target,"wrong goal "+map.tier()+" "+target);
            var trip=new Crossing(f,start,target);
            var at=start;
            for(int i=0;i<40&&trip.running(f,at);i++){
                var to=trip.destination(f,at,this::read);
                var path=Navigation.route(at,to,this::read);
                check(!path.isEmpty(),"unreachable "+map.tier()+" "+at+" -> "+to);
                steps+=path.size();at=path.get(path.size()-1);
                check(to.distance(at)<.01,"blocked waypoint "+to);
            }
            check(at.distance(at(target))<.25,"missed target "+target);
            trips++;
        }
    }
    private static void checkTier(int seed,int tier){
        var city=new Streets(Atlas.generate(seed,tier));
        int seen=mark(0,SOUTH);
        int first=((seed^tier)&1)==0?WEST:EAST,second=first==WEST?EAST:WEST;
        int walk=first==WEST?WALK_W:WALK_E,other=first==WEST?WALK_E:WALK_W;
        var start=city.open(SOUTH,seen);
        check(Crossing.automatic(city.frame(SOUTH,seen,OPEN,1,0))<0,"wait for blessing");
        check(Crossing.automatic(city.frame(SOUTH,seen,OPEN,0,-1))<0,"manual mode");
        check(Crossing.automatic(city.frame(SOUTH,seen,COMBAT,0,1))<0,"wait for battle");
        city.walk(start,city.at(SOUTH),first);
        // A lagging player may be on the other promenade before it is recorded.
        city.walk(start,city.at(other),first);
        var walking=new Crossing(start,city.at(SOUTH),first);
        seen=mark(seen,walk);
        check(walking.running(city.open(walk,seen),city.at(walk)),"premature stop at promenade");
        check(!walking.running(city.frame(first,seen,READY,0,0),city.at(walk)),"stale itinerary during fight");
        city.open(first);seen=mark(seen,first);
        var market=city.open(first,seen);
        city.walk(market,city.at(first),MARKET);
        city.walk(market,city.at(SOUTH),MARKET); // manual return before resuming
        var late=new Crossing(market,city.at(first),MARKET);
        seen=mark(seen,MARKET);
        var remaining=city.open(MARKET,seen);
        check(!late.running(remaining,city.at(first)),"missed shared market receipt");
        city.walk(remaining,city.at(MARKET),second);
        city.walk(remaining,city.at(first),second);
        city.open(second);seen=mark(seen,second);
        city.walk(city.open(second,seen),city.at(second),BOSS);
        city.walk(city.open(second,seen),city.at(other),BOSS);
        seen=mark(seen,BOSS);
        var end=city.open(BOSS,seen);
        if(tier==Arena.TIERS-1){
            check(Crossing.automatic(end)<0&&Crossing.next(end)<0,"no ninth floor");
            return;
        }
        check(Crossing.automatic(end)==MoonTravel.LIFT,"lift not selected");
        var lift=new Crossing(end,city.at(BOSS),MoonTravel.LIFT);
        var plate=lift.destination(end,city.at(BOSS),city::read);
        check(!Navigation.route(city.at(BOSS),plate,city::read).isEmpty(),"blocked lift");
        int room=(tier+1)*3;
        var fresh=new VaultNet.Frame(room,READY.ordinal(),0,0,0,0,0,0,0,0,0,0,ORIGIN,0,0).route(end.seed(),SOUTH,1);
        var dock=fresh.atlas().node(SOUTH);
        Point pad=new Point(dock.x()+.5,ORIGIN+dock.z()+5.5);
        check(lift.running(fresh,pad)&&lift.destination(fresh,pad,city::read)
            .equals(new Point(dock.x()+.5,ORIGIN+dock.z()+2.5)),"lost seed on lift");
        check(!new Crossing(start,city.at(SOUTH),first).running(fresh,pad),"stale same-seed crossing");
    }
    public static void main(String[] args){
        BuiltInRegistries.f_256975_=key->blocks.computeIfAbsent(key.toString(),k->new Block());
        for(int seed:new int[]{0x82ed0000,0x82edffff})
            for(int tier=0;tier<Arena.TIERS;tier++)checkTier(seed,tier);
        System.out.println("Pass: "+trips+" water routes, "+steps+" path steps, both banks, manual detours, party receipts and same-seed lifts.");
    }
}
