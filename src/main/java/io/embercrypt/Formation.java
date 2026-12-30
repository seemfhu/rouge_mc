package io.embercrypt;

import java.util.ArrayList;
import java.util.random.RandomGenerator;

/** Stable save order, two bits per formation. Combinations are derived by Fusion. */
public enum Formation {
    STAR("星海落瀑","技能命中","彗星","颗","落下彗星，造成范围伤害",0xffceb2ff,40),
    RAIN("万箭齐发","普攻击中 2 次","落箭","支","从目标上方向下连射魔法箭",0xff97dbff,41),
    LANCE("雷鸣长枪","锁定最远敌人","间隔","秒","向远处守卫投掷雷枪",0xff6adfff,42),
    SLASH("流影血刃","优先分击近敌","血刃","道","斩出能贯穿敌群的血刃",0xffff8f95,43),
    NEEDLE("猩红之刺","普攻击中 3 次","血刺","枚","从两肩交替发射血刺",0xffff6f95,44),
    HUNT("猎魂魔箭","击杀守卫","魔箭","支","击杀时从阵亡处射出魔箭",0xffc39aff,45),
    WINGS("霜翼齐射","施放攻击技能","冰锥","枚","从两翼交叉射出冰锥",0xff77effe,46),
    DAWN("晨星巡游","锁定残血敌人","曳光弹","枚","发射追踪目标的曳光弹",0xffffd67e,47);

    public final String title,trigger,detail;
    public final int color,icon;
    private final String effect,unit;
    private static final Formation[] ALL=values();
    public static final int MASK=0xffff;
    Formation(String name,String trigger,String effect,String unit,String detail,int color,int icon){
        title=name;this.trigger=trigger;this.effect=effect;this.unit=unit;this.detail=detail;
        this.color=color;this.icon=icon;
    }
    public int rank(int ranks){return (ranks>>>(2*ordinal()))&3;}
    int raise(int ranks){return rank(ranks)<3?ranks+(1<<(2*ordinal())):ranks;}
    int amount(int rank){
        return switch(this){
            case LANCE -> 5-rank;
            case RAIN -> rank+2;
            case NEEDLE,WINGS -> rank+1;
            default -> rank;
        };
    }
    public String benefit(int rank){return effect+" "+amount(rank)+" "+unit;}

    /** Combat timer in server ticks. Triggered attacks and automatic casts share the last cast. */
    public int cooldown(int rank){
        return switch(this){
            case LANCE -> 20*amount(Math.max(1,rank));
            case RAIN,SLASH -> 60;
            case HUNT -> 100;
            default -> 80;
        };
    }
    public int minimum(int rank){
        return switch(this){
            case STAR,WINGS -> 40;
            case RAIN -> 20;
            case NEEDLE -> 30;
            case HUNT -> 10;
            default -> cooldown(rank);
        };
    }
    public boolean timed(){return this==LANCE||this==SLASH||this==DAWN;}
    public String interval(int rank){return cooldown(rank)/20+" 秒";}
    private static final int TAG=0x10000000, AGAIN=1<<17;
    public static boolean draft(int offer){return (offer&0xfffc0000)==TAG;}
    public static boolean refreshed(int offer){return draft(offer)&&(offer&AGAIN)!=0;}
    static int room(int offer){return (offer>>>12)&31;}
    public static Formation card(int offer,int slot){
        if(!draft(offer)||slot<0||slot>2)return null;
        int i=((offer>>>(slot*4))&15)-1;
        return i>=0&&i<ALL.length?ALL[i]:null;
    }
    static int draw(int room,int ranks,int previous,RandomGenerator rng){
        return draw(room,ranks,previous,rng,null,null);
    }
    // The first sluice suggests a spell. Reserve the middle slot for the ordinary fusion
    // search, and the final slot for an unaligned specialization. Rerolls use draw above.
    static int sluice(int room,Kit k,Formation route,RandomGenerator rng){
        Formation partner=null;
        for(Spec s:new Spec[]{k.minor,k.major}){
            if(s!=Spec.NONE&&s.partner!=route&&!s.aligned(k.formations,k.relics)){
                partner=s.partner;break;
            }
        }
        return draw(room,k.formations,0,rng,route,partner);
    }
    private static int draw(int room,int ranks,int previous,RandomGenerator rng,Formation route,Formation partner){
        var pool=new ArrayList<Formation>();
        for(var f:ALL)if(f.rank(ranks)<3)pool.add(f);
        if(pool.size()<3)return 0;
        int result=TAG|(room<<12)|(previous==0?0:AGAIN);
        if(partner!=null&&pool.remove(partner))result|=(1+partner.ordinal())<<8;
        if(route!=null&&pool.remove(route))result|=1+route.ordinal();
        for(int slot=0;slot<3;slot++){
            if(((result>>>(slot*4))&15)!=0)continue;
            var choices=new ArrayList<Formation>();
            int best=-1;
            for(var f:pool){
                boolean seen=f==card(previous,0)||f==card(previous,1)||f==card(previous,2);
                int score=seen?0:4;
                if(slot==0){
                    if(ranks==0?(f==LANCE||f==DAWN||f==SLASH):f.rank(ranks)>0)score+=2;
                }else if(slot==1){
                    var unlocks=Fusion.unlockedBy(f,ranks);
                    if(!unlocks.isEmpty())score+=unlocks.get(0).triple()?3:2;
                }else if(f.rank(ranks)==0)score++;
                if(score>best){choices.clear();best=score;}
                if(score==best)choices.add(f);
            }
            Formation f=choices.get(rng.nextInt(choices.size()));
            pool.remove(f);
            result|=(1+f.ordinal())<<(slot*4);
        }
        return result;
    }
}
