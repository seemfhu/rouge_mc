package io.embercrypt;

import java.util.*;
import java.util.random.RandomGenerator;

/** Two bits per rank. Keep ordinals stable for saves. A draft has its own tag and room ID. */
public enum Rune {
    SPLIT("法术分裂","分裂攻击","额外目标","名",0xffffa25a, 0x22141408141422L),
    CHAIN("连锁释放","命中后跳转","最多连锁","次",0xff65ebdc,0x04182c081a0c10L),
    ECHO("多重施法","每隔 0.6 秒","追加施放","次",0xffbba0ff,0x24120912091224L),
    RESONANCE("元素共鸣","换招2·同招3","基础共鸣","%",0xff81ccff,0x082a1c7f1c2a08L),
    MASTERY("法术精研","主动与被动","法术等级 +","",0xffffd468,0x081c2a4908081cL),
    SIPHON("汲取生命","主动命中回血","每秒最多","点",0xffff819d,0x081c3e7f3f1e0cL);
    public final String title,detail;
    public final int color;
    public final long icon;
    private final String effect,unit;
    Rune(String title,String detail,String effect,String unit,int color,long icon){
        this.title=title;this.detail=detail;this.effect=effect;this.unit=unit;this.color=color;this.icon=icon;
    }
    public int rank(int ranks){return (ranks>>>(ordinal()*2))&3;}
    int raise(int ranks){return rank(ranks)<3?ranks+(1<<(ordinal()*2)):ranks;}
    public String benefit(int level){return effect+(this==RESONANCE?30+30*level:level)+unit;}
    public String hint(){
        return switch(this){
            case SPLIT -> "每级多打 1 名敌人。被动也能分裂，威力 55%";
            case CHAIN -> "每跳 6 格，威力 60%。被动也能连锁，不折返";
            case ECHO -> "追加威力 45%，免法力。被动也能多重施法";
            case RESONANCE -> "8 秒内连击引爆 4 格，双星额外加 30%";
            case MASTERY -> "提升地牢弹体威力和铁魔法基础等级";
            case SIPHON -> "双槽共享 1 秒间隔，治疗与追加攻击除外";
        };
    }

    private static final int TAG=0x20000000, AGAIN=0x10000;
    // The old four-bit room field overlaps the reroll flag above room 15.
    private static final int HIGH=0x20000;
    public static boolean draft(int offer){return (offer&0xfffc0000)==TAG;}
    static int room(int offer){return ((offer>>>12)&15)|((offer&HIGH)!=0?16:0);}
    public static boolean refreshed(int offer){return (offer&AGAIN)!=0;}
    public static Rune card(int offer,int slot){
        if(!draft(offer)||slot<0||slot>=3)return null;
        int value=(offer>>>(4*slot))&15;
        return value>=1&&value<=values().length?values()[value-1]:null;
    }
    static int draw(int room,int ranks,int previous,RandomGenerator rng){
        return draw(room,ranks,previous,null,rng);
    }
    static int draw(int room,Kit k,int previous,RandomGenerator rng){
        return draw(room,k.runes,previous,k,rng);
    }
    public boolean supports(int sigils,Skill skill,Skill reserve){
        return switch(this){
            case SPLIT -> Sigil.PRISM.owned(sigils);
            case CHAIN -> Sigil.ARC.owned(sigils)||skill==Skill.CHAIN||reserve==Skill.CHAIN;
            case ECHO -> Sigil.MIRROR.owned(sigils);
            case RESONANCE -> Sigil.STAR.owned(sigils);
            default -> false;
        };
    }
    private static int draw(int room,int ranks,int previous,Kit kit,RandomGenerator rng){
        var pool=new ArrayList<Rune>();
        for(var rune:values())if(rune.rank(ranks)<3)pool.add(rune);
        if(pool.size()<3)return 0;
        int result=TAG|((room&15)<<12)|(room>=16?HIGH:0)|(previous==0?0:AGAIN);
        // Prefer unseen cards on a reroll. The opening draft always offers a change of play.
        for(int i=0;i<3;i++){
            var candidates=new ArrayList<Rune>();
            for(Rune r:pool){
                if(previous!=0){
                    if(r!=card(previous,0)&&r!=card(previous,1)&&r!=card(previous,2))candidates.add(r);
                }else if(i==0&&r.ordinal()<=RESONANCE.ordinal())candidates.add(r);
                else if(i==1&&kit!=null&&(r==MASTERY||r==SIPHON))candidates.add(r);
            }
            // A matched seal improves a spell, but never consumes the sustain or wild slot.
            if(i==0&&kit!=null&&previous==0&&candidates.stream().anyMatch(r->r.supports(kit.sigils,kit.skill,kit.reserve)))
                candidates.removeIf(r->!r.supports(kit.sigils,kit.skill,kit.reserve));
            if(candidates.isEmpty())candidates=pool;
            Rune chosen=candidates.get(rng.nextInt(candidates.size()));
            pool.remove(chosen);
            result|=(chosen.ordinal()+1)<<(4*i);
        }
        return result;
    }
}
