package io.embercrypt;

import net.minecraft.network.FriendlyByteBuf;
import static io.embercrypt.Relics.*;
import static java.lang.Math.*;

/** Immutable server snapshot. Distances and displayed damage in hundredths, chances in percent. */
public record CombatStats(Weapon weapon,Doctrine style,int normal,int reach,int interval,
                          int crit,int multiplier,int drain,int ammo,int recovery,int shockPower,boolean focused) {
    static final CombatStats EMPTY=new CombatStats(Weapon.FIST,Doctrine.NONE,500,325,14,0,150,0,0,0,1300,false);

    static CombatStats of(Kit kit,Weapon w,double attack,double speed,int ammo,boolean focused){
        boolean ranged=w==Weapon.BOW;
        int interval=kit.has(FEATHER)?round(w.ticks*.78f):w.ticks;
        if(!ranged&&w.enabled())interval=max(interval,(int)min(1200,ceil(20/max(.01,speed)-.5)));
        int critical=(kit.style==Doctrine.HAWK?20:0)+(kit.has(FOCUS)?15:0)+(kit.has(FANG)?5:0);
        int mult=(kit.style==Doctrine.HAWK?200:150)+(kit.has(FANG)?50:0);
        int drain=(kit.style==Doctrine.BLOOD?10:0)+(kit.has(LEECH)?6:0);
        int reach=!w.enabled()?0:!kit.has(EMBER)?w.reach:ranged?1800:700;
        float shock=(13+5*kit.magic)*(kit.has(THUNDER)?1.5f:1);
        float base=ranged?9f:(float)max(5,attack);
        int power=w.enabled()?round(100*boost(base,kit.smith,kit.relics,kit.style)):0;
        return new CombatStats(w,kit.style,power,reach,interval,critical,mult,drain,ammo,kit.attack,round(shock*100),focused);
    }
    static float boost(float raw,int smith,int relics,Doctrine style){
        return (raw+smith)*(EDGE.owned(relics)?1.4f:1)*(style==Doctrine.MIGHT?1.2f:1);
    }
    public boolean emptyBow(){return weapon==Weapon.BOW&&ammo==0;}
    public double radius(){return reach/100d;}
    public static String decimal(int value){
        int tenths=(value+5)/10;
        return tenths%10==0?""+(tenths/10):(tenths/10)+"."+(tenths%10);
    }
    public String distance(){return reach%10==0?decimal(reach):Double.toString(radius());}
    void encode(FriendlyByteBuf b){
        for(int v:new int[]{weapon.ordinal(),style.ordinal(),normal,reach,interval,crit,multiplier,drain,ammo,recovery,shockPower,focused?1:0})b.m_130130_(v);
    }
    static CombatStats read(FriendlyByteBuf b){
        return new CombatStats(Weapon.byId(b.m_130242_()),Doctrine.from(b.m_130242_()),b.m_130242_(),b.m_130242_(),
            b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_()!=0);
    }
}
