package io.embercrypt;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.Moon.*;

/** The sluices share a room template, but only their floor reward is shared. */
public class MoonRewardTest {
    private static final class Owner extends PacketDistributor.PacketTarget {
        final ServerPlayer player;
        Owner(ServerPlayer player){this.player=player;}
    }
    private record Receipt(ServerPlayer player,VaultNet.Burst burst){}
    private static final List<Receipt> sent=new ArrayList<>();
    private static void received(ServerPlayer player,int gold,int potions){
        check(sent.size()==1&&sent.get(0).player==player,"single receipt for the correct player");
        var b=sent.remove(0).burst;
        check(b.gold()==gold&&b.potions()==potions&&b.seed()==seed(77)&&b.tier()==TIER,"exact city income");
    }
    private static Map<ServerLevel,Journey> runs;
    static class City {
        final Field world=new Field();
        final User p=new User();
        final Raid raid;
        final Kit k;
        Journey run;
        int seen;
        City(){
            world.id=RuntimeTest.vault.id;p.place=world;
            enter(SOUTH,OPEN);
            raid=Raid.of(p);k=raid.kit;
            k.offerPath();k.pickPath(0);k.offerStyle();k.chooseStyle(0);
            k.offerSpec(3,new Random(1));k.pickSpec(0);
            k.gold=32;
        }
        void enter(int node,Journey.Phase phase){
            if(phase==OPEN)seen=mark(seen,node);
            run=Journey.mapped(0,seed(77),TIER,node,seen,phase);
            runs.put(world,run);
            p.x=run.x()+.5;p.z=run.z()+.5;p.y=Arena.height(run.id())+1;
        }
        boolean update(boolean near){world.time++;return raid.update(p,run,near);}
        void choose(int slot){world.time++;Raid.action(p,new VaultNet.Action(slot,k.offer));}
    }
    static void route(int first,boolean both){
        var s=new City();var k=s.k;
        check(!s.update(true)&&Study.draft(k.offer),"ordinary quay growth");
        s.choose(1);check(k.talent==2&&s.update(true),"only one growth");
        for(int walk:new int[]{WALK_W,WALK_E,WALK_W}){
            s.enter(walk,OPEN);s.p.x-=3;s.p.z+=5;
            check(s.update(true)&&k.magic==0&&s.p.hp==10&&k.chests==0&&k.services==0,
                    "no well, service, phantom chest or passive on the walks");
        }
        s.enter(first,COMBAT);check(s.update(true)&&k.offer==0,"no reward before clear");
        s.enter(first,OPEN);
        check(!s.update(false)&&Formation.draft(k.offer),"distant party member receives first gate hand");
        check(Formation.card(k.offer,0)==(first==WEST?Formation.WINGS:Formation.STAR),"gate preference");
        check(Formation.card(k.offer,2)==Spec.BRAND.partner,"still suggests specialization partner");
        check(k.gold==32&&k.relics==0&&sent.isEmpty(),"no extra hunt rewards");
        int hand=k.offer;
        s.choose(0);check(s.update(true)&&k.formations!=0,"gate settled");
        s.enter(MARKET,OPEN);
        check(s.update(false)&&!s.update(true)&&k.offer==VaultNet.SHOP,"market requires proximity");
        s.world.time++;Raid.action(s.p,new VaultNet.Action(0,hand));
        check(k.offer==VaultNet.SHOP&&k.gold==32,"stale hand cannot buy supplies");
        s.choose(0);received(s.p,0,3);
        check(k.gold==24&&k.potions==5&&s.update(true),"one purchase");
        s.enter(first,OPEN);check(s.update(true),"no reward on a gate revisit");
        s.enter(MARKET,OPEN);check(s.update(true),"no duplicate market");
        if(both){
            s.enter(first==WEST?EAST:WEST,OPEN);
            check(s.update(true)&&k.formationRooms==(1<<7)&&k.gold==24&&k.relics==0,"one draft across gates");
        }
        s.enter(BOSS,COMBAT);check(s.update(false)&&k.gold==24,"no premature bounty");
        s.enter(BOSS,OPEN);
        check(!s.update(false)&&Relics.choice(k.offer,0)!=null,"shared boss victory, personal relic");
        if(!both)received(s.p,12,0);
        check(k.gold==(both?24:36)&&sent.isEmpty(),"correct one-gate bonus");
        s.choose(0);
        check(sent.size()==1&&sent.remove(0).burst.relic()>0,"relic receipt");
        check(s.update(true)&&sent.isEmpty()&&k.gold==(both?24:36),"no repeat victory rewards");
    }
    static void persistence(){
        for(int gate:new int[]{WEST,EAST}){
            var data=new RaidTest.Data();var k=new Kit(data);var rng=new Random(110);
            var city=new City();city.enter(gate,OPEN);k.bind(city.run);
            k.gold=24;
            k.formations=Formation.RAIN.raise(Formation.LANCE.raise(0));
            k.offerPath();k.pickPath(0);k.offerSpec(3,rng);k.pickSpec(0);
            check(k.offerFormation(7,rng),"first hand");
            int hand=k.offer;
            if(gate==WEST)check(Formation.card(hand,1)==Formation.STAR,"complete a three-passive fusion");
            k=new Kit(data);k.bind(city.run);
            check(k.offer==hand&&!k.offerFormation(7,rng),"restore exactly the pending hand");
            check(k.reroll(new Random(85))&&k.offer==Formation.draw(7,k.formations,hand,new Random(85))&&
                    !k.reroll(rng)&&k.gold==16,"ordinary paid reroll once");
            k.pickFormation(1);k=new Kit(data);k.bind(city.run);
            check(!k.offerFormation(7,rng),"claimed on disk");
            city.enter(BOSS,OPEN);k.bind(city.run);
            check(k.award(8,rng)&&k.gold==28,"one-gate bounty");
            k.pick(0);k=new Kit(data);k.bind(city.run);
            check(!k.award(8,rng)&&k.gold==28,"no repeat bounty on reload");
            var maxed=gate==WEST?Formation.WINGS:Formation.STAR;
            k=new Kit(null);city.enter(gate,OPEN);k.bind(city.run);
            for(int i=0;i<3;i++)k.formations=maxed.raise(k.formations);
            check(k.offerFormation(7,rng),"capped route fallback");
            var cards=EnumSet.noneOf(Formation.class);
            for(int i=0;i<3;i++){
                var f=Formation.card(k.offer,i);
                check(f!=maxed&&cards.add(f),"three other distinct cards");
            }
        }
    }
    static class Guard extends Marked {
        final Journey site;
        Guard(City c,int id){
            super(id,c.p.x+1,c.run.id(),true);site=c.run;world=c.world;c.world.guards.add(this);
        }
        public double m_20186_(){return Arena.height(site.id())+1;}
        public double m_20189_(){return site.z()+.5;}
        public Set<String> m_19880_(){
            return Set.of("ec_guard_"+site.id(),"ec_run_"+site.origin,"ec_node_"+site.node(),
                    "ec_duel_"+Bestiary.ANVIL.ordinal());
        }
    }
    static void death(City c,Guard g){
        Raid.death(new LivingDeathEvent(){
            public LivingEntity getEntity(){return g;}
            public DamageSource getSource(){return new DamageSource(null,c.p);}
        });
    }
    static void isolation(){
        var s=new City();s.enter(WEST,COMBAT);
        var k=s.k;var fx=s.raid.skills.effects;
        var west=new Guard(s,93);
        fx.stars.weaponHit(s.p,s.run,k,west,Weapon.SWORD);
        fx.burst(s.p,s.run,west,7,Skill.FIRE);
        check(fx.stars.cast(s.p,s.run,k,Skill.FIRE,west)&&fx.stars.charges()!=0&&fx.pending()!=0,"west charge");
        var bow=new Arrow(s.world,s.p);
        var stats=CombatStats.of(k,Weapon.BOW,6,2,20,false);
        DamageRules.mark(bow,DamageRules.Hit.roll(stats,k,s.run,99),s.world.time);
        s.seen=mark(s.seen,WEST);s.enter(EAST,COMBAT);
        var east=new Guard(s,94);
        check(west.site.id()==s.run.id()&&!Encounter.tagged(west,s.run)&&Encounter.tagged(east,s.run),
                "two distinct sluices with one room template");
        s.world.time++;fx.tick(s.p,s.run,k,null);
        check(fx.pending()==0&&fx.stars.pending()==0&&fx.stars.charges()==0&&east.damage==0,
                "discard stale spells and reset specialization charges");
        check(!User.simulate(east,arrow(s.p,bow),8),"west arrow cannot damage east guards");
        k.runes=Rune.SIPHON.raise(0);fx.impact(s.p,s.run,k.runes,Skill.FIRE,west,7);
        check(s.p.hp==10,"old spell cannot heal");
        death(s,west);check(sent.isEmpty()&&k.kills==0,"discard late death event");
        death(s,east);check(k.gold==34||k.gold==35,"normal kill only, no extra elite premium");
        received(s.p,k.gold-32,0);
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var sessions=EmberCrypt.class.getDeclaredField("RUNS");sessions.setAccessible(true);
        runs=(Map<ServerLevel,Journey>)sessions.get(null);
        var channel=VaultNet.class.getDeclaredField("channel");channel.setAccessible(true);
        var saved=channel.get(null);var distributor=PacketDistributor.PLAYER;
        try{
            PacketDistributor.PLAYER=new PacketDistributor<>(){
                public PacketTarget with(Supplier<ServerPlayer> target){return new Owner(target.get());}
            };
            channel.set(null,new SimpleChannel(){
                public <M> void send(PacketDistributor.PacketTarget dest,M payload){
                    if(payload instanceof VaultNet.Burst b)sent.add(new Receipt(((Owner)dest).player,b));
                }
            });
            for(int first:new int[]{WEST,EAST})for(boolean both:new boolean[]{false,true})route(first,both);
            persistence();isolation();
        }finally{
            PacketDistributor.PLAYER=distributor;channel.set(null,saved);
        }
        System.out.println("Pass: Moon Quay growth, market and walks, both first-gate choices, fusion and spec "+
                "recommendations, reroll, single-gate bounty, reward packets, save replay and combat isolation.");
    }
}
