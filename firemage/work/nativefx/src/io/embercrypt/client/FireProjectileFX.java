package io.embercrypt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only visuals. Never add a projectile to the world or call its tick,
 * shoot, hit or impact logic. The server supplies the entire flight path. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class FireProjectileFX {
    private FireProjectileFX(){}
    private static final String IRON="io.redspace.ironsspellbooks.";
    private static final String[] TYPES={"firebolt.FireboltProjectile","fireball.SmallMagicFireball","fireball.MagicFireball",
        "magma_ball.FireBomb","flame_strike.FlameStrike"};
    private static final int MAX_FLIGHTS=128;
    private static final Map<Long,Path> paths=new LinkedHashMap<>();
    private static final Model[] models=new Model[TYPES.length];
    private static final boolean[] absent=new boolean[TYPES.length];
    private static ClientLevel world;
    private static LivingEntity player;
    private static Batch batch;
    private static int now,active,trails,sparks;

    private static final class Path {
        int tick,age;
        Model model;
        double x,y,z,dx,dy,dz;
        float yaw,scale;
    }

    /** One inert visual template per family per world, shared across flights.
     * Iron reads velocity for orientation and tickCount for animated frames. */
    private static final class Model {
        final Entity template;
        final Method trail;
        final Field age;
        final double offset;
        final int kind;
        Model(int kind) throws ReflectiveOperationException {
            this.kind=kind;
            Class<?> type=Class.forName(IRON+"entity.spells."+TYPES[kind]);
            if(kind==4){
                template=(Entity)type.getConstructor(Level.class,boolean.class).newInstance(world,false);
                trail=null;
            }else{
                template=(Entity)type.getConstructor(Level.class,LivingEntity.class).newInstance(world,player);
                trail=type.getMethod("trailParticles");
            }
            age=Entity.class.getField("f_19797_");
            offset=.5*(float)Entity.class.getMethod("m_20206_").invoke(template);
        }
        void prepare(Path p,boolean particles) throws ReflectiveOperationException {
            age.setInt(template,p.age);
            // Both native fireball trails use +0.5; the small ball model uses +0.25.
            template.m_6034_(p.x,p.y-(particles&&kind!=0?.5:offset),p.z);
            template.m_20334_(p.dx,p.dy,p.dz);
            if(kind==4)template.m_146922_(p.yaw);
            if(particles&&trail!=null)trail.invoke(template);
        }
    }

    private static void disable(int kind,Throwable cause){
        if(!absent[kind]&&!(cause instanceof ClassNotFoundException))
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
                "Using particle fallback for "+TYPES[kind],cause);
        models[kind]=null;
        absent[kind]=true;
    }

    /** Call once before draining the server's segment queue on the main thread. */
    public static void tick(boolean inside){
        Minecraft mc=Minecraft.m_91087_();
        var nextWorld=inside?mc.f_91073_:null;
        var nextPlayer=inside?mc.f_91074_:null;
        if(world!=nextWorld||player!=nextPlayer){
            paths.clear();
            Arrays.fill(models,null);
            world=nextWorld;
            player=nextPlayer;
        }
        now++;
        paths.values().removeIf(p->p.tick!=now-1);
        active=0;
        rings.clear();
        trails=32; // at most 32 native trail emitters per tick, not per rendered frame
        sparks=192;
    }

    private static boolean nearby(double x,double y,double z){
        if(world==null||player==null||!Double.isFinite(x+y+z))return false;
        double dx=player.m_20185_()-x,dy=player.m_20186_()-y,dz=player.m_20189_()-z;
        return dx*dx+dy*dy+dz*dz<48*48;
    }

    public static void sample(long id,int kind,double fromX,double fromY,double fromZ,double x,double y,double z){
        model(id,kind,fromX,fromY,fromZ,x,y,z,0,1);
    }
    static void model(long id,int kind,double fromX,double fromY,double fromZ,double x,double y,double z,float yaw,float scale){
        if(kind<0||kind>=TYPES.length||!nearby(x,y,z)||!Double.isFinite(fromX+fromY+fromZ))return;
        if(!absent[kind])try{
            if(models[kind]==null)models[kind]=new Model(kind);
            Path p=paths.get(id);
            boolean first=p==null||p.tick!=now;
            // Last tick's entries only preserve age for surviving projectiles.
            // Never count them against this tick's capacity.
            if(first&&active>=MAX_FLIGHTS)return;
            if(p==null){
                p=new Path();
                paths.put(id,p);
            }
            if(first){
                active++;
                p.age=p.model==models[kind]?p.age+1:0;
            }
            p.tick=now;
            p.model=models[kind];p.yaw=yaw;p.scale=scale;
            p.x=x;p.y=y;p.z=z;
            p.dx=x-fromX;p.dy=y-fromY;p.dz=z-fromZ;
            if(first&&trails>0){
                trails--;
                p.model.prepare(p,true);
            }
            return;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){disable(kind,e);}
        paths.remove(id);
        if(kind==2||kind==3)embers((fromX+x)*.5,(fromY+y)*.5,(fromZ+z)*.5,7,.24);
        embers(x,y,z,kind==2?8:3,kind==2?.27:.09);
    }

    private static final class Ember {
        static final ParticleOptions type=resolve();
        static ParticleOptions resolve(){
            try{
                var option=Class.forName(IRON+"util.ParticleHelper").getField("EMBERS").get(null);
                if(option instanceof ParticleOptions p)return p;
            }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
            return ParticleTypes.f_123744_;
        }
    }

    public static void embers(double x,double y,double z,int n,double spread){
        if(sparks<=0||!nearby(x,y,z)||!Double.isFinite(spread))return;
        n=Math.max(0,Math.min(n,sparks));
        sparks-=n;
        var r=ThreadLocalRandom.current();
        for(int i=0;i<n;i++)
            world.m_7106_(Ember.type,x+r.nextGaussian()*spread,y+r.nextGaussian()*spread,z+r.nextGaussian()*spread,
                r.nextGaussian()*.012,r.nextDouble()*.024,r.nextGaussian()*.012);
    }

    /** Use the registered renderer, including any resource reload. Private
     * buffers keep our draw independent of vanilla entities and bloom. Group
     * by material so flame animation frames need only one draw each. */
    private static final class Batch {
        final Map<RenderType,Object> layers=new LinkedHashMap<>();
        final Constructor<?> builder;
        final Method dispatcher,lookup,draw,flush,normal,copy;
        Method scale;
        final MultiBufferSource source,grouped;
        Batch() throws ReflectiveOperationException {
            try{scale=PoseStack.class.getMethod("m_85841_",float.class,float.class,float.class);}
            catch(NoSuchMethodException ignored){}
            dispatcher=Minecraft.class.getMethod("m_91290_");
            lookup=dispatcher.getReturnType().getMethod("m_114382_",Entity.class);
            draw=lookup.getReturnType().getMethod("m_7392_",Entity.class,float.class,float.class,
                PoseStack.class,MultiBufferSource.class,int.class);
            Class<?> buffer=Class.forName("com.mojang.blaze3d.vertex.BufferBuilder");
            builder=buffer.getConstructor(int.class);
            Method create=MultiBufferSource.class.getMethod("m_109900_",Map.class,buffer);
            source=(MultiBufferSource)create.invoke(null,layers,builder.newInstance(1024));
            flush=create.getReturnType().getMethod("m_109911_");
            normal=PoseStack.Pose.class.getMethod("m_252943_");
            copy=normal.getReturnType().getMethod("set",org.joml.Matrix3fc.class);
            grouped=type->{
                if(layers.size()<12&&!layers.containsKey(type))try{
                    layers.put(type,builder.newInstance(4096));
                }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
                return source.m_6299_(type);
            };
        }
        void render(RenderLevelStageEvent event) throws ReflectiveOperationException {
            Object manager=dispatcher.invoke(Minecraft.m_91087_());
            Object[] renderers=new Object[TYPES.length];
            var camera=event.getCamera().m_90583_();
            float partial=Math.max(0,Math.min(1,event.getPartialTick()));
            // Isolate push/pop as well: an incompatible renderer must never
            // leave an extra pose on the world's shared matrix stack.
            var poses=new PoseStack();
            var base=event.getPoseStack().m_85850_();
            poses.m_85850_().m_252922_().set(base.m_252922_());
            copy.invoke(normal.invoke(poses.m_85850_()),normal.invoke(base));
            for(Path p:paths.values()){
                Model model=p.model;
                if(p.tick!=now||absent[model.kind])continue;
                try{
                    int k=model.kind;
                    if(renderers[k]==null)renderers[k]=lookup.invoke(manager,model.template);
                    model.prepare(p,false);
                    poses.m_85836_();
                    poses.m_85837_(p.x-p.dx*(1-partial)-camera.f_82479_,
                        p.y-p.dy*(1-partial)-model.offset-camera.f_82480_,
                        p.z-p.dz*(1-partial)-camera.f_82481_);
                    if(p.scale!=1&&scale!=null){
                        float sy=(k==4?1:p.scale);
                        scale.invoke(poses,p.scale,sy,p.scale);
                    }
                    draw.invoke(renderers[k],model.template,0f,partial,poses,grouped,0x00f000f0);
                    poses.m_85849_();
                }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
                    disable(model.kind,e);
                    batch=null; // discard any half-built geometry
                    return;
                }
            }
            flush.invoke(source);
        }
    }

    private record Band(double x,double y,double z,double radius,double width,
                        double angle,double arc,int rgb,int alpha){}
    private static final List<Band> rings=new ArrayList<>();
    private static RingBatch outlines;
    private static boolean noOutlines;
    static void band(double x,double y,double z,double radius,double width,
                     double angle,double arc,int rgb,int alpha){
        if(!noOutlines&&rings.size()<40&&radius>0&&nearby(x,y,z))
            rings.add(new Band(x,y,z,radius,width,angle,arc,rgb,alpha));
    }
    // One isolated POSITION_COLOR batch for thin world-space, depth-tested
    // boundaries. Use the camera-relative matrix so opaque actors occlude them.
    private static final class RingBatch {
        final MultiBufferSource source;
        final RenderType layer;
        final Method flush;
        final float[] m=new float[16];
        double x,y,z;
        VertexConsumer out;
        RingBatch() throws ReflectiveOperationException {
            Class<?> buffer=Class.forName("com.mojang.blaze3d.vertex.BufferBuilder");
            var create=MultiBufferSource.class.getMethod("m_109900_",Map.class,buffer);
            source=(MultiBufferSource)create.invoke(null,Map.of(),buffer.getConstructor(int.class).newInstance(131072));
            flush=create.getReturnType().getMethod("m_109911_");
            layer=(RenderType)RenderType.class.getMethod("m_269166_").invoke(null);
        }
        void edge(Band b,double a,double r){
            double xx=b.x-x+r*Math.cos(a),yy=b.y-y,zz=b.z-z+r*Math.sin(a);
            out.m_5483_(xx*m[0]+yy*m[4]+zz*m[8]+m[12],xx*m[1]+yy*m[5]+zz*m[9]+m[13],
                xx*m[2]+yy*m[6]+zz*m[10]+m[14]).m_6122_(b.rgb>>16&255,b.rgb>>8&255,b.rgb&255,b.alpha).m_5752_();
        }
        void draw(RenderLevelStageEvent event) throws ReflectiveOperationException {
            var camera=event.getCamera().m_90583_();
            x=camera.f_82479_;y=camera.f_82480_;z=camera.f_82481_;
            event.getPoseStack().m_85850_().m_252922_().get(m);
            out=source.m_6299_(layer);
            for(Band b:rings){
                int n=Math.min(64,Math.max(12,(int)(b.arc*9)));
                double inner=Math.max(0,b.radius-b.width);
                for(int i=0;i<n;i++){
                    double a=b.angle+i*b.arc/n,c=a+b.arc/n;
                    edge(b,a,inner);edge(b,c,inner);edge(b,c,b.radius);edge(b,a,b.radius);
                }
            }
            flush.invoke(source);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||
                world!=Minecraft.m_91087_().f_91073_)return;
        if(!rings.isEmpty()&&!noOutlines)try{
            if(outlines==null)outlines=new RingBatch();
            outlines.draw(event);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            noOutlines=true;outlines=null;
            System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
                "Area outlines unavailable, retaining native particles",e);
        }
        if(active==0||paths.isEmpty())return;
        try{
            if(batch==null)batch=new Batch();
            batch.render(event);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            for(int k=0;k<models.length;k++)disable(k,e);
            paths.clear();
            batch=null;
        }
    }
}
