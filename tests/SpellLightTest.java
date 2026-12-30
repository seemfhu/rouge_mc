package io.embercrypt;

import io.embercrypt.VaultNet.*;
import io.embercrypt.api.ActionFXBridge.Kind;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.AwakeningTest.*;
import static io.embercrypt.CombatTest.*;

/** Run with and without the Iron fixture. Exercise the actual dispatch gate,
 * tick batching and wire codec rather than treating a cast attempt as light. */
public class SpellLightTest {
    private static class Recipient extends PacketDistributor.PacketTarget {
        final ServerPlayer player;
        Recipient(ServerPlayer p){player=p;}
    }
    private static final Map<ServerPlayer,Lights> sent=new IdentityHashMap<>();
    private static final Duelist near=new Duelist(),far=new Duelist();
    private static int inserted;
    private static class Link extends SimpleChannel {
        public <M> void send(PacketDistributor.PacketTarget target,M packet){
            if(!(packet instanceof Lights batch))return;
            var wire=new FormationBookTest.Wire();
            batch.encode(wire);
            var copy=Lights.read(wire);
            check(copy.equals(batch)&&wire.data.isEmpty(),"wire round trip");
            check(sent.put(((Recipient)target).player,copy)==null,"one batch per observer");
        }
    }
    private static void invalid(int n,int flags){
        var wire=new FormationBookTest.Wire();
        for(int word:new int[]{run.origin,run.seed(),run.id(),run.node(),n,flags,0,0})wire.m_130130_(word);
        try{Lights.read(wire);throw new AssertionError("invalid light accepted");}
        catch(IllegalArgumentException expected){}
    }
    private static List<LightRay> finish(){
        var e=new TickEvent.LevelTickEvent();e.level=city;
        city.time++;
        e.phase=TickEvent.Phase.END;
        SpellFlash.flush(e);
        check(sent.isEmpty(),"no odd tick traffic");
        city.time++;
        e.phase=TickEvent.Phase.START;
        SpellFlash.flush(e);
        check(sent.isEmpty(),"wait for end of tick");
        e.phase=TickEvent.Phase.END;
        SpellFlash.flush(e);
        if(sent.isEmpty())return List.of();
        check(sent.size()==2&&sent.containsKey(p)&&sent.get(p).equals(sent.get(near)),
                "share the batch with nearby party only");
        var rays=sent.get(p).rays();
        sent.clear();
        return rays;
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var channel=VaultNet.class.getDeclaredField("channel");
        channel.setAccessible(true);channel.set(null,new Link());
        PacketDistributor.PLAYER=new PacketDistributor<ServerPlayer>(){
            public PacketTarget with(Supplier<ServerPlayer> player){return new Recipient(player.get());}
        };
        p=new Duelist();
        city=new City(){
            public boolean m_7967_(Entity e){if(reject)return false;inserted++;return true;}
            public List<ServerPlayer> m_6907_(){return List.of(p,near,far);}
        };
        city.id=RuntimeTest.vault.id;
        for(var player:List.of(p,near,far)){
            player.place=city;player.x=.5;player.y=97;player.z=.5;
        }
        near.x=6;far.x=48;
        raid=Raid.of(p);run=EmberCrypt.session(city);
        invalid(-1,0);invalid(1000000,0);invalid(1,8<<8|7);
        invalid(1,8<<8|21<<3);invalid(1,0);invalid(1,-8);
        var spell=unit(Weapon.SPELL);
        var target=new Guard(51,7);
        boolean iron=Boolean.getBoolean("test.iron");
        check(spell.launch(p,run,target),"accepted book cast");
        check(inserted==(iron?1:0),"requested native or local fallback path");
        var initial=finish();
        check(initial.size()==1&&initial.get(0).tint()==Tint.ARCANE,"book flight");
        var ray=initial.get(0);
        approx(LightRay.x(ray.from()),.5f);approx(LightRay.x(ray.to()),7);
        check(ray.ticks()==4,"project at form speed");
        if(iron){
            city.reject=true;
            check(!spell.launch(p,run,target)&&finish().isEmpty(),"veto does not illuminate");
            city.reject=false;
        }else{
            for(int i=0;i<6;i++)spell.tick(p,run);
            var impact=finish();
            check(target.damage>0&&impact.size()==1&&impact.get(0).ticks()==0,"actual hit pulse");
        }
        float before=target.damage;
        for(var type:List.of(Skill.FIRE,Skill.ICE,Skill.LIGHTNING,Skill.ARCANE))
            check(spell.hit(p,run,target,type,1),"damage passes");
        var elements=finish();
        check(elements.stream().map(LightRay::tint).toList().equals(List.of(Tint.FIRE,Tint.ICE,Tint.STORM,Tint.ARCANE)),
                "distinct elemental pulses");
        approx(target.damage,before+4);
        spell.combos.paint(p,Kind.SHATTER,ResonanceCombat.Zone.at(target,5));
        for(int i=0;i<300;i++){
            SpellFlash.impact(p,run,target,Skill.ICE);
            spell.hit(p,run,target,Skill.ICE,1);
        }
        var merged=finish();
        check(merged.size()==1&&merged.get(0).quarters()==24,"coalesce and retain larger resonance");
        approx(target.damage,before+304);
        for(int i=0;i<9;i++)SpellFlash.impact(p,run,new Guard(60+i,i-4),Skill.FIRE);
        check(finish().size()==Lights.MAX&&finish().isEmpty(),"batch cap and no periodic idle traffic");
        SpellFlash.impact(p,run,target,Skill.ICE);
        var node=Journey.class.getDeclaredField("node");
        node.setAccessible(true);node.setInt(run,Moon.WEST);
        check(finish().isEmpty(),"drop when node changed before flush");
        System.out.println("Pass: bounded spell lights, accepted "+(iron?"Iron":"fallback")+" casts, recipients, codec and damage.");
    }
}
