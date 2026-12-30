package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Moon;
import io.embercrypt.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static java.lang.Math.*;

/** Dimension-local ambience. One sparse emitter on the client, never one per block. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class VaultAir {
    private VaultAir(){}
    private static final int[] FOG={
        0x582d4a,0x183d63,0x632313,0x46356b,0x391532,0x0a4947,0x583421,0x201956
    };
    private static boolean enabled=true;
    private static long lastTick=Long.MIN_VALUE;
    static void toggle(){
        enabled=!enabled;
        var player=Minecraft.m_91087_().f_91074_;
        if(player!=null)player.m_5661_(Component.m_237113_(enabled?"地牢雾色与微粒 · 开":"地牢雾色与微粒 · 关"),true);
    }
    private static int tier(VaultNet.Frame f){
        return f==null||f.room()<0||f.room()>=Arena.COUNT?-1:f.room()/3;
    }
    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event){
        if(!enabled||!VaultView.inside())return;
        int t=tier(VaultNet.frame());
        if(t<0)return;
        // Preserve the original distance and most of the game's brightness response.
        int rgb=Moon.city(VaultNet.frame().atlas())?0x124761:FOG[t];
        event.setRed(event.getRed()*.60f+(rgb>>16)*(.40f/255));
        event.setGreen(event.getGreen()*.60f+((rgb>>8)&255)*(.40f/255));
        event.setBlue(event.getBlue()*.60f+(rgb&255)*(.40f/255));
    }
    private static SimpleParticleType mote(int t){
        return switch(t){
            case 0 -> ParticleTypes.f_276452_; // petals
            case 1 -> ParticleTypes.f_175821_; // snow
            case 2 -> ParticleTypes.f_175834_; // embers
            case 3 -> ParticleTypes.f_123810_; // star dust
            case 4 -> ParticleTypes.f_123789_; // reverse portal
            case 5 -> ParticleTypes.f_175827_; // glow
            case 6 -> ParticleTypes.f_123783_; // ash
            default -> ParticleTypes.f_175830_; // sparks
        };
    }
    static void tick(VaultNet.Frame f){
        int t=tier(f);
        if(!enabled||t<0||!VaultView.inside())return;
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==null||mc.f_91080_!=null)return;
        var world=mc.f_91073_;
        long now=world.m_46467_();
        if(now==lastTick||now%5!=0)return;
        lastTick=now;
        var player=mc.f_91074_;
        double x=player.m_20185_(),z=player.m_20189_();
        double angle=(now%200000)*.479992646;
        double radius=3.8+2.5*abs(sin(angle*.73));
        double y=Arena.height(f.room())+1.25+(t<=1?4.5:1.3*abs(cos(angle)));
        world.m_7106_(Moon.city(f.atlas())?mote(3):mote(t),x+radius*cos(angle),y,z+radius*sin(angle),
                      .012*sin(angle),t<=1?-.022:.021,.012*cos(angle));
    }
}
