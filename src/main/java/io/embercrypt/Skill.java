package io.embercrypt;

import net.minecraft.network.FriendlyByteBuf;

/** Only this small, fixed vocabulary crosses the wire. No client-provided spell IDs. */
public enum Skill {
    SHOCK("震击","",0xff96dfff),
    FIRE("火焰箭","firebolt",0xffff9751),
    ICE("冰锥","icicle",0xff6feaff),
    ARCANE("魔法飞弹","magic_missile",0xffd4a3ff),
    HEAL("治疗","heal",0xff79e5ab),
    BLOOD("猩红斩击","blood_slash",0xffff637b),
    HOLY("曳光弹","guiding_bolt",0xffffdc78),
    LIGHTNING("闪电球","ball_lightning",0xff86cfff),
    POISON("毒箭","poison_arrow",0xff89e785),
    FLARE("爆炎射击","fire_arrow",0xffff814f),
    COMET("引星术","starfall",0xffc8a1ff),
    GLACIER("落冰术","ice_block",0xff86e8ff),
    BLOOM("荆棘花环","poison_arrow",0xff72e8a8),
    CHAIN("连锁闪电","chain_lightning",0xffffde69),
    BRAND("交火双刃","fire_arrow",0xffff9655),
    PYRE("陨火天雨","fire_arrow",0xffffb048),
    RIFT("裂隙围猎","magic_arrow",0xffd2a1ff),
    ORBIT("三星咒","starfall",0xffb9a6ff),
    THORN("穿林箭","poison_arrow",0xff82efa5),
    GROVE("灵芽归心","poison_arrow",0xff9ae994),
    RIME("霜牙扇","icicle",0xff7bdaff),
    HAIL("冰川崩落","ice_block",0xff99efff);

    // Ordinals remain stable in saves and packets, regardless of the display order.
    public static final java.util.List<Skill> ORDER=java.util.List.of(FIRE,ICE,ARCANE,BLOOD,HOLY,LIGHTNING,HEAL,SHOCK,POISON,FLARE,COMET,GLACIER,BLOOM,CHAIN,
            BRAND,PYRE,RIFT,ORBIT,THORN,GROVE,RIME,HAIL);
    public static final int ALL=(1<<values().length)-1;
    public static final int SPEC_MASK=ALL&(-1<<BRAND.ordinal());
    public boolean exclusive(){return (SPEC_MASK&bit())!=0;}
    static final int NATIVE_MASK=(1<<8)-1;
    public boolean direct(){return ordinal()>=POISON.ordinal();}
    public String summary(){
        return switch(this){
            case SHOCK -> "近身震击，免法力";
            case FIRE -> "远程火焰弹";
            case ARCANE -> "末影魔法飞弹";
            case ICE -> "直射冰锥";
            case BLOOD -> "贯穿斩击，汲取生命";
            case HOLY -> "施加神圣指引";
            case LIGHTNING -> "弹墙后持续攻击";
            case HEAL -> "恢复生命，仅手动";
            case POISON -> "高速毒箭，不留毒云";
            case FLARE -> "爆炎矢，范围溅射";
            case COMET -> "双彗星先后坠落";
            case GLACIER -> "追踪悬冰，落地冲击";
            case BLOOM -> "四向毒箭合围";
            case CHAIN -> "闪电跳向附近敌人";
            case BRAND -> "双爆炎矢交叉射击";
            case PYRE -> "三道爆炎矢从天降下";
            case RIFT -> "追踪魔箭四面合围";
            case ORBIT -> "三颗彗星螺旋坠落";
            case THORN -> "三箭分击附近敌人";
            case GROVE -> "追踪毒雨，首击回血";
            case RIME -> "五枚冰锥扇形齐射";
            case HAIL -> "三重悬冰分击敌人";
        };
    }
    public int delay(){
        return switch(this){
            case FIRE,ICE,ARCANE,POISON -> 36;
            case FLARE -> 70;
            case COMET -> 96;
            case GLACIER -> 90;
            case BLOOM -> 80;
            case CHAIN,THORN -> 72;
            case BRAND -> 64;
            case PYRE -> 96;
            case RIFT -> 80;
            case ORBIT -> 108;
            case GROVE -> 92;
            case RIME -> 76;
            case HAIL -> 116;
            default -> 0;
        };
    }
    public static Skill at(int slot,int mask){
        if(slot<0||slot>=ORDER.size())return null;
        if(mask==1&&slot<8)return slot==0?SHOCK:ORDER.get(slot-1);
        return ORDER.get(slot);
    }

    public static final int RANGE=14;
    public final String title;
    public final int color;
    final String path;
    Skill(String title,String path,int color){this.title=title;this.path=path;this.color=color;}
    public int bit(){return 1<<ordinal();}
    public boolean missile(){return this!=SHOCK&&this!=HEAL;}
    static Skill read(int id){return id>=0&&id<values().length?values()[id]:SHOCK;}
    Skill next(int mask){
        int index=ORDER.indexOf(this);
        for(int i=1;i<=ORDER.size();i++){
            Skill next=ORDER.get((index+i)%ORDER.size());
            if((mask&next.bit())!=0)return next;
        }
        return SHOCK;
    }
    public enum Status {
        OFF("未加载铁魔法"), READY("铁魔法已接入"), PARTIAL("部分法术可用"),
        EMPTY("未找到可用法术"), ERROR("铁魔法接口异常"), BASIC("仅原生施法");
        public final String title;
        Status(String title){this.title=title;}
    }
    public record Panel(Skill skill,int mask,int rank,int mana,int cost,int cooldown,boolean automatic,boolean busy,Status status,Skill reserve,
                        Discipline path,int talent,int learned,Spec major,Spec minor,boolean awakened,int charges,int forge){
        public Panel(Skill s,int mask,int rank,int mana,int cost,int cooldown,boolean automatic,boolean busy,Status status,Skill reserve,
                     Discipline path,int talent,int learned,Spec major,Spec minor,boolean awakened,int charges){
            this(s,mask,rank,mana,cost,cooldown,automatic,busy,status,reserve,path,talent,learned,major,minor,awakened,charges,0);
        }
        Panel options(int ids){
            return ids==forge?this:new Panel(skill,mask,rank,mana,cost,cooldown,automatic,busy,status,reserve,path,talent,
                    learned,major,minor,awakened,charges,ids);
        }
        public Panel(Skill s,int mask,int rank,int mana,int cost,int cooldown,boolean automatic,boolean busy,Status status,Skill reserve,
                     Discipline path,int talent,int learned){
            this(s,mask,rank,mana,cost,cooldown,automatic,busy,status,reserve,path,talent,learned,Spec.NONE,Spec.NONE,false,0);
        }
        public int charge(Spec s){return s==Spec.NONE?0:(charges>>>(3*(s.ordinal()-1)))&7;}
        public int linkSeconds(){return awakened&&major==Spec.ORBIT?2:3;}
        public Panel(Skill s,int mask,int rank,int mana,int cost,int cooldown,boolean automatic,boolean busy,Status status,Skill reserve){
            this(s,mask,rank,mana,cost,cooldown,automatic,busy,status,reserve,Discipline.NONE,0,mask);
        }
        Panel loadout(Kit kit){return loadout(kit,0);}
        Panel loadout(Kit kit,int progress){
            return new Panel(skill,mask,rank,mana,cost,cooldown,automatic,busy,status,reserve,kit.path,kit.talent,
                kit.path==Discipline.NONE?mask:kit.learned,kit.major,kit.minor,kit.awakened,progress);
        }
        public Panel(Skill s,int mask,int rank,int mana,int cost,int cooldown,boolean automatic,boolean busy,Status status){
            this(s,mask,rank,mana,cost,cooldown,automatic,busy,status,null);
        }
        public Panel(Skill s,int mask,int rank,int mana,int cost,int cooldown,boolean automatic,boolean busy){
            this(s,mask,rank,mana,cost,cooldown,automatic,busy,mask==1?Status.OFF:Status.READY);
        }
        public boolean allows(Skill s){return (mask&s.bit())!=0;}
        static final Panel EMPTY=new Panel(SHOCK,1,1,-1,0,0,false,false);
        public boolean canAim(){return skill.missile()||reserve!=null&&reserve.missile();}
        public boolean expanded(){return mask!=1;}
        public boolean low(){return mana>=0&&mana<cost;}
        void encode(FriendlyByteBuf b){
            for(int i:new int[]{skill.ordinal(),mask,rank,mana,cost,cooldown,(automatic?1:0)|(busy?2:0)|(status.ordinal()<<2)|(reserve==null?0:(reserve.ordinal()+1)<<6),path.ordinal(),talent,learned,
                    major.ordinal()|(minor.ordinal()<<4)|(awakened?256:0),charges,forge})b.m_130130_(i);
        }
        static Panel read(FriendlyByteBuf b){
            Skill s=Skill.read(b.m_130242_());
            int mask=b.m_130242_(),level=b.m_130242_(),mana=b.m_130242_(),cost=b.m_130242_(),delay=b.m_130242_(),bits=b.m_130242_();
            var path=Discipline.at(b.m_130242_()-1);
            int talent=b.m_130242_(),learned=b.m_130242_(),specs=b.m_130242_();
            return new Panel(s,mask,level,mana,cost,delay,(bits&1)!=0,(bits&2)!=0,Status.values()[(bits>>>2)&15],bits>>>6==0?null:Skill.read((bits>>>6)-1),path,talent,learned,
                    Spec.read(specs&15),Spec.read((specs>>>4)&15),(specs&256)!=0,b.m_130242_(),b.m_130242_());
        }
    }
}
