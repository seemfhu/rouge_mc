package io.embercrypt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import static java.lang.Math.*;

/** One controller per participant. All distances and permissions are recomputed here. */
final class Combat {
    private int preferred;
    private long expires, lastFocus=Long.MIN_VALUE;
    private int focusRoom=-1;
    record State(Mob target,CombatStats stats){}
    record Ammo(int count,ItemStack first){}
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static final Map<Weapon,Adapter> ADAPTERS=Map.of(
        Weapon.FIST,Combat::melee, Weapon.SWORD,Combat::melee, Weapon.AXE,Combat::melee,
        Weapon.BOW,Combat::shoot);
    @FunctionalInterface private interface Adapter {
        boolean attack(ServerPlayer p,Mob m,ItemStack weapon,Ammo ammo,DamageRules.Hit hit);
    }
    void focus(int id,int room,long now){
        if(now==lastFocus)return;
        lastFocus=now;preferred=id;focusRoom=room;expires=now+8;
    }
    static void face(ServerPlayer p,Mob target){
        double dx=target.m_20185_()-p.m_20185_(),dz=target.m_20189_()-p.m_20189_();
        float yaw=(float)toDegrees(atan2(-dx,dz));
        p.m_146922_(yaw);p.m_5616_(yaw);
        p.m_146926_((float)toDegrees(atan2(p.m_20188_()-target.m_20188_(),max(.1,hypot(dx,dz)))));
    }
    Mob spellTarget(ServerPlayer p,Journey run){
        var visible=Raid.guards(p,run.id(),Skill.RANGE);
        if(visible.isEmpty())return null;
        if(preferred!=0&&run.id()==focusRoom&&p.m_284548_().m_46467_()<expires)
            for(var m:visible)if(m.m_19879_()==preferred)return m;
        return visible.get(0);
    }
    static Ammo ammo(ServerPlayer p){
        if(p.m_7500_())return new Ammo(-1,null);
        var inv=p.m_150109_();
        ItemStack first=null;int count=0;
        for(int i=0;i<min(36,inv.m_6643_());i++){
            ItemStack stack=inv.m_8020_(i);
            if("minecraft:arrow".equals(Weapon.key(stack))){
                if(first==null)first=stack;
                count+=stack.m_41613_();
            }
        }
        return new Ammo(count,first);
    }
    private static CombatStats stats(ServerPlayer p,Weapon w,Kit kit,Ammo ammo,boolean focus){
        return Criticals.totals(p,CombatStats.of(kit,w,p.m_21133_(Attributes.f_22281_),p.m_21133_(Attributes.f_22283_),ammo.count,focus));
    }
    private long swingAt=Long.MIN_VALUE;
    void manualSwing(long now){swingAt=now;}
    State tick(ServerPlayer p,Journey run,Kit kit){
        if(kit.blessings.active())return water(p,run,kit);
        var stack=p.m_21205_();
        Weapon w=Weapon.resolve(Weapon.key(stack));
        Ammo arrows=w==Weapon.BOW?ammo(p):new Ammo(0,null);
        CombatStats stats=stats(p,w,kit,arrows,false);
        long now=p.m_284548_().m_46467_();
        boolean armed=w.enabled()&&!stats.emptyBow();
        kit.canStrike=armed; // Hint for upcoming drafts. Never used to authorize an attack.
        boolean missile=kit.skill.missile()||kit.reserve!=null&&kit.reserve.missile();
        if(run.phase()!=Journey.Phase.COMBAT||kit.offer!=0||!armed&&!missile
           ||p.m_6117_()||p.f_36096_!=p.f_36095_){
            preferred=0;return new State(null,stats);
        }
        double reach=max(armed?stats.radius():0,missile?Skill.RANGE:0);
        var list=Raid.guards(p,run.id(),max(8,reach));
        if(list.isEmpty())return new State(null,stats);
        Mob target=list.get(0);boolean focused=false;
        if(preferred!=0&&now<expires&&run.id()==focusRoom){
            for(Mob mob:list)if(mob.m_19879_()==preferred&&p.m_20280_(mob)<=reach*reach){
                target=mob;focused=true;break;
            }
        }
        face(p,target);
        // A distant spell preference must not suppress a melee hit on a nearby guard.
        Mob primary=p.m_20280_(target)<=stats.radius()*stats.radius()?target:list.get(0);
        boolean attacking=kit.hunt||kit.path==Discipline.NONE||swingAt!=Long.MIN_VALUE&&now>=swingAt&&now-swingAt<=1;
        swingAt=Long.MIN_VALUE;
        if(attacking&&armed&&kit.attack<=0&&p.m_20280_(primary)<=stats.radius()*stats.radius()){
            if(primary!=target)face(p,primary);
            var hit=DamageRules.Hit.roll(stats,kit,run,stats.apothic()?0:ThreadLocalRandom.current().nextInt(100));
            var adapter=ADAPTERS.get(w);
            if(adapter!=null&&adapter.attack(p,primary,stack,arrows,hit)){
                kit.attack=stats.interval();kit.save();
                if(w==Weapon.BOW&&arrows.count>0)arrows=new Ammo(arrows.count-1,null);
            }
        }
        if(primary!=target)face(p,target);
        return new State(target,stats(p,w,kit,arrows,focused));
    }
    // Movement is a separate preference. Manual steering still attacks the nearest
    // visible guard, using the weapon maintained by Loadout (possibly a worn book).
    private State water(ServerPlayer p,Journey run,Kit kit){
        Weapon w=kit.blessings.weapon();
        ItemStack stack=p.m_21205_();
        boolean ready=w==Weapon.SPELL||w.enabled()&&Weapon.of(stack)==w;
        int power=w==Weapon.BOW&&ready?EnchantmentHelper.m_44843_(Enchantments.f_44988_,stack):0;
        double damage=p.m_21133_(Attributes.f_22281_),speed=p.m_21133_(Attributes.f_22283_);
        var stats=Criticals.totals(p,CombatStats.water(kit,w,damage,speed,power,false));
        kit.canStrike=ready;
        if(!ready||kit.offer!=0||run.phase()!=Journey.Phase.COMBAT||!Raid.valid(p)||!Encounter.inCourt(run,p)
                ||p.m_6117_()||p.f_36096_!=p.f_36095_)return new State(null,stats);
        var guards=Raid.guards(p,run.id(),max(8,stats.radius()));
        if(guards.isEmpty())return new State(null,stats);
        Mob target=guards.get(0);
        face(p,target);
        if(kit.attack<=0&&p.m_20280_(target)<=stats.radius()*stats.radius()){
            boolean fired;
            if(w==Weapon.SPELL){
                fired=Raid.of(p).dive.launch(p,run,target);
            }else{
                var hit=DamageRules.Hit.roll(stats,kit,run,0);
                if(w==Weapon.BOW){
                    int punch=EnchantmentHelper.m_44843_(Enchantments.f_44989_,stack);
                    boolean flame=EnchantmentHelper.m_44843_(Enchantments.f_44990_,stack)>0;
                    fired=shoot(p,target,stack,new Ammo(-2,null),hit,CombatStats.arrowDamage(kit.blessings,power),punch,flame);
                }else fired=melee(p,target,stack,null,hit);
            }
            if(fired){
                kit.attack=stats.interval();
                stats=Criticals.totals(p,CombatStats.water(kit,w,damage,speed,power,false));
            }
        }
        return new State(target,stats);
    }
    private static boolean melee(ServerPlayer p,Mob mob,ItemStack weapon,Ammo ammo,DamageRules.Hit hit){
        if(p.m_36403_(.5f)<.999f)return false;
        p.m_21011_(HAND,true);
        if(hit.stats().reach()==700){
            for(int i=1;i<=10;i++){
                double u=i/10d;
                p.m_284548_().m_8767_(ParticleTypes.f_123745_,
                    p.m_20185_()*(1-u)+mob.m_20185_()*u,p.m_20186_()+1,
                    p.m_20189_()*(1-u)+mob.m_20189_()*u,2,.05,.07,.05,.01);
            }
        }
        // Keep the vanilla player attack, its item hooks, durability and damage events.
        // No fallback hurt() when a Forge listener rejects the attack.
        DamageRules.strike(p,mob,hit);
        return true;
    }
    private static boolean shoot(ServerPlayer p,Mob mob,ItemStack bow,Ammo ammo,DamageRules.Hit hit){
        return shoot(p,mob,bow,ammo,hit,3,0,false);
    }
    private static boolean shoot(ServerPlayer p,Mob mob,ItemStack bow,Ammo ammo,DamageRules.Hit hit,
                                 double damage,int punch,boolean flame){
        if(ammo.count==0||ammo.count>0&&(ammo.first==null||ammo.first.m_41619_()))return false;
        var level=p.m_284548_();
        var arrow=new Arrow(level,p);
        double dx=mob.m_20185_()-p.m_20185_(),dz=mob.m_20189_()-p.m_20189_();
        double flight=hypot(dx,dz)/3;
        double dy=(mob.m_20186_()+mob.m_20188_())*.5-p.m_20188_()+.1+.025*flight*max(0,flight-1);
        arrow.m_6686_(dx,dy,dz,3f,0f);
        arrow.m_36781_(damage);
        if(punch>0)arrow.m_36735_(punch);
        if(flame)arrow.m_20254_(100);
        arrow.f_36705_=AbstractArrow.Pickup.DISALLOWED;
        DamageRules.mark(arrow,hit,level.m_46467_());
        if(!level.m_7967_(arrow))return false;
        if(ammo.count>0){
            ammo.first.m_41774_(1);p.m_150109_().m_6596_();
        }
        if(ammo.count>0||ammo.count==-2&&!p.m_7500_())bow.m_41622_(1,p,who->who.m_21190_(HAND));
        level.m_6263_(null,p.m_20185_(),p.m_20186_(),p.m_20189_(),SoundEvents.f_11687_,SoundSource.PLAYERS,.75f,1f);
        p.m_21011_(HAND,true);
        return true;
    }
}
