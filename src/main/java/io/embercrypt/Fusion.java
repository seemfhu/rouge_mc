package io.embercrypt;

import java.util.*;
import static io.embercrypt.Formation.*;
import static io.embercrypt.FormationEffects.Missile.*;

/** Derived from the eight saved ranks. Recipe ordinals never cross the wire or enter a save. */
public enum Fusion {
    TEMPEST("星雷天罚","双星坠落，雷链扫荡",STAR,RAIN,LANCE),
    GALE("雷刃风暴","交叉血刃，三枪落雷",RAIN,LANCE,SLASH),
    CAGE("赤电荆笼","四刺合围，雷球穿心",LANCE,SLASH,NEEDLE),
    MOON("血月轮舞","三刃回旋，凋灵追击",SLASH,NEEDLE,HUNT),
    TOMB("霜狱葬歌","四面冰封，凋灵轰击",NEEDLE,HUNT,WINGS),
    BOW("极昼光弓","三箭贯穿，双光追猎",HUNT,WINGS,DAWN),
    HALO("极光星环","三光环绕，双星坠落",WINGS,DAWN,STAR),
    CORONA("日冕箭阵","螺旋六箭，圣光收束",DAWN,STAR,RAIN),

    SKY("天幕","箭雨追加一颗彗星",RAIN,STAR,COMET,1),
    STORM("雷矢","雷枪引落两支箭",LANCE,RAIN,ARROW,2),
    THUNDER("惊雷","血刃追加连锁闪电",SLASH,LANCE,CHAIN,1),
    TIDE("红潮","血刺后追加血刃",NEEDLE,SLASH,BLADE,1),
    GRAVE("冥契","血刺追加凋灵之首",NEEDLE,HUNT,SKULL,1),
    FANG("寒猎","猎魂魔箭追加双冰锥",HUNT,WINGS,ICE,2),
    AURORA("极光","曳光齐射追加闪电球",DAWN,WINGS,ORB,1),
    LAMP("星灯","星落后曳光追击",STAR,DAWN,LIGHT,1),
    BOLT("雷陨","彗星伴随一柄天降雷枪",STAR,LANCE,LANCE_BOLT,1),
    REAP("斩雨","箭雨追加横扫血刃",RAIN,SLASH,BLADE,1),
    SPIKE("电棘","雷枪两侧齐射血刺",LANCE,NEEDLE,THORN,2),
    RETURN("归魂","血刃追加贯穿魔箭",SLASH,HUNT,SEEKER,1),
    NEEDLES("霜针","霜翼附加两枚血刺",WINGS,NEEDLE,THORN,2),
    CHASE("追光","猎魂魔箭追加曳光弹",HUNT,DAWN,LIGHT,1),
    HAIL("冰星","霜翼引落一颗彗星",WINGS,STAR,COMET,1),
    SUNSHOWER("晨雨","晨星引落两支箭",DAWN,RAIN,ARROW,2);

    public final String title,effect;
    public final List<Formation> parts;
    final FormationEffects.Missile bonus;
    final int count;
    Fusion(String title,String effect,Formation a,Formation b,Formation c){
        this.title=title;this.effect=effect;parts=List.of(a,b,c);bonus=null;count=0;
    }
    Fusion(String title,String effect,Formation trigger,Formation partner,FormationEffects.Missile bonus,int count){
        this.title=title;this.effect=effect;parts=List.of(trigger,partner);this.bonus=bonus;this.count=count;
    }
    public boolean triple(){return parts.size()==3;}
    public boolean contains(Formation f){return parts.contains(f);}
    public boolean active(int ranks){return missing(ranks)==0;}
    public int missing(int ranks){
        int count=0;
        for(Formation f:parts)if(f.rank(ranks)==0)count++;
        return count;
    }
    private static final EnumMap<Formation,List<Fusion>> INDEX=new EnumMap<>(Formation.class);
    static final List<Fusion> TRIPLES=Arrays.stream(values()).filter(Fusion::triple).toList();
    static {
        for(Formation f:Formation.values())
            INDEX.put(f,Arrays.stream(values()).filter(x->x.contains(f)).toList());
    }
    public static List<Fusion> forStar(Formation f){return INDEX.get(f);}
    public static List<Fusion> unlockedBy(Formation f,int ranks){
        if(f.rank(ranks)!=0)return List.of();
        return forStar(f).stream().filter(x->x.missing(ranks)==1).toList();
    }
}
