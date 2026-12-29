package io.embercrypt;

import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.particle.BlastwaveParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import static java.lang.Math.*;

/** Call the installed particle provider only. Damage stays in the room's single attack. */
final class IronSchoolTremor {
    static void play(ServerPlayer p,double radius){
        var world=p.m_284548_();
        double x=p.m_20185_(),y=p.m_20186_(),z=p.m_20189_();
        world.m_8767_(new BlastwaveParticleOptions(.50f,.90f,1f,(float)radius),x,y+.15,z,1,0,0,0,0);
        int deck=Arena.height(EmberCrypt.session(world).id());
        for(int i=0;i<8;i++){
            double a=i*PI/4;
            var pos=new BlockPos((int)floor(x+.72*radius*cos(a)),deck,(int)floor(z+.72*radius*sin(a)));
            if(!world.m_8055_(pos).m_60795_())Utils.createTremorBlock(world,pos,.20f);
        }
    }
}
