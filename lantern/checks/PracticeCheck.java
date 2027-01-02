package io.embercrypt;

import java.util.Arrays;

/** Headless trial with the game's real FireRates and fallback mana facade. Run with -ea. */
public final class PracticeCheck {
    private static Practice.Trial simulate(FireBuild b){
        var cache=b.manaCache;
        int[] levels=b.levels.clone();
        float reserve=b.reserve,cycle=b.recycled;
        int charge=b.charge;
        boolean recovering=b.recovering;
        var sim=new Practice.Trial(b);
        int count=0;
        for(int i=0;i<200;i++){
            count+=sim.step();
            assert sim.mp>=0&&sim.mp<=sim.max;
        }
        assert sim.count==count&&sim.age==200;
        assert Arrays.equals(levels,b.levels)&&sim.levels!=b.levels;
        assert b.reserve==reserve&&b.recycled==cycle&&b.charge==charge&&b.recovering==recovering&&b.manaCache==cache;
        return sim;
    }
    public static void main(String[] args){
        int[] expected={16,67,6,41,101};
        for(int f=0;f<5;f++){
            var b=new FireBuild();
            b.form=f;
            b.levels[4]=3;
            b.charge=73;
            var full=simulate(b);
            assert full.free==0&&full.count==expected[f]:f+" "+full.count;
            assert full.damage==full.count*FireRates.primary(f,b.levels);
            b.levels[4]=0;
            b.reserve=0;
            var empty=simulate(b);
            assert empty.count==expected[0]&&empty.free==(f==0?0:empty.count);
            b.reserve=95;
            b.levels[25]=1;b.recycled=99;
            b.levels[7]=2;b.levels[6]=2;
            var cached=FireMana.get(null,b);
            var tuned=simulate(b);
            assert tuned.power==cached.power()&&tuned.cdr==cached.cdr()&&tuned.speed==cached.speed();
            if(f==2)assert tuned.count>empty.count-empty.free;
            if(f==0)assert tuned.count>full.count;
        }
        System.out.println("PracticeCheck OK: five forms, full and empty pools, cached mana and untouched live state");
    }
}

