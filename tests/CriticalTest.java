package io.embercrypt;

import java.util.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.registries.ForgeRegistries;
import static io.embercrypt.CombatTest.*;

/** Simulates the two live attribute instances and another mod's equipment bonus. */
public class CriticalTest {
    static final Attribute CHANCE=new Attribute(),DAMAGE=new Attribute();
    static class Value extends AttributeInstance {
        final Map<UUID,AttributeModifier> mods=new HashMap<>();
        double base;
        Value(double base){this.base=base;}
        public AttributeModifier m_22111_(UUID id){return mods.get(id);}
        public void m_22118_(AttributeModifier m){check(mods.putIfAbsent(m.m_22209_(),m)==null,"duplicate modifier");}
        public void m_22120_(UUID id){mods.remove(id);}
        double total(){return base+mods.values().stream().mapToDouble(AttributeModifier::m_22218_).sum();}
    }
    static class Player extends User {
        Value chance=new Value(.05),damage=new Value(1.5);
        public AttributeInstance m_21051_(Attribute a){return a==CHANCE?chance:a==DAMAGE?damage:null;}
        public double m_21133_(Attribute a){
            var attr=(Value)m_21051_(a);
            return attr!=null?attr.total():super.m_21133_(a);
        }
    }
    public static void main(String[] args)throws Exception{
        ForgeRegistries.ATTRIBUTES=key->switch(key.toString()){
            case "attributeslib:crit_chance" -> CHANCE;
            case "attributeslib:crit_damage" -> DAMAGE;
            default -> null;
        };
        RuntimeTest.main(args);new EmberCrypt();
        var world=new Field();world.id=RuntimeTest.vault.id;
        var p=new Player();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var k=raid.kit;var run=EmberCrypt.session(world);
        run.tick(new VaultWorld(world),true,false);
        p.chance.m_22118_(new AttributeModifier(UUID.randomUUID(),"gear",.10,AttributeModifier.Operation.ADDITION));
        p.damage.m_22118_(new AttributeModifier(UUID.randomUUID(),"gear",.25,AttributeModifier.Operation.ADDITION));
        k.style=Doctrine.HAWK;
        raid.update(p,run,true);raid.update(p,run,true);
        var s=raid.combat.tick(p,run,k).stats();
        check(s.apothic()&&s.crit()==35&&s.multiplier()==225,"base + equipment + hawk");
        k.relics=Relics.FANG.bit()|Relics.FOCUS.bit();raid.update(p,run,true);
        s=raid.combat.tick(p,run,k).stats();
        check(s.crit()==55&&s.multiplier()==275&&p.chance.mods.size()==2,"stack and replace");
        p.chance.base=.7525;
        s=raid.combat.tick(p,run,k).stats();
        check(s.crit()==125.25&&s.chanceText().equals("125.25%"),"external change and overcrit");
        for(var w:List.of(Weapon.SWORD,Weapon.BOW)){
            var stats=Criticals.totals(p,CombatStats.of(k,w,7,4,5,false));
            var hit=DamageRules.Hit.roll(stats,k,run,0);
            check(!hit.critical()&&hit.damage(8,.8f)==8,"no second roll");
        }
        var b=new FriendlyByteBuf(){
            final Deque<Integer> q=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int n){q.add(n);return this;}
            public int m_130242_(){return q.remove();}
        };
        s.encode(b);check(s.equals(CombatStats.read(b))&&b.q.isEmpty(),"native stats protocol");
        Raid.reset(p);
        check(p.chance.mods.size()==1&&p.damage.mods.size()==1,"only remove our own modifiers");
        approx((float)p.chance.total(),.8525f);approx((float)p.damage.total(),1.75f);
        p.damage=null;
        check(!Criticals.present(p),"partial registry cannot take over");
        var fallback=Criticals.totals(p,CombatStats.of(k,Weapon.SWORD,6,4,0,false));
        check(!fallback.apothic()&&DamageRules.Hit.roll(fallback,k,run,0).critical(),"standalone fallback");
        System.out.println("Pass (attribute doubles): attributeslib total, equipment updates, stacked boosts, overcrit, single damage roll, fallback and cleanup.");
    }
}
