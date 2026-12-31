package io.embercrypt;

import static java.lang.Math.*;

/** The scheduler and the E panel use these same primary-fire rates.
 * Base talents can add free secondary hits. They are never charged as a cast.
 * Costs are gross, before passive regen or crit-triggered mana refunds. */
public record FireRates(double cast, double attack, double rate, double costPerSecond,
                        double costPerCast, int windupTicks) {
    public static FireRates of(int form, int[] levels, float speed, int streak) {
        double cast=Float.isFinite(speed)?max(.1,min(4,speed)):1;
        double attack=levels[20]>0?1.6:1;
        return switch(form){
            case 1 -> {
                // The first shot is unaccelerated. Reach full speed after 40 more ticks.
                double warmup=max(0,min(1,(streak-1)/40.));
                double rate=(20./3)*attack*(1+.15*levels[10]*warmup);
                double cost=3/cast;
                yield new FireRates(cast,attack,rate,rate*cost,cost,0);
            }
            case 2 -> {
                // Fireballs have no separate attack delay. Quantise the charge once,
                // avoiding an extra tick from e.g. a float-valued 1.2x attribute.
                int ticks=(int)ceil(30*(1+.15*levels[13])/cast-1e-5);
                yield new FireRates(cast,attack,20./ticks,500./ticks,25,ticks);
            }
            case 3 -> new FireRates(cast,attack,4*attack,18*attack/cast,0,0);
            case 4 -> new FireRates(cast,attack,(10+3*levels[9])*attack,24*attack/cast,0,0);
            default -> new FireRates(cast,attack,20*attack/13,0,0,0);
        };
    }

    /** Barrage and orb are billed on release. Breath/rain pay once per active tick. */
    float debit(){return (float)(costPerCast>0?costPerCast:costPerSecond/20);}

    /** Steady-state estimate at the current rate. Excludes incidental procs. */
    public double sustain(double mana,double regen){
        if(mana+1e-5<debit())return 0;
        double drain=costPerSecond-regen;
        return drain<=1e-6?Double.POSITIVE_INFINITY:mana/drain;
    }

    /** Unconditional direct hit, before enemy marks, radius bonuses, armour and crit. */
    public static float primary(int form,int[] levels){
        return switch(form){
            case 1 -> 4;
            case 2 -> 45*(1+.35f*levels[13]);
            case 3,4 -> 5;
            default -> 6;
        };
    }
    public static int reach(int form,int[] levels){
        return switch(form){case 1,4->18;case 2->20;case 3->9+2*levels[10];default->16;};
    }
    public static int cooldownTicks(int id,float cdr){
        return max(1,round(FireText.seconds(id)*20*(1-cdr)));
    }
}
