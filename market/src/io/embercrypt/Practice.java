package io.embercrypt;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;

/** Ten seconds against a single stationary, unarmoured illusion. No mob,
 * projectile, damage event, combat timer or real mana transaction is created. */
final class Practice {
    private static final int DURATION=200;
    private final MarketPlan.Site pier;
    private final int origin;
    private final Trial trial;

    Practice(ServerPlayer p,FireBuild b,MarketPlan.Site s,int origin){
        pier=s;
        this.origin=origin;
        trial=new Trial(b);
        EmberCrypt.tip(p,"临水试法 · "+FireCard.form(b.form,b.awake)+" · 10 秒，只估算主击，不计暴击与共鸣");
    }
    int remaining(){return DURATION-trial.age;}

    boolean tick(ServerPlayer p,FireBuild b,Journey j){
        // MarketEvents already checks the encounter and menu state.
        if(remaining()<=0||j.origin!=origin||j.atlas().tier()!=3||Passage.travelling(p)||b.form!=trial.form)return false;
        int y=MarketPlan.level(j.atlas());
        double dx=p.m_20185_()-pier.u()-.5,dz=p.m_20189_()-origin-pier.v()-.5;
        if(dx*dx+dz*dz>16||Math.abs(p.m_20186_()-y)>2)return false;
        int shots=trial.step();
        double x=pier.x()+.5,z=origin+pier.z()+6.5;
        var level=p.m_284548_();
        if(trial.age%5==1)
            level.m_8767_(ParticleTypes.f_175830_,x,y+.95,z,5,.18,.42,.18,.012);
        if(trial.charge>0&&trial.age%3==0){
            double r=.15+trial.charge*.45/ trial.rates.windupTicks();
            level.m_8767_(ParticleTypes.f_123744_,p.m_20185_(),p.m_20186_()+2.35,p.m_20189_(),4,r,r,r,.01);
        }
        // Bound packet count even for rain builds with multiple shots per tick.
        if(shots>0){
            int f=trial.last;
            double sx=f==4?x-1:p.m_20185_(),sy=f==4?y+7:p.m_20186_()+(f==2?2.35:1.3),sz=f==4?z-.5:p.m_20189_();
            level.m_8767_(ParticleTypes.f_123744_,sx,sy,sz,0,x-sx,y+.9-sy,z-sz,.13);
            double w=f==2?1.1:f==3?.72:.22;
            level.m_8767_(ParticleTypes.f_123744_,x,y+.9,z,f==2?22:f==3?10:3,w,w*.55,w,.035);
        }
        if(remaining()==0){
            EmberCrypt.tip(p,"试法 10 秒 · 主击秒伤估算 "+Math.round(trial.damage/10)
                    +" · "+trial.count+" 次"+(trial.free>0?"（含回退 "+trial.free+" 次）":"")
                    +" · 模拟余蓝 "+Math.round(trial.mp));
            return false;
        }
        if(trial.age%40==0)EmberCrypt.tip(p,"试法还剩 "+remaining()/20+" 秒 · 主击 "+trial.count+" 次 · 模拟余蓝 "+Math.round(trial.mp));
        return true;
    }

    /** Snapshot only. The player and the live build are not retained. See
     * FireCombat.attack for channel payment and the recovery hysteresis. */
    static final class Trial {
        final int form;
        final int[] levels;
        final float max,power,speed,cdr,natural,flat;
        float mp,cycle;
        int age,streak,charge,last,count,free;
        boolean recovering,channel;
        double delay,damage;
        FireRates rates;

        Trial(FireBuild b){
            form=b.form;
            levels=b.levels.clone();
            recovering=b.recovering;
            cycle=b.recycled;
            FireMana m;
            if(b.manaCache instanceof FireMana live)m=live;
            else {
                // Cold cache on rejoin. Never call get(player,liveBuild) here:
                // it may install a real max-mana modifier or fill the reserve.
                var copy=new FireBuild();
                copy.form=form;copy.reserve=b.reserve;copy.bookBonus=b.bookBonus;
                System.arraycopy(levels,0,copy.levels,0,levels.length);
                m=FireMana.get(null,copy);
            }
            max=m.max();mp=m.mana();power=m.power();speed=m.speed();cdr=m.cdr();
            flat=2*levels[4];
            natural=(m.regen()-flat)/bonus();
        }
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
