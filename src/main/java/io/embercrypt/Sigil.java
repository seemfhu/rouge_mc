package io.embercrypt;

import java.util.ArrayList;
import java.util.random.RandomGenerator;

/** One-time run rules. Offers carry their room to reject stale picks. */
public enum Sigil {
    PRISM("七彩棱镜","分裂目标 +1","威力升至 75%","与法术分裂叠加，震击会向圈外的敌人放电。",0xff7beaff,16),
    MIRROR("双生镜","多重施法 +1","免额外法力","与多重施法叠加，追加攻击不会再次追加。",0xffcc9dff,18),
    ARC("逐雷环","连锁跳数 +1","每跳可达 8 格","与连锁释放叠加，攻击会寻找尚未命中的敌人。",0xff7ce6bc,17),
    STAR("双星共鸣","两次命中引爆","范围升至 5 格","任意两次主技能命中触发共鸣，至少按一级结算。",0xffffcb75,19),
    HUNTER("猎手烙印","每三次普攻","引发雷爆","自动普攻命中三次后，在目标处释放 60% 震击。",0xffff9a61,28),
    ASH("余烬葬礼","击杀时爆炸","可连续引爆","击杀守卫时在原地爆炸，波及 4 格内可见的守卫。",0xffff7c86,23),
    GALE("风行雷步","闪避后放电","闪避冷却 −20%","闪避后在落点附近释放一次 70% 威力的震击。",0xff72dfff,29),
    MINT("金辉冠冕","每存 30 金币","法术等级 +1","最多增加三级，消费后重新计算。震击每级增加 5 点。",0xffffd461,22);

    public final String title,first,second,description;
    public final int color,icon;
    Sigil(String t,String a,String b,String d,int c,int i){title=t;first=a;second=b;description=d;color=c;icon=i;}
    public boolean owned(int mask){return (mask&(1<<ordinal()))!=0;}
    public static final int MASK=255, SCAR=256;
    private static final int TAG=0x40000000, BLOOD=1<<17;
    public static boolean draft(int offer){return (offer&0xfffc0000)==TAG;}
    public static boolean sacrifice(int offer){return draft(offer)&&(offer&BLOOD)!=0;}
    public static Sigil card(int offer,int slot){
        if(!draft(offer)||slot<0||slot>2)return null;
        int i=((offer>>>(slot*4))&15)-1;
        return i>=0&&i<values().length?values()[i]:null;
    }
    static int draw(int room,int mask,boolean blood,RandomGenerator rng){
        var pool=new ArrayList<Sigil>();
        for(var s:values())if(!s.owned(mask))pool.add(s);
        if(pool.size()<3)return 0;
        int cards=TAG|(room<<12)|(blood?BLOOD:0);
        for(int i=0;i<3;i++)cards|=(1+pool.remove(rng.nextInt(pool.size())).ordinal())<<(4*i);
        return cards;
    }
}
