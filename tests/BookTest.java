package io.embercrypt;

import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.PickerTest.click;
import static io.embercrypt.PickerTest.press;
import static io.embercrypt.Relics.*;

public class BookTest {
    static VaultNet.Frame frame(int hunt){
        Kit k=new Kit(null);
        k.relics=EDGE.bit()|EMBER.bit();
        return new VaultNet.Frame(0,1,50,3,k.relics,0,0,0,0,0,0,5,0,0,0,0,1,1,
            CombatStats.of(new Kit(null),Weapon.SWORD,6,2,0,false),Skill.Panel.EMPTY,1,0,hunt);
    }
    public static class RulesFixture {
        private static Object classifier;
        static int calls;
        public static void setDamageRules(String json){
            check(json.contains("irons_spellbooks:fire_magic")&&json.contains("embercrypt:flame"),"fire types");
            calls++;classifier=new Object();
        }
    }
    static void logic()throws Exception{
        check(NumberRules.configure(RulesFixture.class).contains("地牢元素表"),"empty table");
        NumberRules.configure(RulesFixture.class);
        Object pack=new Object();RulesFixture.classifier=pack;
        check(NumberRules.configure(RulesFixture.class).contains("外部规则")&&
            RulesFixture.calls==1&&RulesFixture.classifier==pack,"keep pack rules");
        int bits=0;
        for(var set:RelicSet.values()){
            int i=0;
            for(var r:set.pieces){
                check(RelicSet.of(r)==set&&!r.owned(bits),"unique piece");
                bits|=r.bit();
                check(set.level(bits)==i++,"set threshold");
            }
        }
        check(Integer.bitCount(bits)==15,"whole collection");
        approx(CombatStats.boost(10,0,EDGE.bit()|EMBER.bit(),Doctrine.NONE),15.5f);
        approx(CombatStats.boost(10,0,bits,Doctrine.NONE),17f);
        approx(CombatStats.boost(10,0,bits,Doctrine.MIGHT),19f);
        var b=new FriendlyByteBuf(){
            final java.util.ArrayDeque<Integer> q=new java.util.ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int n){q.add(n);return this;}
            public int m_130242_(){return q.remove();}
        };frame(51).encode(b);
        check(frame(51).equals(VaultNet.Frame.read(b)),"hunt packet");
        var world=new Field();world.id=RuntimeTest.vault.id;
        var p=new User();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var fight=new Journey(0,Journey.Phase.COMBAT);
        world.foe(31,2,1,true);world.foe(32,11,0,false);
        check(raid.pursuit(p,fight,null)==-1,"manual default");
        Raid.action(p,new VaultNet.Action(VaultNet.HUNT,1));
        check(raid.pursuit(p,fight,null)==32,"pursue own room behind cover");
        check(raid.pursuit(p,fight,world.foe(33,4,0,true))==33,"combat target priority");
        check(raid.pursuit(p,new Journey(0,Journey.Phase.OPEN),null)==0,"no chase after room");
        raid.kit.offer=VaultNet.STYLE;
        check(raid.pursuit(p,fight,null)==0,"choice pauses chase");
        Raid.action(p,new VaultNet.Action(VaultNet.HUNT,0));
        check(!raid.kit.hunt,"manual override");
        int i=0;
        for(Skill s:new Skill[]{Skill.SHOCK,Skill.FIRE,Skill.ICE,Skill.ARCANE}){
            var source=Elements.source(p,s);
            String id=((Holder.Reference<?>)source.type).key.m_135782_().toString();
            check(id.equals("embercrypt:"+new String[]{"shock","flame","frost","arcane"}[i++]),id);
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();logic();
        var client=Minecraft.m_91087_();var p=new ClientTest.Hero();client.f_91074_=p;
        var foe=new Marked(51,.5,0,true){public double m_20189_(){return -4.5;}};
        client.f_91073_=new ClientTest.Terrain(){public Entity m_6815_(int id){return id==51?foe:null;}};
        var state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        state.set(null,frame(-1));VaultView.tick(tick);
        var hud=new AimTest.Hud();hud.draw();
        click(15,50);hud.draw();
        check(hud.has("本局已装备")&&hud.has("淬火之锋")&&hud.has("2/3"),"rail opens owned relic");
        check(hud.has("已激活套装  1")&&hud.has("+15%")&&!hud.has("+30%"),"show only current set bonus");
        click(124,163);hud.draw();
        check(hud.has("已激活")&&hud.has("缺少")&&hud.has("+30%"),"set inline");
        click(297,132);hud.draw();check(hud.has("斩决之刃")&&hud.has("尚未获得"),"navigate to missing relic");
        click(295,132);hud.draw();check(hud.has("缺少 1 件"),"back to set");
        press(73);click(14,73);hud.draw();
        check(hud.has("已激活")&&hud.has("缺少")&&hud.has("+30%"),"set badge in combat rail");
        press(50);hud.draw();check(hud.has("法术分裂")&&hud.has("下级")&&hud.has("当前")&&hud.has("被动技能"),"unified skills");
        press(73);hud.draw();check(!hud.has("烬石图鉴"),"close");
        press(73);hud.draw();check(hud.has("烬石图鉴"),"hotkey open");
        var all=new VaultNet.Frame(0,1,0,0,0x7fff,0,0,0,0,0,0,0,0,0,0);
        state.set(null,all);hud.draw();
        check(hud.has("已激活套装  5"),"five active sets");
        for(var set:RelicSet.values())check(hud.has(set.full),"visible full effect "+set);
        for(var set:RelicSet.values()){
            int n=set.ordinal();
            click(125+141*(n%2),163+13*(n/2));hud.draw();
            check(hud.has("已集齐")&&hud.has(set.pair),"all set rows accessible "+set);
        }
        state.set(null,new VaultNet.Frame(0,1,0,0,0,0,0,0,0,0,0,0,0,0,0));
        press(73);press(73);hud.draw();
        check(hud.has("已激活套装  0")&&!hud.has("+15%"),"empty collection has no active bonus");
        press(73);state.set(null,frame(-1));
        press(66);check(new VaultNet.Action(VaultNet.HUNT,1).equals(SimpleChannel.last),"toggle");
        state.set(null,frame(51));
        for(int i=0;i<130;i++){
            VaultView.tick(tick);p.step();
            check(!(p.x>-.30&&p.x<1.30&&p.z>.70&&p.z<2.30),"pillar collision");
        }
        double reach=Math.hypot(p.x-.5,p.z+4.5);
        check(reach<=frame(51).stats().radius()&&reach>1,"standoff "+reach);
        VaultView.anchor(p.x,98.16,p.z);click(200,115);
        check(new VaultNet.Action(VaultNet.HUNT,0).equals(SimpleChannel.last),"manual cancels");
        System.out.println("Pass (test doubles): relic rail, collection tabs, five sets, preserve external rules, four damage keys, chase packet, guard filtering, pillar route, stopping range and manual override.");
    }
}
