package io.embercrypt;

import java.util.*;
import io.embercrypt.mixin.VaultHit;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Rune.*;

/** The build binds the real tag callback to an offline source. No Forge injection is simulated. */
public class RapidTest {
    static boolean answers(DamageSource s,String id){
        TagKey<DamageType> key=TagKey.m_203882_(Registries.f_268580_,new ResourceLocation("minecraft",id));
        try{
            var result=new CallbackInfoReturnable<Boolean>();
            var hook=VaultHit.class.getDeclaredMethod("embercrypt$cooldown",TagKey.class,CallbackInfoReturnable.class);
            hook.setAccessible(true);hook.invoke(s,key,result);
            return Boolean.TRUE.equals(result.result);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    static boolean rapid(DamageSource s){return answers(s,"bypasses_cooldown");}
    static LivingAttackEvent attack(LivingEntity m, DamageSource s,float amount){
        var event=new LivingAttackEvent(m,s,amount);DamageRules.protect(event);return event;
    }
    static class Guard extends Marked {
        final List<Float> hits=new ArrayList<>();
        float previous=80;
        Guard(int id,Field field,double x){super(id,x,0,true);world=field;field.guards.add(this);}
        // Simulate an active vanilla hurt window for every call, including the first.
        public boolean m_6469_(DamageSource s,float amount){
            if(attack(this,s,amount).isCanceled())return false;
            float accepted=rapid(s)?amount:amount-previous;
            if(accepted<=0)return false;
            previous=amount;hits.add(accepted);damage+=accepted;return true;
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        Field world=new Field();world.id=RuntimeTest.vault.id;
        User p=new User();p.place=world;p.x=.5;p.z=.5;p.y=97;
        Raid raid=Raid.of(p);var run=EmberCrypt.session(world);
        run.tick(new VaultWorld(world),true,false);
        Guard near=new Guard(1,world,2),next=new Guard(2,world,3);
        var wrong=world.foe(3,1,1,true);
        var manual=new DamageSource(){public Entity m_7639_(){return p;}};
        check(!near.m_6469_(manual,8)&&near.m_6469_(manual,85),"vanilla threshold");
        approx(near.damage,5);
        var k=raid.kit;var book=raid.skills;var fx=book.effects;
        k.runes=CHAIN.raise(0);
        book.manual(p,run,k,raid.combat,0);
        approx(near.damage,18);approx(next.damage,13);
        check(k.shock>0&&fx.pending()==1,"real skill cooldown retained");
        book.manual(p,run,k,raid.combat,0);approx(next.damage,13);
        world.time=3;book.tick(p,run,k,raid.combat);
        approx(next.damage,20.8f);check(next.hits.size()==2,"quick chain after shock");
        int echo=ECHO.raise(0);
        fx.launch(p,run,echo,Skill.SHOCK,1,20,4);
        fx.launch(p,run,echo,Skill.SHOCK,1,10,4);
        world.time=15;book.tick(p,run,k,raid.combat);
        check(next.hits.size()==4,"same-tick effects must be separate");
        approx(next.hits.get(2),9);approx(next.hits.get(3),4.5f);
        // One fire and one frost impact trigger a frost pulse. A shock echo
        // is due on the same tick and must neither absorb nor cancel it.
        int resonance=RESONANCE.raise(0);
        fx.impact(p,run,resonance,Skill.FIRE,near,10);
        fx.impact(p,run,resonance,Skill.ICE,near,10);
        fx.launch(p,run,echo,Skill.SHOCK,1,10,4);
        world.time+=12;book.tick(p,run,k,raid.combat);
        check(next.hits.size()==6,"same-tick resonance and echo");
        approx(next.hits.get(4),6);approx(next.hits.get(5),4.5f);
        for(Skill skill:List.of(Skill.SHOCK,Skill.FIRE,Skill.ICE,Skill.ARCANE)){
            var pulse=Elements.source(p,skill);
            check(near.m_6469_(pulse,3)&&near.m_6469_(pulse,1),"independent weaker hits");
            for(String key:List.of("bypasses_armor","bypasses_shield","bypasses_invulnerability","bypasses_effects","is_fire"))
                check(!answers(pulse,key),"leaked into "+key);
            check(attack(wrong,pulse,3).isCanceled()&&!rapid(pulse),"other room");
            check(attack(p,pulse,3).isCanceled()&&!rapid(pulse),"player protected");
            check(near.m_6469_(pulse,1),"same source revalidated");
            p.place=RuntimeTest.over;
            check(attack(near,pulse,3).isCanceled()&&!rapid(pulse),"outside vault");
            p.place=world;
        }
        check(!near.m_6469_(manual,1)&&!rapid(manual),"manual attack still normal");
        int before=near.hits.size();
        var stats=CombatStats.of(k,Weapon.SWORD,6,2,0,false);
        var hit=DamageRules.Hit.roll(stats,k,run,99);
        near.previous=99;
        DamageRules.strike(p,near,hit);
        check(near.hits.size()==before+1,"automatic melee after spell");
        var a=new Arrow(world,p);var source=arrow(p,a);
        check(!near.m_6469_(source,1),"ordinary arrow");
        DamageRules.mark(a,hit,world.time);
        check(near.m_6469_(source,1),"tracked arrow");
        world.time+=41;
        check(attack(near,source,9).isCanceled()&&!rapid(source),"stale arrow");
        while(run.phase()==Journey.Phase.COMBAT&&world.time++<90)run.tick(new VaultWorld(world),true,false);
        var after=Elements.source(p,Skill.SHOCK);
        check(run.phase()!=Journey.Phase.COMBAT&&attack(near,after,10).isCanceled()&&!rapid(after),"room ended");
        System.out.println("Pass (callback fixture): same-tick 9 + 4.5, 13 + 7.8 chain, mixed resonance + echo, four elements, auto melee/bow, skill cooldown and tag isolation, no player, manual or other-room bypass.");
    }
}
