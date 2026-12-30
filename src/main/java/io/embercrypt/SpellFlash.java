package io.embercrypt;

import io.embercrypt.VaultNet.LightRay;
import io.embercrypt.VaultNet.Lights;
import io.embercrypt.VaultNet.Tint;
import io.embercrypt.api.ActionFXBridge.Kind;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static java.lang.Math.*;

/** Collect only committed effects. All divers share one bounded, two-tick
 * batch. No entity scans, temporary light blocks or projectile update packets. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class SpellFlash {
    private SpellFlash(){}
    private static final Map<ServerLevel,Pool> pending=new WeakHashMap<>();
    private static final class Pool {
        final int origin,seed,room,node;
        final List<LightRay> rays=new ArrayList<>(Lights.MAX);
        Pool(Journey r){origin=r.origin;seed=r.seed();room=r.id();node=r.node();}
        boolean matches(Journey r){
            return r!=null&&origin==r.origin&&seed==r.seed()&&room==r.id()&&node==r.node();
        }
        void add(LightRay ray){
            int weakest=0;
            for(int i=0;i<rays.size();i++){
                var old=rays.get(i);
                if(old.tint()==ray.tint()&&(old.ticks()==0)==(ray.ticks()==0)&&
                        abs(LightRay.x(old.to())-LightRay.x(ray.to()))<1.5&&
                        abs(LightRay.z(old.to())-LightRay.z(ray.to()))<1.5){
                    if(ray.quarters()>old.quarters())rays.set(i,ray);
                    return;
                }
                if(old.quarters()<rays.get(weakest).quarters())weakest=i;
            }
            if(rays.size()<Lights.MAX)rays.add(ray);
            else if(ray.quarters()>rays.get(weakest).quarters())rays.set(weakest,ray);
        }
    }
    private static Tint tint(Skill skill){
        return switch(skill){
            case FIRE,FLARE,BRAND,PYRE -> Tint.FIRE;
            case ICE,RIME,HAIL,GLACIER -> Tint.ICE;
            case LIGHTNING,SHOCK,CHAIN -> Tint.STORM;
            case HOLY -> Tint.SUN;
            case BLOOD -> Tint.BLOOD;
            default -> Tint.ARCANE;
        };
    }
    static void cast(ServerPlayer p,Journey r,Mob target,Skill skill,double x,double y,double z,double speed){
        double u=target.m_20185_(),v=(target.m_20186_()+target.m_20188_())*.5,w=target.m_20189_();
        double distance=sqrt((x-u)*(x-u)+(y-v)*(y-v)+(z-w)*(z-w));
        int ticks=(int)max(1,min(20,ceil(distance/max(.1,speed))));
        emit(p,r,tint(skill),x,y,z,u,v,w,ticks,skill==Skill.COMET?5:3.75);
    }
    static void impact(ServerPlayer p,Journey r,Mob m,Skill skill){
        double x=m.m_20185_(),y=m.m_20186_()+.8,z=m.m_20189_();
        emit(p,r,tint(skill),x,y,z,x,y,z,0,skill==Skill.LIGHTNING?4:3.25);
    }
    static void resonance(ServerPlayer p,Kind kind,ResonanceCombat.Zone zone){
        Tint tint=switch(kind){
            case BLAST,PYRE,STEAM -> Tint.FIRE;
            case SHATTER,FROST_STORM -> Tint.ICE;
            case OVERLOAD,PULSE -> Tint.STORM;
            case SIPHON,RETURN -> Tint.BLOOD;
            case ECHO,VOLLEY,NOVA -> Tint.ARCANE;
            case SLASH,CLEAVE,SWEEP,SUNDER -> Tint.SUN;
        };
        double reach=zone.width()>0?zone.radius()*.45:0;
        double x=zone.x()+reach*zone.dx(),y=zone.y()+.65,z=zone.z()+reach*zone.dz();
        emit(p,EmberCrypt.current(p.m_284548_()),tint,x,y,z,x,y,z,0,min(7,max(3,zone.radius()+1)));
    }
    private static boolean fits(double x,double y,double z){
        return abs(x)<=63&&abs(y)<=31&&abs(z)<=63;
    }
    private static void emit(ServerPlayer p,Journey r,Tint tint,double x,double y,double z,
                             double u,double v,double w,int ticks,double radius){
        var level=p.m_284548_();
        if(r==null||!r.modern()||r.phase()!=Journey.Phase.COMBAT||r!=EmberCrypt.current(level)||
                !Raid.valid(p)||!Encounter.inCourt(r,p))return;
        int deck=Arena.height(r.id()),cz=r.origin+r.atlas().node(Moon.BOSS).z();
        y-=deck;v-=deck;z-=cz;w-=cz;
        if(!fits(x,y,z)||!fits(u,v,w)||!(radius>=2&&radius<=8))return;
        var pool=pending.get(level);
        if(pool==null||!pool.matches(r))pending.put(level,pool=new Pool(r));
        pool.add(new LightRay(LightRay.point(x,y,z),LightRay.point(u,v,w),tint,ticks,(int)round(radius*4)));
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void flush(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel level)||
                pending.isEmpty()||(level.m_46467_()&1)!=0)return;
        var pool=pending.remove(level);
        var r=EmberCrypt.current(level);
        if(pool==null||!pool.matches(r)||r.phase()!=Journey.Phase.COMBAT||Passage.revealing(r))return;
        var batch=new Lights(pool.origin,pool.seed,pool.room,pool.node,pool.rays);
        for(var player:level.m_6907_()){
            if(!Raid.valid(player))continue;
            double dx=player.m_20185_()-r.x()-.5,dz=player.m_20189_()-r.origin-r.z()-.5;
            if(dx*dx+dz*dz<=24*24&&abs(player.m_20186_()-Arena.height(r.id()))<8)
                VaultNet.lights(player,batch);
        }
    }
}
