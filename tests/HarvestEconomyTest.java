package io.embercrypt;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.CombatTest.check;

/** The displayed rewards are receipts only. Replay stale choices, relog mid-hand,
 * and simulate a pair of divers to test the private, server-authoritative ledger. */
public final class HarvestEconomyTest {
    static Blessings load(CompoundTag t,Weapon w){
        var b=new Blessings();b.bind(t);b.equip(w,5);return b;
    }
    static void refreshes(){
        for(var w:List.of(Weapon.SWORD,Weapon.BOW,Weapon.AXE,Weapon.SPELL))for(int seed=0;seed<100;seed++){
            var rng=new Random(seed);
            var data=new CompoundTag();
            var b=load(data,w);
            check(b.coins()==0&&!b.refresh(0,rng),"empty account");
            for(int i=0;i<3;i++)b.kill(Bestiary.BLADE);
            check(b.clear(0,Moon.SOUTH,false)&&!b.clear(0,Moon.SOUTH,false),"first dock paid once");
            check(b.coins()==6&&b.xp()==5,"opening budget");
            b.draft(rng);
            var old=b.hand();int first=b.token();
            check(first>0&&b.refreshPrice()==6&&!b.refresh(first+1,rng),"invalid coupon");
            check(b.refresh(first,rng)&&b.coins()==0&&b.xp()==5&&b.level()==1,"no level cost");
            check(Collections.disjoint(old,b.hand())&&b.hand().size()==3,"prefer fresh cards");
            int second=b.token();
            check(!b.refresh(first,rng)&&!b.choose(first,0)&&!b.refresh(second,rng),"no duplicate or overdraft");
            check(b.token()==second&&b.coins()==0&&b.refreshPrice()==10,"second price");
            var rejoined=load(data,w);
            check(rejoined.hand().equals(b.hand())&&rejoined.token()==second&&rejoined.refreshPrice()==10,"rejoin");
            check(rejoined.choose(second,1)&&rejoined.level()==2&&rejoined.xp()==0,"one level");
            b=rejoined;
            b.kill(Bestiary.LUNAR);b.kill(Bestiary.LOCKKEEPER);b.kill(Bestiary.LUNAR);b.kill(Bestiary.BLADE);
            check(b.coins()==17&&b.xp()==4,"denominations");
            check(b.clear(0,Moon.EAST,true),"elite");b.draft(rng);
            check(b.premium()&&b.refreshPrice()==6,"fresh premium offer");
            check(b.refresh(b.token(),rng)&&b.refresh(b.token(),rng)&&b.refreshPrice()==14,"scaling price");
            var rejoin=load(data,w);
            check(rejoin.coins()==1&&rejoin.refreshPrice()==14&&rejoin.premium()&&rejoin.xp()==4,"persist cost, balance and quality");
            var c=rejoin.hand().get(0);int rank=rejoin.rank(c);
            check(rejoin.choose(rejoin.token(),0)&&rejoin.rank(c)==rank+c.gain(rank,true),"preserve tidal gain");
            rejoin.singleGateBonus();check(rejoin.coins()==1&&rejoin.xp()==9,"single-gate XP, no phantom kills");
        }
    }
    static void leftovers(){
        var rng=new Random(42);
        for(int n=1;n<=6;n++){
            var b=load(new CompoundTag(),Weapon.SPELL);
            for(var c:Blessings.Card.values())if((c.arcane()||c.group().equals("通用"))&&c.ordinal()>=n)
                for(int j=0;j<c.cap;j++)b.add(c);
            b.kill(Bestiary.LUNAR);b.clear(0,Moon.EAST,true);b.draft(rng);
            var old=b.hand();int token=b.token();
            check(old.size()==Math.min(3,n),"last available cards");
            if(n<=3){
                check(b.refreshPrice()==0&&!b.refresh(token,rng)&&b.coins()==6&&b.token()==token,"exhausted");
            }else{
                check(b.refresh(token,rng)&&b.hand().size()==3&&new HashSet<>(b.hand()).size()==3,"no duplicate");
                check(b.hand().stream().filter(c->!old.contains(c)).count()==n-3,"use all new cards first");
            }
        }
    }
    static class Link extends SimpleChannel{
        final List<VaultNet.HarvestCue> cues=new ArrayList<>();
        public <M> void send(PacketDistributor.PacketTarget t,M m){if(m instanceof VaultNet.HarvestCue cue)cues.add(cue);}
    }
    static void party()throws Exception{
        RuntimeTest.main(new String[0]);
        var net=new Link();
        var channel=VaultNet.class.getDeclaredField("channel");channel.setAccessible(true);channel.set(null,net);
        var a=new CombatTest.User();var b=new CombatTest.User();
        var city=new BlessingCritTest.Water(){
            public List<ServerPlayer> m_6907_(){return List.of(a,b);}
        };
        city.id=RuntimeTest.vault.id;a.place=b.place=city;
        var run=EmberCrypt.session(city);
        var mob=new CombatTest.Marked(4,3.75,run.id(),true){
            public Set<String> m_19880_(){return Set.of(tag,"ec_node_"+run.node(),"ec_run_"+run.origin,
                    "ec_duel_"+Bestiary.LUNAR.ordinal());}
        };
        mob.world=city;
        var event=new LivingDeathEvent(){
            public LivingEntity getEntity(){return mob;}
            public DamageSource getSource(){return new BlessingCritTest.Direct(a);}
        };
        event.setCanceled(true);Raid.death(event);check(net.cues.isEmpty(),"no payout for canceled death");
        event.setCanceled(false);Raid.death(event);
        check(net.cues.size()==2&&net.cues.get(0).equals(net.cues.get(1)),"one personal receipt per member");
        var receipt=net.cues.get(0);
        check(receipt.gold()==6&&receipt.xp()==1&&receipt.x()==3.75&&receipt.seed()==run.seed(),"exact values and coordinates");
        var packet=new FormationBookTest.Wire();receipt.encode(packet);
        check(VaultNet.HarvestCue.read(packet).equals(receipt)&&packet.data.isEmpty(),"receipt wire format");
        var ra=Raid.of(a);var account=ra.kit.blessings;
        account.equip(Weapon.BOW,0);account.clear(0,Moon.WEST,true);account.draft(new Random(1));
        int token=ra.kit.offer=account.token();
        var hand=new VaultNet.Water(run.origin,token,1,1,true,List.of(),account.hand(),account.ranks(),account.refreshPrice());
        hand.encode(packet);
        check(hand.equals(VaultNet.Water.read(packet))&&packet.data.isEmpty(),"hand and price wire format");
        Raid.action(a,new VaultNet.Action(VaultNet.REROLL,token));
        check(account.coins()==0&&ra.kit.offer!=token&&ra.kit.offer==account.token(),"replace hand now");
        city.time++;
        Raid.action(a,new VaultNet.Action(0,token));
        check(account.level()==1&&Raid.of(b).kit.blessings.coins()==6,"private funds, replayed token rejected");
        // Delayed fire damage has no direct player owner. Match the active court,
        // including origin and node, even when adjacent courts share a template.
        for(int i=0;i<3;i++){
            int origin=run.origin+(i==0?1:0),node=run.node()+(i==1?1:0);
            var burn=new CombatTest.Marked(10+i,4,run.id(),true){
                public Set<String> m_19880_(){return Set.of(tag,"ec_node_"+node,"ec_run_"+origin,
                        "ec_duel_"+Bestiary.BLADE.ordinal());}
            };
            burn.world=city;
            Raid.death(new LivingDeathEvent(){
                public LivingEntity getEntity(){return burn;}
                public DamageSource getSource(){return new DamageSource();}
            });
            check(account.coins()==(i==2?2:0)&&account.xp()==(i==2?2:1),"ownerless last hit, matching court only");
        }
        check(Raid.of(b).kit.blessings.coins()==8&&net.cues.size()==4,"one delayed payout per member");
        VaultNet.clear();check(VaultNet.pollHarvest()==null,"drop old receipts");
    }
    public static void main(String[] args)throws Exception{
        refreshes();leftovers();party();
        System.out.println("Pass: 400 private wallets, draft refresh prices, premium retention, stale token checks, pool exhaustion, co-op, ownerless kills, court isolation and wire format.");
    }
}
