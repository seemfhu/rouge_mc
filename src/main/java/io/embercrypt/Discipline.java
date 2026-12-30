package io.embercrypt;

/** One talent per run. Links depend on the two equipped spells, regardless of the starting path. */
public enum Discipline {
    NONE("未选",0xff8993a5,Skill.SHOCK,Skill.SHOCK,"","","",3),
    FIRE("火焰",0xffff9555,Skill.FIRE,Skill.FLARE,"火焰斩击","剑击两次，挥出扇形火斩","剑击",23),
    ENDER("末影",0xffc1a0ff,Skill.ARCANE,Skill.COMET,"星轨追猎","法术命中，侧翼射出追踪箭","追踪",40),
    NATURE("自然",0xff80eaa5,Skill.POISON,Skill.BLOOM,"荆棘回生","三次法术命中，回血并射毒箭","回复",2),
    ICE("寒冰",0xff7beaff,Skill.ICE,Skill.GLACIER,"碎冰齐射","普攻命中三次，冰锥合围","冰锥",46);

    public final String title,talent,detail,tag;
    public final int color,icon;
    public final Skill starter,signature;
    Discipline(String title,int color,Skill starter,Skill signature,String talent,String detail,String tag,int icon){
        this.title=title;this.color=color;this.starter=starter;this.signature=signature;
        this.talent=talent;this.detail=detail;this.tag=tag;this.icon=icon;
    }
    public static Discipline at(int slot){
        return switch(slot){case 0->FIRE;case 1->ENDER;case 2->NATURE;case 3->ICE;default->NONE;};
    }
    public String rankText(int level){
        int n=Math.max(1,Math.min(3,level));
        return switch(this){
            case FIRE -> "火斩 "+(4+n*2)+" 点 · "+(3+n)+" 格";
            case ENDER -> "追踪魔箭 "+n+" 支";
            case NATURE -> "回复 "+n+" 点 · 毒箭 "+n+" 支";
            case ICE -> "冰锥 "+(n+1)+" 枚";
            default -> "";
        };
    }
    public Doctrine doctrine(){
        return switch(this){
            case FIRE,ICE -> Doctrine.MIGHT;
            case ENDER -> Doctrine.HAWK;
            case NATURE -> Doctrine.BLOOD;
            default -> Doctrine.NONE;
        };
    }
    static Discipline school(Skill s){
        if(s==null)return NONE;
        return switch(s){
            case FIRE,FLARE,BRAND,PYRE -> FIRE;
            case ARCANE,COMET,RIFT,ORBIT -> ENDER;
            case POISON,BLOOM,THORN,GROVE -> NATURE;
            case ICE,GLACIER,RIME,HAIL -> ICE;
            default -> NONE;
        };
    }
    public enum Link {
        NONE(""), INFERNO("烈焰 · 双火矢追击"), VOID("星坠 · 追加大彗星"),
        GARDEN("繁生 · 毒箭环射并回血"), WINTER("冻土 · 追加落冰"),
        NOVA("焰星 · 追踪爆炎矢"), SPORES("火种 · 四面毒箭"), MELT("融霜 · 冰火交击"),
        SEED("星芽 · 追踪毒箭"), HAIL("冰星 · 彗星与冰锥"), BRIAR("霜棘 · 冰锥毒箭合围"),
        STORM("引雷 · 追加连锁闪电");
        public final String label;
        Link(String label){this.label=label;}
    }
    static Link pair(Skill a,Skill b){
        if(a==null||b==null||a==b||a==Skill.HEAL||b==Skill.HEAL)return Link.NONE;
        if(a==Skill.CHAIN||b==Skill.CHAIN||a==Skill.LIGHTNING||b==Skill.LIGHTNING)return Link.STORM;
        var x=school(a);var y=school(b);
        if(x==NONE||y==NONE)return Link.NONE;
        if(x.ordinal()>y.ordinal()){var t=x;x=y;y=t;}
        return switch(x){
            case FIRE -> y==FIRE?Link.INFERNO:y==ENDER?Link.NOVA:y==NATURE?Link.SPORES:Link.MELT;
            case ENDER -> y==ENDER?Link.VOID:y==NATURE?Link.SEED:Link.HAIL;
            case NATURE -> y==NATURE?Link.GARDEN:Link.BRIAR;
            case ICE -> Link.WINTER;
            default -> Link.NONE;
        };
    }
    public static String link(Skill a,Skill b){return pair(a,b).label;}
}
