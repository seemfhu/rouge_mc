package io.embercrypt;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.FusionTest.ArenaSpy;
import static io.embercrypt.FormationEffects.Missile;
import static io.embercrypt.Spec.*;

/** Exercise the specialization layer with the same event inputs as native casts and dungeon weapons. */
public final class SpecCombatTest {
    private static ArenaSpy scene(Spec spec,boolean awake,boolean aligned){
        var s=BuildTest.start(spec.path,1);
        var k=s.kit;
        k.major=spec;k.awakened=awake;
        if(aligned)k.relics=spec.set.pieces.get(0).bit()|spec.set.pieces.get(1).bit();
        // Isolate the new passive from the previous starter talent.
        k.talent=0;
        BuildTest.equip(k,spec.spell,spec==ORBIT?Skill.ICE:null);
        return s;
    }
    static int charge(ArenaSpy s,Spec spec){
        var k=s.kit;
        var panel=Skill.Panel.EMPTY.loadout(k,s.effects.stars.charges());
        var b=new FriendlyByteBuf(){
            final ArrayDeque<Integer> q=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int v){q.add(v);return this;}
            public int m_130242_(){return q.remove();}
        };
        panel.encode(b);
        var result=Skill.Panel.read(b);
        check(result.equals(panel)&&b.q.isEmpty()&&result.major()==k.major&&result.minor()==k.minor&&
              result.awakened()==k.awakened,"protocol specialization round trip");
        return result.charge(spec);
    }
    static void hit(ArenaSpy s,Spec spec,int tick){
        switch(spec){
            case BRAND,RIME -> BuildTest.weapon(s,Weapon.AXE,tick);
            case THORN,RIFT -> BuildTest.weapon(s,Weapon.BOW,tick);
            default -> BuildTest.spell(s,spec.spell,tick);
        }
    }
    static long shots(ArenaSpy s,Missile type){return s.events.stream().filter(e->e.shot().type()==type).count();}
    static void assertSpecial(Spec spec,boolean awake,boolean aligned){
        var s=scene(spec,awake,aligned);
        if(spec==BRAND||spec==RIME)BuildTest.weapon(s,Weapon.BOW,0);
        check(charge(s,spec)==0,"bow cannot charge melee");
        for(int i=1;i<spec.goal;i++){
            hit(s,spec,i);
            check(charge(s,spec)==i&&s.effects.stars.pending()==0,spec+" progress "+i);
        }
        hit(s,spec,spec.goal);
        check(charge(s,spec)==0,spec+" consumes exactly one charge");
        BuildTest.drain(s,spec.goal);
        check(!s.events.isEmpty()&&s.events.stream().allMatch(e->e.shot().primary()==null),spec+" no primary flag");
        switch(spec){
            case BRAND -> {
                check(shots(s,Missile.FLAME)==1&&shots(s,Missile.SPARK)==(awake?3:0),"brand tracking");
                approx(s.events.get(0).shot().radius(),aligned?4:3);
            }
            case PYRE -> check(shots(s,Missile.SPARK)==2&&shots(s,Missile.FLAME)==(awake?2:0)
                &&s.events.get(0).shot().tracking()==aligned,"pyre homing");
            case RIFT -> check(shots(s,Missile.SEEKER)==(aligned?3:2)&&shots(s,Missile.SKULL)==(awake?2:0),"rift");
            case ORBIT -> {
                check(shots(s,Missile.COMET)==2&&shots(s,Missile.ARROW)==(aligned?3:0),"orbit and hail link");
                s.events.clear();
                int cd=awake?40:60;
                BuildTest.spell(s,Skill.ICE,cd);
                check(s.effects.stars.pending()==0,"orbit cooldown still active");
                BuildTest.spell(s,Skill.ICE,cd+1);
                check(s.effects.stars.pending()>0,"orbit cooldown elapsed");
            }
            case THORN -> {
                check(shots(s,Missile.VENOM)==(awake?5:3),"thorn arrows");
                approx(s.player.hp,aligned?11:10);
            }
            case GROVE -> {
                check(shots(s,Missile.VENOM)==(awake?5:2),"grove arrows");
                approx(s.player.hp,10+spec.goal+(aligned?3:2));
            }
            case RIME -> check(shots(s,Missile.ICE)==(aligned?5:3)&&shots(s,Missile.FALL)==(awake?1:0),"rime");
            case HAIL -> check(shots(s,Missile.FALL)==1&&shots(s,Missile.ICE)==(awake?6:0)+(aligned?2:0),"hail");
            default -> throw new AssertionError(spec);
        }
    }
    static void crossTraining(){
        int pairs=0;
        for(var a:values())for(var b:values())if(a!=NONE&&b!=NONE&&a.path!=b.path){
            var s=scene(a,false,false);
            s.kit.minor=b;BuildTest.equip(s.kit,a.spell,b.spell);
            var link=Discipline.pair(a.spell,b.spell);
            check(link!=Discipline.Link.NONE&&link==Discipline.pair(a.path.starter,b.path.starter),"school link "+a+" "+b);
            BuildTest.weapon(s,Weapon.SWORD,0);
            BuildTest.spell(s,b.spell,1);
            check(charge(s,a)==(a==ORBIT?0:1)&&charge(s,b)==(b==ORBIT?0:1),"independent counters "+a+" "+b);
            s.effects.tick(s.player,new Journey(0,Journey.Phase.OPEN),s.kit,s);
            check(s.effects.stars.pending()==0&&s.effects.stars.charges()==0,"room cleanup");
            pairs++;
        }
        check(pairs==48,"all cross-school pairings");
    }
    static void passiveChoice(){
        for(var a:values())if(a!=NONE){
            for(int seed=0;seed<48;seed++){
                var k=new Kit(new RaidTest.Data());
                k.path=a.path;k.major=a;k.specRooms=1<<3;
                var rng=new Random(seed);
                check(!a.aligned(0,0)&&a.aligned(a.partner.raise(0),0),"passive enables bonus");
                check(k.offerFormation(4,rng),"next branch");
                var cards=EnumSet.noneOf(Formation.class);
                for(int slot=0;slot<3;slot++)cards.add(Formation.card(k.offer,slot));
                check(cards.size()==3&&cards.contains(a.partner),"partner present and no duplicate");
                k.gold=9;
                check(k.reroll(rng)&&Formation.refreshed(k.offer)&&k.gold==1,"optional reroll preserved");
                check(Spec.favor(k,4,k.offer)==k.offer,"no forced refreshed offer");
                int later=Formation.draw(7,0,0,rng);
                check(Spec.favor(k,7,later)==later,"later hands independent");
            }
        }
    }
    static void auto(){
        for(Spec spec:values())if(spec!=NONE){
            var s=scene(spec,false,false);
            var k=s.kit;
            var raid=Raid.of(s.player);
            k.hunt=true;k.talent=1;
            var panel=BuildTest.tick(s,0);
            check(panel.major()==spec&&panel.cooldown()==spec.spell.delay(),"automatic exclusive "+spec);
            check(!raid.skills.effects.stars.cast(s.player,s.run,k,Skill.SHOCK,s.a),"not a projectile");
            for(int t=1;t<=50;t++)BuildTest.tick(s,t);
            check(s.a.damage>0&&k.delays[spec.spell.ordinal()]==spec.spell.delay()-50,"damage and cooldown "+spec);
            check(s.effects.stars.pending()==0,"no recursive salvo "+spec);
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        for(Spec spec:values())if(spec!=NONE)for(int flags=0;flags<4;flags++)
            assertSpecial(spec,(flags&1)!=0,(flags&2)!=0);
        crossTraining();passiveChoice();auto();
        System.out.println("Pass: 32 awakening and alignment scenarios, 48 cross-school pairs, 384 branch draws, protocol 21, cooldowns and room cleanup.");
    }
}
