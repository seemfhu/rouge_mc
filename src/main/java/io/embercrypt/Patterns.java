package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;
import io.embercrypt.Battle.*;
import static io.embercrypt.Battle.Move.*;

/** Lock once. Secondary lanes share the same timer and will not stack damage on overlap. */
final class Patterns {
    private Patterns(){}
    static List<Cast> lock(int id,Move move,double x,double z,double tx,double tz,int phase,int index){
        int ticks=move.windup-2*(phase-1);
        double angle=atan2(tz-z,tx-x),dx=cos(angle),dz=sin(angle);
        List<Cast> out=new ArrayList<>(3);
        switch(move){
            case RUNE,FORGE,NOVA -> out.add(new Cast(id,move,tx,tz,dx,dz,ticks,ticks));
            case STAR,SAND,AXIS -> {
                double tilt=(index&1)==0?0:PI/4;
                out.add(new Cast(id,move,tx,tz,cos(tilt),sin(tilt),ticks,ticks));
            }
            case BLOOM,SKY,WHIRL -> {
                // Leave escape routes along the approach vector.
                double spacing=move==WHIRL?1.55:move==SKY?3.9:3.35;
                for(int lane=-1;lane<=1;lane++){
                    if(lane==0&&move==WHIRL)continue;
                    out.add(new Cast(id,move,tx-dz*spacing*lane,tz+dx*spacing*lane,dx,dz,ticks,ticks));
                }
            }
            case PETALS -> {
                for(int i=-1;i<=1;i++)
                    out.add(new Cast(id,move,x,z,cos(angle+.50*i),sin(angle+.50*i),ticks,ticks));
            }
            case ECLIPSE,MIRAGE -> {
                int bias=(index&1)*2-1;
                for(int i=move==ECLIPSE?0:-1;i<=1;i++){
                    double offset=(move==MIRAGE?4:3.8)*i*bias;
                    out.add(new Cast(id,move,x-dz*offset,z+dx*offset,dx,dz,ticks,ticks));
                }
            }
            default -> out.add(new Cast(id,move,x,z,dx,dz,ticks,ticks));
        }
        return List.copyOf(out);
    }
}
