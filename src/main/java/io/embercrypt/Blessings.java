package io.embercrypt;

import java.util.*;
import java.util.random.RandomGenerator;
import net.minecraft.nbt.CompoundTag;

/** All progression in a water run lives here. The wallet is private to this expedition. */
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
        SPARK("跳电","每 3 击落雷，造成 3 点雷伤",3,4,School.ALL),
        RING("余波","每 4 击震出 4 点冲击波",34,4,School.ALL),
        SWEEP("横斩","近身横扫 3 点，独敌返 1 点",42,4,School.BLADE),
        HEAVY("破浪","剑气或斧劈主目标 +5",0,4,School.BLADE),
        PARRY("剑盾","近战预警减伤 +6%",6,3,School.BLADE),
        DRAW("满弦","箭矢基础威力 +15%",13,4,School.BOW),
        SPLIT("散射","额外射出一支追击箭",17,3,School.BOW),
        VOLLEY("连珠","每 2 轮齐射加射一箭",29,4,School.BOW),
        STAR("星核","法术基础威力 +2",19,4,School.ARCANE),
        BOUNCE("折光","主弹多弹射 1 次",25,3,School.ARCANE),
        DOUBLE("复唱","偶数发副弹威力 +25%",18,4,School.ARCANE),
        ECLIPSE("月蚀","暴击率 +10% · 爆伤 +35%",4,1,School.ALL),
        STORM("磁暴","跳电每 2 击触发并溅射",40,1,School.ALL),
        TIDE("海啸","余波每 2 击触发",46,1,School.ALL),
        BLADESTORM("剑潮","重击 3 刻后原地返斩 6 点",28,1,School.BLADE),
        RAIN("箭雨","散射与连珠伤害 +50%",43,1,School.BOW),
        NOVA("群星","弹射翻倍，命中触发星爆",47,1,School.ARCANE),
        // Append only. Saves prior to 2.1 use the first 23 ordinals for pending cards.
        EDGE("开锋","剑气与斧劈范围 +1 格",32,2,School.BLADE),
        LEECH("汲血","每 3 击回复 1 点生命",8,3,School.BLADE),
        FURY("狂意","半血以下近战增伤 18%",10,3,School.BLADE),
        RIPOSTE("回锋","预警命中时反击 4 点",39,3,School.BLADE),
        SUNDER("裂甲","重击使敌易伤 +8% 3秒",14,3,School.BLADE),
        REAP("斩决","敌血低于三成增伤 16%",5,3,School.BLADE),
        FRENZY("血战","低于半血每次近战吸血",44,1,School.BLADE),
        AEGIS("镜盾","每三次受击格挡并反击",30,1,School.BLADE),
        TEMPEST("断岳","重击间隔减少一击",23,1,School.BLADE),
        PIERCE("贯穿","箭穿透 +1，主箭增伤 6%",36,3,School.BOW),
        SIGHT("鹰眼","远距主箭伤害 +15%",24,3,School.BOW),
        MARK("索敌","连续射中同一敌人增伤 12%",28,3,School.BOW),
        BLAST("爆矢","主箭引发 3 格火爆 3 点",11,3,School.BOW),
        CHARGE("蓄势","每三轮主箭威力 +40%",27,3,School.BOW),
        SNIPER("贯日","蓄势箭每两轮触发",46,1,School.BOW),
        SALVO("骤雨","连珠改为每轮触发",33,1,School.BOW),
        FRAG("裂星","穿透到的敌人也触发爆矢",9,1,School.BOW),
        EMBER("余烬","共鸣火焰箭，灼烧 2 次",12,3,School.ARCANE),
        RIME("凝霜","共鸣冰锥 3 点并减速",22,3,School.ARCANE),
        CHAIN("引雷","共鸣闪电连锁 +1 目标",41,3,School.ARCANE),
        ORBIT("流星","共鸣额外发射 1 颗星弹",15,3,School.ARCANE),
        PYRE("焚潮","灼烧掀起两道火浪",40,1,School.ARCANE),
        SHATTER("冰葬","短暂定身，后续命中碎冰",6,1,School.ARCANE),
        ARC("雷域","连锁命中敌人感电易伤",37,1,School.ARCANE),
        CHORUS("星河","每两发触发一次共鸣",34,1,School.ARCANE);
        public final String title,detail;
        public final int icon,cap;
        private final School school;
        Card(String name,String line,int icon,int cap,School school){
            title=name;detail=line;this.icon=icon;this.cap=cap;this.school=school;
        }
        public String requires(){return switch(this){
            case ECLIPSE->"月瞳＋碎晶";case STORM->"跳电 2";case TIDE->"余波 2";
            case BLADESTORM->"破浪＋横斩";case RAIN->"散射＋满弦";case NOVA->"折光＋星核";
            case FRENZY->"汲血＋狂意";case AEGIS->"剑盾＋回锋";case TEMPEST->"开锋＋裂甲";
            case SNIPER->"鹰眼＋蓄势";case SALVO->"散射＋连珠";case FRAG->"贯穿＋爆矢";
            case PYRE->"余烬 2＋星核";case SHATTER->"凝霜 2＋复唱";case ARC->"引雷 2＋折光";
            case CHORUS->"流星＋复唱";default->"";
        };}
        public boolean arcane(){return school==School.ARCANE;}
        public boolean rare(){return cap==1;}
        public String group(){return switch(school){
            case ALL->"通用";case BLADE->"近战";case BOW->"弓术";case ARCANE->"奥术";
        };}
        public int gain(int rank,boolean premium){return Math.min(cap-rank,premium?2:1);}
    }
    static final Card[] ALL=Card.values();
    private final int[] ranks=new int[ALL.length];
    private Weapon style=Weapon.OTHER;
    private int slots,paid,clears,xp,picks,refund,coins,refreshes;
    private Skill affinity=Skill.ARCANE;
    private float bookPower=1;
    void focus(float factor,Skill element){
        bookPower=Float.isFinite(factor)?Math.max(.5f,Math.min(1.6f,factor)):1;
        affinity=element==null?Skill.ARCANE:element;
    }
    Skill affinity(){return affinity;}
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
    // Derive the attack from earned ranks, never from a second progression counter.
    // Old saves, premium picks and refunds consequently use exactly the same thresholds.
    public enum Form {
        MISSILE("奥术飞弹","magic_missile",1.7f,1),
        ARROW("魔法箭","magic_arrow",2.3f,1.15f),
        CASCADE("星海落瀑","starfall",1.7f,1.15f);
        public final String title;
        final String spell;
        final float speed,power;
        Form(String title,String spell,float speed,float power){
            this.title=title;this.spell=spell;this.speed=speed;this.power=power;
        }
        public String progress(int n){
            return "奥术 "+n+switch(this){
                case MISSILE->"/2 → 魔法箭";
                case ARROW->"/5 → 星海落瀑";
                case CASCADE->" · 已觉醒";
            };
        }
    }
    public static Form form(int n){return n>=5?Form.CASCADE:n>=2?Form.ARROW:Form.MISSILE;}
    public static int arcaneRanks(List<Integer> ranks){
        int n=0;
        for(Card c:ALL)if(c.arcane()&&c.ordinal()<ranks.size())n+=ranks.get(c.ordinal());
        return n;
    }
    Form form(){
        int n=0;
        for(Card c:ALL)if(c.arcane())n+=rank(c);
        return form(n);
    }
    float mainSpell(){return arcane()*form().power;}
    float arcane(){return (7+Math.min(16,slots)*.35f)*bookPower+rank(Card.STAR)*2;}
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
            case FRENZY -> rank(Card.LEECH)>0&&rank(Card.FURY)>0;
            case AEGIS -> rank(Card.PARRY)>0&&rank(Card.RIPOSTE)>0;
            case TEMPEST -> rank(Card.EDGE)>0&&rank(Card.SUNDER)>0;
            case SNIPER -> rank(Card.SIGHT)>0&&rank(Card.CHARGE)>0;
            case SALVO -> rank(Card.SPLIT)>0&&rank(Card.VOLLEY)>0;
            case FRAG -> rank(Card.PIERCE)>0&&rank(Card.BLAST)>0;
            case PYRE -> rank(Card.EMBER)>=2&&rank(Card.STAR)>0;
            case SHATTER -> rank(Card.RIME)>=2&&rank(Card.DOUBLE)>0;
            case ARC -> rank(Card.CHAIN)>=2&&rank(Card.BOUNCE)>0;
            case CHORUS -> rank(Card.ORBIT)>0&&rank(Card.DOUBLE)>0;
            default -> true;
        };
    }
    // Each cleared encounter pays once, even when both sluices share a room template.
    boolean clear(int tier,int site,boolean high){
        int bit=1<<(tier*4+switch(site){case Moon.SOUTH->0;case Moon.WEST->1;case Moon.EAST->2;default->3;});
        if((paid&bit)!=0)return false;
        paid|=bit;
        if(high)clears++;
        else if(site==Moon.SOUTH&&tier==0)xp+=2;
        save();return true;
    }
    void kill(){kill(null);}
    int kill(Bestiary foe){
        int gold=foe==null?2:switch(foe.rank){case GUARD->2;case ELITE->3;case BOSS->6;};
        coins+=gold;xp++;save();
        return gold;
    }
    int coins(){return coins;}
    void singleGateBonus(){xp+=GOAL;save();}
    // A book nudges the draft, but never closes the other elemental branches.
    private Card resonance(){
        return switch(affinity){
            case FIRE -> Card.EMBER;case ICE -> Card.RIME;case LIGHTNING -> Card.CHAIN;
            default -> Card.ORBIT;
        };
    }
    private Card pick(List<Card> pool,RandomGenerator rng){
        if(style==Weapon.SPELL&&pool.contains(resonance())&&rng.nextInt(4)==0)return resonance();
        return pool.get(rng.nextInt(pool.size()));
    }
    void draft(RandomGenerator random){
        if(hand!=0||school()==School.ALL||refund==0&&clears==0&&xp<GOAL)return;
        premium=refund==0&&clears>0;
        var pool=pool();
        if(pool.isEmpty()){clears=xp=refund=0;save();return;}
        refreshes=0;
        issue(draw(pool,random,false));
    }
    private ArrayList<Card> pool(){
        var pool=new ArrayList<Card>();
        for(Card c:ALL)if(accepts(c))pool.add(c);
        // A forced re-specialization only refunds spent school ranks into that school.
        if(refund>0&&pool.stream().anyMatch(c->c.school!=School.ALL))pool.removeIf(c->c.school==School.ALL);
        return pool;
    }
    private List<Card> draw(ArrayList<Card> pool,RandomGenerator random,boolean redraw){
        var selected=new ArrayList<Card>();
        // Prefer three new faces. Only draw from the old hand to fill an exhausted pool.
        var reserve=new ArrayList<Card>();
        if(redraw)for(var c:offers)if(pool.remove(c))reserve.add(c);
        // One weapon upgrade, one universal and one evolution/flex pick when possible.
        for(int i=0;i<3&&!pool.isEmpty();i++){
            final int slot=i;
            List<Card> subset=pool.stream().filter(c->switch(slot){
                case 0->c.school!=School.ALL&&!c.rare();
                case 1->c.school==School.ALL&&!c.rare();
                default->c.rare();
            }).toList();
            if(subset.isEmpty())subset=pool;
            Card next=pick(subset,random);pool.remove(next);selected.add(next);
        }
        while(selected.size()<3&&!reserve.isEmpty())selected.add(reserve.remove(random.nextInt(reserve.size())));
        return List.copyOf(selected);
    }
    int refreshPrice(){
        if(hand<=0||pool().stream().allMatch(offers::contains))return 0;
        return 6+4*refreshes;
    }
    boolean refresh(int token,RandomGenerator random){
        if(token!=hand||hand<=0)return false;
        int price=refreshPrice();
        if(price<=0||coins<price)return false;
        var next=draw(pool(),random,true);
        if(next.stream().allMatch(offers::contains))return false;
        coins-=price;refreshes++;
        issue(next);return true;
    }
    private void issue(List<Card> next){
        offers=next;
        serial=serial==Integer.MAX_VALUE?1:serial+1;
        hand=serial;save();
    }
    boolean choose(int token,int slot){
        if(hand==0||hand!=token||slot<0||slot>=offers.size())return false;
        Card c=offers.get(slot);
        if(!accepts(c))return false;
        ranks[c.ordinal()]+=c.gain(rank(c),premium);
        if(refund>0)refund--;
        else{if(premium)clears--;else xp-=GOAL;picks++;}
        hand=0;offers=List.of();premium=false;refreshes=0;save();return true;
    }
    void bind(CompoundTag tag){
        data=tag;
        for(Card c:ALL)ranks[c.ordinal()]=Math.min(c.cap,Math.max(0,read(c.name())));
        refund=Math.min(80,Math.max(0,read("refund")));xp=read("xp");clears=read("pending");picks=read("picks");paid=read("paid");serial=read("serial");
        hand=read("hand");premium=read("premium")==1;
        coins=Math.min(1000000,Math.max(0,read("coins")));
        refreshes=Math.min(1000,Math.max(0,read("refreshes")));
        var list=new ArrayList<Card>();
        for(int i=0;i<3;i++){int id=read("slot"+i)-1;if(id>=0&&id<ALL.length)list.add(ALL[id]);}
        offers=List.copyOf(list);
        if(offers.isEmpty())hand=0;
    }
    // A broken item may force a new school. Keep the earned choice, never a stale hand.
    void equip(Weapon next,int size){
        activate(next);book(size);
        if(school()==School.ALL)return;
        boolean changed=false;
        for(Card c:ALL)if(c.school!=School.ALL&&c.school!=school()&&rank(c)>0){
            refund+=rank(c);ranks[c.ordinal()]=0;changed=true;
        }
        if(changed||hand!=0&&offers.stream().anyMatch(c->!accepts(c))){
            hand=0;offers=List.of();premium=false;save();
        }
    }
    private int read(String key){return data.m_128451_(key);}
    void save(){
        if(data==null)return;
        for(Card c:ALL)data.m_128405_(c.name(),rank(c));
        data.m_128405_("refund",refund);data.m_128405_("xp",xp);data.m_128405_("pending",clears);data.m_128405_("paid",paid);
        data.m_128405_("picks",picks);data.m_128405_("serial",serial);data.m_128405_("hand",hand);
        data.m_128405_("premium",premium?1:0);
        data.m_128405_("coins",coins);data.m_128405_("refreshes",refreshes);
        for(int i=0;i<3;i++)data.m_128405_("slot"+i,i<offers.size()?offers.get(i).ordinal()+1:0);
    }
}
