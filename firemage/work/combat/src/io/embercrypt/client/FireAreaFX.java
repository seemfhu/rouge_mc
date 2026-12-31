package io.embercrypt.client;

import io.embercrypt.FireTrails.Trace;
import io.embercrypt.Journey;
import io.embercrypt.VaultNet.Frame;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import static io.embercrypt.FireTrails.*;
import static java.lang.Math.*;

/** Client timelines only. In particular LightningStrike and FireField are
 * damaging entities. Reuse their particle options without adding, ticking or
 * dispatching either spell. An incompatible family falls back independently. */
final class FireAreaFX {
    private static final String ROOT="io.redspace.ironsspellbooks.";
    private static final double TAU=PI*2, CLOUD_HEIGHT=7;
    private static final List<FireAreaFX> active=new ArrayList<>();
    private static final ThreadLocalRandom RNG=ThreadLocalRandom.current();
    private static ClientLevel world;
    private static int origin,room,node,particles,auras;
    private static boolean combat;
    private static long next;
    private final long uid=--next*16;
    private final double x,y,z,r;
    private final int kind,detail,life;
    private int age;
    private FireAreaFX(Trace s){
        x=s.x();y=s.y();z=s.z();kind=s.kind();
        r=((s.id()>>>8)&255)/16.;detail=s.id()>>>16;life=s.id()&255;
    }
    static void reset(){active.clear();world=null;}
    static void begin(Frame f){
        var current=Minecraft.m_91087_().f_91073_;
        boolean fight=f.phase()==Journey.Phase.COMBAT.ordinal();
        if(world!=current||origin!=f.origin()||room!=f.room()||node!=f.node()||fight!=combat)
            active.clear();
        world=current;origin=f.origin();room=f.room();node=f.node();combat=fight;
        particles=128;auras=0;
    }
    static void accept(Trace s){
        if(!combat&&s.kind()!=PROMOTION)return;
        var player=Minecraft.m_91087_().f_91074_;
        if(world==null||player==null||abs(player.m_20185_()-s.x())>42||abs(player.m_20189_()-s.z())>42)return;
        if(active.size()>=64){
            int victim=0;
            for(int i=0;i<active.size();i++)if(active.get(i).kind==FIELD){victim=i;break;}
            active.remove(victim);
        }
        active.add(new FireAreaFX(s));
    }
    static void advance(){
        // Timed strikes and player promotions take priority over ambient fire;
        // drop particles first, not time or cues, on large multiplayer fights.
        for(int pass=0;pass<2;pass++)for(int i=active.size()-1;i>=0;i--){
            var a=active.get(i);
            if((a.kind==FIELD)!=(pass==1))continue;
            a.draw();
            if(++a.age>=a.life)active.remove(i);
        }
    }

    private static ParticleOptions option(String name,ParticleOptions fallback){
        try{
            if(Class.forName(ROOT+"util.ParticleHelper").getField(name).get(null) instanceof ParticleOptions p)return p;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return fallback;
    }
    private static SoundEvent sound(String name){
        try{
            var field=Class.forName(ROOT+"registries.SoundRegistry").getField(name).get(null);
            if(field instanceof Supplier<?> s&&s.get() instanceof SoundEvent e)return e;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return null;
    }
    private static final class Palette {
        static final ParticleOptions FIRE=option("FIRE",ParticleTypes.f_123744_),
            HOT=option("FIERY_SPARKS",FIRE),COLD=option("ELECTRIC_SPARKS",ParticleTypes.f_175830_),
            LIGHT=option("FOG_THUNDER_LIGHT",COLD),DARK=option("FOG_THUNDER_DARK",COLD);
        static final SoundEvent THUNDER=sound("SMALL_LIGHTNING_STRIKE"),HEAT=sound("HEAT_SURGE_PREPARE"),
            PULL=sound("SCORCH_PREPARE"),CAST=sound("FIRE_CAST");
        static Constructor<?> zap,blast,wave;
        static Object ice,fire;
        static {
            try{zap=Class.forName(ROOT+"particle.ZapParticleOption").getConstructor(Vec3.class);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            try{
                var type=Class.forName("org.joml.Vector3f");
                var vec=type.getConstructor(float.class,float.class,float.class);
                ice=vec.newInstance(.36f,.86f,1f);fire=vec.newInstance(1f,.39f,.08f);
                blast=Class.forName(ROOT+"particle.BlastwaveParticleOptions").getConstructor(type,float.class);
                wave=Class.forName(ROOT+"particle.ShockwaveParticleOptions").getConstructor(type,float.class,boolean.class);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        }
    }
    private void play(SoundEvent s,float volume){
        var p=Minecraft.m_91087_().f_91074_;
        if(p!=null&&s!=null)world.m_6263_(p,x,y,z,s,SoundSource.PLAYERS,volume,.97f+RNG.nextFloat()*.09f);
    }
    private static void dot(ParticleOptions p,double x,double y,double z,double dx,double dy,double dz){
        if(particles>0&&p!=null){
            particles--;
            world.m_7106_(p,x,y,z,dx,dy,dz);
        }
    }
    private void flash(boolean thunder){
        if(thunder&&Palette.wave!=null)try{
            dot((ParticleOptions)Palette.wave.newInstance(Palette.ice,-.075f*life,true),
                x,y+.08,z,0,0,0);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){Palette.wave=null;}
        if(!thunder&&Palette.blast!=null)try{
            dot((ParticleOptions)Palette.blast.newInstance(Palette.fire,(float)r),
                x,y+.09,z,0,0,0);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){Palette.blast=null;}
    }
    private void bolt(double x1,double y1,double z1,double x2,double y2,double z2){
        if(Palette.zap!=null)try{
            dot((ParticleOptions)Palette.zap.newInstance(new Vec3(x2,y2,z2)),x1,y1,z1,0,0,0);
            return;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){Palette.zap=null;}
        // Preserve vertical origin even without the optional mod.
        for(int i=0;i<=14&&particles>0;i++){
            double t=i/14.;
            dot(Palette.COLD,x1+(x2-x1)*t,y1+(y2-y1)*t,z1+(z2-z1)*t,0,.018,0);
        }
    }
    private void strike(){
        double mx=x+RNG.nextDouble(-1.05,1.05),mz=z+RNG.nextDouble(-1.05,1.05);
        bolt(mx,y+3.4,mz,x,y+CLOUD_HEIGHT,z);
        bolt(x,y+.09,z,mx,y+3.4,mz);
        bolt(mx,y+3.4,mz,mx+.9,y+2.1,mz-.7);
        for(int i=0;i<16&&particles>0;i++)
            dot(i%5==4?Palette.HOT:Palette.COLD,x,y+.18,z,RNG.nextGaussian()*.14,
                RNG.nextDouble()*.24,RNG.nextGaussian()*.14);
        play(Palette.THUNDER,.81f);
    }
    private void circle(double radius,double width,int rgb,int alpha){
        FireProjectileFX.band(x,y+.035,z,radius,width,0,TAU,rgb,alpha);
    }
    private void field(){
        double fade=min(1,(life-age)/8.);
        circle(r,.053,0xffa335,(int)(fade*167));
        // Same FIRE option and edge-weighted circular distribution as Iron's
        // FireField. Scale to visible radius and limit overlapping emissions.
        int count=(int)ceil(min(14,r*r*1.2)*fade);
        for(int i=0;i<count&&auras<48&&particles>0;i++){
            double a=RNG.nextDouble()*TAU,d=r*(1-RNG.nextDouble()*RNG.nextDouble());
            auras++;
            dot(Palette.FIRE,x+cos(a)*d,y+.17,z+sin(a)*d,RNG.nextDouble(-.035,.035),
                RNG.nextDouble()*.018,RNG.nextDouble(-.035,.035));
        }
    }
    private void slash(){
        double angle=toRadians(detail&511),arc=toRadians((detail&512)==0?100:160);
        double d=r*.46;
        // Registered FlameStrike renderer advances its 4 textures every two ticks.
        double sx=x+cos(angle)*d,sz=z+sin(angle)*d;
        FireProjectileFX.model(uid,4,sx,y+.7,sz,sx,y+.7,sz,(float)toDegrees(angle)-90,(float)(r/4));
        double sweep=min(1,(age+1)/4.);
        FireProjectileFX.band(x,y+.06,z,r,.11,angle-arc/2,arc*sweep,0xffbe65,(life-age)*22);
        for(int i=0;i<5;i++){
            double a=angle-arc/2+arc*sweep*RNG.nextDouble();
            dot(Palette.HOT,x+r*cos(a),y+.42,z+r*sin(a),cos(a)*.047,.04,sin(a)*.047);
        }
    }
    private void promotion(double p){
        if(age==0)play(Palette.CAST,.56f);
        if(age<25){
            double radius=2*sin(PI*.95*p);
            circle(radius,.08,0xffb252,172);
            for(int i=0;i<6;i++){
                double a=p*4+i*TAU/6;
                dot(Palette.FIRE,x+radius*cos(a),y+.15,z+radius*sin(a),0,.025,0);
            }
        }
        if(detail==2){
            if(age<23){
                float size=(float)(.2+1.55*sin(PI*age/23.));
                FireProjectileFX.model(uid,2,x,y+2.6,z,x,y+2.61,z,0,size);
                for(int i=0;i<6;i++){
                    double a=RNG.nextDouble()*TAU;
                    dot(Palette.HOT,x+cos(a)*2,y+2.9,z+sin(a)*2,-cos(a)*.17,-.032,-sin(a)*.17);
                }
            }
        }else if(age<25){
            int count=detail==4?10:6;
            for(int i=0;i<count;i++){
                Vec3 from=point(i,count,max(0,age-1)/24.),to=point(i,count,age/24.);
                FireProjectileFX.sample(uid-i,detail==4?0:1,from.f_82479_,from.f_82480_,from.f_82481_,
                    to.f_82479_,to.f_82480_,to.f_82481_);
            }
        }
        if(age==23){flash(false);play(Palette.CAST,.65f);}
        if(age>=23)for(int i=0;i<9;i++){
            double a=i*TAU/9+p,d=(age-22)*.31;
            dot(Palette.HOT,x+cos(a)*d,y+.5,z+sin(a)*d,.08*cos(a),.08,.08*sin(a));
        }
    }
    private Vec3 point(int i,int count,double t){
        if(detail==4){
            double a=TAU*i/count+.4,d=1.55+pow(t,4)*1.6;
            return new Vec3(x+d*cos(a),y+.1+3.95*sin(PI*t),z+d*sin(a));
        }
        double a=TAU*i/count+7*t,d=1.75*(1-t*t)+.15;
        return new Vec3(x+cos(a)*d,y+.25+1.1*t+.8*sin(PI*t),z+sin(a)*d);
    }
    private void draw(){
        double p=(age+1.)/life;
        switch(kind){
            case PROMOTION -> promotion(p);
            case CLOUD -> {
                if(age%7==0)for(int i=0;i<(age==0?5:2);i++)
                    dot((i&1)==0?Palette.LIGHT:Palette.DARK,
                        x+RNG.nextGaussian()*.87,y+CLOUD_HEIGHT+RNG.nextGaussian()*.27,z+RNG.nextGaussian()*.87,
                        .013,0,.012);
            }
            case WARN -> {
                if(age==0)flash(true);
                circle(r,.037,0x75ccff,115);
                circle(max(.12,r*(1-p)),.095,0x9debff,232);
                for(int i=0;i<8;i++){
                    double a=TAU*i/8+p;
                    dot(Palette.COLD,x+cos(a)*r*(1-p),y+.14,z+sin(a)*r*(1-p),0,.014,0);
                }
            }
            case STRIKE -> strike();
            case FIELD -> field();
            case SLASH -> slash();
            case SURGE -> {
                if(age==0){flash(false);play(Palette.HEAT,.44f);}
                double d=r*(1-pow(1-p,2));
                circle(d,.08,0xffcf82,(int)(230*(1-p)));
                for(int i=0;i<18&&particles>0;i++){
                    double a=TAU*i/18+.45*age;
                    dot(Palette.FIRE,x+cos(a)*d,y+.12,z+sin(a)*d,cos(a)*.078,.024,sin(a)*.078);
                }
            }
            // A fresh one-tick sample tracks the actual pull radius. No
            // autonomous animation can persist after losing the target.
            case GATHER -> {
                circle(r,.058,0xffc65b,162);
                for(int i=0;i<3;i++)
                    FireProjectileFX.band(x,y+.043,z,r-.07,.077,detail*.21+i*TAU/3,1.08,0xffed9e,218);
                for(int i=0;i<12&&particles>0;i++){
                    double f=1-((detail+i%4*3)%12)/12.,d=r*f,a=TAU*i/3+detail*.2-f*1.4;
                    dot((i%4)==0?Palette.FIRE:Palette.HOT,x+d*cos(a),y+.13+.46*(1-f),z+d*sin(a),
                        -.16*cos(a),.028,-.16*sin(a));
                }
            }
            case VORTEX -> {
                if(age==0)play(Palette.PULL,.52f);
                circle(r,.042,0xff7f35,131);
                for(int i=0;i<15&&particles>0;i++){
                    double d=r*(1-(age+i%5*2)%15/15.),a=TAU*i/3+age*.4-d*.36;
                    dot((i&1)==0?Palette.HOT:Palette.FIRE,x+d*cos(a),y+.15+.65*(1-d/r),z+d*sin(a),
                        -.08*(cos(a)+sin(a)),.04,.08*(cos(a)-sin(a)));
                }
            }
        }
    }
}
