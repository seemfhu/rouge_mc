package io.embercrypt.client;

/** Render-only state, advanced by world ticks, independent of the number of GL passes. */
final class TideCycle {
    private int seed, origin;
    private double previous;
    private float highWater, startWater, startCurtain;
    private double strikes;
    boolean active, endless;
    float rain, wet, dawn, clock, progress, curtain;
    static float clamp(float v){return Math.max(0f,Math.min(1f,v));}
    static float smooth(float v){float a=clamp(v);return a*a*(3-2*a);}
    void reset(){
        active=endless=false;
        previous=0;
        highWater=startWater=startCurtain=rain=wet=dawn=clock=progress=curtain=0;
        strikes=0;
    }
    void sample(int run,int start,int wave,double seconds,boolean covered,float damage,
                float duration,float shade){
        boolean fresh=!active||seed!=run||origin!=start||(endless&&wave==0);
        if(fresh){
            reset();
            active=true; seed=run; origin=start; previous=seconds;
            // Do not inherit the overworld thunder clock on arrival.
            strikes=.001;
        }
        float dt=covered?0:(float)Math.max(0,Math.min(.20,seconds-previous));
        previous=seconds;
        if(wave>0){
            if(!endless){
                startWater=fresh?.95f:wet;
                startCurtain=fresh?shade:curtain;
                progress=fresh&&wave>1?1:0;
                endless=true;
                dt=0;
            }
            // The entire new wave family is dry. Keep the old film to catch the first light.
            rain=0;
            progress=clamp(progress+dt/duration);
            dawn=smooth(progress);
            wet=startWater+(.18f-startWater)*smooth((progress-.14f)/.86f);
            curtain=startCurtain*(1-smooth(progress*1.34f));
        }else{
            // Never rewind on missing boss updates, card menus, adds or a healed boss.
            if(Float.isFinite(damage))highWater=Math.max(highWater,clamp(damage));
            float desired=.10f+.90f*smooth(highWater/.84f);
            wet=fresh?desired:Math.min(desired,wet+dt*.54f);
            rain=.58f+.42f*wet;
            curtain=shade*(.55f+.45f*wet);
            strikes=(strikes+dt*(1.+.84*wet*wet))%128.;
        }
        clock=Math.max(.0001f,(float)strikes);
    }
}
