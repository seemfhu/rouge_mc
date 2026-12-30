package io.embercrypt;

import java.util.List;
import io.embercrypt.Blessings.Card;
import static io.embercrypt.Blessings.Card.*;

/** Free pairs, derived on both sides from existing ranks. No new save or packet IDs. */
public enum Resonance {
    THUNDER_TIDE(SPARK,RING,"潮雷","余波化为雷环，向四周放电"),
    UNDERTOW(HASTE,RING,"回潮","余波 4 刻后原地再震半伤"),
    BLOOD_EDGE(HEAVY,LEECH,"血刃","重击向前释放猩红斩击"),
    BREAKER(SUNDER,SPARK,"裂霆","再击裂甲目标引雷，冷却 1 秒"),
    RETORT(SWEEP,RIPOSTE,"回身斩","回锋时横扫近敌并减速"),
    BLOOD_HUNT(FURY,REAP,"血猎","半血下或敌血低于三成时射血针"),
    LANCE(DRAW,CHARGE,"惊弦","蓄势箭同时射出闪电长矛"),
    FIREWORK(BLAST,SPARK,"雷火箭","每 3 击再落一支爆炎矢"),
    HUNTER(MARK,SPLIT,"追星","连中同一目标时追射魔法箭"),
    HIGH_ARC(SIGHT,VOLLEY,"天矢","七格外连珠时追加落箭"),
    STEAM(EMBER,RIME,"雾爆","冰火命中同敌，爆发并减速"),
    OVERLOAD(EMBER,CHAIN,"超载","火雷命中同敌，落下爆炎矢"),
    WHITEOUT(RIME,CHAIN,"霜雷","冰雷命中同敌，冰环定身小怪"),
    METEOR(ORBIT,BOUNCE,"星坠","共鸣时向附近敌人追加彗星"),
    GLINT(POWER,STAR,"辉星","每四次主弹命中追加曳光弹");

    public final Card first,second;
    public final String title,detail;
    Resonance(Card first,Card second,String title,String detail){
        this.first=first;this.second=second;this.title=title;this.detail=detail;
    }
    boolean active(Blessings b){return b.rank(first)>0&&b.rank(second)>0;}
    private static boolean has(List<Integer> ranks,Card c){
        return c.ordinal()<ranks.size()&&ranks.get(c.ordinal())>0;
    }
    public boolean active(List<Integer> ranks){return has(ranks,first)&&has(ranks,second);}
    public boolean involves(Card card){return card==first||card==second;}
    public boolean unlocks(List<Integer> ranks,Card pick){
        return involves(pick)&&!has(ranks,pick)&&has(ranks,pick==first?second:first);
    }
}
