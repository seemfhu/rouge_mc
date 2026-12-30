package io.embercrypt;

import java.util.ArrayList;
import java.util.random.RandomGenerator;

/** One-time run rules. Offers carry their room to reject stale picks. */
public enum Sigil {
    PRISM("七彩棱镜","分裂目标 +1","威力升至 75%","主动和被动弹体多打一个目标，强化所有分裂。",0xff7beaff,16),
    MIRROR("双生镜","多重施法 +1","免额外法力","与多重施法叠加，追加攻击不会再次追加。",0xffcc9dff,18),
    ARC("逐雷环","连锁跳数 +1","每跳可达 8 格","与连锁释放叠加，攻击会寻找尚未命中的敌人。",0xff7ce6bc,17),
    STAR("双星共鸣","两次命中引爆","范围升至 5 格","主动命中两次，引爆 60%，共鸣每级再加 30%。",0xffffcb75,19),
    HUNTER("猎手烙印","普攻命中三次","8 至 14 点雷爆","目标 4 格内引爆，法术加成每级加 1，最多加 6。",0xffff9a61,28),
    ASH("余烬葬礼","击杀时爆炸","可连续引爆","波及 4 格内可见守卫，首层造成 8 点，每层加 1 点。",0xffff7c86,23),
    GALE("风行雷步","闪避落点引雷","闪避冷却-20%","落点 4 格内打出 10 点，法术加成每级加 1，最多加 6。",0xff72dfff,29),
    MINT("金辉冠冕","每存 30 金币","法术等级 +1","最多加三级，主动与被动均有效。消费后重新计算。",0xffffd461,22);

    public final String title,first,second,description;
    public final int color,icon;
    Sigil(String t,String a,String b,String d,int c,int i){title=t;first=a;second=b;description=d;color=c;icon=i;}
    public boolean owned(int mask){return (mask&(1<<ordinal()))!=0;}
    public static final int MASK=255, SCAR=256;
    private static final int TAG=0x40000000, BLOOD=1<<17;
    public static boolean draft(int offer){return (offer&0xfffc0000)==TAG;}
    public static boolean sacrifice(int offer){return draft(offer)&&(offer&BLOOD)!=0;}
    public static Sigil card(int offer,int slot){
        if(!draft(offer)||slot<0||slot>2)return null;
        int i=((offer>>>(slot*4))&15)-1;
        return i>=0&&i<values().length?values()[i]:null;
    }
    static int draw(int room,int mask,boolean blood,RandomGenerator rng){
        return draw(room,mask,blood,null,rng);
    }
    static int draw(int room,Kit k,boolean blood,RandomGenerator rng){
        return draw(room,k.sigils,blood,k,rng);
    }
    float power(Kit k){
        return switch(this){
            case HUNTER -> 8+Math.min(6,k.rankBonus());
            case GALE -> 10+Math.min(6,k.rankBonus());
            default -> throw new IllegalStateException("Not a lightning seal");
        };
    }
    public boolean supports(VaultNet.Frame f){
        return supports(f.runes(),f.relics(),f.formations(),f.coins(),f.skills().skill(),f.skills().reserve(),
                f.stats().weapon().enabled()&&!f.stats().emptyBow());
    }
    private boolean supports(int runes,int relics,int formations,int gold,Skill skill,Skill reserve,boolean armed){
        return switch(this){
            case PRISM -> Rune.SPLIT.rank(runes)>0;
            case MIRROR -> Rune.ECHO.rank(runes)>0;
            case ARC -> Rune.CHAIN.rank(runes)>0||skill==Skill.CHAIN||reserve==Skill.CHAIN;
            case STAR -> Rune.RESONANCE.rank(runes)>0;
            case HUNTER -> armed&&(Relics.CORE.owned(relics)||RelicSet.FORGE.level(relics)>0);
            case ASH -> Formation.HUNT.rank(formations)>0;
            case GALE -> Relics.STEP.owned(relics)||RelicSet.WIND.level(relics)>0;
            case MINT -> gold>=60&&RelicSet.GOLD.level(relics)>0;
        };
    }
    private static int draw(int room,int mask,boolean blood,Kit k,RandomGenerator rng){
        var pool=new ArrayList<Sigil>();
        for(var s:values())if(!s.owned(mask))pool.add(s);
        if(pool.size()<3)return 0;
        if(k!=null&&pool.size()>3&&!k.canStrike)pool.remove(HUNTER);
        int cards=TAG|(room<<12)|(blood?BLOOD:0);
        for(int slot=0;slot<3;slot++){
            var choices=new ArrayList<Sigil>();
            if(k!=null&&slot==0){
                for(var s:pool)if(s.supports(k.runes,k.relics,k.formations,k.gold,k.skill,k.reserve,k.canStrike))choices.add(s);
            }else if(k!=null&&slot==1){
                // Always leave room for a choice from the other family.
                boolean spell=card(cards,0).ordinal()<=STAR.ordinal();
                for(var s:pool)if((s.ordinal()<=STAR.ordinal())!=spell)choices.add(s);
            }
            if(choices.isEmpty())choices=pool;
            var s=choices.get(rng.nextInt(choices.size()));
            pool.remove(s);
            cards|=(1+s.ordinal())<<(4*slot);
        }
        return cards;
    }
}
