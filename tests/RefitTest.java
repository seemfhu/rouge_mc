package io.embercrypt;

import java.util.Random;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import static io.embercrypt.CombatTest.*;

/** Integration checks for choices, manual takeover and the run-only economy. */
public class RefitTest {
    static void exchange(){
        var rng=new Random(103);
        for(int iteration=0;iteration<128;iteration++){
            var data=new RaidTest.Data();
            var k=new Kit(data);
            int origin=-1024*iteration;
            k.offerPath();k.pickPath(iteration%4);k.defaultStyle();
            k.hall(0,Skill.ALL,rng);k.pickStudy(iteration%3);
            k.hall(3,Skill.ALL,rng);k.pickSpec(iteration%2);
            if(iteration%3==1)k.reserve=k.major.spell;
            var oldA=k.skill;var oldB=k.reserve;
            int mask=Reforge.options(k,Skill.ALL,origin);
            check(Integer.bitCount(mask)==3&&mask==Reforge.options(new Kit(data),Skill.ALL,origin),"stable choices");
            check((mask&(Skill.HEAL.bit()|Skill.SHOCK.bit()|oldA.bit()|oldB.bit()))==0,"no manual, duplicate or shock");
            if(k.major.spell!=oldB)check((mask&k.major.spell.bit())!=0,"exclusive recipe");
            boolean second=iteration%2!=0;
            Skill next=Reforge.card(mask,iteration%3);
            int valid=Reforge.request(oldA,oldB,second,next);
            check(!Reforge.apply(k,Skill.ALL,origin,valid^1<<8),"stale slots");
            check(!Reforge.apply(k,Skill.ALL,origin,Reforge.request(oldA,oldB,second,Skill.SHOCK)),"unoffered id");
            k.offer=VaultNet.SHOP;
            check(!Reforge.apply(k,Skill.ALL,origin,valid),"modal prevents spending");
            k.offer=0;k.delays[next.ordinal()]=18;
            check(Reforge.apply(k,Skill.ALL,origin,valid),"confirm");
            k=new Kit(data);
            check(k.skill==(second?oldA:next)&&k.reserve==(second?next:oldB)&&k.delays[next.ordinal()]==18,"replace one, preserve cooldowns");
            check(k.reforged&&Reforge.options(k,Skill.ALL,origin)==Reforge.SPENT&&!Reforge.apply(k,Skill.ALL,origin,valid),"persistent limit");
            k.hall(6,Skill.ALL,rng);check(Rune.draft(k.offer),"no new active after reforge");
        }
    }
    static void drops(LivingEntity who,boolean deny){
        var items=new LivingDropsEvent(){public LivingEntity getEntity(){return who;}};
        var xp=new LivingExperienceDropEvent(){public LivingEntity getEntity(){return who;}};
        Protection.drops(items);Protection.experience(xp);
        check(items.isCanceled()==deny&&xp.isCanceled()==deny,"drop scope");
    }
    static void game(){
        var w=new Field();w.id=RuntimeTest.vault.id;
        var p=new User();p.place=w;p.x=.5;p.y=97;p.z=.5;
        var enemy=w.foe(1,2,0,true);
        drops(enemy,true);enemy.world=RuntimeTest.over;drops(enemy,false);enemy.world=w;
        drops(p,false);
        var run=EmberCrypt.session(w);var raid=Raid.of(p);var k=raid.kit;
        k.offerPath();Raid.action(p,new VaultNet.Action(0,VaultNet.PATH));
        check(k.hunt&&k.style==Doctrine.MIGHT,"integrated path start");
        k.offerStudy(0,Skill.ALL,new Random(4));k.pickStudy(0);
        int choice=Reforge.request(k.skill,k.reserve,false,Reforge.card(raid.skills.hand(p,k,run.origin),0));
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.SELECT,Skill.FIRE.ordinal()<<8));
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.RESERVE,Skill.FIRE.ordinal()<<8));
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.AUTO,Skill.FIRE.ordinal()));
        check(k.skill==Skill.FIRE&&k.reserve==Skill.FLARE&&!k.automatic,"no alternate swap or auto bypass");
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.STANCE,2));
        check(k.style==Doctrine.HAWK&&!k.reforged,"free stance");
        run.tick(new VaultWorld(w,run),true,false);
        check(run.phase()==Journey.Phase.COMBAT,"battle fixture");
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.REFORGE,choice));
        check(!k.reforged,"reject during combat");
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.HUNT,0));
        raid.combat.tick(p,run,k);
        check(!k.hunt&&!k.automatic&&p.swings==0,"stop cancels basic attack");
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.SHOCK,k.skill.ordinal()));
        raid.combat.tick(p,run,k);
        check(p.swings==1&&!k.hunt,"one manual strike");
        k.attack=0;w.time+=5;raid.combat.tick(p,run,k);
        check(p.swings==1,"no repeated manual strike");
        Raid.action(p,new VaultNet.Action(VaultNet.HUNT,1));raid.combat.tick(p,run,k);
        check(p.swings==2,"resume");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();exchange();game();
        System.out.println("Pass: 128 reforge sessions, stable hands and one commit, slot checks, combat lock, stance, manual takeover, mob-only XP and drops.");
    }
}
