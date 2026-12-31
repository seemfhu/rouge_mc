package io.embercrypt;

import static java.lang.Math.*;

/** Shared between encounter, gear page, and advancement preview. Rates count
 * paid primaries only; follow-ups and on-hit refunds are not guaranteed. */
public record FireRates(double cast, double attack, double rate, double costPerSecond,
                        double costPerCast, int windupTicks, int cooldownTicks) {
    public static FireRates of(int form,int[] levels,float speed,int streak,float cdr){
        return active(form,levels,speed,streak,cdr,false);
    }
    public static FireRates active(int equipped,int[] levels,float speed,int streak,float cdr,boolean recovering){
        double cast=Float.isFinite(speed)?max(.1,min(4,speed)):1;
        double attack=1+(equipped==1&&levels[20]>0?.6:0)+(levels[27]>0?.2:0);
        double scale=Float.isFinite(cdr)?max(.1,min(2,1.-cdr)):1;
        return switch(recovering?0:equipped){
            case 1 -> {
                double warmup=max(0,min(1,(streak-1)/40.));
                double rate=(20./3)*attack*(1+.45*levels[10]*warmup);
                double cost=3/cast;
                yield new FireRates(cast,attack,rate,rate*cost,cost,0,0);
            }
            case 2 -> {
                // Charge and recovery have different modifiers and tick boundaries.
                int windup=(int)ceil(24*(1+.3*levels[13])/cast-1e-5);
                int recovery=max(1,(int)round(6*scale));
                int cycle=windup+recovery;
                yield new FireRates(cast,attack,20./cycle,500./cycle,25,windup,recovery);
            }
            case 3 -> new FireRates(cast,attack,4*attack,18*attack/cast,0,0,0);
            case 4 -> new FireRates(cast,attack,(10+6*levels[9])*attack,24*attack/cast,0,0,0);
            // Instant free shots are limited to 5/s even on very high CDR gear.
            default -> new FireRates(cast,attack,20/max(4,13*scale/attack),0,0,0,0);
        };
    }
    float debit(){return (float)(costPerCast>0?costPerCast:costPerSecond/20);}
    public double sustain(double mana,double regen){
        if(mana+1e-5<debit())return 0;
        double drain=costPerSecond-regen;
        return drain<=1e-6?Double.POSITIVE_INFINITY:mana/drain;
    }
    public static boolean fused(int form,int[] levels){
        return form==2&&levels.length>32&&levels[32]>0;
    }
    /** Acquired talent slots remain intact for the codex and reforge refunds. */
    public static int layers(int[] levels){
        return min(1,levels[9])+min(1,levels[10])+min(1,levels[11])+min(1,levels[12])+min(1,levels[21]);
    }
    public static double radius(int[] levels){
        return fused(2,levels)?6.5+.5*layers(levels):4+3*levels[9];
    }
    public static float primary(int form,int[] levels){
        return switch(form){
            case 1->4;
            case 2->(45+(fused(2,levels)?12*layers(levels):0))*(1+.75f*levels[13]);
            case 3,4->5;
            default->6;
        };
    }
    public static int reach(int form,int[] levels){
        return switch(form){case 1,4->18;case 2->20;case 3->9+6*levels[10];default->16;};
    }
    public static int cooldownTicks(int id,float cdr){
        return max(1,round(FireText.seconds(id)*20*(1-cdr)));
    }
}
