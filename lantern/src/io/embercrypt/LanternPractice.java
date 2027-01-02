package io.embercrypt;

/**
 * Local, full-mana projection for the waterside desk. Only live, server-provided
 * spell stats are read. An actual practice request still runs Practice on the
 * server using its own mana cache, recovery state and cycle remainder.
 */
public final class LanternPractice {
    public record Sample(int shots, int fallback, long damage, int mana){}
    public static Sample[] estimate(FireView v){
        Sample[] samples=new Sample[10];
        Trial t=new Trial(v);
        for(int sec=0;sec<10;sec++){
            for(int i=0;i<20;i++)t.step();
            samples[sec]=new Sample(t.count,t.free,Math.round(t.damage),Math.round(t.mp));
        }
        return samples;
    }
    private LanternPractice(){}
    private static final class Trial {
        final int form;
        final int[] levels;
        final float max,power,speed,cdr,natural,flat;
        float mp,cycle;
        int age,streak,charge,last,count,free;
        boolean recovering,channel;
        double delay,damage;
        FireRates rates;

        Trial(FireView v){
            form=v.form;levels=v.levels.clone();
            max=mp=v.max;power=v.power;speed=v.speed;cdr=v.cdr;
            flat=2*levels[4];
            natural=(v.regen-flat)/(levels[25]>0&&v.mana<.3f*max?1.25f:1f);
        }
        // The payment and shot schedule follow market/Practice.Trial.step.
        private float bonus(){return levels[25]>0&&mp<.3f*max?1.25f:1;}
        private boolean pay(float cost){
            if(mp<cost){recovering=true;channel=false;streak=0;return false;}
            mp-=cost;
            if(levels[25]>0&&(cycle+=cost)+1e-5>=100){
                cycle=Math.max(0,cycle-100);
                mp=Math.min(max,mp+15);
            }
            return true;
        }
        int step(){
            if(++age%10==0)mp=Math.min(max,mp+(flat+natural*bonus())*.5f);
            rates=FireRates.of(form,levels,speed,streak+1,cdr);
            float cost=rates.debit();
            if(form==0||form==2||mp+1e-5>=max*.3)recovering=false;
            if(mp+1e-5<cost)recovering=true;
            last=recovering?0:form;
            if(recovering)rates=FireRates.active(form,levels,speed,0,cdr,true);
            if(last==0){channel=false;streak=charge=0;}
            delay=Math.max(-1,delay-1);
            if(!channel&&delay>1e-5)return 0;
            if(last==1)streak++;
            if(last==3||last==4){
                if(!pay(cost))return 0;
                streak++;
            }
            channel=last==1||last==3||last==4;
            if(delay>1e-5)return 0;
            int shots=0;
            if(last==2){
                delay=0;
                if(++charge<rates.windupTicks())return 0;
                charge=0;
                if(!pay(cost))return 0;
                shots=1;
                delay=1+rates.cooldownTicks();
            }else do{
                if(last==1&&!pay(cost)){delay=1;break;}
                shots++;
                delay+=20/rates.rate();
            }while((last==1||last==4)&&delay<=1e-6);
            count+=shots;
            if(recovering)free+=shots;
            damage+=shots*FireRates.primary(last,levels)*power;
            return shots;
        }
    }
}
