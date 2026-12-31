package io.embercrypt.client;

import io.embercrypt.*;
import java.util.*;
import java.io.IOException;
import static org.lwjgl.opengl.GL33C.*;

/** Gate faces are attached to the actual solid shutter cells. The local world,
 * not a combat prediction, owns the closed/open state. */
final class Locks {
    private static final int MAX=32;
    private static final double OPEN=20*Tides.seconds("gate.openSeconds",.65f,1.5f),
            CLOSE=20*Tides.seconds("gate.closeSeconds",.30f,1f);
    private static final float[] rows=new float[MAX*8];
    private static int program,matrix,gates,origin,tier,seed;
    private static Door[] doors;
    private static boolean failed;
    private static final boolean DISABLED=Tides.disabled("gates.animated","skipLocks");

    // Wired to the pinned 1.20.1 client in LocksPatch. Only four game calls.
    private static Object anchor(int x,int y,int z){return null;}
    private static boolean loaded(Object level,Object pos){return false;}
    private static boolean empty(Object level,Object pos){return true;}
    private static long tick(Object level){return 0;}

    static final class Door {
        final int x,z,dx,dz,width,height;
        Object probe;
        long sampled=Long.MIN_VALUE;
        boolean known,closed;
        double changed;
        float from;
        Door(int x,int z,int dx,int dz,int width,int height){
            this.x=x; this.z=z; this.dx=dx; this.dz=dz; this.width=width; this.height=height;
        }
        float openness(double time){
            float u=(float)Math.max(0.,Math.min(1.,(time-changed)/(closed?CLOSE:OPEN)));
            return from+((closed?0f:1f)-from)*u;
        }
        void update(boolean shut,double time){
            if(!known || time<changed){
                from=shut?0f:1f;
                changed=time-32;
            }else if(closed!=shut){
                from=openness(time);
                changed=time;
            }
            closed=shut;
            known=true;
        }
    }
    private static long key(int x,int z){return (long)x<<32 | (z&0xffffffffL);}
    private static void collect(Set<Long> points,List<Arena.Cell> cells){
        for(var c:cells)if(c.y()==97 && c.block().equals("light_blue_stained_glass"))
            points.add(key(c.x(),c.z()));
    }
    static Door[] layout(Atlas atlas){
        Set<Long> points=new LinkedHashSet<>();
        for(var n:atlas.nodes())collect(points,MoonCity.seal(atlas,n.index(),true));
        collect(points,MoonCity.entrySeal(atlas,true));
        List<Door> all=new ArrayList<>();
        for(long point:points){
            int x=(int)(point>>32),z=(int)point;
            if(points.contains(key(x-1,z)) || points.contains(key(x,z-1)))continue;
            int dx=points.contains(key(x+1,z))?1:0, dz=1-dx;
            int width=1;
            while(points.contains(key(x+width*dx,z+width*dz)))width++;
            if(width!=3 && width!=5 && width!=7)continue;
            all.add(new Door(x+dx*(width/2),z+dz*(width/2),dx,dz,width,atlas.tier()<3?3:4));
        }
        if(all.size()>MAX)throw new IllegalStateException("Too many gate faces");
        return all.toArray(Door[]::new);
    }
    private static void prepare() throws IOException {
        program=PortalSurface.link(PortalSurface.resource("locks.vert"),Tides.paint(PortalSurface.resource("locks.frag")));
        matrix=glGetUniformLocation(program,"Camera");
        gates=glGetUniformLocation(program,"Gates[0]");
        if(program==0 || gates<0 || matrix<0) throw new IOException("Missing lock uniforms");
    }
    static void draw(VaultNet.Frame frame,Object level,float[] camera,double cx,double cy,double cz,float partial){
        if(DISABLED || failed || !Moon.five(frame.seed()) || !VaultAir.decorations())return;
        try {
            int next=frame.room()/3;
            int y=Arena.height(frame.room())+1;
            if(doors==null || origin!=frame.origin() || tier!=next || seed!=frame.seed()){
                origin=frame.origin();tier=next;seed=frame.seed();
                doors=layout(frame.atlas());
                for(var d:doors)d.probe=anchor(d.x,y+1,d.z+origin);
            }
            long now=tick(level);
            double time=now+(double)partial;
            float clock=(Math.floorMod(now,2560)+partial)*.05f;
            int count=0;
            for(Door d:doors){
                float x=(float)(d.x+.5-cx), z=(float)(d.z+origin+.5-cz);
                float center=(float)(y+.5*d.height-cy);
                // Matrix is column major, as supplied to glUniformMatrix4fv.
                float u=x*camera[0]+center*camera[4]+z*camera[8]+camera[12];
                float v=x*camera[1]+center*camera[5]+z*camera[9]+camera[13];
                float ex=Math.abs(d.dx*camera[0]+d.dz*camera[8])*(.5f*d.width+.5f)+
                         Math.abs(camera[4])*3+Math.abs(d.dz*camera[0]+d.dx*camera[8])*1.75f;
                float ey=Math.abs(d.dx*camera[1]+d.dz*camera[9])*(.5f*d.width+.5f)+
                         Math.abs(camera[5])*3+Math.abs(d.dz*camera[1]+d.dx*camera[9])*1.75f;
                if(Math.abs(u)>1+ex || Math.abs(v)>1+ey){d.known=false;continue;}
                if(!d.known || d.sampled!=now){
                    d.sampled=now;
                    if(!loaded(level,d.probe)){d.known=false;continue;}
                    d.update(!empty(level,d.probe),time);
                }
                float open=d.openness(time);
                if(open>=1 && !d.closed)continue;
                int m=d.width/2;
                float shift=QuayRise.shift(d.x-m*d.dx,d.z+origin-m*d.dz);
                if(Math.abs(shift-QuayRise.shift(d.x+m*d.dx,d.z+origin+m*d.dz))>.005f)continue;
                int i=8*count++;
                rows[i]=x;rows[i+1]=(float)(y-cy)+shift;rows[i+2]=z;
                rows[i+3]=(d.dx==1?1:-1)*.5f*d.width;
                rows[i+4]=d.height;rows[i+5]=Math.max(0,tier-2);
                rows[i+6]=open;rows[i+7]=clock;
            }
            if(count==0)return;
            if(program==0)prepare();
            // Reuse DepthCue's VAO, blend ONE/ONE_MINUS_SRC_ALPHA, depth test
            // and read-only depth buffer. Caller restores program and state.
            glUseProgram(program);
            glUniformMatrix4fv(matrix,false,camera);
            glUniform4fv(gates,rows);
            glDrawArrays(4,0,count*(tier>=4?108:12));
        } catch(IOException | RuntimeException | LinkageError ex){
            failed=true;
            System.getLogger("embercrypt.locks").log(System.Logger.Level.WARNING,
                    "Gate animation unavailable; glass shutters remain visible.",ex);
            close();
        }
    }
    static void close(){
        if(program!=0)glDeleteProgram(program);
        program=0;doors=null;
    }
}
