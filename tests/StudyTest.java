package io.embercrypt;

import java.util.EnumSet;
import java.util.Random;
import static io.embercrypt.CombatTest.check;

public class StudyTest {
    static Kit start(int slot,RaidTest.Data data){
        var rng=new Random(31);
        Kit k=new Kit(data);
        k.gold=40;k.automatic=true;
        check(!k.offerStudy(0,Skill.ALL,rng)&&k.pickPath(slot)==Discipline.NONE,"no path yet");
        check(k.offerStyle()&&!k.offerPath()&&k.chooseStyle(1),"existing choice gets priority");
        check(k.offerPath()&&!k.offerPath()&&!k.reroll(rng)&&k.gold==40,"path once, no reroll");
        k=new Kit(data);
        check(k.learned==0&&k.offer==VaultNet.PATH&&k.pickPath(-1)==Discipline.NONE&&
                k.pickPath(4)==Discipline.NONE,"pending path after reload");
        Discipline path=Discipline.at(slot);
        check(k.pickPath(slot)==path&&k.pickPath(slot)==Discipline.NONE&&!k.offerPath(),"path selected");
        k=new Kit(data);
        check(k.path==path&&k.skill==path.starter&&k.reserve==null&&k.automatic&&k.attuned,"starter and B");
        check(k.talent==1&&k.learned==(path.starter.bit()|Skill.SHOCK.bit()),"restricted opening loadout");
        return k;
    }
    static void halls(int slot,int enabled){
        var random=new Random(142+slot);
        var cross=EnumSet.noneOf(Skill.class);
        for(int run=0;run<32;run++){
            var data=new RaidTest.Data();
            Kit k=start(slot,data);
            check(!k.offerStudy(-3,enabled,random)&&!k.offerStudy(Arena.COUNT,enabled,random)&&
                    !k.offerStudy(1,enabled,random)&&!k.offerStudy(2,enabled,random),"hall only");
            for(int room=0;room<Arena.COUNT;room+=3){
                check(k.offerStudy(room,enabled,random),"study "+room);
                int hand=k.offer;
                k=new Kit(data);
                check(k.offer==hand&&Study.draft(hand)&&Study.room(hand)==room&&
                        !k.offerStudy(room,enabled,random)&&!k.reroll(random)&&k.gold==40,"stable hand");
                check(k.pickStudy(-1)==null&&k.pickStudy(3)==null&&k.pick(0)==null&&
                        k.pickRune(0)==null&&k.pickFormation(0)==null&&k.pickSigil(0)==null,"no other rewards");
                var cards=EnumSet.noneOf(Study.class);
                for(int i=0;i<3;i++){
                    Study card=Study.card(hand,i);
                    check(card!=null&&cards.add(card),"distinct choices");
                    if(card.skill!=null)check((enabled&~k.learned&card.skill.bit())!=0,"enabled and new");
                }
                check((Study.card(hand,1)==Study.TALENT)==(k.talent<3),"upgrade offered until capped");
                if(room==0){
                    check(Study.card(hand,0).skill==k.path.signature,"same school signature");
                    Skill last=Study.card(hand,2).skill;
                    cross.add(last);
                    check(Discipline.school(last)!=Discipline.NONE&&Discipline.school(last)!=k.path,"cross-school");
                }
                for(Skill s:Skill.values())if(!s.exclusive()&&(enabled&~k.learned&s.bit())!=0&&
                        Discipline.pair(k.skill,s)!=Discipline.Link.NONE){
                    check(Discipline.pair(k.skill,Study.card(hand,0).skill)!=Discipline.Link.NONE,"linked lead");
                    break;
                }
                int pick=room==0?0:k.talent<3?1:random.nextInt(3);
                Study card=Study.card(hand,pick);
                int learned=k.learned,talent=k.talent;
                check(k.pickStudy(pick)==card&&k.offer==0&&k.pickStudy(pick)==null,"one claim");
                k=new Kit(data);
                check(k.talent==talent+(card==Study.TALENT?1:0)&&
                        k.learned==(learned|(card.skill==null?0:card.skill.bit())),"claim persisted");
                check(k.skill==k.path.starter&&k.reserve==k.path.signature,"keep both equipped slots");
                check(!k.offerStudy(room,enabled,random),"no duplicate hall");
                k.offer=hand;
                check(k.pickStudy((pick+1)%3)==null,"old hand cannot claim a different card");
                k.offer=0;
            }
            check(k.talent==3&&Integer.bitCount(k.studyRooms)==Arena.TIERS,"eight halls, max talent");
        }
        check(cross.size()>1,"random cross-school choices");
    }
    static void limits(){
        var rng=new Random(66);
        Kit k=start(0,new RaidTest.Data());
        int enabled=Skill.HEAL.bit()|Skill.CHAIN.bit();
        check(!k.offerStudy(0,Skill.HEAL.bit(),rng)&&k.offer==0,"no incomplete hand");
        check(k.offerStudy(0,enabled,rng)&&k.pickStudy(2)==Study.HEAL&&k.reserve==null,"manual healing");
        k.skill=Skill.HEAL;
        check(k.offerStudy(3,enabled|Skill.ICE.bit(),rng)&&k.pickStudy(0)!=null&&k.reserve==null,
                "no reserve while healing");
        k.talent=3;k.offer=Study.preview(Study.TALENT,Study.FIRE,Study.HEAL)|(6<<12);
        check(k.pickStudy(0)==null&&k.pickStudy(1)==null&&k.pickStudy(2)==null,"capped or known");
        check(Study.card(VaultNet.PATH,0)==null&&Study.card(k.offer|15,0)==null,"reject invalid ids");
        int a=Study.preview(Study.FIRE,Study.ICE,Study.CHAIN);
        check(Study.room(a)==0&&Study.room(a|(18<<12))==18,"same cards in a later hall");
    }
    static void legacy(){
        var data=new RaidTest.Data();
        data.m_128405_("skill",Skill.BLOOD.ordinal());data.m_128405_("reserve",Skill.HOLY.ordinal()+1);
        data.m_128405_("skillAuto",1);data.m_128405_("formations",0x52);
        data.m_128405_("style",Doctrine.HAWK.ordinal());data.m_128405_("runes",23);
        data.m_128405_("offer",VaultNet.SHOP);
        Kit k=new Kit(data);
        check(!k.offerPath()&&k.trade(3,new Random(3))&&k.offerPath(),"preserve pending shop");
        k=new Kit(data);
        check(k.pickPath(2)==Discipline.NATURE,"new path on an old save");
        k=new Kit(data);
        check(k.skill==Skill.BLOOD&&k.reserve==Skill.HOLY&&k.automatic&&k.formations==0x52&&
                k.style==Doctrine.HAWK&&k.runes==23,"preserve existing build");
        check(k.learned==(Skill.NATIVE_MASK|Skill.POISON.bit()),"keep all legacy spell choices");
    }
    static void timers(){
        var data=new RaidTest.Data();
        Kit k=start(1,data);
        int a=Skill.ARCANE.ordinal(),b=Skill.COMET.ordinal();
        k.delays[a]=3;k.delays[b]=1;k.dash=2;k.shock=1;k.attack=1;k.save();
        k=new Kit(data);k.step();
        k=new Kit(data);
        check(k.delays[a]==2&&k.delays[b]==0&&k.shock==0&&k.attack==0&&k.dash==1,"independent timers");
        for(int i=0;i<5;i++)k.step();
        k=new Kit(data);
        check(k.delays[a]==0&&k.delays[b]==0&&k.dash==0,"cooldowns stop at zero");
    }
    public static void main(String[] args){
        var catalog=EnumSet.of(Skill.SHOCK);
        for(Study card:Study.values())if(card!=Study.TALENT)check(catalog.add(card.skill),"one card per skill");
        for(Spec spec:Spec.values())if(spec!=Spec.NONE){
            check(spec.spell.exclusive()&&Spec.of(spec.spell)==spec&&catalog.add(spec.spell),"one spell per specialization");
            check(Discipline.school(spec.spell)==spec.path,"exclusive school identity");
        }
        check(catalog.size()==Skill.values().length&&Study.values().length<=15,"full spell catalog and four-bit general hands");
        int fallback=Skill.SHOCK.bit();
        for(int i=0;i<4;i++)fallback|=Discipline.at(i).starter.bit();
        for(Skill s:Skill.values())if(s.direct())fallback|=s.bit();
        for(int i=0;i<4;i++){halls(i,Skill.ALL);halls(i,fallback);}
        limits();legacy();timers();
        System.out.println("Pass: four paths, 256 eight-floor runs with full and fallback spell pools, linked offers, "+
                "talent cap, two equipped slots, stale hands, legacy saves and cooldowns.");
    }
}
