package io.embercrypt;

/** A default fighting style for the path. It may be changed between fights. */
public enum Doctrine {
    NONE("未选择","","",0xffa9bbcd),
    MIGHT("破军","普攻伤害 +20%","稳定强化每一击",0xffffad64),
    HAWK("鹰隼","暴击率 +20%","暴击倍率 +0.5",0xff80dbff),
    BLOOD("赤契","普攻吸血 10%","每击至多 1 颗心",0xffff789a);
    public final String title,detail,extra;
    public final int color;
    Doctrine(String t,String d,String e,int c){title=t;detail=d;extra=e;color=c;}
    static Doctrine from(int n){return n>0&&n<values().length?values()[n]:NONE;}
}
