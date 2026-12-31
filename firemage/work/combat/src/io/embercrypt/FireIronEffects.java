package io.embercrypt;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Only effect descriptors from the installed mod. No spell calls, entities,
 * damage handlers or player-originating lightning. */
final class FireIronEffects {
    private static final String ROOT="io.redspace.ironsspellbooks.";
    private static SoundEvent ball;
    private static boolean resolved;
    private static SoundEvent sound(String field){
        try{
            Object value=Class.forName(ROOT+"registries.SoundRegistry").getField(field).get(null);
            return (SoundEvent)((Supplier<?>)value).get();
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return null;}
    }
    private static void resolve(){
        if(resolved)return;
        resolved=true;ball=sound("FIREBALL_START");
    }
    static void charge(ServerPlayer p){
        resolve();
        if(ball!=null)p.m_284548_().m_6263_(null,p.m_20185_(),p.m_20186_(),p.m_20189_(),ball,SoundSource.PLAYERS,.45f,1);
    }
}
