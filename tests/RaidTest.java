package io.embercrypt;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import java.util.*;
import static io.embercrypt.Relics.*;

public class RaidTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static class Data extends CompoundTag {
        Map<String,Integer> v=new HashMap<>();
        public void m_128405_(String s,int n){v.put(s,n);}
        public int m_128451_(String s){return v.getOrDefault(s,0);}
        public boolean m_128441_(String s){return v.containsKey(s);}
    }
    static void ledger(){
        var data=new Data();Kit kit=new Kit(data);Random rand=new Random(77);
        check(kit.potions==2&&!kit.reroll(rand));
        for(int room=0;room<Arena.COUNT;room++){
            check(kit.chest(room));int gold=kit.gold;
            kit=new Kit(data);
            check(kit.gold==gold&&!kit.chest(room)&&kit.potions==room+3);
            check(kit.award(room,rand)==(room%3==2&&room<Arena.COUNT-1));
            if(kit.offer!=0){
                int old=kit.offer;
                check(kit.reroll(rand)&&kit.gold==gold-8&&old!=kit.offer);
                kit=new Kit(data);
                Set<Relics> three=new HashSet<>();
                for(int i=0;i<3;i++){
                    var r=choice(kit.offer,i);
                    check(r!=null&&!kit.has(r)&&three.add(r));
                }
                check(kit.pick(-1)==null&&kit.pick(3)==null);
                check(kit.pick(room%3)!=null&&kit.pick(1)==null);
                check(!kit.award(room,rand));
            }
        }
        check(Integer.bitCount(kit.relics)==7);
        kit.relics=255;
        check(kit.kill(rand)==false&&!kit.kill(rand)&&kit.kill(rand));
        var stats=CombatStats.of(kit,Weapon.SWORD,5,2,0,false);
        check(stats.normal()==805&&stats.interval()==11&&kit.radius()==6&&kit.shockTime()==60&&kit.dashTime()==18);
        kit.shock=70;for(int i=0;i<80;i++)kit.step();
        check(new Kit(data).shock==0);
    }
    static class Foe extends Mob {
        Level world;
        public Level m_9236_(){return world;}
        String tag;double x;float damage;boolean visible;
        Foe(double x,int room,boolean visible){this.x=x;tag="ec_guard_"+room;this.visible=visible;}
        public double m_20185_(){return x;}
        public double m_20186_(){return 97;}
        public double m_20189_(){return .5;}
        public Set<String> m_19880_(){return Set.of(tag);}
        public boolean m_6469_(DamageSource s,float f){damage+=f;return true;}
    }
    static class Chest extends BlockEntity implements net.minecraft.world.Container {
        ItemStack[] stacks={new ItemStack(1,1,1),new ItemStack(2,12,64)};
        public int m_6643_(){return stacks.length;}
        public ItemStack m_8020_(int i){return stacks[i];}
        public void m_6836_(int i,ItemStack s){stacks[i]=s;}
        public boolean m_7983_(){return Arrays.stream(stacks).allMatch(ItemStack::m_41619_);}
        public void m_6596_(){}
    }
    static class Room extends RuntimeTest.World{
        Chest chest=new Chest();
        public BlockEntity m_7702_(BlockPos pos){return chest;}
        List<Mob> guards=new ArrayList<>();long time;
        public long m_46467_(){return time;}
        public <T extends Entity> List<T> m_45976_(Class<T> type,AABB box){return guards.stream().map(type::cast).toList();}
        public BlockState m_8055_(BlockPos pos){
            return new BlockState(){
                public boolean m_60713_(Block b){return true;}
                public MenuProvider m_60750_(Level w,BlockPos p){return new MenuProvider(){};}
            };
        }
    }
    static class Hero extends RuntimeTest.Player {
        int opens;float hp=10;
        int swings;
        public double m_21133_(net.minecraft.world.entity.ai.attributes.Attribute a){
            return a==net.minecraft.world.entity.ai.attributes.Attributes.f_22283_?4:1;
        }
        public void m_5706_(Entity e){
            swings++;
            var source=new DamageSource(){public Entity m_7639_(){return Hero.this;}};
            simulate((Foe)e,source,(float)m_21133_(net.minecraft.world.entity.ai.attributes.Attributes.f_22281_));
        }
        static boolean simulate(Foe f,DamageSource source,float raw){
            var attack=new LivingAttackEvent(f,source,raw);DamageRules.protect(attack);
            if(attack.isCanceled())return false;
            var hit=new LivingHurtEvent(f,source,raw);DamageRules.scale(hit);
            if(!f.m_6469_(source,hit.getAmount()))return false;
            DamageRules.landed(new LivingDamageEvent(f,source,hit.getAmount()));return true;
        }
        public boolean m_142582_(Entity e){return ((Foe)e).visible;}
        public OptionalInt m_5893_(MenuProvider menu){return OptionalInt.of(++opens);}
        public float m_21223_(){return hp;}
        public void m_5634_(float delta){hp=Math.min(hp+delta,20);}
    }
    static void combat()throws Exception{
        RuntimeTest.main(new String[0]);
        new EmberCrypt();
        Room room=new Room();room.id=RuntimeTest.vault.id;
        var p=new Hero();p.place=room;p.x=.5;p.y=97;p.z=.5;
        Foe valid=new Foe(3,0,true),blocked=new Foe(1,0,false),wrongRoom=new Foe(2,1,true),far=new Foe(7,0,true);
        room.guards.addAll(List.of(blocked,far,valid,wrongRoom));
        for(var mob:room.guards)((Foe)mob).world=room;
        check(Raid.guards(p,0,8).equals(List.of(valid,far)));
        var run=new Journey(0,Journey.Phase.COMBAT);var raid=Raid.of(p);
        raid.update(p,run,true);
        check(valid.damage==5&&blocked.damage==0&&wrongRoom.damage==0&&far.damage==0);
        for(int i=0;i<13;i++)raid.update(p,run,true);
        check(valid.damage==5);raid.update(p,run,true);check(valid.damage==10);
        room.guards.remove(valid);raid.kit.attack=0;raid.update(p,run,true);check(far.damage==0);
        raid.kit.relics=EMBER.bit();raid.update(p,run,true);check(far.damage==5);
        p.x=-2;p.z=5.5;
        for(int i=0;i<15;i++)raid.update(p,run,true);
        check(p.opens==0&&room.chest.m_7983_()&&p.bag.items[0].count==1&&p.bag.items[1].count==12&&raid.kit.gold==7&&raid.kit.potions==3);
        p.x=.5;raid.update(p,run,true);p.x=-2;raid.update(p,run,true);
        check(p.opens==0&&p.bag.items[1].count==12&&raid.kit.gold==7&&raid.kit.potions==3);
        Raid.action(p,new VaultNet.Action(VaultNet.POTION,0));check(p.hp==18&&raid.kit.potions==2);
        Raid.action(p,new VaultNet.Action(VaultNet.POTION,0));check(p.hp==18);
        room.time++;
        raid.update(p,new Journey(2,Journey.Phase.OPEN),true);
        int offer=raid.kit.offer;check(offer!=0);
        Raid.action(p,new VaultNet.Action(0,offer+1));check(raid.kit.offer==offer);
        room.time++;Raid.action(p,new VaultNet.Action(0,offer));check(raid.kit.offer==0);
        p.place=RuntimeTest.over;Raid.action(p,new VaultNet.Action(VaultNet.POTION,0));check(p.hp==18||p.hp==20);
        check(raid.kit.potions==2);
        for(Level l:new Level[]{room,RuntimeTest.over}){
            var mine=new BlockEvent.BreakEvent(){public LevelAccessor getLevel(){return l;}};
            var place=new BlockEvent.EntityPlaceEvent(){public LevelAccessor getLevel(){return l;}};
            var use=new PlayerInteractEvent.RightClickBlock(){public Level getLevel(){return l;}};
            Protection.breakBlock(mine);Protection.place(place);Protection.use(use);
            check(mine.isCanceled()==(l==room)&&place.isCanceled()==(l==room)&&use.isCanceled()==(l==room));
        }
    }
    static void network(){
        var b=new FriendlyByteBuf(){
            ArrayDeque<Integer> q=new ArrayDeque<>();
            public int m_130242_(){return q.removeFirst();}
            public FriendlyByteBuf m_130130_(int i){q.add(i);return this;}
        };
        var f=new VaultNet.Frame(14,4,43,2,66,534,526,10,135,33,70,52,-512,1,3);
        var a=new VaultNet.Action(VaultNet.DASH,315);
        f.encode(b);a.encode(b);
        check(f.equals(VaultNet.Frame.read(b))&&a.equals(VaultNet.Action.read(b))&&b.q.isEmpty());
    }
    public static void main(String[]args)throws Exception{
        ledger();combat();network();
        System.out.println("Pass (test doubles): guard selection, sight, reach, cooldown, auto chest latch, data ledger, relics, action checks, dimension protection, packet fields.");
    }
}
