package io.embercrypt;

import io.embercrypt.api.ActionFXBridge.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Load this class with and without the optional provider on the class path. */
public class ResonanceFXTest {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static class Stage extends ServerLevel {
        final List<String> packets=new ArrayList<>();
        int count,sounds;
        double bladeX,bladeSpeed;
        boolean mute;
        @Override public boolean m_7967_(Entity entity){throw new AssertionError("Effect spawned an entity");}
        @Override public <T extends ParticleOptions> int m_8767_(T type,double x,double y,double z,
                int n,double a,double b,double c,double speed){
            check(Double.isFinite(x+y+z+a+b+c+speed)&&n>=0,"invalid packet");
            String name=type==null?"":type.getClass().getSimpleName();
            if(name.equals("EnderSlashParticleOptions")){
                check(n==0,"blade needs deterministic velocity");
                bladeX=x;bladeSpeed=a*speed;
            }
            if(name.equals("TraceParticleOptions"))check(n==0&&speed>0,"directed trace");
            packets.add(name);
            count+=Math.max(1,n);
            return 1;
        }
        @Override public void m_6263_(Player player,double x,double y,double z,SoundEvent sound,SoundSource bus,float volume,float pitch){
            if(mute)throw new NoSuchFieldError("simulated missing sound");
            check(sound!=null&&bus==SoundSource.PLAYERS&&volume>0&&volume<=.5&&pitch>0,"sound budget");
            sounds++;
        }
        long number(String type){return packets.stream().filter(type::equals).count();}
        void reset(){packets.clear();count=sounds=0;}
    }

    public static void main(String[] args){
        var world=new Stage();
        var player=new ServerPlayer(){@Override public ServerLevel m_284548_(){return world;}};
        boolean iron=Boolean.getBoolean("test.iron");
        for(Kind kind:Kind.values()){
            world.reset();
            ResonanceFX.play(player,kind,10,97,4,1,0,6);
            check(!world.packets.isEmpty()&&world.packets.size()<=8&&world.sounds<=1
                    &&world.count<=20,"unbounded or empty burst "+kind);
            if(!iron){check(world.sounds==0&&world.number("BlastwaveParticleOptions")==0,"optional link");continue;}
            switch(kind){
                case SLASH -> check(world.bladeX==10&&world.bladeSpeed>0&&world.sounds==1,"outbound blade");
                case RETURN -> check(world.bladeX==16&&world.bladeSpeed<0&&world.sounds==1,"return blade");
                case SWEEP -> check(world.number("EnderSlashParticleOptions")==2,"sweep");
                case OVERLOAD,FROST_STORM -> check(world.number("ZapParticleOption")==3,"arcing storm");
                case PYRE -> check(world.number("FlameStrikeParticleOptions")==2,"opposing flame fronts");
                case SUNDER,VOLLEY,SIPHON -> check(world.number("TraceParticleOptions")>0,"directed lights");
                default -> check(world.number("BlastwaveParticleOptions")>0,"missing native wave "+kind);
            }
        }
        world.reset();
        ResonanceFX.play(player,Kind.PULSE,0,0,0,0,1,Double.NaN);
        check(world.packets.isEmpty(),"nonfinite cue");
        if(iron){
            world.mute=true;
            ResonanceFX.play(player,Kind.BLAST,1,2,3,0,0,4);
            check(world.number("BlastwaveParticleOptions")==1&&world.packets.size()==3,"missing audio must not replay effects");
        }
        System.out.println("Pass (test doubles): 16 "+(iron?"Iron":"fallback")+" effect cues, bounded packets, no entity spawns.");
    }
}
