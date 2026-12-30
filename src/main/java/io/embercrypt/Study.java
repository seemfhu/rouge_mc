package io.embercrypt;

import java.util.ArrayList;
import java.util.random.RandomGenerator;

/** Hall rewards. Keep these ordinals stable in pending offers saved across logins. */
public enum Study {
    TALENT(null), FIRE(Skill.FIRE), ICE(Skill.ICE), ARCANE(Skill.ARCANE),
    HEAL(Skill.HEAL), BLOOD(Skill.BLOOD), HOLY(Skill.HOLY), LIGHTNING(Skill.LIGHTNING),
    POISON(Skill.POISON), FLARE(Skill.FLARE), COMET(Skill.COMET),
    GLACIER(Skill.GLACIER), BLOOM(Skill.BLOOM), CHAIN(Skill.CHAIN);

    public final Skill skill;
    Study(Skill skill){this.skill=skill;}

    // Five bits of room identity keep identical hands from different halls distinct.
    private static final int TAG=0x08000000;
    private static final Study[] ALL=values();
    public static boolean draft(int offer){return (offer&0xfffe0000)==TAG;}
    public static int room(int offer){return (offer>>>12)&31;}
    public static Study card(int offer,int slot){
        if(!draft(offer)||slot<0||slot>2)return null;
        int id=((offer>>>(slot*4))&15)-1;
        return id>=0&&id<ALL.length?ALL[id]:null;
    }
    public static int preview(Study a,Study b,Study c){
        return TAG|(a.ordinal()+1)|((b.ordinal()+1)<<4)|((c.ordinal()+1)<<8);
    }

    static int draw(int room,Kit kit,int enabled,RandomGenerator rng){
        if(kit.reserve!=null||kit.skill==Skill.HEAL)return 0;
        boolean upgrade=kit.talent<3;
        int available=enabled&Skill.ALL&~Skill.SPEC_MASK&~kit.learned&~Skill.SHOCK.bit()&~Skill.HEAL.bit();
        if(Integer.bitCount(available)<(upgrade?2:3))return 0;
        var pool=new ArrayList<Study>();
        for(var card:ALL)if(card.skill!=null&&(available&card.skill.bit())!=0)pool.add(card);

        // Teach the starting pair first. Later hands favor a link with a currently equipped spell.
        boolean first=kit.studyRooms==0;
        var links=new ArrayList<Study>();
        Study lead=null;
        for(var card:pool){
            if(first&&card.skill==kit.path.signature)lead=card;
            if(Discipline.pair(kit.skill,card.skill)!=Discipline.Link.NONE||
                    Discipline.pair(kit.reserve,card.skill)!=Discipline.Link.NONE)links.add(card);
        }
        if(lead==null)lead=random(links.isEmpty()?pool:links,rng);
        pool.remove(lead);
        Study middle=upgrade?TALENT:pool.remove(rng.nextInt(pool.size()));
        if(first){
            var cross=new ArrayList<Study>();
            for(var card:pool){
                var other=Discipline.school(card.skill);
                if(other!=Discipline.NONE&&other!=kit.path)cross.add(card);
            }
            if(!cross.isEmpty())pool=cross;
        }
        return preview(lead,middle,random(pool,rng))|(room<<12);
    }
    private static Study random(ArrayList<Study> pool,RandomGenerator rng){
        return pool.get(rng.nextInt(pool.size()));
    }
}
