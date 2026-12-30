package io.embercrypt;

import io.embercrypt.Atlas.Node;
import io.embercrypt.Navigation.Tile;
import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.TierTest.*;
import static java.lang.Math.*;

/** One real route click per fork, automatic single exits and inertial movement, then
 * the server's own entry predicate. Never tell the client which doorway it hit. */
public final class AtlasWalkTest {
    private static final int[] KEYS={78,77,44};
    private static int trips,moves,keys;
    private record Gates(Floor floor,Atlas plan) implements Journey.Port {
        private void gate(Node n,int dz,boolean open){
            for(int a=-1;a<=1;a++){
                Tile t=new Tile(n.x()+a,n.z()+dz);
                if(open)floor.opened.add(t);else floor.opened.remove(t);
            }
        }
        public void doors(Node from,int selected){
            gate(from,-9,true);
            for(int i:from.exits())gate(plan.node(i),9,selected<0||selected==i);
        }
        public void floor(int id){throw new AssertionError("skipped a floor");}
        public void spawn(int id){throw new AssertionError("spawn before entry");}
        public boolean alive(int id){return false;}
        public void seal(int id,boolean open){throw new AssertionError("legacy gate");}
        public void save(int id,Journey.Phase phase){check(phase==READY,"wrong phase");}
        public void message(String text){}
        public void chime(int id){}
    }
    private static void sync(Journey run,Kit kit)throws Exception{
        var slot=new Skill.Panel(kit.skill,kit.learned,1,-1,0,0,false,false,Skill.Status.OFF,kit.reserve).loadout(kit);
        var f=new VaultNet.Frame(run.id(),run.phase().ordinal(),30,2,0,kit.offer,0,0,0,0,0,0,run.origin,
                0,0,0,0,0,CombatStats.EMPTY,slot,0,0,0);
        state.set(null,f.route(run.seed(),run.node(),run.visited()));
    }
    private static void locked(Journey run,Kit kit,int choice)throws Exception{
        sync(run,kit);
        VaultView.tick(tick);
        for(int i=0;i<8;i++)VaultView.tick(tick);
        var trip=VaultView.class.getDeclaredField("trip");trip.setAccessible(true);
        check(trip.get(null)==null,"crossed before claiming reward");
    }
    private static Kit ready(Journey run,int choice)throws Exception{
        var rng=new java.util.Random(run.seed());
        Kit kit=new Kit(new RaidTest.Data());
        kit.bind(run);
        check(kit.offerPath(),"no opening path");
        locked(run,kit,choice);
        check(kit.pickPath(run.atlas().tier()%4)!=Discipline.NONE,"could not choose path");
        if(kit.offerStyle())check(kit.chooseStyle(0),"style");
        if(run.role()==Branch.HALL){
            boolean growth=run.id()%6==0;
            check(growth?kit.offerStudy(run.id(),Skill.ALL,rng):kit.offerRune(run.id(),run.role(),rng),"no reward");
            locked(run,kit,choice);
            check(growth?kit.pickStudy(0)!=null:kit.pickRune(0)!=null,"claim failed");
        }
        check(kit.offer==0,"crossing still locked");
        return kit;
    }
    private static void walk(Atlas plan,Node from,int choice,Floor terrain,boolean fast)throws Exception{
        int origin=fast?-Atlas.EXPEDITION:0;
        Floor level=new Floor(){
            public BlockState m_8055_(BlockPos pos){
                return super.m_8055_(new BlockPos(pos.m_123341_(),pos.m_123342_(),pos.m_123343_()-origin));
            }
        };
        level.columns=terrain.columns;level.y=Arena.height(from.room());
        var player=level.hero();
        player.x=from.x()+.5;player.z=origin+from.z()+1.5;
        var mc=Minecraft.m_91087_();
        mc.f_91073_=level;mc.f_91074_=player;
        var run=Journey.mapped(origin,plan.seed(),plan.tier(),from.index(),1<<from.index(),OPEN);
        var gates=new Gates(level,plan);
        Node target=plan.node(from.exits().get(choice));
        var waypoint=Causeways.via(plan,from,target);
        String desc="seed "+plan.seed()+" tier "+plan.tier()+" "+from.index()+"->"+target.index()+" choice "+choice+" fast "+fast;
        check(!run.arrive(gates,player.x-.5,player.z-origin-.5),"instant arrival");
        Kit kit=ready(run,choice);
        sync(run,kit);
        VaultView.tick(tick);
        for(int key:KEYS)PickerTest.press(key);
        var field=VaultView.class.getDeclaredField("trip");field.setAccessible(true);
        check(field.get(null)==null,"removed route keys still active");
        if(from.exits().size()>1){
            for(int i=0;i<10;i++)VaultView.tick(tick);
            check(field.get(null)==null,"automatic travel chose a fork");
            route(choice,from.exits().size());
        }
        keys|=1<<choice;
        boolean crossed=false,via=false;
        for(int i=0;i<640;i++){
            double x=player.x,z=player.z,y=player.m_20186_(),vx=player.vx,vz=player.vz;
            VaultView.anchor(x,y+1.16,z);
            VaultView.tick(tick);
            player.step();
            if(fast){
                // Apply the speed relic's 18% to acceleration only. Friction stays unchanged.
                double ax=.18*(player.x-x-vx),az=.18*(player.z-z-vz);
                player.x+=ax;player.z+=az;player.vx+=.546*ax;player.vz+=.546*az;
            }
            moves++;
            level.safe(player,i);
            check(abs(player.m_20186_()-y)<=.5,"unsafe climb "+desc);
            if(hypot(player.x-waypoint.x(),player.z-origin-waypoint.z())<1.5)via=true;
            if(run.arrive(gates,player.x-.5,player.z-origin-.5)){
                check(!crossed&&run.node()==target.index()&&run.phase()==READY,"wrong doorway "+desc);
                check(via,"missed branch waypoint "+desc);
                crossed=true;
                kit.bind(run);sync(run,kit);
            }
            if(crossed&&abs(player.z-origin-target.z()-.5)<=3.6&&abs(player.x-target.x()-.5)<=8.4){
                check(run.visited()==((1<<from.index())|(1<<target.index())),"unexpected route "+desc);
                trips++;return;
            }
        }
        throw new AssertionError("Stalled "+desc+" at "+player.x+", "+player.z+" via="+via+" entered="+crossed);
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(new String[0]);
        tick.phase=TickEvent.Phase.END;
        state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        int seed=args.length==0?149297119:Integer.parseInt(args[0]);
        for(int tier=0;tier<Arena.TIERS;tier++){
            Atlas plan=Atlas.generate(seed,tier);
            var terrain=new Floor();
            for(Node n:plan.nodes())Arena.chamber(n).forEach(terrain::build);
            Causeways.build(plan).forEach(terrain::build);
            for(Node n:plan.nodes())for(int i=0;i<n.exits().size();i++){
                walk(plan,n,i,terrain,false);
                walk(plan,n,i,terrain,true);
            }
        }
        check(keys==7,"not all three branch slots exercised");
        System.out.println("Pass (client doubles): "+trips+" automatic atlas trips, "+moves+" motion ticks, 4 schools, growth and rune gates, auto exits, compact route clicks, disabled old keys, all eight tiers, shifted replay origin and +18% acceleration.");
    }
}
