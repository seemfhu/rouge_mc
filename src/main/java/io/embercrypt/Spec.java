package io.embercrypt;

import java.util.ArrayList;
import java.util.random.RandomGenerator;

/** Append-only save IDs. A major and a second school, or one awakened major. */
public enum Spec {
    NONE(Discipline.NONE,Skill.SHOCK,"","",1,"","","",Formation.STAR,RelicSet.FORGE),
    BRAND(Discipline.FIRE,Skill.BRAND,"烬刃剑豪","近战命中",3,"近身爆炎矢","追加三道追踪火箭","爆炸半径加一格",Formation.SLASH,RelicSet.FORGE),
    PYRE(Discipline.FIRE,Skill.PYRE,"焚天术士","法术命中",2,"双火箭追击","天降两支爆炎矢","火箭追踪目标",Formation.LANCE,RelicSet.STORM),
    RIFT(Discipline.ENDER,Skill.RIFT,"裂隙猎手","普攻命中",3,"两侧追踪魔箭","召唤裂隙双骷髅","多射一支魔箭",Formation.HUNT,RelicSet.WIND),
    ORBIT(Discipline.ENDER,Skill.ORBIT,"星蚀先知","双槽联动",1,"天降巨型彗星","联动冷却减至两秒","追加三枚星箭",Formation.STAR,RelicSet.GOLD),
    THORN(Discipline.NATURE,Skill.THORN,"荆棘游侠","普攻命中",3,"毒箭分击三个目标","再射两支追踪毒箭","额外回复一点",Formation.RAIN,RelicSet.WIND),
    GROVE(Discipline.NATURE,Skill.GROVE,"灵木祭司","法术命中",3,"回两点血并射双箭","追加三向毒箭合围","额外回复一点",Formation.DAWN,RelicSet.BLOOM),
    RIME(Discipline.ICE,Skill.RIME,"霜刃先锋","近战命中",2,"冰锥三面合围","追加一记落冰","多射两枚冰锥",Formation.NEEDLE,RelicSet.FORGE),
    HAIL(Discipline.ICE,Skill.HAIL,"暴雪使者","法术命中",2,"目标头顶降下悬冰","追加六枚旋转冰锥","追加两枚冰锥",Formation.WINGS,RelicSet.STORM);

    public final Discipline path;
    public final Skill spell;
    public final String title,trigger,effect,upgrade,bonus;
    public final int goal;
    public final Formation partner;
    public final RelicSet set;
    Spec(Discipline path,Skill spell,String title,String trigger,int goal,String effect,String upgrade,String bonus,
            Formation partner,RelicSet set){
        this.path=path;this.spell=spell;this.title=title;this.trigger=trigger;this.goal=goal;
        this.effect=effect;this.upgrade=upgrade;this.bonus=bonus;this.partner=partner;this.set=set;
    }
    private static final Spec[] ALL=values();
    public static Spec read(int ordinal){return ordinal>=0&&ordinal<ALL.length?ALL[ordinal]:NONE;}
    public static Spec of(Skill skill){
        if(skill==null||!skill.exclusive())return NONE;
        return read(1+skill.ordinal()-Skill.BRAND.ordinal());
    }
    public boolean aligned(int formations,int relics){
        return this!=NONE&&(partner.rank(formations)>0||set.level(relics)>0);
    }

    // A saved hand includes the source hall. No client decides which specs a hand offers.
    private static final int TAG=0x04000000;
    public static boolean draft(int offer){return (offer&0xfffe0000)==TAG;}
    public static int room(int offer){return (offer>>>12)&31;}
    public static Spec card(int offer,int slot){
        return !draft(offer)||slot<0||slot>2?NONE:read((offer>>>(slot*4))&15);
    }
    public static int preview(int room,Spec first,Spec second,Spec third){
        return TAG|((room&31)<<12)|first.ordinal()|(second.ordinal()<<4)|(third.ordinal()<<8);
    }
    static int draw(int room,Kit k,RandomGenerator rng){
        if(k.path==Discipline.NONE||k.awakened||k.minor!=NONE)return 0;
        if(k.major==NONE){
            int id=2*k.path.ordinal();
            return preview(room,read(id-1),read(id),NONE);
        }
        var all=new ArrayList<Spec>();
        for(Spec s:ALL)if(s!=NONE&&s.path!=k.path)all.add(s);
        // Prefer equipped schools and already working synergies. Offer two different schools.
        Spec left=pick(all,k,rng);
        all.removeIf(s->s.path==left.path);
        return preview(room,k.major,left,pick(all,k,rng));
    }
    // On the branch immediately after specializing, offer the matching passive if still missing.
    // Keep the other two cards (including the fusion candidate) and all rerolls independent.
    static int favor(Kit k,int room,int cards){
        if(!Formation.draft(cards)||Formation.refreshed(cards)||room<1||Formation.room(cards)!=room||
                (k.specRooms&(1<<(room-1)))==0)return cards;
        Spec s=k.minor==NONE?k.major:k.minor;
        if(s==NONE||s.aligned(k.formations,k.relics))return cards;
        for(int slot=0;slot<3;slot++)if(Formation.card(cards,slot)==s.partner)return cards;
        return (cards&~0xf00)|((s.partner.ordinal()+1)<<8);
    }
    private static Spec pick(ArrayList<Spec> all,Kit k,RandomGenerator rng){
        int best=-1;
        var choices=new ArrayList<Spec>();
        for(Spec s:all){
            int score=s.aligned(k.formations,k.relics)?1:0;
            if(Discipline.school(k.skill)==s.path||Discipline.school(k.reserve)==s.path)score+=2;
            if(score>best){choices.clear();best=score;}
            if(score==best)choices.add(s);
        }
        return choices.get(rng.nextInt(choices.size()));
    }
}
