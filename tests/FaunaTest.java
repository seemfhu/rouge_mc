package io.embercrypt;

import java.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static io.embercrypt.Arena.*;
import static io.embercrypt.EncounterTest.*;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Journey.Phase.*;

public final class FaunaTest {
    static void catalog(){
        var legacy="GARDEN ICE SMITH MOONSHOT CORE SEA JUDGE KING DUELIST SNIPER CINDER ORACLE BLADE ARCHER LANCER SEER MAUL REAPER".split(" ");
        var labels=new HashSet<String>();
        for(var b:Bestiary.values()){
            int id=b.ordinal();
            check(labels.add(b.title()),"unique role label");
            if(id<legacy.length)check(legacy[id].equals(b.name()),"legacy tag "+id);
            check(Bestiary.identify(Set.of("ec_duel_"+id))==b,"stable spawn ID");
            check(Bestiary.leaderName(id).equals(b.leader()?b.title():""),"health bar "+b);
            String cmd=b.summon(2,0,0,0,new World(2));
            if(Set.of("piglin","piglin_brute","hoglin").contains(b.body))
                check(cmd.contains("IsImmuneToZombification:1b"),"prevent conversion");
            if(b.body.equals("evoker"))check(cmd.contains("minecraft:empty"),"no totem farming");
        }
        var guards=EnumSet.noneOf(Bestiary.class);
        var packs=new HashSet<Set<Bestiary>>();
        var visitors=EnumSet.noneOf(Visitor.class);
        for(int index=0;index<24;index++){
            int first=-2048*index-(index%2)*512;
            var bosses=EnumSet.noneOf(Bestiary.class);
            var elites=EnumSet.noneOf(Bestiary.class);
            for(int origin:new int[]{first,first-1024}){
                int rivals=0;
                for(int tier=0;tier<TIERS;tier++){
                    int hall=tier*3;
                    var scout=Scout.floor(tier,origin);
                    var b=Bestiary.party(hall+2,origin,0).get(0);
                    check(b.rank==Bestiary.Rank.BOSS&&bosses.add(b),"complementary boss");
                    if(b.ordinal()>=18)rivals++;
                    check(scout.boss().name().equals(b.title())&&scout.rival().name().equals(Bestiary.boss(tier,origin,true).title()),"boss forecast");
                    check((b.patterns.length==3)==(tier==TIERS-1),"finale");
                    var mob=Bestiary.party(hall,origin,0);
                    packs.add(Set.copyOf(mob));
                    for(var g:mob){
                        check(g.rank==Bestiary.Rank.GUARD&&scout.party().contains(g.title()),"hall forecast");
                        guards.add(g);
                    }
                    check(Bestiary.party(hall+1,origin,0).isEmpty(),"unselected wing stays empty");
                    for(int side:new int[]{-1,1}){
                        var branch=Branch.at(hall+1,side,origin);
                        String forecast=side<0?scout.left():scout.right();
                        if(branch.fight()){
                            var elite=Bestiary.party(hall+1,origin,side).get(0);
                            check(!elite.wide()||Bestiary.wideHunt(tier),"no heavy fighter behind narrow balconies");
                            check(elite.rank==Bestiary.Rank.ELITE&&elites.add(elite)&&forecast.contains(elite.title()),"hunt forecast");
                        }else{
                            var v=Visitor.at(branch);
                            check(forecast.contains(v.label),"visitor forecast");
                            visitors.add(v);
                        }
                    }
                    check(scout.equals(Scout.floor(tier,origin)),"read-only preview");
                }
                check(rivals==4,"four alternate bosses per run");
            }
            check(bosses.size()==16&&elites.size()==8,"complete pair");
        }
        check(guards.size()==18&&packs.size()==24&&visitors.size()==7,"all packs and guests reachable");
    }
    static final class Guest extends Mob {
        Set<String> tags;int removed;
        Guest(String... tags){this.tags=Set.of(tags);}
        public Set<String> m_19880_(){return tags;}
        public void m_146870_(){removed++;}
    }
    static void arrivals(){
        for(int lap=0;lap<5;lap++)for(int id=1;id<COUNT;id+=3){
            int origin=-1024*lap;
            for(int side:new int[]{-1,1}){
                var role=Branch.at(id,side,origin);
                if(role.fight())continue;
                var w=new World(id);w.build(id,origin);
                int x=Visitor.x(side),z=Visitor.z(id,origin)-origin;
                var ground=Ground.read(w,x,height(id),z+origin);
                check(ground.walkable()&&ground.steps==Terraces.grade(id,2,1),"visitor clearance "+role);
                var r=new Journey(id,READY,origin,side);
                var port=new VaultWorld(w,origin,side);
                r.tick(port,true,false);
                check(r.phase()==OPEN,"no combat phase");
                String spawn=w.commands.stream().filter(c->c.startsWith("summon")).findFirst().orElseThrow();
                check(spawn.equals(Visitor.at(role).summon(id,origin,side,ground.rise()))&&!spawn.contains("ec_guard_")
                     &&spawn.contains("Invulnerable:1b")&&spawn.contains("ec_visitor_"+id+"\""),"isolated guest "+role);
                var guest=new Guest("ec_visitor_"+id,"ec_run_"+origin);
                var other=new Guest("ec_visitor_"+id,"ec_run_"+(origin-1024));
                var stray=new Guest("ec_guard_"+id,"ec_run_"+origin);
                w.mobs.addAll(List.of(guest,other,stray));
                port.visit(id,true);
                r.tick(port,true,false);
                check(w.commands.stream().filter(c->c.startsWith("summon")).count()==1&&guest.removed==0,"no duplicates");
                r.tick(port,true,true);
                check(r.id()==id+1&&guest.removed==1&&other.removed==0&&stray.removed==0,"scoped departure");
            }
        }
    }
    static void protection(){
        for(boolean locked:new boolean[]{false,true})for(String tag:new String[]{"ec_guard_3","ec_visitor_1","other"}){
            var target=new Guest(tag);
            var level=locked?RuntimeTest.vault:RuntimeTest.over;
            var first=new PlayerInteractEvent.EntityInteractSpecific(){
                public Entity getTarget(){return target;}
                public Level getLevel(){return level;}
            };
            var second=new PlayerInteractEvent.EntityInteract(){
                public Entity getTarget(){return target;}
                public Level getLevel(){return level;}
            };
            Protection.specific(first);Protection.interact(second);
            boolean expected=locked&&!tag.equals("other");
            check(first.isCanceled()==expected&&second.isCanceled()==expected,"scoped interaction");
        }
        for(var b:List.of(Bestiary.DEEP,Bestiary.BREWER,Bestiary.BLADE)){
            var f=new Fight(2,b);
            var heal=new LivingHealEvent(){public LivingEntity getEntity(){return f.boss;}};
            Protection.heal(heal);
            check(heal.isCanceled()==b.body.equals("witch"),"witch heal filter");
        }
    }
    static void exercise(){
        for(var kind:Bestiary.values())if(kind.rank!=Bestiary.Rank.BOSS){
            var f=new Fight(0,kind);
            if(kind.leader()){
                f.r=new Journey(1,COMBAT,-1024,-1);
                check(f.r.role()==Branch.HUNT,"hunt test location");
                f.port=new VaultWorld(f.w,f.r.origin,f.r.side());f.w.mobs.clear();f.w.players.clear();
                f.player=new Hero(f.w,f.r);f.boss=new Enemy(f.w,f.r,kind);
            }
            for(int phase=1;phase<=kind.patterns.length;phase++){
                if(phase==2)f.boss.hp=1;
                for(var move:kind.patterns[phase-1]){
                    var cast=f.windup();
                    check(cast.move()==move,"move rotation "+kind+" "+move);
                    var state=roundTrip(f.r.encounter.view());
                    check(state.name().equals(kind.leader()?kind.title():""),"correct leader "+kind);
                    double x=f.boss.x,z=f.boss.z;
                    f.advance(cast.left()+move.rest-2*(phase-1));
                    check(x==f.boss.x&&z==f.boss.z,"stationary during windup and recovery");
                    if(kind.skirmish()){
                        f.advance(9);
                        check(Math.hypot(f.boss.x-x,f.boss.z-z)>.5,"retreat after recovery "+kind);
                        f.player.x=f.boss.x;f.player.z=f.boss.z+2;
                    }
                }
            }
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        catalog();arrivals();protection();exercise();
        System.out.println("Pass (test doubles): 48 runs, 24 squads, 18 guard and 8 elite rotations, 16 bosses, visitor clearance, cleanup, scoped interaction and witch healing.");
    }
}
