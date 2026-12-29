package io.embercrypt;

import java.util.ArrayList;
import java.util.random.RandomGenerator;

/** Adjacent entries are a constellation. Save order, two bits per formation. */
public enum Formation {
    STAR("星海落瀑","攻击技能命中","彗星","颗","彗星从目标上方落下，造成范围伤害。间隔 2 秒。",0xffceb2ff,40,Pair.SKY),
    RAIN("万箭齐发","每 2 次自动普攻","落箭","支","普攻命中两次，在目标头顶依次落箭。",0xff97dbff,41,Pair.SKY),
    LANCE("雷鸣长枪","自动锁定远敌","间隔","秒","有敌人进入视野时，向最远的守卫投掷雷枪。",0xff6adfff,42,Pair.THUNDER),
    SLASH("踏影血刃","闪避后","血刃","道","闪避后向近敌斩出贯穿血刃，优先分击不同目标。",0xffff8f95,43,Pair.THUNDER),
    NEEDLE("猩红之刺","每 3 次自动普攻","血刺","枚","普攻命中三次，血刺从肩侧交错射向目标。",0xffff6f95,44,Pair.GRAVE),
    HUNT("猎魂魔箭","击杀守卫","魔箭","支","从阵亡处向存活的守卫发射魔箭。间隔半秒。",0xffc39aff,45,Pair.GRAVE),
    WINGS("霜翼齐射","释放攻击技能","冰锥","枚","冰锥从两翼交叉飞向目标。间隔 2 秒。",0xff77effe,46,Pair.AURORA),
    DAWN("晨星巡游","每 4 秒","曳光弹","枚","从肩头升起曳光弹，优先追踪生命最低的敌人。",0xffffd67e,47,Pair.AURORA);

    public final String title,trigger,detail,pairName,pairEffect;
    public final int color,icon;
    private final String effect,unit;
    private static final Formation[] ALL=values();
    public static final int MASK=0xffff;
    private enum Pair {
        SKY("天幕","箭雨额外落下 1 颗彗星"),
        THUNDER("惊雷","闪避追加 1 道连锁闪电"),
        GRAVE("冥契","血刺齐射追加凋灵之首"),
        AURORA("极光","曳光齐射追加闪电球");
        final String title,effect;
        Pair(String title,String effect){this.title=title;this.effect=effect;}
    }
    Formation(String name,String trigger,String effect,String unit,String detail,int color,int icon,Pair link){
        title=name;this.trigger=trigger;this.effect=effect;this.unit=unit;this.detail=detail;
        this.color=color;this.icon=icon;this.pairName=link.title;this.pairEffect=link.effect;
    }
    public Formation partner(){return ALL[ordinal()^1];}
    public int rank(int ranks){return (ranks>>>(2*ordinal()))&3;}
    public boolean linked(int ranks){return rank(ranks)>0&&partner().rank(ranks)>0;}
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
        var pool=new ArrayList<Formation>();
        for(var f:ALL)if(f.rank(ranks)<3)pool.add(f);
        if(pool.size()<3)return 0;
        int result=TAG|(room<<12)|(previous==0?0:AGAIN);
        for(int slot=0;slot<3;slot++){
            var preferred=new ArrayList<Formation>();
            var fresh=new ArrayList<Formation>();
            for(var f:pool){
                if(f==card(previous,0)||f==card(previous,1)||f==card(previous,2))continue;
                fresh.add(f);
                // A passive starter, then choices to deepen or complete an existing build.
                if(slot==0&&(ranks==0?f==LANCE||f==DAWN:f.rank(ranks)>0)
                   ||slot==1&&f.rank(ranks)==0&&f.partner().rank(ranks)>0)preferred.add(f);
            }
            var choices=!preferred.isEmpty()?preferred:!fresh.isEmpty()?fresh:pool;
            Formation f=choices.get(rng.nextInt(choices.size()));
            pool.remove(f);
            result|=(1+f.ordinal())<<(slot*4);
        }
        return result;
    }
}
