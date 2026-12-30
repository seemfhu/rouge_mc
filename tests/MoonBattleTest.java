package io.embercrypt;

import io.embercrypt.EncounterTest.Enemy;
import io.embercrypt.EncounterTest.Hero;
import io.embercrypt.EncounterTest.World;
import java.util.List;
import static io.embercrypt.Battle.Move.*;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Moon.*;
import static java.lang.Math.*;

/** Run the sluices and the lake court with full encounters, including co-op damage and phase changes. */
public final class MoonBattleTest {
    private static Journey cityFight(int node,int done){
        return Journey.mapped(-Atlas.EXPEDITION*107,Moon.seed(77),TIER,node,done,Journey.Phase.COMBAT);
    }
    private static final class Court {
        final Journey run;
        final World world;
        final VaultWorld port;
        final Hero player;
        final Enemy boss;
        final double cx,cz;
        Court(Journey r,Bestiary foe){
            run=r;world=new World(r.id());port=new VaultWorld(world,r);
            cx=r.x()+.5;cz=r.origin+r.z()+.5;
            player=new Hero(world,r);player.z=cz;
            boss=new Enemy(world,r,foe);boss.z=cz-2;boss.tags.add("ec_node_"+r.node());
        }
        Battle tick(){
            world.time++;
            run.encounter.tick(world,run,port);
            return run.encounter.view();
        }
        Battle windup(){
            for(int i=0;i<100;i++){
                var b=tick();
                if(b!=null&&!b.casts().isEmpty()){
                    var c=b.casts().get(0);
                    check(c.left()==c.total(),"full warning on lock");
                    return EncounterTest.roundTrip(b);
                }
            }
            throw new AssertionError("missing moon court attack");
        }
        void finish(Battle b){
            int time=b.casts().get(0).total();
            for(int i=1;i<time;i++){
                var current=tick().casts();
                check(current.size()==b.casts().size(),"warning count stable");
                for(int j=0;j<current.size();j++)
                    check(current.get(j).equals(b.casts().get(j).countdown(time-i)),"fixed footprint");
            }
            check(tick().casts().isEmpty()&&run.encounter.exposed(boss),"recovery window");
        }
    }
    private static void gates(int first,int second){
        int visited=Moon.mark(0,SOUTH);
        var one=cityFight(first,visited);
        var two=cityFight(second,Moon.mark(visited,first));
        check(one.id()==two.id()&&one.node()!=two.node(),"shared template");
        check(Bestiary.party(one).equals(List.of(Bestiary.LANCER,Bestiary.BREWER)),"first gate squad");
        check(Bestiary.party(two).equals(List.of(Bestiary.LOCKKEEPER)),"second gate commander");
        int squadHp=Bestiary.party(one).stream().mapToInt(b->b.health(TIER)).sum();
        var court=new Court(two,Bestiary.LOCKKEEPER);
        check(court.boss.hp>squadHp&&court.boss.hp<Bestiary.LUNAR.health(TIER),"optional fight difficulty");
        var old=new Enemy(court.world,one,Bestiary.LANCER);
        old.tags.add("ec_node_"+first);
        check(!Encounter.tagged(old,two)&&Encounter.tagged(court.boss,two),"foreign gate tags");
        var b=court.windup();
        check(b.name().equals("镇闸统领")&&old.swings==0,"second gate leader");
        var frame=FieldGuideTest.frame(two.id(),1,0,two.origin);
        check(b.matches(frame.route(two.seed(),second,two.visited()))
            &&!b.matches(frame.route(one.seed(),first,one.visited())),"late alert rejected across sluices");
        court.finish(b);
        check(old.swings==0,"foreign gate cannot attack");
    }
    private static void palace(int first,boolean calm){
        int seen=Moon.mark(Moon.mark(0,SOUTH),first);
        if(calm)seen=Moon.mark(seen,first==WEST?EAST:WEST);
        var r=cityFight(BOSS,seen);
        check(Bestiary.party(r).equals(List.of(Bestiary.LUNAR)),"one lake boss");
        var c=new Court(r,Bestiary.LUNAR);
        check(c.boss.maxHp==176,"tier three health");
        var other=new Hero(c.world,r);other.z=c.cz+4;
        for(int n=1;n<=6;n++){
            var b=c.windup();
            var attack=b.casts().get(0);
            boolean surge=!calm&&n%3==0;
            check(b.phase()==(n<3?1:2),"phase on next lock");
            check((attack.move()==SURGE)==surge&&attack.move()!=TIDE,"sluice cadence "+n);
            if(n==2)c.boss.hp=c.boss.maxHp/2;
            int otherHits=other.hits,playerHits=c.player.hits;
            if(surge){
                check(b.casts().size()==2&&attack.total()==30,"two lanes, full 30 ticks");
                check(attack.dx()==(first==WEST?-1:1),"flow from unopened gate");
                double gap=abs(b.casts().get(1).z()-attack.z())-2*SURGE.width;
                check(gap>=3.5,"dry central passage");
                for(double x=c.cx-9;x<=c.cx+9;x+=.5){
                    for(var lane:b.casts()){
                        check(lane.contains(x,lane.z()),"lane crosses the court");
                        check(!lane.contains(x,c.cz-1.6)&&!lane.contains(x,c.cz+1.6),"safe middle");
                    }
                }
                c.player.z=c.cz+(n==3?-4:4);
                other.z=c.cz;
            }
            c.finish(b);
            if(surge){
                check(c.player.hits==playerHits+1&&other.hits==otherHits,"one hit in the band, none in the channel");
                c.player.z=c.cz;other.z=c.cz+4;
            }
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        for(int first:new int[]{WEST,EAST}){
            gates(first,first==WEST?EAST:WEST);
            palace(first,false);palace(first,true);
        }
        System.out.println("Pass (moon court): both sluice orders, node isolation, third-cast surge, 30-tick warning, co-op channel, phase change and two-gate suppression.");
    }
}
