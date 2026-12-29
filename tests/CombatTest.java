package io.embercrypt;

import java.util.*;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import static io.embercrypt.Relics.*;
import static io.embercrypt.Weapon.*;

public class CombatTest {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static void approx(float a,float b){check(Math.abs(a-b)<.001,a+" != "+b);}
    static class Named extends Item {
        final ResourceLocation name;
        Named(String key){String[] p=key.split(":");name=new ResourceLocation(p[0],p[1]);}
    }
    static ItemStack item(String name,int count){
        return new ItemStack(47,count,64){final Item it=new Named(name);public Item m_41720_(){return it;}};
    }
    static class Field extends RaidTest.Room{
        public List<net.minecraft.server.level.ServerPlayer> m_6907_(){return List.of();}
        Arrow arrow;boolean reject;
        public boolean m_7967_(Entity e){if(reject)return false;arrow=(Arrow)e;return true;}
        Marked foe(int id,double x,int room,boolean visible){
            var m=new Marked(id,x,room,visible);m.world=this;guards.add(m);return m;
        }
    }
    static class Marked extends RaidTest.Foe{
        int id;
        Marked(int id,double x,int room,boolean visible){super(x,room,visible);this.id=id;}
        public int m_19879_(){return id;}
    }
    static class User extends RaidTest.Hero {
        float readiness=1;ItemStack held;boolean creative,using,fail;
        public ItemStack m_21205_(){return held;}
        public boolean m_7500_(){return creative;}
        public boolean m_6117_(){return using;}
        public double m_21133_(Attribute a){return a==Attributes.f_22283_?2:6;}
        public float m_36403_(float f){return readiness;}
        public void m_5706_(Entity e){
            if(fail)throw new IllegalStateException("fixture attack failure");
            super.m_5706_(e);
        }
    }
    static DamageSource arrow(User p,Arrow a){
        return new DamageSource(){
            public Entity m_7639_(){return p;}
            public Entity m_7640_(){return a;}
        };
    }
    static void weapons(){
        for(String tier:new String[]{"wooden","stone","golden","iron","diamond","netherite"}){
            check(resolve("minecraft:"+tier+"_sword")==SWORD,"sword");
            check(resolve("minecraft:"+tier+"_axe")==AXE,"axe");
        }
        check(resolve("minecraft:bow")==BOW&&resolve("minecraft:air")==FIST,"bow + empty");
        check(resolve("minecraft:pickaxe")==OTHER&&resolve("other:iron_sword")==OTHER,"no loose match");
        check(resolve("tacz:any")==TACZ&&resolve("irons_spellbooks:staff")==SPELL&&resolve("slashblade:blade")==BLADE,"optional items");
        for(var w:new Weapon[]{TACZ,SPELL,BLADE,OTHER})check(!w.enabled(),"no spoofed attacks");
    }
    static void stats(){
        var data=new RaidTest.Data();Kit kit=new Kit(data);kit.gold=25;kit.smith=2;
        check(kit.offerStyle()&&!kit.offerStyle()&&!kit.chooseStyle(3)&&!kit.chooseStyle(-1),"offer guard");
        check(!kit.reroll(new Random())&&kit.pick(0)==null&&kit.gold==25,"style isn't a shop or relic");
        kit=new Kit(data);check(kit.offer==VaultNet.STYLE&&kit.chooseStyle(1),"pending");
        kit=new Kit(data);check(kit.style==Doctrine.HAWK&&!kit.offerStyle()&&!kit.chooseStyle(0),"once");
        kit.relics=FOCUS.bit()|FANG.bit()|LEECH.bit()|EMBER.bit()|FEATHER.bit()|FINISH.bit()|EDGE.bit();
        var s=CombatStats.of(kit,SWORD,6,1.9,0,true);
        check(s.normal()==1456&&s.crit()==40&&s.multiplier()==250&&s.drain()==6&&s.interval()==11&&s.reach()==700,"stacked");
        var run=new Journey(0,Journey.Phase.COMBAT);
        var hit=DamageRules.Hit.roll(s,kit,run,39);var plain=DamageRules.Hit.roll(s,kit,run,40);
        approx(hit.damage(6,.5f),54.6f);approx(plain.damage(6,1),14.56f);
        approx(hit.heal(100,90),2);approx(hit.heal(55,3),.18f);
        check(CombatStats.of(kit,BOW,6,4,4,false).reach()==1800,"ember bow");
        check(CombatStats.of(kit,AXE,9,.8,0,false).interval()==25,"native delay");
        var b=new FriendlyByteBuf(){
            final ArrayDeque<Integer> q=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int v){q.add(v);return this;}
            public int m_130242_(){return q.remove();}
        };
        var frame=new VaultNet.Frame(6,1,3,4,11,0,44,15,20,0,0,0,-512,5,8,1,2,1,s);
        frame.encode(b);check(frame.equals(VaultNet.Frame.read(b))&&b.q.isEmpty(),"sheet roundtrip");
        var full=(1<<Relics.values().length)-1;
        int draft=Relics.draw(full&~(LEECH.bit()|FOCUS.bit()|FANG.bit()),0,new Random(57));
        check(Set.of(choice(draft,0),choice(draft,1),choice(draft,2)).equals(Set.of(FOCUS,FANG,LEECH)),"last three codes");
        check(Relics.choice(0xc21,2)==BREW,"v4 offer");
    }
    static void integration()throws Exception{
        RuntimeTest.main(new String[0]);new EmberCrypt();
        BuiltInRegistries.f_257033_=new DefaultedRegistry<Item>(){
            public ResourceLocation m_7981_(Item it){return ((Named)it).name;}
            public Item m_7745_(ResourceLocation n){return null;}
        };
        var field=new Field();field.id=RuntimeTest.vault.id;
        var p=new User();p.place=field;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var run=EmberCrypt.session(field);
        var port=new VaultWorld(field);run.tick(port,true,false);
        check(run.phase()==Journey.Phase.COMBAT,"test arena start");
        var k=raid.kit;Combat controller=raid.combat;
        var close=field.foe(1,2,0,true);var next=field.foe(2,3.5,0,true);
        var far=field.foe(3,11,0,true);var hidden=field.foe(4,2.1,0,false);
        var wrong=field.foe(5,2,1,true);
        p.held=item("minecraft:iron_sword",1);p.readiness=.65f;
        Raid.action(p,new VaultNet.Action(VaultNet.FOCUS,2));
        check(controller.tick(p,run,k).stats().focused()&&p.swings==0,"prefer visible, wait for recharge");
        p.readiness=1;k.style=Doctrine.MIGHT;
        check(controller.tick(p,run,k).target()==next&&p.swings==1&&k.attack==14,"native sword");
        approx(next.damage,7.2f);approx(close.damage,0);
        p.held=item("minecraft:iron_axe",1);
        for(int id:new int[]{3,4,5,999,-1,0}){
            controller.focus(id,0,++field.time);
            check(controller.tick(p,run,k).target()==close&&p.swings==1,"reject stale/invisible/invalid focus; keep cd");
        }
        controller.focus(2,0,++field.time);field.time+=9;
        k.attack=0;check(controller.tick(p,run,k).target()==close&&k.attack==24,"timeout and axe");
        approx(close.damage,9.72f);
        k.attack=0;p.using=true;controller.tick(p,run,k);p.using=false;
        p.f_36096_=new AbstractContainerMenu();controller.tick(p,run,k);p.f_36096_=null;
        for(String id:new String[]{"minecraft:bread","minecraft:crossbow","irons_spellbooks:spell_book","tacz:gun","slashblade:blade"}){
            p.held=item(id,1);check(controller.tick(p,run,k).target()==null,"suspend on "+id);
        }
        check(p.swings==2&&k.attack==0,"no attack while occupied");
        ItemStack bow=item("minecraft:bow",1);p.held=bow;
        p.bag.items[3]=item("minecraft:spectral_arrow",6);p.bag.items[39]=item("minecraft:arrow",9);
        check(controller.tick(p,run,k).stats().emptyBow()&&field.arrow==null,"ordinary ammo only");
        p.bag.items[4]=item("minecraft:arrow",1);field.reject=true;
        controller.tick(p,run,k);check(k.attack==0&&p.bag.items[4].count==1&&bow.wear==0,"spawn veto");
        field.reject=false;controller.focus(3,0,++field.time);k.style=Doctrine.BLOOD;k.smith=2;
        var snapshot=controller.tick(p,run,k);
        check(snapshot.target()==far&&snapshot.stats().ammo()==0&&k.attack==20,"ranged priority");
        var arrow=field.arrow;var src=arrow(p,arrow);
        check(arrow.owner==p&&arrow.dx==10.5&&arrow.speed==3&&arrow.f_36705_==AbstractArrow.Pickup.DISALLOWED,"real arrow setup");
        check(bow.wear==1&&p.bag.items[4].count==0&&far.damage==0,"launch only");
        p.held=item("minecraft:iron_sword",1);k.style=Doctrine.MIGHT;
        check(!User.simulate(wrong,src,9),"wrong room blocked");
        check(User.simulate(far,src,9),"arrow landed");
        approx(far.damage,11);approx(p.hp,11.1f);
        check(!User.simulate(far,src,9),"flight spent");
        p.held=bow;p.creative=true;k.attack=0;
        check(controller.tick(p,run,k).stats().ammo()==-1&&bow.wear==1,"creative");
        field.time+=45;check(!User.simulate(far,arrow(p,field.arrow),9),"expired arrow");
        p.fail=true;p.held=new ItemStack();k.attack=0;
        try{controller.tick(p,run,k);throw new AssertionError("no failure");}catch(IllegalStateException expected){}
        p.fail=false;
        var manual=new DamageSource(){public Entity m_7639_(){return p;}};
        check(User.simulate(wrong,manual,3),"native hook cleared on failure");approx(wrong.damage,3);
        k.style=Doctrine.NONE;
        var cleared=new Journey(0,Journey.Phase.OPEN);
        check(!raid.update(p,cleared,true)&&k.offer==VaultNet.STYLE,"style blocks route");
        field.time++;Raid.action(p,new VaultNet.Action(2,VaultNet.STYLE));
        check(!raid.update(p,cleared,true)&&k.style==Doctrine.BLOOD&&Rune.draft(k.offer),"style then upgrades");
        field.time++;Raid.action(p,new VaultNet.Action(1,VaultNet.STYLE));
        check(k.runes==0&&Rune.draft(k.offer),"outdated style click ignored");
        field.time++;Raid.action(p,new VaultNet.Action(0,k.offer));
        check(k.runes!=0&&raid.update(p,cleared,true),"upgrade unlocks route");
    }
    public static void main(String[] args)throws Exception{
        weapons();stats();integration();
        System.out.println("Pass (test doubles): native melee hooks, bow flights, ammo, rejected spawn, scoped damage, targeting, cooldown, snapshots, styles, 15 relics.");
    }
}
