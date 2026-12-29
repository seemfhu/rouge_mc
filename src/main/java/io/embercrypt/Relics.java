package io.embercrypt;

import java.util.*;
import java.util.random.RandomGenerator;

public enum Relics {
    EDGE("淬火之锋","自动攻击伤害 +40%","剑气同样强化",0xffffa957),
    HEART("生命琥珀","生命上限 +2 颗心","立即回满生命",0xffff7777),
    FEATHER("疾风羽饰","攻击间隔缩短","近战与弓均生效",0xff6fe4be),
    THUNDER("雷鸣符文","震击伤害 +50%","范围扩大至 6 格",0xff9eceff),
    VOID("虚空行者","移动速度 +18%","闪避冷却缩短",0xffc1a1ff),
    PACT("猩红契约","每击杀 3 名守卫","回复 1 颗心",0xfff07398),
    CORE("静电核心","震击冷却 -30%","更频繁地施法",0xffffe37b),
    EMBER("余烬护符","近战剑气 7 格","弓射程升至 18 格",0xffff995a),
    LUCK("寻金罗盘","每次击杀额外","获得 2 金币",0xffffd061),
    FINISH("斩决之刃","敌人半血以下","普攻伤害 +50%",0xfffa7b75),
    STEP("逐影靴","击杀守卫时","刷新闪避冷却",0xff72e4cd),
    BREW("炼金秘典","药水额外恢复","2 颗心",0xffce96ff),
    FOCUS("鹰眼石","普攻暴击率 +15%","近战与弓均生效",0xff60e6ff),
    FANG("狼牙印","暴击率 +5%","暴击倍率 +0.5",0xffe1c1ff),
    LEECH("鲜血蔷薇","普攻吸血 +6%","每击至多 1 颗心",0xffff86a2);
    public final String name,detail,extra;
    public final int color;
    Relics(String n,String d,String e,int c){name=n;detail=d;extra=e;color=c;}
    public int bit(){return 1<<ordinal();}
    public boolean owned(int mask){return (mask&bit())!=0;}
    public static Relics choice(int options,int slot){
        if(slot<0||slot>2||options<=0||options>0xfff)return null;
        int code=(options>>>(slot*4))&15;
        return code<1||code>values().length?null:values()[code-1];
    }
    public static int draw(int owned,int previous,RandomGenerator rng){
        ArrayList<Relics> pool=new ArrayList<>();
        for(var r:values())if(!r.owned(owned))pool.add(r);
        if(pool.size()<3)return 0;
        int mask=0;
        for(int i=0;i<3;i++){
            int j=rng.nextInt(pool.size());
            if(i==0&&pool.size()>3){
                while(pool.get(j)==choice(previous,0)||pool.get(j)==choice(previous,1)||pool.get(j)==choice(previous,2))
                    j=(j+1)%pool.size();
            }
            mask|=(pool.remove(j).ordinal()+1)<<(4*i);
        }
        return mask;
    }
}
