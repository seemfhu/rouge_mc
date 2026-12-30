package io.embercrypt;

import java.util.EnumSet;
import java.util.Random;
import static io.embercrypt.CombatTest.check;

public class SpecDraftTest {
    static void catalog(){
        var exclusive=EnumSet.noneOf(Skill.class);
        for(Spec s:Spec.values())if(s!=Spec.NONE){
            check(Spec.read(s.ordinal())==s&&s.path!=Discipline.NONE,"stable specialization id");
            check(s.spell.exclusive()&&Spec.of(s.spell)==s&&exclusive.add(s.spell),"unique spell "+s);
        }
        check(exclusive.size()==8,"two specializations per path");
        for(var card:Study.values())check(!exclusive.contains(card.skill),"exclusive spell in regular pool");
    }
    static void progression(int path,int branch,int finalSlot,int rank){
        var data=new RaidTest.Data();
        var rng=new Random(1000*path+100*branch+10*finalSlot+rank);
        var k=new Kit(data);
        check(!k.offerSpec(3,rng)&&k.pickSpec(0)==Spec.NONE,"no draft before original path");
        check(k.offerPath()&&k.pickPath(path)==Discipline.at(path),"opening path");
        check(k.offerStyle()&&!k.offerSpec(3,rng)&&k.chooseStyle(0),"another reward takes priority");
        k.talent=rank;k.gold=32;k.automatic=true;
        for(int room:new int[]{-3,0,1,2,4,5,Arena.COUNT,32})
            check(!k.offerSpec(room,rng),"invalid entry room "+room);
        check(k.offerSpec(3,rng),"second floor main specialization");
        int first=k.offer,learned=k.learned;
        k=new Kit(data);
        check(k.offer==first&&Spec.draft(first)&&Spec.room(first)==3&&k.specRooms==0,"pending main choice");
        var options=EnumSet.of(Spec.card(first,0),Spec.card(first,1));
        check(options.equals(EnumSet.of(Spec.read(1+path*2),Spec.read(2+path*2))),"same-school pair");
        check(!k.offerSpec(3,rng)&&!k.offerStudy(3,Skill.ALL,rng)&&!k.reroll(rng)&&k.gold==32,"no redraw");
        check(k.pick(0)==null&&k.pickRune(0)==null&&k.pickFormation(0)==null&&
                k.pickSigil(0)==null&&k.pickStudy(0)==null,"reward namespaces isolated");
        check(k.pickSpec(-1)==Spec.NONE&&k.pickSpec(2)==Spec.NONE&&k.pickSpec(3)==Spec.NONE&&
                k.offer==first&&k.learned==learned,"two selectable cards");
        var main=Spec.card(first,branch);
        check(k.pickSpec(branch)==main&&k.pickSpec(1-branch)==Spec.NONE,"claim main once");
        k=new Kit(data);
        check(k.major==main&&k.minor==Spec.NONE&&!k.awakened&&k.specRooms==(1<<3),"persist main");
        check(k.skill==k.path.starter&&k.reserve==main.spell&&k.automatic&&
                k.learned==(learned|main.spell.bit()),"equip first exclusive spell");
        for(int room:new int[]{3,6,9,11})check(!k.offerSpec(room,rng),"too early to awaken");
        k.offer=first;
        check(k.pickSpec(branch)==Spec.NONE,"stale primary hand");
        k.offer=0;
        // Cover both an occupied reserve and a deliberately empty one after reload.
        if(finalSlot==2)k.reserve=null;
        k.delays[main.spell.ordinal()]=23;
        check(k.offerSpec(12,rng),"fifth floor choice");
        int second=k.offer;
        k=new Kit(data);
        check(k.offer==second&&Spec.room(second)==12&&Spec.card(second,0)==main&&
                !k.reroll(rng)&&k.gold==32,"stable awakening option");
        var left=Spec.card(second,1);var right=Spec.card(second,2);
        check(left!=Spec.NONE&&right!=Spec.NONE&&left.path!=right.path&&left.path!=k.path&&right.path!=k.path,
                "two distinct off-school options");
        var choice=Spec.card(second,finalSlot);
        check(k.pickSpec(3)==Spec.NONE&&k.pickSpec(finalSlot)==choice&&k.offer==0,"claim final choice");
        k=new Kit(data);
        check(k.major==main&&k.specRooms==((1<<3)|(1<<12))&&k.delays[main.spell.ordinal()]==23,
                "persist both claims and prior cooldown");
        check(k.automatic&&k.skill==k.path.starter&&k.reserve==(finalSlot==2?choice.spell:main.spell),
                "only auto-equip an empty slot");
        check(k.learned==(learned|main.spell.bit()|choice.spell.bit()),"retain all learned spells");
        if(finalSlot==0)check(k.awakened&&k.minor==Spec.NONE&&k.talent==Math.min(3,rank+1),
                "talent upgrade capped at three");
        else check(!k.awakened&&k.minor==choice&&k.talent==rank,"minor does not awaken");
        for(int room=12;room<Arena.COUNT;room+=3)check(!k.offerSpec(room,rng),"final choice is permanent");
        k.offer=second;
        check(k.pickSpec((finalSlot+1)%3)==Spec.NONE,"cannot awaken and cross-train");
    }
    static void returning(){
        var rng=new Random(81);
        var data=new RaidTest.Data();
        // A 0.15 run has learned spells and two equipped slots but no specialization fields.
        data.m_128405_("path",Discipline.NATURE.ordinal());data.m_128405_("talent",2);
        data.m_128405_("learned",Skill.POISON.bit()|Skill.ICE.bit()|Skill.BLOOM.bit()|Skill.SHOCK.bit());
        data.m_128405_("skill",Skill.ICE.ordinal());data.m_128405_("reserve",Skill.BLOOM.ordinal()+1);
        data.m_128405_("skillAuto",1);data.m_128405_("studyRooms",1|(1<<6));
        data.m_128405_("runes",13);data.m_128405_("formations",37);
        var k=new Kit(data);
        check(k.major==Spec.NONE&&k.minor==Spec.NONE&&!k.awakened&&k.specRooms==0,"legacy defaults");
        check(k.offerSpec(15,rng)&&k.pickSpec(1)!=Spec.NONE,"late primary offer");
        k=new Kit(data);
        check(k.automatic&&k.skill==Skill.ICE&&k.reserve==Skill.BLOOM&&k.runes==13&&k.formations==37&&
                k.studyRooms==(1|(1<<6))&&(k.learned&k.major.spell.bit())!=0,"existing build untouched");
        check(!k.offerSpec(12,rng)&&!k.offerSpec(15,rng)&&k.offerSpec(18,rng),"one catch-up per later hall");
        check(k.pickSpec(0)==k.major&&new Kit(data).talent==3,"awaken next hall");

        var old=new RaidTest.Data();
        old.m_128405_("skill",Skill.HEAL.ordinal());
        k=new Kit(old);
        check(k.offerPath()&&k.pickPath(3)==Discipline.ICE&&k.offerSpec(12,rng),"pre-path save");
        check(k.pickSpec(0)!=Spec.NONE&&!k.offerSpec(12,rng)&&k.offerSpec(15,rng)&&k.pickSpec(2)!=Spec.NONE,
                "two legacy unlocks");
        k=new Kit(old);
        check(k.skill==Skill.HEAL&&k.reserve==null&&!k.automatic&&
                k.learned==(Skill.NATIVE_MASK|k.major.spell.bit()|k.minor.spell.bit()),"healing stays manual");
    }
    static void preference(){
        var rng=new Random(202);
        var k=new Kit(null);
        k.offerPath();k.pickPath(0);
        k.reserve=Skill.ICE;k.learned|=Skill.ICE.bit();
        k.formations=Spec.RIME.partner.raise(0);
        check(k.offerSpec(3,rng)&&k.pickSpec(0)==Spec.BRAND&&k.reserve==Skill.ICE,"preserve equipped school");
        check(k.offerSpec(12,rng)&&Spec.card(k.offer,1)==Spec.RIME,"favor the equipped school and its partner");
    }
    static void malformed(){
        var data=new RaidTest.Data();var k=new Kit(data);
        k.offerPath();k.pickPath(0);
        for(int hand:new int[]{
                Spec.preview(3,Spec.BRAND,Spec.RIFT,Spec.NONE),
                Spec.preview(3,Spec.BRAND,Spec.BRAND,Spec.NONE),
                Spec.preview(3,Spec.BRAND,Spec.PYRE,Spec.NONE)|(15<<8),
                Spec.preview(3,Spec.BRAND,Spec.PYRE,Spec.HAIL)}){
            k.offer=hand;check(k.pickSpec(0)==Spec.NONE&&k.major==Spec.NONE,"invalid main choices");
        }
        k.offer=Spec.preview(3,Spec.BRAND,Spec.PYRE,Spec.NONE);
        check(k.pickSpec(0)==Spec.BRAND,"valid fire pair");
        for(int hand:new int[]{
                Spec.preview(12,Spec.PYRE,Spec.ORBIT,Spec.GROVE),
                Spec.preview(12,Spec.BRAND,Spec.PYRE,Spec.GROVE),
                Spec.preview(12,Spec.BRAND,Spec.RIFT,Spec.ORBIT),
                Spec.preview(12,Spec.BRAND,Spec.RIFT,Spec.RIFT)}){
            k.offer=hand;
            check(k.pickSpec(0)==Spec.NONE&&k.pickSpec(1)==Spec.NONE&&!k.awakened&&k.minor==Spec.NONE,
                    "invalid secondary choices");
            k.save();check(new Kit(data).offer==0,"bad pending hand cannot trap player");
        }
        data.m_128405_("major",Spec.GROVE.ordinal());data.m_128405_("minor",Spec.HAIL.ordinal());
        data.m_128405_("learned",Skill.ALL);
        data.m_128405_("awakened",1);k=new Kit(data);
        check(k.major==Spec.NONE&&k.minor==Spec.NONE&&!k.awakened,"reject foreign major in save");
        check((k.learned&Skill.SPEC_MASK)==0&&k.reserve==null,"reject unowned exclusive spells");
    }
    public static void main(String[] args){
        catalog();
        for(int path=0;path<4;path++)for(int branch=0;branch<2;branch++)
            for(int slot=0;slot<3;slot++)for(int rank=1;rank<=3;rank++)progression(path,branch,slot,rank);
        returning();preference();malformed();
        System.out.println("Pass: 72 specialization paths, awakening cap, cross-training, exclusive spells, "+
                "old saves, catch-up, pending choices, rejected stale and malformed offers.");
    }
}
