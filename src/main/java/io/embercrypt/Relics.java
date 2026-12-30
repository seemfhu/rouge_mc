package io.embercrypt;

import java.util.*;
import java.util.random.RandomGenerator;

public enum Relics {
    EDGE("淬火之锋","普攻伤害+40%","剑气同样强化",0xffffa957),
    HEART("生命琥珀","上限多两颗心","立即回满生命",0xffff7777),
    FEATHER("疾风羽饰","攻击间隔缩短","近战与弓均生效",0xff6fe4be),
    THUNDER("雷鸣符文","主动首击引雷","3格内4点伤害",0xff9eceff),
    VOID("虚空行者","移动速度 +18%","闪避冷却缩短",0xffc1a1ff),
    PACT("猩红契约","每杀 3 个守卫","回复 1 颗心",0xfff07398),
    CORE("静电核心","普攻两击引雷","3格内4点伤害",0xffffe37b),
    EMBER("余烬护符","近战剑气 7 格","弓射程 18 格",0xffff995a),
    LUCK("寻金罗盘","每次击杀额外","获得 2 金币",0xffffd061),
    FINISH("斩决之刃","敌人半血以下","普攻伤害 +50%",0xfffa7b75),
    STEP("逐影靴","击杀守卫时","刷新闪避冷却",0xff72e4cd),
    BREW("炼金秘典","药水额外恢复","2 颗心",0xffce96ff),
    FOCUS("鹰眼石","普攻暴击+15%","近战与弓均生效",0xff60e6ff),
    FANG("狼牙印","暴击率 +5%","暴击倍率 +0.5",0xffe1c1ff),
    LEECH("鲜血蔷薇","普攻吸血 +6%","每击至多一心",0xffff86a2);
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
        return draw(owned,previous,null,rng);
    }
    static int draw(Kit kit,int previous,RandomGenerator rng){
        return draw(kit.relics,previous,kit,rng);
    }
    boolean usable(Kit k){
        if(k.canStrike)return true;
        // A staff can still complete a useful set. The Forge set only improves basic attacks.
        return switch(this){
            case EDGE,EMBER,FINISH -> false;
            case CORE,FOCUS -> k.has(THUNDER);
            case FANG,LEECH,FEATHER -> RelicSet.of(this).count(k.relics)>0;
            default -> true;
        };
    }
    private int synergy(Kit k){
        var set=RelicSet.of(this);
        boolean partner=(k.major!=Spec.NONE&&set==k.major.set)||(k.minor!=Spec.NONE&&set==k.minor.set);
        // Taking the second piece unlocks both a set and possibly a specialization.
        if(set.count(k.relics)==1)return partner?6:4;
        if(partner)return 3;
        if(set.count(k.relics)==2)return 2;
        return 0;
    }
    private static int draw(int owned,int previous,Kit kit,RandomGenerator rng){
        ArrayList<Relics> pool=new ArrayList<>();
        for(var r:values())if(!r.owned(owned))pool.add(r);
        if(pool.size()<3)return 0;
        // Holding a staff or an empty bow should not produce a hand of basic-attack bonuses.
        // If the remaining collection is too small, keep the best usable picks first.
        if(kit!=null&&!kit.canStrike&&pool.stream().filter(r->r.usable(kit)).count()>=3)
            pool.removeIf(r->!r.usable(kit));
        if(pool.size()==3&&pool.contains(choice(previous,0))&&pool.contains(choice(previous,1))
                &&pool.contains(choice(previous,2)))return 0; // No fresh cards. Keep the current offer.
        int mask=0;
        for(int i=0;i<3;i++){
            int best=Integer.MIN_VALUE;
            var candidates=new ArrayList<Relics>();
            for(var r:pool){
                boolean seen=r==choice(previous,0)||r==choice(previous,1)||r==choice(previous,2);
                int score=seen?-10:0;
                if(kit!=null){
                    if(!r.usable(kit))score-=20;
                    if(i==0&&previous==0)score+=r.synergy(kit);
                    if(i==1&&(r==HEART||r==PACT||r==LEECH||r==BREW))score++;
                }
                if(score>best){candidates.clear();best=score;}
                if(score==best)candidates.add(r);
            }
            var next=candidates.get(rng.nextInt(candidates.size()));
            pool.remove(next);
            mask|=(next.ordinal()+1)<<(4*i);
        }
        return mask;
    }
}
