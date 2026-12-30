package io.embercrypt;

import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.CommandStorage;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.registries.ForgeRegistries;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.CombatTest.*;

/** Simulate the HIGHEST stage just before AttributesLib's HIGH listener. */
public class BlessingCritTest {
    public static class Numbers {
        private static final Object classifier=new Object();
        private static boolean scriptedDamage;
    }
    static class Water extends Field {
        public RuntimeTest.Server m_7654_(){
            return new RuntimeTest.Server(){
                public CommandStorage m_129897_(){
                    return new CommandStorage(){
                        public CompoundTag m_78044_(ResourceLocation id){
                            var tag=new CompoundTag();
                            tag.m_128405_("layout",9);tag.m_128405_("seed",0x82ed0001);
                            tag.m_128405_("room",0);tag.m_128405_("phase",Journey.Phase.COMBAT.ordinal());
                            return tag;
                        }
                    };
                }
            };
        }
    }
    static class Direct extends DamageSource implements DungeonHit {
        final Entity owner;
        boolean rapid;
        Direct(Entity owner){this.owner=owner;}
        public Entity m_7639_(){return owner;}
        public void embercrypt$rapid(boolean active){rapid=active;}
    }
    static float scale(Mob target,DamageSource source){
        var event=new LivingHurtEvent(target,source,2);
        DamageRules.scale(event);
        return event.getAmount();
    }
    static class Fighter extends CriticalTest.Player {
        public double m_20188_(){return y+1.62;}
        public void m_5706_(Entity victim){
            swings++;
            Mob target=(Mob)victim;
            var weapon=new Direct(this);
            var extra=new Direct(this);
            DamageRules.protect(new LivingAttackEvent(target,weapon,2));
            DamageRules.protect(new LivingAttackEvent(target,extra,2));
            check(weapon.rapid&&!extra.rapid,"an attribute proc is not a second weapon swing");
            approx(scale(target,extra),2.24f);
            approx(scale(target,weapon),2.24f);
            DamageRules.landed(new LivingDamageEvent(target,extra,2.24f));
            DamageRules.landed(new LivingDamageEvent(target,weapon,2.24f));
        }
    }
    static ItemStack gear(Item item){
        return new ItemStack(1,1,1){public Item m_41720_(){return item;}};
    }
    static void weapons(Fighter p,Field world,Journey run,Marked foe){
        var raid=Raid.of(p);var kit=raid.kit;
        kit.hunt=false;kit.offer=0;kit.attack=0;
        kit.blessings.activate(Weapon.SWORD);
        kit.blessings.add(HASTE);
        p.held=gear(new SwordItem());
        int before=p.swings;
        p.readiness=.5f;
        raid.combat.tick(p,run,kit);
        check(p.swings==before&&kit.attack==0,"wait for vanilla cooldown");
        p.readiness=1;
        raid.combat.tick(p,run,kit);
        check(p.swings==before+1&&kit.attack==10,"use actual equipped attack speed while steering");
        kit.blessings.activate(Weapon.BOW);kit.blessings.add(DRAW);
        var bow=gear(new BowItem());p.held=bow;
        bow.enchantments.put(Enchantments.f_44988_,3);
        bow.enchantments.put(Enchantments.f_44989_,2);
        bow.enchantments.put(Enchantments.f_44990_,1);
        kit.attack=0;kit.offer=1;
        check(raid.combat.tick(p,run,kit).target()==null&&world.arrow==null,"pause for blessing");
        kit.offer=0;world.reject=true;
        raid.combat.tick(p,run,kit);
        check(bow.wear==0&&kit.attack==0,"no cost on rejected arrow");
        world.reject=false;
        var fired=raid.combat.tick(p,run,kit);var shot=world.arrow;
        check(fired.target()==foe&&shot.owner==p&&shot.f_36705_==AbstractArrow.Pickup.DISALLOWED,"free uncollectable arrow");
        check(fired.stats().ammo()==-2&&fired.stats().recovery()==18&&kit.attack==18,"haste and free ammo");
        check(shot.punch==2&&shot.fireSeconds==100&&bow.wear==0,"punch, flame, protected survival bow");
        approx((float)shot.damage,5*1.15f);
        approx(scale(foe,arrow(p,shot)),2.24f);
        raid.combat.tick(p,run,kit);
        check(world.arrow==shot&&bow.wear==0,"no second arrow during cooldown");
        kit.attack=0;p.creative=true;
        raid.combat.tick(p,run,kit);
        check(world.arrow!=shot&&bow.wear==0,"no creative wear");
        p.creative=false;
        // A worn spellbook need not be the item in the player's main hand.
        kit.blessings.equip(Weapon.SPELL,6);kit.attack=0;
        var cast=raid.combat.tick(p,run,kit);
        check(cast.stats().weapon()==Weapon.SPELL&&kit.attack==15&&p.held==bow,"auto missile and haste");
        for(int i=0;i<3;i++)raid.dive.tick(p,run,raid,true);
        approx(foe.damage,kit.blessings.arcane());
    }
    public static void main(String[] args)throws Exception{
        ForgeRegistries.ATTRIBUTES=key->switch(key.toString()){
            case "attributeslib:crit_chance" -> CriticalTest.CHANCE;
            case "attributeslib:crit_damage" -> CriticalTest.DAMAGE;
            default -> null;
        };
        RuntimeTest.main(args);new EmberCrypt();
        var world=new Water();world.id=RuntimeTest.vault.id;
        var p=new Fighter();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var kit=Raid.of(p).kit;
        var run=EmberCrypt.session(world);
        check(run.modern()&&run.phase()==Journey.Phase.COMBAT,"water encounter");
        var foe=new Marked(1,2,run.id(),true){
            public double m_20188_(){return m_20186_()+1.4;}
            public Set<String> m_19880_(){
                return Set.of(tag,"ec_run_"+run.origin,"ec_node_"+run.node());
            }
        };
        foe.world=world;world.guards.add(foe);
        kit.blessings.activate(Weapon.SWORD);
        kit.blessings.add(CHANCE);kit.blessings.add(CRIT);kit.blessings.add(POWER);
        // A stale save must not reapply old styles, axe first hits or the melee floor.
        kit.style=Doctrine.HAWK;kit.relics=Relics.FANG.bit();kit.smith=3;
        p.chance.m_22118_(new AttributeModifier(UUID.randomUUID(),"gear",.10,AttributeModifier.Operation.ADDITION));
        Criticals.apply(p,kit,true);Criticals.apply(p,kit,true);
        approx((float)p.chance.total(),.23f);approx((float)p.damage.total(),1.75f);
        check(p.chance.mods.size()==2&&p.damage.mods.size()==1,"one transient bonus per attribute");
        for(var w:new Weapon[]{Weapon.SWORD,Weapon.AXE,Weapon.BOW,Weapon.SPELL}){
            var base=CombatStats.of(kit,w,2,2,0,false);
            check(base.crit()==8&&base.multiplier()==175,"standalone blessing stats");
            check(!DamageRules.Hit.roll(base,kit,run,0).critical(),"never pre-roll at launch");
            var stats=Criticals.totals(p,base);
            check(stats.apothic()&&stats.crit()==23&&stats.multiplier()==175,"native totals");
            var hit=DamageRules.Hit.roll(stats,kit,run,0);
            if(w==Weapon.SWORD||w==Weapon.AXE){
                check(stats.normal()==224,"native weapon damage estimate");
                DamageRules.strike(p,foe,hit);
            }else if(w==Weapon.BOW){
                check(stats.ammo()==-2&&!stats.emptyBow(),"free arrow");
                var arrow=new Arrow(world,p);DamageRules.mark(arrow,hit,world.time);
                DamageSource src=arrow(p,arrow);
                approx(scale(foe,src),2.24f);
                DamageRules.landed(new LivingDamageEvent(foe,src,2.24f));
            }else{
                check(stats.reach()==1400&&stats.interval()==16,"missile range and delay");
                check(stats.normal()==Math.round(100*kit.blessings.arcane()*kit.blessings.power()),"spell estimate");
            }
        }
        for(var skill:new Skill[]{Skill.ARCANE,Skill.FIRE,Skill.LIGHTNING}){
            var src=Elements.source(p,skill);
            check(src.m_7639_()==p,"player owns spell");
            approx(scale(foe,src),2.24f);
        }
        weapons(p,world,run,foe);
        approx(scale(foe,new Direct(foe)),2);
        approx(scale(world.foe(2,2,run.id(),true),new Direct(p)),2);
        p.x=100;approx(scale(foe,new Direct(p)),2);
        Raid.reset(p);
        check(p.chance.mods.size()==1&&p.damage.mods.isEmpty(),"only equipment survives reset");
        approx(Criticals.fallback(0,25,0),1);
        approx(Criticals.fallback(8,25,7),1.75f);
        approx(Criticals.fallback(8,25,8),1);
        approx(Criticals.fallback(108,25,7),1.75f*1.75f*.85f);
        check(NumberRules.configure(Numbers.class).contains("独立模式"),"standalone display");
        Numbers.scriptedDamage=true;
        check(NumberRules.configure(Numbers.class).contains("脚本判暴"),"pack display");
        System.out.println("Pass (event doubles): manual steering with auto attacks, enchanted free arrows, weapon, spell and secondary damage before native crit, fallback, cleanup and display modes.");
    }
}
