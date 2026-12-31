package io.embercrypt;

import net.minecraft.nbt.CompoundTag;

/** Part of FireBuild's per-expedition save, never PlayerPersisted. */
final class PortBook {
    static final int FAVOR=1, LUCK=2, PLAIN=3, CURSE=4, CLEANSED=5;
    static final int FISH=1, CAT=2, CHEST=4, PORT=8, ISLAND=16, KOI=32, USED=64;
    int sign, attempts, result, free, flags;
    boolean extra,bounty;
    boolean has(int mask){return (flags&mask)!=0;}
    void mark(int mask){flags|=mask;}

    void load(CompoundTag data){
        flags=data.m_128451_("port_flags")&127;
        sign=read(data,"port_slip",CLEANSED);
        attempts=read(data,"port_incense",1_000_000);
        result=read(data,"port_result",9);
        free=read(data,"port_free",16);
        extra=data.m_128451_("port_lucky")==1;
        bounty=data.m_128451_("port_bounty")==1;
    }
    private int read(CompoundTag data,String key,int max){
        return Math.max(0,Math.min(max,data.m_128451_(key)));
    }
    void save(CompoundTag data){
        data.m_128405_("port_flags",flags);
        data.m_128405_("port_slip",sign);
        data.m_128405_("port_incense",attempts);
        data.m_128405_("port_result",result);
        data.m_128405_("port_free",free);
        data.m_128405_("port_lucky",extra?1:0);
        data.m_128405_("port_bounty",bounty?1:0);
    }
    static int slip(int n){return n<15?FAVOR:n<40?LUCK:n<85?PLAIN:CURSE;}
    double chance(){return Math.scalb(0.5,-attempts);}
    // Fireball can unlock two mutually exclusive gifts. Offer both and let
    // the player choose. A reforge can change the set until a gift is claimed.
    int gift(FireBuild b,int slot){
        if(sign!=FAVOR||has(USED))return -1;
        for(int id:FireCard.GIFTS)if(b.lv(id)==0&&FireCard.ready(b.form,b.levels,id)&&slot--==0)return id;
        return -1;
    }
}
