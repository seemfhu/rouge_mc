package io.embercrypt;

import io.embercrypt.api.ActionFXBridge.Kind;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import static java.lang.Math.*;

/** One cue per attack or reaction, never per victim. Server thread only. */
final class ResonanceFX {
    private static final EnumSet<Kind> missing=EnumSet.noneOf(Kind.class);
    private static final EnumSet<Kind> silent=EnumSet.noneOf(Kind.class);

    static void play(ServerPlayer p,Kind kind,double x,double y,double z,double dx,double dz,double radius){
        if(!Double.isFinite(x+y+z+dx+dz+radius))return;
        double length=hypot(dx,dz);
        if(length<.0001){dx=0;dz=1;}else{dx/=length;dz/=length;}
        float r=(float)max(.35,min(16,radius));
        var world=p.m_284548_();
        if(SkillBook.provider()!=null&&!missing.contains(kind)){
            try{
                IronSchoolResonanceFX.particles(p,kind,x,y,z,dx,dz,r);
                // An older sound registry must not replace a successful particle burst.
                if(!silent.contains(kind)){
                    try{IronSchoolResonanceFX.sound(world,kind,x,y,z);}
                    catch(LinkageError|RuntimeException e){silent.add(kind);}
                }
                return;
            }catch(LinkageError|RuntimeException e){
                missing.add(kind);
                System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
                        "Iron visual unavailable, using dungeon particles for "+kind,e);
            }
        }
        basic(world,kind,x,y,z,dx,dz,r);
    }

    private static void basic(ServerLevel w,Kind kind,double x,double y,double z,double dx,double dz,float r){
        var dust=switch(kind){
            case SHATTER,FROST_STORM,STEAM -> ParticleTypes.f_175821_;
            case PYRE,BLAST,OVERLOAD -> ParticleTypes.f_123744_;
            case NOVA,ECHO,PULSE -> ParticleTypes.f_175830_;
            default -> ParticleTypes.f_123810_;
        };
        switch(kind){
            case SLASH,RETURN -> {
                for(int i=1;i<=7;i++){
                    double u=i/7d,d=r*u,side=sin(PI*u)*(kind==Kind.RETURN?-.55:.55);
                    w.m_8767_(dust,x+dx*d-dz*side,y+.8,z+dz*d+dx*side,2,.1,.1,.1,.025);
                }
            }
            case SUNDER,SIPHON,VOLLEY -> w.m_8767_(dust,x,y+1,z,7,.22,.2,.22,.05);
            default -> {
                for(int i=0;i<8;i++){
                    double a=i*PI/4;
                    w.m_8767_(dust,x+r*cos(a),y+.25,z+r*sin(a),2,.11,.14,.11,.045);
                }
            }
        }
    }
}
