package io.embercrypt;

import java.util.StringJoiner;

/** IDs are saved and sent on the wire. IDs 5 and 8 are retired, never drawn. */
public final class FireCard {
    private FireCard(){}
    public static final int COUNT=33;
    public static final int[] BASE={0,1,2,3,4,6,7}, TALENTS={9,10,11,12,13,21},
        ECHOES={14,15,16,17,18,19,22,23}, MARKS={24,25,26,27,28}, GIFTS={20,29,30,31,32};
    public static boolean market(int tier,int node){
        return tier>=0&&tier<=2&&(node==6||node==tier+1)||tier==3&&node==3;
    }
    private static final String[] FORM={"火焰箭","烈焰风暴","爆裂火球","烈焰吐息","焚天箭雨"};
    private static final String[] BASE_NAME={"月瞳","碎晶","生息","回春","魔力源泉","","法术精研","时光流转"};
    private static final String[] RARE={"碎瞳","魔力循环","炽烈魔核","迅捷施法","生命虹吸","二重日蚀","熔炉之心","末日天幕","聚聚爆"};
    public static boolean talent(int id){return id>=9&&id<=13||id==21;}
    public static boolean gift(int id){return id==20||id>=29&&id<=32;}
    public static boolean mark(int id){return id>=24&&id<=28;}
    public static boolean base(int id){return id>=0&&id<=7&&id!=5;}
    public static boolean resonance(int id){return id>=14&&id<=19||id==22||id==23;}
    public static int timer(int id){return !resonance(id)?-1:id<20?id-14:id-16;}
    public static int cap(int id){
        if(base(id))return id==3?3:5;
        if(resonance(id))return 3;
        return talent(id)||gift(id)||mark(id)?1:0;
    }
    static int valid(int f){return f>0&&f<=4?f:0;}
    public static String form(int f,boolean ignored){return FORM[valid(f)];}
    public static String name(int f,int id){
        if(base(id))return BASE_NAME[id];
        if(talent(id)||resonance(id))return FireText.name(valid(f),id);
        return id==20?"怒火中烧":id>=24&&id<COUNT?RARE[id-24]:"";
    }
    public static boolean spell(int id){
        return id==4||id==6||id==7||talent(id)||resonance(id)&&id!=14||id==25||id==26||id==27||gift(id);
    }
    public static String tags(int f,int id){
        if(id<4)return id==3?"通用 · 恢复":"通用 · 属性";
        if(base(id))return "法术 · 属性";
        if(talent(id))return "专属 · 火法 · "+form(f,false);
        if(resonance(id))return switch(id){
            case 14->"共鸣 · 雷法 · 落雷";
            case 15->"共鸣 · 火法 · 熔甲";
            case 16->"共鸣 · 火法 · 爆破";
            case 17->"共鸣 · 火法 · 场地";
            case 18->"共鸣 · 火法 · 陨落";
            case 19->"共鸣 · 火法 · 近身";
            case 22->"共鸣 · 火法 · 牵引";
            default->"共鸣 · 火法 · 追踪";
        };
        if(mark(id))return id==26?"铭刻 · 火法":"铭刻 · "+(spell(id)?"法术":"通用");
        return "传说 · 火法 · 联动";
    }
    public static int price(int id){
        if(resonance(id))return 20;
        return id==24||id==28?20:mark(id)?25:0;
    }
    public static int forgePrice(int from,int to){
        if(to<1||to>4||to==from)return -1;
        if(to==3)return from==1?20:-1;
        return from==0?0:from==3&&to==1?5:30;
    }
    public static String basic(int f){return FireText.basic(f);}
    public static String desc(int f,int id,int rank){
        int n=Math.max(1,Math.min(rank,cap(id)));
        return switch(id){
            case 0 -> "所有伤害的暴击率 +"+(8*n)+"%";
            case 1 -> "所有伤害的暴击伤害 +"+(25*n)+"%";
            case 2 -> "生命上限 +"+(4*n);
            case 3 -> rank>3?"立即回满生命，不再提升等级":"击杀回复 "+n+" 点生命。满级后受伤可再选并回满";
            case 4 -> "法力上限 +"+(20*n)+"，每秒额外回蓝 "+(2*n);
            case 6 -> "通用法术强度 +"+(10*n)+"%";
            case 7 -> "咏速 +"+(8*n)+"%，冷缩 +"+(5*n)+"%。火焰箭受冷缩影响，持续施法更省蓝";
            case 20 -> "暴击率+20%，移速+25%，攻速+60%。失去追踪，弹幕散射，耗蓝随射速提高";
            case 24 -> "所有伤害的暴击率+10%，暴击伤害+30%";
            case 25 -> "每累计消耗100法力返还15。低于30%法力时每秒额外回复基础回蓝的25%";
            case 26 -> "灼烧上限提高至15层，持续6秒";
            case 27 -> "攻击速度+20%。爆裂火球改为咏速+15%";
            case 28 -> "每击败10名敌人，回复最大生命的8%";
            case 29 -> "首爆0.8秒后原地唤回火球，造成首爆70%的基础火伤";
            case 30 -> "每2秒在脚下留下2格焚地，吐息对火场内敌人额外造成50%伤害";
            case 32 -> "保留过度蓄能，其他火球专属每项转为基础火伤+12、暴击率+10%。首层半径7格，之后每层+0.5格。蓄力聚怪，溢出暴击按1比1.5转暴伤";
            case 31 -> "每12支主箭落下3颗陨星，各造成12点范围火伤并叠2层灼烧";
            default -> FireText.desc(f,id,n);
        };
    }
    // Dependencies are purchase requirements. Only the required form can put a gift to sleep.
    private static final int[][] BOOK=new int[COUNT][];
    static {
        BOOK[24]=new int[]{0,2,1,2}; BOOK[25]=new int[]{4,2,7,1};
        BOOK[26]=new int[]{6,2,16,1}; BOOK[27]=new int[]{7,2,6,1}; BOOK[28]=new int[]{2,2,3,1};
        BOOK[20]=new int[]{24,1,10,1}; BOOK[29]=new int[]{26,1,9,1};
        BOOK[30]=new int[]{25,1,17,1}; BOOK[31]=new int[]{27,1,18,1}; BOOK[32]=new int[]{13,1};
    }
    public static int requiredForm(int id){
        return switch(id){case 20->1;case 29,32->2;case 30->3;case 31->4;default->0;};
    }
    public static boolean active(int f,int id){return !gift(id)||requiredForm(id)==f;}
    public static boolean ready(int f,int[] levels,int id){
        if(!mark(id)&&!gift(id))return resonance(id)&&levels[id]<3;
        if(!active(f,id)||id==29&&levels[32]>0||id==32&&(levels[29]>0||!other(f,levels)))return false;
        int[] deps=BOOK[id];
        for(int i=0;i<deps.length;i+=2)if(levels[deps[i]]<deps[i+1])return false;
        return true;
    }
    private static boolean other(int f,int[] levels){
        if(f==2)for(int key:TALENTS)if(key!=13&&levels[key]>0)return true;
        return false;
    }
    public static String missing(int f,int[] levels,int id){
        if(!mark(id)&&!gift(id))return "";
        int target=requiredForm(id);
        StringJoiner items=new StringJoiner("、");
        int[] deps=BOOK[id];
        for(int i=0;i<deps.length;i+=2){
            int key=deps[i],need=deps[i+1];
            if(levels[key]<need||talent(key)&&target!=f)items.add(name(target,key)+(need>1?"Ⅱ":""));
        }
        if(id==32&&!other(f,levels))items.add("其他专属");
        return items.toString();
    }
    public static String recipe(int f,int[] levels,int id){
        if(!mark(id)&&!gift(id))return "";
        StringJoiner line=new StringJoiner(" · ");
        int target=requiredForm(id);
        if(target!=0)line.add(form(target,false));
        int[] deps=BOOK[id];
        for(int i=0;i<deps.length;i+=2){
            int key=deps[i],need=deps[i+1];
            int got=talent(key)&&target!=f?0:levels[key];
            line.add(name(target,key)+" "+Math.min(need,got)+"/"+need);
        }
        if(id==32)line.add("其他专属 "+(other(f,levels)?1:0)+"/1");
        if(id==29&&levels[32]>0||id==32&&levels[29]>0)line.add("与"+name(f,id==29?32:29)+"互斥");
        return line.toString();
    }
}
