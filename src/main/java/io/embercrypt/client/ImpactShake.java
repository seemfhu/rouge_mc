package io.embercrypt.client;

import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.Navigation;
import io.embercrypt.Navigation.Camera;
import io.embercrypt.VaultNet;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.ImpactCue;
import io.embercrypt.VaultNet.ImpactKind;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import static java.lang.Math.*;

/** Render-only kick, sampled in real time. No yaw, pitch, zoom or entity changes. */
final class ImpactShake {
    // Amplitude in pixels at 1080p. The impulse starts on the first rendered frame
    // and recoils along the projected line of contact before returning to zero.
    private record Profile(double peak,int duration,double cycles){}
    private static final Profile LIGHT=new Profile(1.7,100,1.2), STRIKE=new Profile(2.8,124,1.35),
            HEAVY=new Profile(4.4,160,1.5), CRIT=new Profile(5.4,176,1.65),
            HURT=new Profile(5.8,185,1.45), BOSS=new Profile(7.2,218,1.8);
    private static Profile profile(ImpactKind kind){
        return switch(kind){
            case LIGHT -> LIGHT; case STRIKE -> STRIKE; case HEAVY -> HEAVY;
            case CRIT -> CRIT; case HURT -> HURT; case BOSS -> BOSS;
        };
    }
    private static final double K=sqrt(.5),SIN=sin(toRadians(Navigation.PITCH)),COS=cos(toRadians(Navigation.PITCH));
    private static final long QUIET=220_000_000L;
    private static final ImpactShake LIVE=new ImpactShake();
    private static ShakeSettings settings;
    private ImpactCue last;
    private long start,lastContact;
    private double side,down;
    private boolean alternate;

    static void load(){settings=ShakeSettings.load(ShakeSettings.file());}
    static void toggle(boolean combo){
        if(settings==null)load();
        settings=settings.toggle(combo);
        boolean saved=settings.save(ShakeSettings.file());
        clear();
        String message="震屏 · "+settings.strength().label+"  连续 · "+(settings.continuous()?"开":"关");
        if(settings.minIntervalMs()>0)message+="  间隔 "+settings.minIntervalMs()+" ms";
        Minecraft.m_91087_().f_91074_.m_5661_(Component.m_237113_(message+(saved?"":"  本次有效")),true);
    }
    static void clear(){
        LIVE.last=null;
        VaultNet.clearImpacts();
    }
    static Camera apply(Camera base,Entity focus,long now){
        var f=VaultNet.frame();
        if(f==null||!Moon.series(f.seed())||f.offer()!=0||f.phase()!=Journey.Phase.COMBAT.ordinal()
                ||FloorTide.active()||!VaultView.ready()||focus!=Minecraft.m_91087_().f_91074_||!focus.m_6084_()){
            clear();return base;
        }
        if(settings==null)load();
        return LIVE.frame(base,f,settings,now);
    }
    Camera frame(Camera base,Frame f,ShakeSettings options,long now){
        if(last!=null&&!last.matches(f))last=null;
        // Several ticks may arrive before a single video frame. Play the most
        // important one now, never a backlog after a hitch or a menu.
        ImpactCue best=null;
        for(ImpactCue cue;(cue=VaultNet.pollImpact())!=null;){
            if(cue.matches(f)&&(best==null||cue.kind().compareTo(best.kind())>=0))best=cue;
        }
        if(options.strength()==ShakeSettings.Strength.OFF){last=null;return base;}
        if(best!=null)kick(best,options,now);
        if(last==null)return base;
        var profile=profile(last.kind());
        double t=(now-start)/(profile.duration*1_000_000d);
        if(t<0||t>=1)return base;
        double phase=2*PI*profile.cycles*t;
        double scale=min(10,options.strength().gain*profile.peak)*base.halfHeight()/540;
        double decay=scale*(1-t)*(1-t);
        double along=cos(phase)*decay,across=sin(phase)*decay*(alternate?.19:-.19);
        double u=side*along-down*across,v=down*along+side*across;
        // Inverse of Camera.project's screen right/down basis. Moving the
        // camera in this plane keeps the projected depth of every point intact.
        return new Camera(base.x()+K*(u+SIN*v),base.y()-COS*v,base.z()+K*(-u+SIN*v),
                base.halfHeight(),base.aspect());
    }
    private void kick(ImpactCue cue,ShakeSettings options,long now){
        boolean linked=last!=null&&now-lastContact<QUIET;
        lastContact=now;
        if(linked&&!options.continuous())return;
        if(last!=null&&now-start<options.minIntervalMs()*1_000_000L)return;
        // Re-strike from the stable anchor. No stacking and no cooldown by default.
        alternate=linked&&!alternate;
        last=cue;start=now;
        double angle=cue.bearing()*PI/128;
        double dx=cos(angle),dz=sin(angle);
        double u=dx-dz,v=(dx+dz)*SIN;
        double sign=cue.kind()==ImpactKind.HURT||cue.kind()==ImpactKind.BOSS?-1:1;
        double norm=sign/hypot(u,v);
        side=u*norm;down=v*norm;
    }
}
