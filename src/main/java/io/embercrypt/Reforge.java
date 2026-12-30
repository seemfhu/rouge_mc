package io.embercrypt;

import java.util.*;

/** An out-of-combat transaction. The server publishes three ids and rechecks the
 * current slots, candidate, battle state and unspent credit on commit. */
public final class Reforge {
    private Reforge(){}
    public static final int SPENT=-1;

    // No hand reroll by opening and closing the menu or moving between rooms.
    static int options(Kit k,int enabled,int origin){
        if(k.reforged)return SPENT;
        if(k.path==Discipline.NONE||k.reserve==null&&k.skill!=Skill.HEAL)return 0;
        int pool=(enabled&~Skill.SPEC_MASK)&~(k.skill.bit()|Skill.HEAL.bit()|Skill.SHOCK.bit());
        if(k.reserve!=null)pool&=~k.reserve.bit();
        int result=0;
        for(Spec s:new Spec[]{k.major,k.minor})
            if(s!=Spec.NONE&&s.spell!=k.skill&&s.spell!=k.reserve)result|=s.spell.bit();
        if(Integer.bitCount(result)<3&&(pool&k.path.signature.bit())!=0)
            result|=k.path.signature.bit();
        var rng=new Random(341873128712L*origin+53*k.skill.ordinal()+k.path.ordinal());
        while(Integer.bitCount(result)<3&&(pool&~result)!=0){
            int best=-1,chosen=0,count=0;
            for(Skill s:Skill.ORDER)if(((pool&~result)&s.bit())!=0){
                int score=((k.learned&s.bit())!=0?2:0)
                    +(Discipline.pair(k.skill,s)!=Discipline.Link.NONE?1:0)
                    +(Discipline.pair(k.reserve,s)!=Discipline.Link.NONE?1:0);
                if(score>best){best=score;count=0;}
                if(score==best&&rng.nextInt(++count)==0)chosen=s.bit();
            }
            result|=chosen;
        }
        return result;
    }
    public static Skill card(int options,int index){
        if(options<=0||index<0||index>=3)return null;
        for(int i=Skill.ORDER.size()-1;i>=0;i--){
            Skill s=Skill.ORDER.get(i);
            if((options&s.bit())!=0&&index--==0)return s;
        }
        return null;
    }
    public static int request(Skill primary,Skill reserve,boolean second,Skill replacement){
        return primary.ordinal()<<16|(reserve==null?0:reserve.ordinal()+1)<<8|
                (second?128:0)|replacement.ordinal();
    }
    static boolean apply(Kit k,int enabled,int origin,int argument){
        if(k.offer!=0||k.reforged)return false;
        boolean second=(argument&128)!=0;
        int id=argument&127;
        if(id>=Skill.ORDER.size()||second&&k.reserve==null)return false;
        Skill replacement=Skill.read(id);
        if(argument!=request(k.skill,k.reserve,second,replacement)||
                (options(k,enabled,origin)&replacement.bit())==0)return false;
        Skill prior=second?k.reserve:k.skill;
        if(second)k.reserve=replacement;
        else k.skill=replacement;
        // Learned also contains legacy knowledge and specialization recipes. Neither
        // grants a bypass around the two slots or another transaction.
        k.learned=(k.learned&~prior.bit())|replacement.bit();
        k.attuned=true;k.reforged=true;k.save();
        return true;
    }
}
