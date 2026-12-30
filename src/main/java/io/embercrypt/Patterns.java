package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;
import io.embercrypt.Battle.*;
import static io.embercrypt.Battle.Move.*;

/** Lock once. Secondary lanes share the same timer and will not stack damage on overlap. */
final class Patterns {
    private Patterns(){}
    static List<Cast> lock(int id,Move move,double x,double z,double tx,double tz,int phase,int index){
        if(move==SURGE){
            // Gate-to-court flow. Four blocks remain dry between the two inner edges.
            // This environmental attack always gives 30 ticks, even after half health.
            double flow=x<tx?1:-1,start=tx-flow*move.reach/2,offset=move.width+2;
            return List.of(new Cast(id,move,start,tz-offset,flow,0,move.windup,move.windup),
                           new Cast(id,move,start,tz+offset,flow,0,move.windup,move.windup));
        }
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
            case WEB -> {
                // Three thorn patches overlap at the original target. Slip between two petals.
                for(int i=0;i<3;i++){
                    double a=angle+2*PI*i/3;
                    out.add(new Cast(id,move,tx+1.35*cos(a),tz+1.35*sin(a),dx,dz,ticks,ticks));
                }
            }
            case FANGS,ROAR -> {
                int spokes=move==FANGS?2:3;
                for(int i=0;i<spokes;i++){
                    double a=angle+2*PI*i/spokes;
                    out.add(new Cast(id,move,x,z,cos(a),sin(a),ticks,ticks));
                }
            }
            case CLAW,BRINE -> {
                // The bear rakes forward. The priest instead cuts across the approach.
                boolean sea=move==BRINE;
                double ax=sea?-dz:dx,az=sea?dx:dz;
                double ox=sea?tx-ax*move.reach/2:x,oz=sea?tz-az*move.reach/2:z;
                for(int i=-1;i<=1;i++){
                    double offset=i*(sea?3.45:2.8);
                    out.add(new Cast(id,move,ox-az*offset,oz+ax*offset,ax,az,ticks,ticks));
                }
            }
            case AVALANCHE -> {
                for(int i=-1;i<=1;i++)
                    out.add(new Cast(id,move,tx+dx*3.5*i,tz+dz*3.5*i,dx,dz,ticks,ticks));
            }
            case CINDERS -> {
                // One circle seals the furnace, one runs through the target on the far side.
                out.add(new Cast(id,move,x,z,dx,dz,ticks,ticks));
                out.add(new Cast(id,move,tx+dx*4.25,tz+dz*4.25,dx,dz,ticks,ticks));
            }
            case BELLOWS -> {
                double a=angle+((index&1)==0?.47:-.47);
                out.add(new Cast(id,move,x,z,cos(a),sin(a),ticks,ticks));
            }
            case PRISM,LOOM -> {
                int count=move==PRISM?2:3;
                for(int i=0;i<count;i++){
                    double a=angle+(move==PRISM?(i==0?-.56:.56):PI*i/3);
                    double ax=cos(a),az=sin(a);
                    out.add(new Cast(id,move,tx-ax*move.reach/2,tz-az*move.reach/2,ax,az,ticks,ticks));
                }
            }
            case MIRRORS,FAULT -> {
                out.add(new Cast(id,move,x,z,dx,dz,ticks,ticks));
                out.add(new Cast(id,move,tx,tz,dx,dz,ticks,ticks));
            }
            case RIPPLE -> {
                for(int i:new int[]{-1,1})
                    out.add(new Cast(id,move,tx-dz*3.25*i,tz+dx*3.25*i,dx,dz,ticks,ticks));
            }
            case TUSKS -> {
                // One tusk follows the locked line. The other splits away, leaving a wedge.
                double a=angle+((index&1)==0?.43:-.43);
                out.add(new Cast(id,move,x,z,dx,dz,ticks,ticks));
                out.add(new Cast(id,move,x,z,cos(a),sin(a),ticks,ticks));
            }
            case VOID_EYE -> {
                out.add(new Cast(id,move,tx,tz,dx,dz,ticks,ticks));
                out.add(new Cast(id,move,tx,tz,cos(angle+PI/4),sin(angle+PI/4),ticks,ticks));
            }
            default -> out.add(new Cast(id,move,x,z,dx,dz,ticks,ticks));
        }
        return List.copyOf(out);
    }
}
