package io.embercrypt;

import net.minecraft.nbt.CompoundTag;

/** Per-player campaign state. Geometry and the active stock belong to the shared seed. */
final class MarketBook {
    private final int[] taken=new int[6];
    int locked=-1, shieldFloor;
    float shield;
    int desk;
    boolean freeElite;
    Practice practice;

    void load(CompoundTag tag) {
        for(int f=2;f<=5;f++)taken[f]=tag.m_128451_("tide_market_"+f)&2047;
        freeElite=tag.m_128451_("tide_elite")==1;
        locked=tag.m_128451_("tide_lock")-1;
        if(!FireCard.base(locked))locked=-1;
        shieldFloor=tag.m_128451_("tide_barrier_floor");
        shield=Math.max(0,tag.m_128451_("tide_barrier"))/1000f;
        if(shieldFloor<2||shieldFloor>5){shieldFloor=0;shield=0;}
        practice=null;desk=0;
    }
    void save(CompoundTag tag) {
        for(int f=2;f<=5;f++)tag.m_128405_("tide_market_"+f,taken[f]);
        tag.m_128405_("tide_elite",freeElite?1:0);
        tag.m_128405_("tide_lock",locked+1);
        tag.m_128405_("tide_barrier_floor",shieldFloor);
        tag.m_128405_("tide_barrier",Math.round(shield*1000));
    }
    boolean used(int f,int bit){return (taken[f]&bit)!=0;}
    void mark(int f,int bit){taken[f]|=bit;}
    void advance(int floor,boolean finished){
        if(shieldFloor>0&&(floor>shieldFloor||floor==shieldFloor&&finished)){
            shield=0;shieldFloor=0;
        }
    }
    float absorb(int floor,int node,boolean combat,float amount){
        if(!combat||floor!=shieldFloor||node!=6||amount<=0||shield<=0)return amount;
        float debit=Math.min(amount,shield);
        shield-=debit;
        return amount-debit;
    }
    static boolean canReroll(FireBuild b){
        // Even when fully upgraded, Mend can reappear once the player takes damage.
        int choices=0;
        for(int id:FireCard.BASE)if(id==3||b.lv(id)<FireCard.cap(id))choices++;
        return choices>3;
    }
    static int targets(FireBuild b){
        int mask=0;
        for(int i:FireCard.BASE)if(b.lv(i)>0&&b.lv(i)<FireCard.cap(i))mask|=1<<i;
        return mask;
    }
    void guarantee(FireBuild b,int[] hand){
        if(locked<0||hand.length==0)return;
        int id=locked;locked=-1;
        if((targets(b)&(1<<id))==0){b.port.free++;return;}
        for(int v:hand)if(v==id)return;
        // Keep the guaranteed spell-progress option even when the buyer pins a utility card.
        hand[hand.length-1]=id;
    }
    static boolean permits(int service,int code){
        if(code==4||code==5)return service>=40&&service<=44;
        if(code>=11&&code<=14)return service==40||service==43;
        if(code>=6&&code<=9)return service==40||service==42;
        int id=code-20;
        if(FireCard.gift(id))return service==44;
        if(FireCard.mark(id))return service==40||service==41;
        if(FireCard.resonance(id))return service==40||service==43;
        return false;
    }
}
