package io.embercrypt;

import net.minecraft.network.FriendlyByteBuf;
import static io.embercrypt.Relics.*;
import static java.lang.Math.*;

/** Immutable server snapshot. Distances and displayed damage in hundredths, chances in percent. */
public record CombatStats(Weapon weapon,Doctrine style,int normal,int reach,int interval,
                          double crit,int multiplier,int drain,int ammo,int recovery,int shockPower,boolean focused,boolean apothic) {
    static final CombatStats EMPTY=new CombatStats(Weapon.FIST,Doctrine.NONE,500,325,14,0,150,0,0,0,1300,false,false);

    static double arrowDamage(Blessings blessings,int power){
        double base=3+(power>0?.5*power+.5:0);
        return base*(1+.15*blessings.rank(Blessings.Card.DRAW));
    }
    static CombatStats water(Kit kit,Weapon w,double attack,double speed,int bowPower,boolean focused){
        var blessings=kit.blessings;
        boolean ranged=w==Weapon.BOW,spell=w==Weapon.SPELL;
        int interval=blessings.interval(spell?16:w.ticks);
        // The actual attribute includes the held item's speed, affixes and haste.
        // Keep the weapon fully charged. Bound extreme modded attack rates separately.
        if(!ranged&&!spell&&w.enabled()){
            int floor=w==Weapon.AXE?12:w==Weapon.SWORD?8:14;
            interval=max(blessings.interval(floor),(int)min(1200,ceil(20/max(.01,speed)-.5)));
        }
        // A launch-speed estimate only. Scale the actual impact in DamageRules.
        float base=spell?blessings.mainSpell():ranged?(float)(3*arrowDamage(blessings,bowPower)):w.enabled()?(float)max(0,attack):0;
        return new CombatStats(w,Doctrine.NONE,round(100*base*blessings.power()),spell?1400:w.reach,
                interval,blessings.critChance(),150+blessings.critDamage(),0,ranged?-2:0,kit.attack,0,focused,false);
    }
    static CombatStats of(Kit kit,Weapon w,double attack,double speed,int ammo,boolean focused){
        if(kit.blessings.active())return water(kit,w,attack,speed,0,focused);
        boolean ranged=w==Weapon.BOW;
        int interval=kit.has(FEATHER)?round(w.ticks*.78f):w.ticks;
        if(!ranged&&w.enabled())interval=max(interval,(int)min(1200,ceil(20/max(.01,speed)-.5)));
        int critical=Criticals.chanceBonus(kit);
        int mult=150+Criticals.damageBonus(kit);
        int drain=(kit.style==Doctrine.BLOOD?10:0)+(kit.has(LEECH)?6:0);
        int reach=!w.enabled()?0:!kit.has(EMBER)?w.reach:ranged?1800:700;
        float shock=kit.shockPower();
        float base=ranged?9f:(float)max(5,attack);
        int power=w.enabled()?round(100*boost(base,kit.smith,kit.relics,kit.style)):0;
        return new CombatStats(w,kit.style,power,reach,interval,critical,mult,drain,ammo,kit.attack,round(shock*100),focused,false);
    }
    CombatStats nativeTotals(double chance,int damage){
        return new CombatStats(weapon,style,normal,reach,interval,chance,damage,drain,ammo,recovery,shockPower,focused,true);
    }
    static float boost(float raw,int smith,int relics,Doctrine style){
        // Permanent damage bonuses share one base. Crit and finishing blows are still conditional.
        int percent=(EDGE.owned(relics)?40:0)+(style==Doctrine.MIGHT?20:0)+15*RelicSet.FORGE.level(relics);
        return (raw+smith)*(100+percent)/100f;
    }
    public boolean emptyBow(){return weapon==Weapon.BOW&&ammo==0;}
    public double radius(){return reach/100d;}
    public static String decimal(int value){
        int tenths=(value+5)/10;
        return tenths%10==0?""+(tenths/10):(tenths/10)+"."+(tenths%10);
    }
    public String chanceText(){return (crit==floor(crit)?Integer.toString((int)crit):Double.toString(crit))+"%";}
    public String distance(){return reach%10==0?decimal(reach):Double.toString(radius());}
    void encode(FriendlyByteBuf b){
        for(int v:new int[]{weapon.ordinal(),style.ordinal(),normal,reach,interval,(int)round(crit*100),multiplier,drain,ammo,recovery,shockPower,focused?1:0,apothic?1:0})b.m_130130_(v);
    }
    static CombatStats read(FriendlyByteBuf b){
        return new CombatStats(Weapon.byId(b.m_130242_()),Doctrine.from(b.m_130242_()),b.m_130242_(),b.m_130242_(),
            b.m_130242_(),b.m_130242_()/100d,b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_(),b.m_130242_()!=0,b.m_130242_()!=0);
    }
}
