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
    LIGHTNING("闪电球","ball_lightning",0xff86cfff);

    // Ordinals remain stable in saves and packets, regardless of the display order.
    public static final java.util.List<Skill> ORDER=java.util.List.of(FIRE,ICE,ARCANE,BLOOD,HOLY,LIGHTNING,HEAL,SHOCK);
    public static final int ALL=(1<<values().length)-1;
    public static Skill at(int slot,int mask){
        if(slot<0||slot>=ORDER.size())return null;
        if(mask==1)return slot==0?SHOCK:ORDER.get(slot-1);
        return ORDER.get(slot);
    }

    public static final int RANGE=14;
    public final String title;
    public final int color;
    final String path;
    Skill(String title,String path,int color){this.title=title;this.path=path;this.color=color;}
    int bit(){return 1<<ordinal();}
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
    public record Panel(Skill skill,int mask,int rank,int mana,int cost,int cooldown,boolean automatic,boolean busy,Status status,Skill reserve){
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
            for(int i:new int[]{skill.ordinal(),mask,rank,mana,cost,cooldown,(automatic?1:0)|(busy?2:0)|(status.ordinal()<<2)|(reserve==null?0:(reserve.ordinal()+1)<<6)})b.m_130130_(i);
        }
        static Panel read(FriendlyByteBuf b){
            Skill s=Skill.read(b.m_130242_());
            int mask=b.m_130242_(),level=b.m_130242_(),mana=b.m_130242_(),cost=b.m_130242_(),delay=b.m_130242_(),bits=b.m_130242_();
            return new Panel(s,mask,level,mana,cost,delay,(bits&1)!=0,(bits&2)!=0,Status.values()[(bits>>>2)&15],bits>>>6==0?null:Skill.read((bits>>>6)-1));
        }
    }
}
