package io.embercrypt.client;

import java.lang.reflect.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

/**
 * PlayerAnimator's public API, resolved once on the client. Iron's Spellbooks registers
 * this layer with its own arm tracking and mirroring. Use the installed keyframes
 * without issuing a real spell, changing ClientMagicData or copying assets.
 */
final class FireIronPose {
    private static final String ROOT="dev.kosmx.playerAnim.";
    private static final String[] CLIPS={"","continuous_thrust_one_handed","long_cast",
        "continuous_thrust","continuous_overhead","long_cast_finish"};
    private static ResourceLocation key(String name){return new ResourceLocation("irons_spellbooks",name);}
    private final ResourceLocation slot=key("animation");
    private final Method data,layer,frames,current,active,stop,set,fade,replace;
    private final Constructor<?> player;
    private final Class<?> modifier;
    private final Object ease;

    FireIronPose() throws ReflectiveOperationException {
        Class<?> registry=Class.forName(ROOT+"minecraftApi.PlayerAnimationRegistry");
        Class<?> access=Class.forName(ROOT+"minecraftApi.PlayerAnimationAccess");
        Class<?> clip=Class.forName(ROOT+"core.data.KeyframeAnimation");
        Class<?> run=Class.forName(ROOT+"api.layered.KeyframeAnimationPlayer");
        Class<?> anim=Class.forName(ROOT+"api.layered.IAnimation");
        Class<?> transition=Class.forName(ROOT+"api.layered.modifier.AbstractFadeModifier");
        Class<?> curve=Class.forName(ROOT+"core.util.Ease");
        modifier=Class.forName(ROOT+"api.layered.ModifierLayer");
        data=access.getMethod("getPlayerAssociatedData",AbstractClientPlayer.class);
        layer=data.getReturnType().getMethod("get",ResourceLocation.class);
        frames=registry.getMethod("getAnimation",ResourceLocation.class);
        player=run.getConstructor(clip);
        current=modifier.getMethod("getAnimation");
        active=anim.getMethod("isActive");
        stop=run.getMethod("stop");
        set=modifier.getMethod("setAnimation",anim);
        fade=transition.getMethod("standardFadeIn",int.class,curve);
        ease=curve.getField("INOUTSINE").get(null);
        replace=modifier.getMethod("replaceAnimationWithFade",transition,anim,boolean.class);
    }

    record Playing(Object layer,Object instance){}
    Playing play(AbstractClientPlayer target,int form,Playing ours,boolean refresh) throws ReflectiveOperationException {
        Object track=layer.invoke(data.invoke(null,target),slot);
        if(!modifier.isInstance(track))return null;
        Object before=current.invoke(track);
        if(before!=null&&Boolean.TRUE.equals(active.invoke(before))){
            if(ours==null||ours.instance()!=before)return null; // A real cast has priority.
            if(refresh)return ours;
        }
        // Look up at play time so resource pack reloads take effect on the next cast.
        Object clip=frames.invoke(null,key(CLIPS[form]));
        if(clip==null&&form==1)clip=frames.invoke(null,key(CLIPS[3]));
        if(clip==null)return null;
        Object next=player.newInstance(clip);
        replace.invoke(track,fade.invoke(null,2,ease),next,true);
        return new Playing(track,next);
    }

    void end(Playing ours) throws ReflectiveOperationException {
        if(ours==null)return;
        // If the spellbook took over, leave the replacement completely untouched.
        if(current.invoke(ours.layer())==ours.instance()){
            stop.invoke(ours.instance());
            set.invoke(ours.layer(),(Object)null);
        }
    }
}
