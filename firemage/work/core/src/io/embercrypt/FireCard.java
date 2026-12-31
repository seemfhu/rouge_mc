package io.embercrypt;

/** Stable save IDs. The five talent slots change names, never ranks, at the forge. */
public final class FireCard {
    private FireCard(){}
    static final int COUNT=21;
    public static boolean market(int tier,int node){
        return tier>=0&&tier<=2&&(node==6||node==tier+1)||tier==3&&node==3;
    }
    static final int MASTERY=30, REFORGE=20, AWAKEN=60;
    private static final String[] FORM={"火焰箭","烈焰弹幕","爆裂火球","烈焰吐息","焚天箭雨"};
    private static final String[] EVOLVED={"火焰箭","赤焰风暴","熔核爆破","焚世龙息","天火降临"};
    private static final String[] SHARED={"月瞳","碎晶","生息","回春","法力之井","魔力潮汐","法术精研","回响","迅咏",
        "","","","","","引雷","焰涌","引燃","焚地","灼烧","高温","怒火中烧"};
    private static final String[][] TALENTS={
        {"","","","",""},
        {"双重火舌","炽热加速","火种追猎","分裂火种","灼热回流"},
        {"巨型火球","二次爆破","熔岩核心","烈焰余烬","过度蓄能"},
        {"扩散喷射","高压火流","炙烤","熔甲","地狱火径"},
        {"密集降雨","天火追随","爆裂箭头","焚土","双重天幕"}
    };
    public static int cap(int id){return id>=20?1:id==3||id>=9?3:5;}
    public static boolean resonance(int id){return id>=14&&id<=19;}
    static int valid(int f){return f>0&&f<=4?f:0;}
    public static String form(int f,boolean awake){return (awake?EVOLVED:FORM)[valid(f)];}
    public static String name(int f,int id){
        if(id==21)return form(f,true);
        if(id<0||id>=COUNT)return "";
        return id>=9&&id<=13?TALENTS[valid(f)][id-9]:SHARED[id];
    }
    public static String tags(int f,int id){
        if(id<4)return id==3?"通用 · 恢复":"通用 · 属性";
        if(id<9)return "法术 · 属性";
        if(id<14)return "火法 · "+form(f,false);
        return switch(id){
            case 14 -> "共鸣 · 雷法 · 连锁";
            case 15 -> "共鸣 · 火法 · 熔甲";
            case 16 -> "共鸣 · 火法 · 爆破";
            case 17,18 -> "共鸣 · 火法 · 持续";
            case 19 -> "共鸣 · 火法 · 易伤";
            case 20 -> "联动 · 觉醒 · 月瞳Ⅴ";
            default -> "火法 · 觉醒";
        };
    }
    public static String basic(int f){return FireText.basic(f);}
    public static String desc(int f,int id,int rank){
        int n=Math.max(1,Math.min(rank,cap(id)));
        return switch(id){
            case 0 -> "所有伤害的暴击率 +"+(8*n)+"%";
            case 1 -> "所有伤害的暴击伤害 +"+(25*n)+"%";
            case 2 -> "生命上限 +"+(4*n);
            case 3 -> rank>3?"立即回满生命，不再提升等级":"击杀回复 "+n+" 点生命。满级后再次选择立即回满生命";
            case 4 -> "法力上限 +"+(20*n);
            case 5 -> "每秒额外回复 "+(2*n)+" 点法力";
            case 6 -> "通用法术强度 +"+(12*n)+"%";
            case 7 -> "共鸣冷却缩减 +"+(6*n)+"%，仅影响共鸣";
            case 8 -> "咏唱速度 +"+(10*n)+"%。缩短火球蓄力，持续施法耗蓝÷咏唱倍率";
            default -> FireText.desc(f,id,n);
        };
    }
}
