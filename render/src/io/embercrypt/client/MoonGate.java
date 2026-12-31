package io.embercrypt.client;

import io.embercrypt.ExitBeacon;
import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.VaultNet;
import static org.lwjgl.opengl.GL33C.glUniform4f;

/** Render-thread only. Store a single latch, never the world, player or frame. */
final class MoonGate {
    private static final float DURATION=Tides.seconds("portal.unfoldSeconds",1.45f,4f);
    private static int seed,room,origin;
    private static boolean unlocked;
    private static float previous,progress;
    static boolean visible(VaultNet.Frame f){
        int phase=f.phase();
        return phase==Journey.Phase.COMBAT.ordinal() || phase==Journey.Phase.READY.ordinal()
                || phase==Journey.Phase.OPEN.ordinal();
    }
    static void reset(){
        unlocked=false;
        progress=0f;
    }
    static float update(int run,int exit,int zone,float time,boolean open){
        if(!open || run!=seed || room!=exit || origin!=zone)reset();
        if(open){
            if(unlocked){
                // TideWindow supplies game time modulo 128 seconds. Pausing
                // freezes playback; returning to this same exit keeps it open.
                float step=time-previous;
                if(step< -64f)step+=128f;
                progress=Math.min(1f,progress+Math.max(0f,step)/DURATION);
            }
            seed=run;
            room=exit;
            origin=zone;
            unlocked=true;
            previous=time;
        }
        return progress;
    }
    static void bind(int location,float time,VaultNet.Frame f){
        boolean open=f.phase()==Journey.Phase.OPEN.ordinal() && Moon.cleared(f.visited(),6);
        float amount=update(f.seed(),f.room(),f.origin(),time,open);
        glUniform4f(location,time,f.room()/3+2,amount,(float)ExitBeacon.axis(f));
    }
}
