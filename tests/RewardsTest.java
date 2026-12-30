package io.embercrypt;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.Relics.*;
import io.embercrypt.VaultNet.Burst;

/** Capture the actual owner-only messages emitted by the ledger mutation paths. */
public final class RewardsTest {
    private static final class Recipient extends PacketDistributor.PacketTarget {
        final ServerPlayer p;
        Recipient(ServerPlayer p){this.p=p;}
    }
    private record Delivery(ServerPlayer player,Burst burst){}
    private static final List<Delivery> sent=new ArrayList<>();
    private static Burst take(ServerPlayer p){
        check(sent.size()==1&&sent.get(0).player==p,"one delivery to the owner only");
        return sent.remove(0).burst;
    }
    private static void silent(){check(sent.isEmpty(),"no phantom receipt: "+sent);}
    private static final class Buffer extends FriendlyByteBuf {
        final ArrayDeque<Integer> ints=new ArrayDeque<>();
        final ArrayDeque<ItemStack> items=new ArrayDeque<>();
        public FriendlyByteBuf m_130130_(int v){ints.add(v);return this;}
        public int m_130242_(){return ints.remove();}
        public FriendlyByteBuf m_130055_(ItemStack s){items.add(s);return this;}
        public ItemStack m_130267_(){return items.remove();}
    }
    private static Burst roundTrip(Burst burst){
        var buf=new Buffer();burst.encode(buf);
        var result=Burst.read(buf);
        check(burst.equals(result)&&buf.items.isEmpty()&&buf.ints.isEmpty(),"complete reward payload");
        return result;
    }
    private static void rejected(Runnable r){
        try{r.run();throw new AssertionError("malformed receipt accepted");}
        catch(IllegalArgumentException expected){}
    }
    private static void wire(){
        var stacks=new ArrayList<ItemStack>();
        stacks.add(new ItemStack(1,12,64));
        var full=new Burst(-18.6,121.5,-28999235.25,stacks,-28998400,-19182271,2,9,1,2,1,15);
        stacks.clear();
        check(roundTrip(full).items().size()==1,"copy the list");
        rejected(()->new Burst(0,97,0,List.of(),0,0,1,-1,0,0,0,0));
        rejected(()->new Burst(Double.NaN,97,0,List.of(),0,0,1,2,0,0,0,0));
        rejected(()->new Burst(0,97,0,List.of(),0,0,1,0,0,0,0,16));
        rejected(()->new Burst(0,97,0,Collections.nCopies(28,new ItemStack(1,1,64))));
        var buf=new Buffer();
        new Burst(0,97,0,List.of()).encode(buf);buf.ints.removeLast();buf.ints.add(28);
        rejected(()->Burst.read(buf));
    }
    private static RaidTest.Hero player(RaidTest.Room w,Journey run){
        w.id=RuntimeTest.vault.id;
        var p=new RaidTest.Hero();p.place=w;
        p.x=run.x()+.5;p.y=Arena.height(run.id())+1;p.z=run.origin+run.z()+.5;
        return p;
    }
    private static void chests(){
        var t=new Treasure();var w=new RaidTest.Room();
        var run=Journey.mapped(-2048,1187,2,0,1,OPEN);
        var p=player(w,run);p.x-=3;p.z+=5;
        var data=new RaidTest.Data();
        var k=new Kit(data);k.bind(run);
        for(int i=0;i<36;i++)p.bag.m_6836_(i,new ItemStack(2,i==0?61:64,64));
        t.visit(p,run,k);
        var first=take(p);
        check(first.gold()==7&&first.potions()==1&&first.items().size()==1&&first.items().get(0).m_41613_()==3,
            "one chest receipt with only the partial transfer");
        check(first.origin()==-2048&&first.seed()==1187&&first.tier()==2&&first.x()==p.x&&first.z()==p.z&&first.y()==p.y,
            "atlas chest base");
        w.time+=20;t.visit(p,run,k);silent();
        p.bag.m_6836_(0,new ItemStack());p.bag.m_6836_(1,new ItemStack());
        k=new Kit(data);k.bind(run);
        new Treasure().visit(p,run,k);
        var rest=take(p);
        check(rest.gold()==0&&rest.potions()==0&&rest.items().size()==2&&rest.items().get(0).m_41613_()==1&&
            rest.items().get(1).m_41613_()==9&&w.chest.m_7983_(),"retry after restore shows only the remainder");
        new Treasure().visit(p,run,k);silent();
        var other=player(w,run);other.x=p.x;other.z=p.z;
        var partner=new Kit(null);partner.bind(run);
        new Treasure().visit(other,run,partner);
        var empty=take(other);
        check(empty.gold()==7&&empty.potions()==1&&empty.items().isEmpty(),"second owner receives their own currency only");
        for(var bonus:run.bonuses())if(bonus.source()==0){
            p.x=bonus.x()+.5;p.z=run.origin+bonus.z()+.5;
            t.visit(p,run,k);var b=take(p);
            check(b.x()==p.x&&b.z()==p.z&&(bonus.spring()?b.potions()==1&&b.gold()==0:b.gold()==12&&b.potions()==0),
                "treasury and spring");
            t.visit(p,run,k);silent();
        }
        check(k.gold==19&&k.potions==4,"synchronized balances");
    }
    private static void actions(){
        var run=new Journey(4,OPEN,0,1);
        var w=new RaidTest.Room();var p=player(w,run);var raid=Raid.of(p);var k=raid.kit;
        k.gold=0;k.offer=VaultNet.SHOP;
        Raid.action(p,new VaultNet.Action(0,k.offer));silent();
        k.gold=60;w.time++;Raid.action(p,new VaultNet.Action(0,k.offer));
        var deal=take(p);
        check(deal.potions()==3&&deal.gold()==0&&k.gold==52,"successful purchase, price excluded");
        k.offer=VaultNet.SHOP;w.time++;Raid.action(p,new VaultNet.Action(1,k.offer));
        check(take(p).smith()==1&&k.gold==36,"forge upgrade");
        k.offer=VaultNet.SHOP;w.time++;Raid.action(p,new VaultNet.Action(2,k.offer));silent();
        int offer=k.offer;
        w.time++;Raid.action(p,new VaultNet.Action(0,offer+1));silent();
        w.time++;Raid.action(p,new VaultNet.Action(0,offer));
        check(take(p).relic()==Relics.choice(offer,0).ordinal()+1,"actual relic choice");
        w.time++;Raid.action(p,new VaultNet.Action(0,offer));silent();
        // HEART can restore the player to full during the randomized draft.
        p.hp=20;
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.POTION,0));silent();
        check(k.potions==5,"full health rejects the potion without a receipt");
        p.hp=8;
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.POTION,0));silent();
        check(k.potions==4&&p.hp>8,"potion use heals without a gain receipt");
    }
    private static void service(int id,int side,Branch role,int coins,int bottles,int smith,int magic){
        var run=new Journey(id,OPEN,0,side);
        check(run.role()==role,"service fixture "+role);
        var w=new RaidTest.Room();var p=player(w,run);var raid=Raid.of(p);
        raid.update(p,run,true);var gain=take(p);
        check(gain.gold()==coins&&gain.potions()==bottles&&gain.smith()==smith&&gain.magic()==magic&&gain.items().isEmpty(),
            "service gains for "+role);
        raid.kit.offer=0;w.time+=40;raid.update(p,run,true);silent();
    }
    private static void deaths(){
        var f=new EncounterTest.Fight(2,Bestiary.BROOD);
        var k=Raid.of(f.player).kit;k.relics=LUCK.bit()|BREW.bit()|FANG.bit();
        var other=new EncounterTest.Hero(f.w,f.r);var friend=Raid.of(other).kit;
        int total=0;
        for(int i=0;i<3;i++){
            var mob=i==0?f.boss:new EncounterTest.Enemy(f.w,f.r,Bestiary.BLADE);
            mob.x+=i+.375;mob.y+=.5;
            Raid.death(new LivingDeathEvent(){
                public LivingEntity getEntity(){return mob;}
                public DamageSource getSource(){return new DamageSource(null,f.player);}
            });
            var gain=take(f.player);
            check(gain.x()==mob.x&&gain.y()==mob.y&&gain.z()==mob.z&&gain.origin()==f.r.origin,
                "exact death coordinates");
            int expected=i==0?14:6;
            check(gain.gold()==expected||gain.gold()==expected+1,"boss and luck bonuses once");
            total+=gain.gold();
        }
        check(total==k.gold&&k.kills==3&&friend.gold==0,"chain rewards reconcile for one player");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var channel=VaultNet.class.getDeclaredField("channel");channel.setAccessible(true);
        var saved=channel.get(null);var distributor=PacketDistributor.PLAYER;
        try{
            PacketDistributor.PLAYER=new PacketDistributor<>(){
                public PacketTarget with(Supplier<ServerPlayer> target){return new Recipient(target.get());}
            };
            channel.set(null,new SimpleChannel(){
                public <M> void send(PacketDistributor.PacketTarget dest,M message){
                    if(message instanceof Burst b)sent.add(new Delivery(((Recipient)dest).p,roundTrip(b)));
                }
            });
            wire();chests();actions();deaths();
            service(1,-1,Branch.CAMP,0,2,0,0);
            service(1,1,Branch.HUNT,10,0,0,0);
            service(4,-1,Branch.FORGE,0,0,2,0);
            service(7,1,Branch.STORM,0,0,0,1);
            service(16,-1,Branch.ARCHIVE,8,0,0,0);
            service(19,-1,Branch.WELL,0,0,0,1);
            silent();
        }finally{channel.set(null,saved);PacketDistributor.PLAYER=distributor;}
        System.out.println("Pass (server doubles): scoped reward packets, 3 same-tick kills, atlas chests and springs, partial transfer, full bag, restore, 6 services, purchases, relics and invalid input.");
    }
}
