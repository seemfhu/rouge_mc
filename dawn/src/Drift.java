package io.embercrypt.client;

import java.io.IOException;
import java.nio.ByteBuffer;
import static io.embercrypt.client.Orchard.*;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

/** One bounded batch on Lagoon's VAO, inside its saved render state.
 * Water impulses and drifting sprites are sampled from the same clock. */
final class Drift {
    private static final boolean OFF=Tides.disabled("harbour.drift","noDrift");
    private static final int LIMIT=64, CAP=8;
    private static final float[] items=new float[LIMIT*8], hits=new float[CAP*4];
    private static Orchard plan;
    private static int seaProgram,hitLoc,countLoc,coastLoc,program,cameraLoc,baseLoc,itemLoc;
    private static boolean failed,badAudio;
    private static final boolean QUIET=Tides.disabled("harbour.ambience","noHarbourSound");
    private static float last=-1,nextSound;
    private static int sprites,hitCount,limit,center,pending;
    private static float[] view;
    private static float x0,y0,z0,clock,gateTime=-1;
    private static int gateSide;

    static void install(ByteBuffer texture){
        Orchard previous=plan;
        plan=Orchard.acquire(texture);last=-1;
        pending=0;gateTime=-1;
        if(previous!=null && plan!=null && plan.tier==3 && previous.tier==3 && plan.seed==previous.seed)
            pending=plan.gates&~previous.gates;
    }
    private static boolean visible(float x,float y,float z,float border){
        float a=x+x0,b=y+y0,c=z+z0;
        return abs(view[0]*a+view[4]*b+view[8]*c+view[12])<border
            && abs(view[1]*a+view[5]*b+view[9]*c+view[13])<border;
    }
    private static float frac(float x){return x-(float)floor(x);}
    private static float down(float x){return min(1,max(0,x));}
    private static float wave(float x){return (float)sin(x);}
    private static void sprite(float x,float y,float z,float size,int kind,float a,float angle,float settle){
        if(a<.008f || sprites>=limit || !visible(x,y,z,1.14f))return;
        int offset=sprites++*8;
        items[offset]=x;items[offset+1]=y;items[offset+2]=z;items[offset+3]=size;
        items[offset+4]=kind;items[offset+5]=a;items[offset+6]=angle;items[offset+7]=settle;
    }
    private static void impact(float x,float z,float age,float gain){
        if(hitCount>=CAP||age<0||age>1||!visible(x,0,z,1.33f))return;
        int i=hitCount++*4;
        hits[i]=x;hits[i+1]=z;hits[i+2]=age;hits[i+3]=gain;
    }
    // All sine phases advance by integer turns per cycle. Cycle-to-cycle
    // variation uses the wrapped index, preserving continuity at t=128.
    private static void flight(Flight f,boolean inGame){
        int k=f.kind();
        if(k!=GULL&&!visible((f.x()+f.u())*.5f,(f.y()+f.h())*.5f,(f.z()+f.v())*.5f,2.75f))return;
        float phase=f.seed()+clock*(f.cycles()/128f), age=frac(phase);
        float index=(float)floor(phase)%f.cycles();
        float spin=f.seed()*19.1f+index*6.776f;
        float alpha=down(age*12)*down((1-age)*5);
        float x=f.u(), y=f.h()-SEA+.032f, z=f.v();
        if(inGame && k!=GULL && abs(QuayRise.shift((int)floor(x),center+(int)floor(z)))>.065f)return;
        if(k==SPRAY){
            float pulse=wave(x*.78f+z*.32f-clock*1.5217089f);
            if(age>.43f||pulse<-.65f)return;
            float u=age/.43f;
            float height=(plan.tier==1?.72f:.33f)*(.79f+.42f*pulse);
            sprite(x+.3f*u,y+height*4*u*(1-u),z-.13f*u,.078f,k,alpha*(1-u)*.87f,spin+u,0);
            return;
        }
        if(k==DROP){
            float u=age*6;
            if(u<1)sprite(x+.65f*(1-u),y+5*(1-u),z,.14f,k,.59f*down(u*8),0,0);
            else impact(x,z,(u-1)*.62f,.47f);
            return;
        }
        if(k==MOTE){
            float p=age*6.2831853f;
            sprite(x+wave(p+spin)*.48f, y+1.1f+.8f*wave(p*2),z+.57f*wave(p*2+spin),
                .127f,k,alpha*(.61f+.34f*wave(p*3)),spin,0);return;
        }
        if(k==GULL){
            sprite(f.x()+(x-f.x())*age,y+.25f*wave(age*37.6991f),f.z()+(z-f.z())*age,
                .52f,k,alpha,age*138.23008f,0);return;
        }
        float touchdown=.56f+.075f*wave(spin);
        float u=min(1,age/touchdown), v=max(0,age-touchdown);
        float bend=4*u*(1-u), gust=wave(f.x()*.32f+f.z()*.17f-clock*1.5217089f);
        float travel=1-(1-u)*(1-u);
        float px=f.x()+(x-f.x())*travel+bend*(.57f*wave(10*u+spin)+.26f*gust);
        float pz=f.z()+(z-f.z())*travel+bend*(.63f*wave(12*u+spin)+.31f*wave(6*u));
        float py=y+(f.y()-SEA-y)*(1-u*u)+bend*.21f*wave(17*u+spin);
        if(f.h()==SEA && u>=1){
            impact(x,z,v*128/(f.cycles()*1.42f),.93f);
            // The whole drift stays inside its verified wet square.
            px+=.27f*down(v*2.5f); pz+=.17f*wave(v*7);
            py+=.012f*wave(v*22);
        }
        sprite(px,py,pz,.119f+.029f*wave(spin),k,alpha,spin+u*10.8f+v*2.15f,down((u-.84f)*6.25f));
    }
    static void sample(Orchard map,float[] camera,float x,float y,float z,float time,int origin,int quality,boolean inGame){
        plan=map;view=camera;x0=x;y0=y;z0=z;clock=time;center=origin;
        limit=quality==2?64:quality==1?44:18;
        sprites=hitCount=0;
        if(pending!=0){gateTime=time;gateSide=(pending&4)!=0?0:2;pending=0;}
        for(Flight f:map.paths){
            if(sprites>=limit)break;
            flight(f,inGame);
        }
    }
    // Use the vanilla client sound registry and the weather volume slider.
    // No tasks are queued across a cutscene, menu, world swap or logout.
    private static void ambience(){
        if(QUIET||badAudio)return;
        if(last<0||last>clock||clock-last>.4f)nextSound=clock+1.3f;
        last=clock;
        if(clock<nextSound)return;
        nextSound=clock+2.8f+.8f*wave(clock);
        try{
            var camera=VaultView.projection();
            if(camera==null || Squall.screen()!=null)return;
            float x=(float)camera.x(),z=(float)camera.z();
            float phase=wave(clock*1.5217089f);
            if(plan.tier==2 && phase<.1f){
                Squall.sound("block.wood.step",x+2,camera.y(),z-1,.15f,.56f);
            }else{
                for(int r=1;r<=8;r++){
                    float u=x+r*(phase>0?1:-1),v=z+r*.55f;
                    if(!plan.water(u,v-center))continue;
                    Squall.sound(plan.tier==3?"block.pointed_dripstone.drip_water":"block.water.ambient",
                        u,camera.y(),v,plan.tier==1?.28f:.20f,.82f+phase*.17f);
                    break;
                }
            }
        }catch(RuntimeException|LinkageError e){
            badAudio=true;
            System.getLogger("embercrypt.drift").log(System.Logger.Level.WARNING,"Harbour ambience unavailable",e);
        }
    }
    // No Orchard is built for the storm court. Reuse the existing sprite
    // batch, without sampling tiles, scanning entities or allocating particles.
    static boolean hot(float x,float y,float z,float red,float green,float blue){
        if(red<.9f||green<.29f||green>.42f||blue>.14f||y<.74f||y>2.95f)return false;
        float a=abs(x-.5f), b=abs(z-.5f);
        if(max(a,b)>21.9f||a+b>35.2f)return false;
        // Same low-frequency basin as depthcue.frag. No steam from dry tiles.
        float low=.50f+.20f*wave(.45f*x+.25f*z)+.16f*wave(.217f*x-.48f*z);
        return Daybreak.sky.wet+low*.7f>.88f;
    }
    static void courtMist(float[] camera,float x,float y,float z,float time,int quality,
                          int lights,float[] pos,float[] colour){
        if(quality<1||quality>2||lights<=0||Daybreak.sky.wet<.2f)return;
        limit=9;view=camera;x0=x;y0=y;z0=z;
        for(int i=0;i<min(lights,3)*4;i+=4){
            float u=pos[i],v=pos[i+2];
            if(!hot(u,pos[i+1],v,colour[i],colour[i+1],colour[i+2]))continue;
            float force=down(colour[i+3]*2.8f);
            for(int j=0;j<3;j++){
                float age=frac(time*1.25f+j/3f);
                float bend=wave(age*5.1f+j*2.7f)*.17f;
                sprite(u+age*.48f+bend,1.31f+age*1.47f,v-bend,.21f+.45f*age,
                        VAPOUR,1.48f*age*(1-age)*force,age*2+j,0);
            }
        }
    }
    static void start(int sea,float[] camera,float x,float y,float z,float time,int origin,int quality,
                      int lights,float[] positions,float[] radiant){
        sprites=hitCount=0;
        if(seaProgram!=sea){
            seaProgram=sea;countLoc=glGetUniformLocation(sea,"HitCount");
            hitLoc=glGetUniformLocation(sea,"Impacts[0]");coastLoc=glGetUniformLocation(sea,"Coast");
        }
        if(!OFF&&Daybreak.sky.active&&VaultAir.decorations()&&!FloorTide.pauseEffects()){
            pending=0;gateTime=-1;
            glUniform1i(countLoc,0);glUniform4f(coastLoc,4,0,0,-1);
            courtMist(camera,x,y,z,time,quality,lights,positions,radiant);
            return;
        }
        if(OFF || plan==null || !VaultAir.decorations() || FloorTide.pauseEffects()){
            pending=0;gateTime=-1;
            glUniform1i(countLoc,0);glUniform4f(coastLoc,-1,0,0,-1);
            return;
        }
        sample(plan,camera,x,y,z,time,origin,quality,true);
        ambience();
        if(quality>0)for(int i=0;i<min(lights,3)*4;i+=4){
            float u=positions[i],v=positions[i+2];
            if(radiant[i]<radiant[i+2]*1.15f||positions[i+1]>2.7f||!plan.water(u,v))continue;
            for(int j=0;j<2;j++){
                float age=frac(time*1.25f+j*.5f);
                sprite(u+age*.28f,.1f+age*.95f,v,.18f+.31f*age,VAPOUR,age*(1-age),age*2,0);
            }
        }
        float pulse=gateTime<0?-1:(time-gateTime+128)%128;
        if(pulse>4){gateTime=-1;pulse=-1;}
        glUniform4f(coastLoc,plan.tier,plan.sluice[gateSide],plan.sluice[gateSide+1],pulse);
        glUniform1i(countLoc,hitCount);
        if(hitCount>0)glUniform4fv(hitLoc,hits);
    }
    static void draw(){
        if(failed||sprites==0)return;
        try{
            if(program==0){
                program=PortalSurface.link(PortalSurface.resource("drift.vert"),Tides.paint(PortalSurface.resource("drift.frag")));
                cameraLoc=glGetUniformLocation(program,"Camera");
                baseLoc=glGetUniformLocation(program,"Base");
                itemLoc=glGetUniformLocation(program,"Items[0]");
                if(min(cameraLoc,min(baseLoc,itemLoc))<0)throw new IOException("Missing drift uniform");
            }
            glDepthMask(false);
            glUseProgram(program);
            glUniformMatrix4fv(cameraLoc,false,view);
            glUniform3f(baseLoc,x0,y0,z0);
            glUniform4fv(itemLoc,items);
            glDrawArrays(4,0,sprites*6);
        }catch(IOException|RuntimeException|LinkageError problem){
            failed=true;
            System.getLogger("embercrypt.drift").log(System.Logger.Level.WARNING,"Skipping wind batch",problem);
        }finally{glUseProgram(seaProgram);}
    }
    static void close(){
        if(program!=0)glDeleteProgram(program);
        program=seaProgram=sprites=pending=0;
        gateTime=-1;failed=false;plan=null;view=null;
    }
}
