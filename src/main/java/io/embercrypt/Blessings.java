package io.embercrypt;

import java.util.*;
import java.util.random.RandomGenerator;
import net.minecraft.nbt.CompoundTag;

/** All progression in a water run lives here. No old paths, skill slots or currencies. */
public final class Blessings {
    public static final int GOAL=5;
    private enum School { ALL, BLADE, BOW, ARCANE }
    public enum Card {
        CHANCE("月瞳","暴击率 +8%",12,5,School.ALL),
        CRIT("碎晶","暴击伤害 +25%",31,5,School.ALL),
        POWER("怒潮","全伤害 +12%",7,5,School.ALL),
        HEART("生息","生命上限 +4",1,5,School.ALL),
        MEND("回春","击杀回复 1 点生命",26,3,School.ALL),
        HASTE("急流","攻击间隔缩短 8%",2,4,School.ALL),
        SPARK("跳电","每 3 击追加 3 点雷伤",3,4,School.ALL),
        RING("余波","每 4 击溅射 4 点伤害",34,4,School.ALL),
        SWEEP("横斩","横扫身旁敌人 3 点",42,4,School.BLADE),
        HEAVY("破浪","每 3 击重斩 6 点",0,4,School.BLADE),
        PARRY("剑盾","近战受伤减少 7%",6,3,School.BLADE),
        DRAW("满弦","箭矢基础威力 +15%",13,4,School.BOW),
        SPLIT("散射","分裂 1 支追击箭",17,3,School.BOW),
        VOLLEY("连珠","每 2 箭追击 4 点",29,4,School.BOW),
        STAR("星核","飞弹基础威力 +2",19,4,School.ARCANE),
        BOUNCE("折光","飞弹多弹射 1 次",25,3,School.ARCANE),
        DOUBLE("复唱","每 2 发追加 4 点",18,4,School.ARCANE),
        ECLIPSE("月蚀","暴击率 +10% · 爆伤 +35%",4,1,School.ALL),
        STORM("磁暴","跳电每 2 击触发并溅射",40,1,School.ALL),
        TIDE("海啸","余波每 2 击触发",46,1,School.ALL),
        BLADESTORM("剑潮","重斩时再斩周围 8 点",28,1,School.BLADE),
        RAIN("箭雨","追击箭伤害翻倍",43,1,School.BOW),
        NOVA("群星","弹射威力翻倍",47,1,School.ARCANE);
        public final String title,detail;
        public final int icon,cap;
        private final School school;
        Card(String name,String line,int icon,int cap,School school){
            title=name;detail=line;this.icon=icon;this.cap=cap;this.school=school;
        }
        public boolean rare(){return cap==1;}
        public String group(){return switch(school){
            case ALL->"通用";case BLADE->"近战";case BOW->"弓术";case ARCANE->"奥术";
        };}
        public int gain(int rank,boolean premium){return Math.min(cap-rank,premium?2:1);}
    }
    static final Card[] ALL=Card.values();
    private final int[] ranks=new int[ALL.length];
    private Weapon style=Weapon.OTHER;
    private int slots,paid,clears,xp,picks;
    private int hand,serial;
    private boolean premium;
    private List<Card> offers=List.of();
    private CompoundTag data;
    private boolean live;
    void activate(Weapon weapon){live=true;style=weapon;}
    boolean active(){return live;}
    Weapon weapon(){return style;}
    void book(int size){slots=size;}
    int rank(Card c){return ranks[c.ordinal()];}
    void add(Card c){if(rank(c)<c.cap)ranks[c.ordinal()]++;}
    int critChance(){return rank(Card.CHANCE)*8+rank(Card.ECLIPSE)*10;}
    int critDamage(){return rank(Card.CRIT)*25+rank(Card.ECLIPSE)*35;}
    float power(){return 1+.12f*rank(Card.POWER);}
    float arcane(){return 7+Math.min(16,slots)*.35f+rank(Card.STAR)*2;}
    int interval(int base){return Math.max(3,Math.round(base*(1-.08f*rank(Card.HASTE))));}
    int token(){return hand;}
    int xp(){return xp;}
    int level(){return picks+1;}
    boolean premium(){return premium;}
    List<Card> hand(){return offers;}
    List<Integer> ranks(){return Arrays.stream(ranks).boxed().toList();}
    private School school(){return switch(style){
        case SWORD,AXE,FIST->School.BLADE;
        case BOW->School.BOW;
        case SPELL->School.ARCANE;
        default->School.ALL;
    };}
    boolean accepts(Card c){
        if(rank(c)>=c.cap||c.school!=School.ALL&&c.school!=school())return false;
        return switch(c){
            case ECLIPSE -> rank(Card.CHANCE)>0&&rank(Card.CRIT)>0;
            case STORM -> rank(Card.SPARK)>=2;
            case TIDE -> rank(Card.RING)>=2;
            case BLADESTORM -> rank(Card.HEAVY)>0&&rank(Card.SWEEP)>0;
            case RAIN -> rank(Card.SPLIT)>0&&rank(Card.DRAW)>0;
            case NOVA -> rank(Card.BOUNCE)>0&&rank(Card.STAR)>0;
            default -> true;
        };
    }
    // Each cleared encounter pays once, even when both sluices share a room template.
    boolean clear(int tier,int site,boolean high){
        int bit=1<<(tier*4+switch(site){case Moon.SOUTH->0;case Moon.WEST->1;case Moon.EAST->2;default->3;});
        if((paid&bit)!=0)return false;
        paid|=bit;
        if(high)clears++;
        else if(site==Moon.SOUTH&&tier==0)xp+=3;
        save();return true;
    }
    void kill(){xp++;save();}
    void draft(RandomGenerator random){
        if(hand!=0||school()==School.ALL||clears==0&&xp<GOAL)return;
        premium=clears>0;
        var pool=new ArrayList<Card>();
        for(Card c:ALL)if(accepts(c))pool.add(c);
        if(pool.isEmpty()){clears=xp=0;save();return;}
        var selected=new ArrayList<Card>();
        // Make an unlocked evolution visible, then mix the selected weapon with universal upgrades.
        for(int i=0;i<3&&!pool.isEmpty();i++){
            List<Card> subset=pool.stream().filter(c->c.rare()&&!selected.stream().anyMatch(Card::rare)).toList();
            if(subset.isEmpty()&&i==0)subset=pool.stream().filter(c->c.school!=School.ALL).toList();
            if(subset.isEmpty()&&i==1)subset=pool.stream().filter(c->c.school==School.ALL).toList();
            if(subset.isEmpty())subset=pool;
            Card next=subset.get(random.nextInt(subset.size()));pool.remove(next);selected.add(next);
        }
        offers=List.copyOf(selected);
        serial=serial==Integer.MAX_VALUE?1:serial+1;
        hand=serial;save();
    }
    boolean choose(int token,int slot){
        if(hand==0||hand!=token||slot<0||slot>=offers.size())return false;
        Card c=offers.get(slot);
        if(!accepts(c))return false;
        ranks[c.ordinal()]+=c.gain(rank(c),premium);
        if(premium)clears--;else xp-=GOAL;
        picks++;hand=0;offers=List.of();premium=false;save();return true;
    }
    void bind(CompoundTag tag){
        data=tag;
        for(Card c:ALL)ranks[c.ordinal()]=Math.min(c.cap,Math.max(0,read(c.name())));
        xp=read("xp");clears=read("pending");picks=read("picks");paid=read("paid");serial=read("serial");
        hand=read("hand");premium=read("premium")==1;
        var list=new ArrayList<Card>();
        for(int i=0;i<3;i++){int id=read("slot"+i)-1;if(id>=0&&id<ALL.length)list.add(ALL[id]);}
        offers=List.copyOf(list);
        if(offers.isEmpty())hand=0;
    }
    // A broken item may force a new school. Keep the earned choice, never a stale hand.
    void equip(Weapon next,int size){
        activate(next);book(size);
        if(hand!=0&&offers.stream().anyMatch(c->!accepts(c))){hand=0;offers=List.of();save();}
    }
    private int read(String key){return data.m_128451_(key);}
    void save(){
        if(data==null)return;
        for(Card c:ALL)data.m_128405_(c.name(),rank(c));
        data.m_128405_("xp",xp);data.m_128405_("pending",clears);data.m_128405_("paid",paid);
        data.m_128405_("picks",picks);data.m_128405_("serial",serial);data.m_128405_("hand",hand);
        data.m_128405_("premium",premium?1:0);
        for(int i=0;i<3;i++)data.m_128405_("slot"+i,i<offers.size()?offers.get(i).ordinal()+1:0);
    }
}
