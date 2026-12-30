package io.embercrypt;

import io.embercrypt.Navigation.Point;
import io.embercrypt.Navigation.Tile;
import io.embercrypt.client.Crossing;
import io.embercrypt.client.VaultView;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.Input;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.Moon.*;
import static io.embercrypt.TierTest.*;
import static java.lang.Math.*;

/** Real HUD coordinates, inertial movement and Ground.read on the generated city.
 * The test supplies server frames, never client coordinates or a navigation path. */
public class MoonClientTest {
    private static final int ORIGIN=-Atlas.EXPEDITION;
    private static int moves,trips;

    static final class Chart extends ClientTest.Canvas {
        final int w,h;
        final Map<String,Tile> labels=new HashMap<>();
        Chart(int w,int h){this.w=w;this.h=h;}
        public int m_280182_(){return w;}
        public int m_280206_(){return h;}
        public int m_280488_(Font font,String text,int x,int y,int color){
            int extent=0;
            for(char c:text.toCharArray())extent+=c==' '?4:c<128?6:9;
            check(x>=0&&y>=0&&x+extent<=w&&y+8<=h,"off screen "+text+" "+x+","+y+" at "+w+"x"+h);
            labels.putIfAbsent(text,new Tile(x+3,y+3));return 0;
        }
        Tile find(String title){
            Tile pos=labels.get(title);
            check(pos!=null,"missing "+title+": "+labels.keySet());
            return pos;
        }
        void click(String title)throws Exception{
            Tile p=find(title);
            check(w==400&&h==240,"picker canvas size");
            PickerTest.click(p.x(),p.z());
        }
        Chart draw(){
            VaultView.draw(new RenderGuiEvent.Post(){public Chart getGuiGraphics(){return Chart.this;}});
            return this;
        }
    }
    private static Chart chart(){return new Chart(400,240).draw();}
    private static class City {
        final Floor level=new Floor();
        final ClientTest.Hero player=level.hero();
        final Atlas a;
        int node=SOUTH,seen=mark(0,SOUTH),hunt=0;
        City(int seed)throws Exception{
            a=Atlas.generate(Moon.seed(seed),TIER);
            level.y=Arena.height(6);
            apply(MoonCity.build(a));
            var mc=Minecraft.m_91087_();mc.f_91073_=level;mc.f_91074_=player;
            place(SOUTH);sync(OPEN,0);
            VaultView.tick(tick);
        }
        void apply(List<Arena.Cell> cells){
            for(var c:cells){
                var k=new Tile(c.x(),ORIGIN+c.z());
                var all=level.columns.computeIfAbsent(k,t->new Arena.Column(t.x(),t.z(),new ArrayList<>())).blocks();
                all.removeIf(other->other.y()==c.y());
                all.add(c);
            }
        }
        void bridge(int gate){
            for(int i=0;i<MoonCity.span(a,gate);i++)apply(MoonCity.segment(a,gate,i));
        }
        void place(int id){
            player.x=a.node(id).x()+.5;
            player.z=a.node(id).z()+ORIGIN+.5;
            player.vx=player.vz=0;
        }
        void sync(Journey.Phase phase,int offer)throws Exception{
            int room=a.node(node).room();
            var f=new VaultNet.Frame(room,phase.ordinal(),30,2,0,offer,0,0,0,0,0,0,ORIGIN,
                    0,0,0,0,0,CombatStats.EMPTY,Skill.Panel.EMPTY,0,0,hunt);
            state.set(null,f.route(a.seed(),node,seen|1<<node));
        }
        void move(){
            VaultView.tick(tick);
            double y=player.m_20186_();
            player.step();level.safe(player,++moves);
            check(abs(player.m_20186_()-y)<=.5,"climb");
        }
        double distance(int id){
            var n=a.node(id);
            return hypot(player.x-n.x()-.5,player.z-ORIGIN-n.z()-.5);
        }
        void walk(int target)throws Exception{
            for(int i=0;i<1250;i++){
                move();
                for(var n:a.nodes()){
                    int id=n.index();
                    if(id==node||!within(n,player.x-.5,player.z-ORIGIN-.5))continue;
                    check(!route(a,node,id,seen).isEmpty(),"inaccessible island");
                    if(!cleared(seen,id)&&n.role().fight())check(id==target,"entered an unchosen fight");
                    node=id;
                    if(!n.role().fight())seen=mark(seen,id);
                    sync(cleared(seen,id)?OPEN:READY,0);
                }
                if(node==target&&(distance(node)<.32||!cleared(seen,node))){
                    VaultView.tick(tick);trips++;return;
                }
            }
            throw new AssertionError("stalled at "+player.x+","+(player.z-ORIGIN)+" heading to "+name(target));
        }
        void fight(boolean interrupt)throws Exception{
            int gate=node;
            sync(COMBAT,0);
            for(int i=0;i<8;i++)move();
            check(!chart().labels.containsKey("沉月水城"),"combat chart steals aim");
            if(interrupt){
                var input=new Input();input.f_108567_=1;
                SimpleChannel.last=null;
                VaultView.movement(new MovementInputUpdateEvent(){public Input getInput(){return input;}});
                check(new VaultNet.Action(VaultNet.HUNT,0).equals(SimpleChannel.last),"manual takeover");
                hunt=-1;
            }
            seen=mark(seen,gate);bridge(gate);sync(OPEN,VaultNet.STYLE);
            for(int i=0;i<24;i++)move();
            check(distance(gate)<10,"moved during reward");
            sync(OPEN,0);
            if(interrupt){
                for(int i=0;i<90;i++)move();
                check(distance(gate)<10&&chart().labels.containsKey("N"),"manual takeover must cancel the route");
            }
        }
    }
    private static void path(int seed,boolean west,boolean cancel)throws Exception{
        City c=new City(seed);
        var ui=chart();
        check(ui.find("西闸").x()<ui.find("王庭").x()&&ui.find("王庭").x()<ui.find("东闸").x(),"east/west");
        check(ui.find("北市").z()<ui.find("王庭").z()&&ui.find("王庭").z()<ui.find("码头").z(),"north/south");
        SimpleChannel.last=null;
        ui.click("王庭");ui.click("北市");
        check(SimpleChannel.last==null&&chart().labels.containsKey("N"),"locked island is not a ground click");
        PickerTest.press(west?78:77);
        c.walk(west?WALK_W:WALK_E);
        chart().click("北市");
        c.walk(west?WEST:EAST);
        c.fight(cancel);
        if(cancel)return;
        c.walk(MARKET);
        c.sync(OPEN,VaultNet.SHOP);
        for(int t=0;t<12;t++)c.move();
        c.sync(OPEN,0);
        for(int t=0;t<40;t++)c.move();
        chart().click("码头");c.walk(SOUTH);
        chart().click("王庭");c.walk(BOSS);
        check(gates(c.seen)==1,"never auto-open the second gate");
    }
    private static void remote()throws Exception{
        City c=new City(77);
        c.node=WEST;c.seen=mark(mark(c.seen,WALK_W),WEST);c.bridge(WEST);c.sync(OPEN,0);
        // A party member changed the checkpoint while this player stayed south.
        chart().click("西闸");c.walk(WEST);
        for(int i=0;i<12;i++)c.move();
        for(int[] d:new int[][]{{320,180},{320,240},{400,240},{640,360}}){
            var v=new Chart(d[0],d[1]).draw();
            for(String s:List.of("N","M",",","西闸","西廊","北市","王庭","东闸","东廊","码头"))v.find(s);
        }
        PickerTest.press(44);c.walk(WALK_W);
        for(int i=0;i<10;i++)c.move();
        chart().click("北市");c.walk(MARKET);
        for(int i=0;i<10;i++)c.move();
        chart().click("东闸");c.walk(EAST);
        c.fight(false);
        for(int i=0;i<12;i++)c.move();
        check(gates(c.seen)==2&&chart().labels.keySet().stream().anyMatch(s->s.contains("潮")),"double gate");
        PickerTest.press(77);c.walk(BOSS);
    }
    private static void hints()throws Exception{
        City c=new City(751);
        Tile west=chart().find("西闸");
        for(String name:new String[]{"u","v"}){
            var field=VaultView.class.getDeclaredField(name);field.setAccessible(true);
            field.setDouble(null,name.equals("u")?west.x()/200d-1:west.z()/120d-1);
        }
        int two=Formation.DAWN.raise(Formation.STAR.raise(0));
        int max=Formation.WINGS.raise(Formation.WINGS.raise(Formation.WINGS.raise(0)));
        var slot=new Skill.Panel(Skill.FIRE,3,1,-1,0,0,true,false,Skill.Status.READY,null,Discipline.ICE,
                1,3,Spec.HAIL,Spec.NONE,false,0);
        for(int ranks:new int[]{0,two,max}){
            var f=new VaultNet.Frame(6,OPEN.ordinal(),30,2,0,0,0,0,0,0,0,0,ORIGIN,
                    0,0,0,0,0,CombatStats.EMPTY,slot,0,0,0,0,ranks);
            state.set(null,f.route(c.a.seed(),SOUTH,c.seen));
            var v=chart();
            v.find(ranks==two?"可组 · 极光星环":ranks==max?"霜翼齐射 · 满级":"激活 · 暴雪使者");
        }
    }
    static void lifts(){
        for(int tier:new int[]{1,2}){
            Atlas before=Atlas.generate(tier==TIER?seed(77):77,tier);
            var n=before.node(before.nodes().size()-1);
            var f=TierTest.frame(n.room(),OPEN,0,0).route(before.seed(),n.index(),0xffff);
            var trip=new Crossing(f,new Point(n.x()+.5,n.z()+.5),tier==TIER?7:0);
            var next=TierTest.frame(n.room()+1,READY,0,0).route(tier==1?seed(77):77,0,1);
            var dest=next.atlas().node(0);
            var at=new Point(dest.x()+.5,dest.z()+4.5);
            check(trip.running(next,at)&&trip.destination(next,at,null).equals(new Point(dest.x()+.5,dest.z()+2.5)),
                    "seed sign changed at lift "+tier);
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(new String[0]);new EmberCrypt();
        tick.phase=TickEvent.Phase.END;
        state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        path(77,true,false);path(208,false,false);path(991,true,true);remote();hints();lifts();
        System.out.println("Pass (water city client doubles): "+trips+" trips, "+moves+" movement ticks, market queue, manual cancel, shifted origin, local party position, chart, shortcuts and lifts.");
    }
}
