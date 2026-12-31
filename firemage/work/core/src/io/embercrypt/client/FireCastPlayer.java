package io.embercrypt.client;

import io.embercrypt.FireCasting;
import io.embercrypt.Journey;
import io.embercrypt.VaultNet.Frame;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/** Client tick only. A heartbeat prolongs a channel, never restarts it. */
final class FireCastPlayer {
    private static final int TIMEOUT=48, FINISH=4;
    private static final Map<UUID,Cast> casts=new HashMap<>();
    private static FireIronPose bridge;
    private static boolean unavailable;
    private static int clock,waiting;
    private FireCastPlayer(){}

    private static final class Cast {
        final AbstractClientPlayer actor;
        int wanted,shown,until,releaseUntil;
        FireIronPose.Playing playing;
        FireBreathFX breath;
        FireCasting.Pose aim;
        Cast(AbstractClientPlayer actor){this.actor=actor;}
        void end(){
            try{if(playing!=null)bridge.end(playing);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError e){warn(e);}
            playing=null;
        }
        boolean step(){
            if(clock>=until||!actor.m_6084_()||actor.m_5833_())return false;
            if(wanted==3){
                if(breath==null)breath=new FireBreathFX();
                breath.tick(actor,aim);
            }else breath=null;
            // Fire Breath still has a visible stream if the animation layer is
            // unavailable or temporarily owned by a real spell.
            if(!enabled())return wanted==3;
            boolean refresh=shown==wanted;
            if(refresh&&until-clock!=TIMEOUT)return true;
            if(shown==FireCasting.RELEASE&&wanted==2&&clock<releaseUntil)return true;
            try{
                var next=bridge.play(actor,wanted,playing,refresh);
                if(next==null){end();shown=wanted;return wanted==3;}
                playing=next;shown=wanted;
                if(shown==FireCasting.RELEASE)releaseUntil=clock+FINISH;
                return true;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
                warn(e);end();return wanted==3;
            }
        }
    }
    private static void warn(Throwable error){
        if(!unavailable)System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
            "Iron's Spellbooks cast poses unavailable. Combat is unaffected.",error);
        unavailable=true;
    }
    private static boolean enabled(){
        if(unavailable)return false;
        if(bridge==null)try{bridge=new FireIronPose();}
        catch(ClassNotFoundException e){unavailable=true;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){warn(e);}
        return bridge!=null;
    }
    private static void stopAll(){
        if(casts.isEmpty())return;
        for(var cast:casts.values())cast.end();
        casts.clear();
    }
    static void reset(){
        FireTrailPlayer.reset();
        stopAll();
        while(FireCasting.poll()!=null){}
        clock=waiting=0;
    }
    static void tick(Frame f,boolean inside){
        Minecraft mc=Minecraft.m_91087_();
        if(!inside||f==null||mc.f_91073_==null||mc.f_91074_==null||FloorTide.active()){
            reset();return;
        }
        if(mc.m_91104_())return;
        FireTrailPlayer.tick(f);
        if(f.phase()!=Journey.Phase.COMBAT.ordinal()){
            stopAll();
            // The first cast packet is sent just before the room's new COMBAT frame.
            // Promotion plays on the safe-room frame. Expire cast poses separately.
            if(!FireCasting.pending()||++waiting>3){
                while(FireCasting.poll()!=null){}
                clock=waiting=0;
            }
            return;
        }
        waiting=0;
        clock++;
        for(var msg=FireCasting.poll();msg!=null;msg=FireCasting.poll()){
            Cast prior=casts.get(msg.uuid());
            if(msg.form()==0){
                if(prior!=null&&prior.actor.m_19879_()==msg.id()){
                    prior.end();casts.remove(msg.uuid());
                }
                continue;
            }
            var entity=mc.f_91073_.m_6815_(msg.id());
            if(!(entity instanceof AbstractClientPlayer p)||!p.m_20148_().equals(msg.uuid()))continue;
            if(prior!=null&&prior.actor!=p){prior.end();casts.remove(msg.uuid());}
            Cast cast=casts.computeIfAbsent(msg.uuid(),key->new Cast(p));
            cast.aim=msg;
            // If both packets arrived in one tick, still show the release before recharging.
            if(msg.form()==2&&cast.wanted==FireCasting.RELEASE&&cast.shown!=FireCasting.RELEASE)cast.step();
            cast.wanted=msg.form();
            cast.until=clock+(msg.form()==FireCasting.RELEASE?FINISH:TIMEOUT);
        }
        if(casts.isEmpty())return;
        for(var iter=casts.values().iterator();iter.hasNext();){
            Cast cast=iter.next();
            if(mc.f_91073_.m_6815_(cast.actor.m_19879_())!=cast.actor||!cast.step()){
                cast.end();iter.remove();
            }
        }
    }
}
