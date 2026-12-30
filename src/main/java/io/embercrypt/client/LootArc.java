package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Ground;
import io.embercrypt.VaultNet;
import net.minecraft.world.level.Level;
import static java.lang.Math.*;

/** A single throw and landing in world coordinates. Sampled on ticks for item models
 * and at sub-tick times for sprites. Reading terrain is confined to launch time. */
record LootArc(double x,double y,double z,double landX,double floor,double landZ,int index){
    record Point(double x,double y,double z){}
    static final int LAND=8, PULL=12, END=20;
    static LootArc from(Level level,VaultNet.Burst b,int i,int count){
        return from(level,b.x(),b.y(),b.z(),b.tier(),i,count);
    }
    static LootArc from(Level level,double x,double y,double z,int tier,int i,int count){
        double a=(i+.23)*PI*2/count+.53*(x+z);
        double r=1.22+.34*(i%3);
        int deck=Arena.height(tier*3);
        // Rotate a blocked landing off pillars, chests, and the edge of a bridge.
        for(int attempt=0;attempt<8;attempt++){
            double ray=a+attempt*2.4,d=r*(1-.065*attempt);
            double tx=x+d*cos(ray),tz=z+d*sin(ray);
            var surface=Ground.read(level,(int)Math.floor(tx),deck,(int)Math.floor(tz));
            if(!surface.walkable())continue;
            return new LootArc(x,y+.88,z,tx,deck+1+surface.rise(),tz,i);
        }
        // A ledge or temporarily unloaded chunk must never send the display into the void.
        return new LootArc(x,y+.88,z,x,y+.7,z,i);
    }
    Point sample(double age,double px,double py,double pz){
        double rest=floor+.19;
        if(age<LAND){
            double t=max(0,age/LAND);
            return new Point(x+(landX-x)*t,y+(rest-y)*t+4*(1.28+.14*(index%3))*t*(1-t),z+(landZ-z)*t);
        }
        if(age<PULL){
            double t=(age-LAND)/(PULL-LAND);
            return new Point(landX,rest+1.16*t*(1-t),landZ);
        }
        double t=min(1,(age-PULL)/(END-PULL)),u=t*t*(3-2*t);
        double dx=px-landX,dz=pz-landZ;
        double bend=((index&1)==0?1:-1)*sin(PI*u)*.54/max(.8,hypot(dx,dz));
        return new Point(landX+dx*u-dz*bend,rest+(py+.93-rest)*u+.44*sin(PI*u),landZ+dz*u+dx*bend);
    }
}
