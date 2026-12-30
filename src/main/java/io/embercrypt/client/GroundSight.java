package io.embercrypt.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.embercrypt.*;
import io.embercrypt.Battle.Cast;
import io.embercrypt.Battle.Move;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

/**
 * Depth-tested floor geometry, submitted after opaque actors and bloom, before
 * the interface. A player standing on a warning hides it with both boots.
 * No depth copies, display entities or per-tick terrain scans.
 */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class GroundSight implements AutoCloseable {
    private static final GroundSight WORLD=new GroundSight();
    private static final int MAX_ROWS=96;
    private static Battle drawn;
    private static boolean failed;
    private WeakReference<ClientLevel> level=new WeakReference<>(null);
    private final Map<Key,List<float[]>> cache=new LinkedHashMap<>();
    private final int[] viewport=new int[4];
    private final float[] transform=new float[16];
    private int program,vao,camera,base,tiles,heading,size,light,shape,style;
    private record Key(Move move,double x,double z,double dx,double dz,int deck){}

    // Consume only an exact frame. If a renderer suppresses AFTER_LEVEL, the old
    // projected overlay still works, even when the server reuses a Battle object.
    static boolean consumed(Battle b){
        boolean matched=b!=null&&b==drawn;
        drawn=null;
        return matched;
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        drawn=null;
        var mc=Minecraft.m_91087_();
        if(!VaultView.active()||mc.f_91074_==null){
            WORLD.close();return;
        }
        if(failed||FloorTide.active())return;
        Battle b=ThreatHud.current(VaultNet.frame());
        if(b==null||b.casts().isEmpty()){WORLD.cache.clear();return;}
        try{
            if(WORLD.draw(event,mc.f_91073_,b,VaultView.ground()-1))drawn=b;
        }catch(IOException|RuntimeException|LinkageError ex){
            failed=true;
            WORLD.close();
            System.getLogger("embercrypt.sight").log(System.Logger.Level.WARNING,
                "Using projected warnings until reconnect",ex);
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        WORLD.close();failed=false;drawn=null;
    }

    /** Expand the coarse rejection by a tile's half diagonal. Exact clipping
     * happens in the fragment program, including corners and the safe ring. */
    private static boolean touches(Cast c,double u,double v){
        double reach=c.move().reach+.708,width=c.move().width;
        if(c.move().shape==Battle.Shape.LANE||c.move().shape==Battle.Shape.CROSS){
            double a=u*c.dx()+v*c.dz(),b=abs(v*c.dx()-u*c.dz());
            if(c.move().shape==Battle.Shape.LANE)return a>=-.708&&a<=reach&&b<=width+.708;
            return abs(a)<=reach&&b<=width+.708||b<=reach&&abs(a)<=width+.708;
        }
        double sq=u*u+v*v;
        return sq<=reach*reach&&(c.move().shape!=Battle.Shape.RING||sq>=(width-.708)*(width-.708));
    }
    // The walkable terrain reader recognizes carpets as floor. Account for the
    // extra sixteenth visually as well, so carpet depth cannot hide the warning.
    static double rise(ClientLevel world,int x,int deck,int z){
        var floor=Ground.read(world,x,deck,z);
        if(!floor.walkable())return -1;
        double rise=floor.rise();
        if((floor.steps&1)==0&&!world.m_8055_(new BlockPos(x,deck+1+(int)rise,z)).m_60795_())rise+=.0625;
        return rise;
    }
    List<float[]> mesh(ClientLevel world,Cast c,int deck){
        if(level.get()!=world){cache.clear();level=new WeakReference<>(world);}
        var key=new Key(c.move(),c.x(),c.z(),c.dx(),c.dz(),deck);
        var existing=cache.get(key);
        if(existing!=null)return existing;
        double radius=hypot(c.move().reach,c.move().width);
        int x0=(int)floor(c.x()-radius),x1=(int)floor(c.x()+radius);
        int z0=(int)floor(c.z()-radius),z1=(int)floor(c.z()+radius);
        var batches=new ArrayList<float[]>();
        float[] rows=new float[MAX_ROWS*4];
        int count=0;
        boolean loaded=true;
        for(int z=z0;z<=z1;z++){
            int start=x0;
            double last=-1;
            for(int x=x0;x<=x1+1;x++){
                double height=-1;
                if(x<=x1&&touches(c,x+.5-c.x(),z+.5-c.z())){
                    if(world.m_46805_(new BlockPos(x,deck,z)))height=rise(world,x,deck,z);
                    else loaded=false;
                }
                if(last==height)continue;
                if(last>=0){
                    rows[count++]=(float)(start-c.x());
                    rows[count++]=(float)last;
                    rows[count++]=(float)(z-c.z());
                    rows[count++]=x-start;
                    if(count==rows.length){
                        batches.add(rows);rows=new float[MAX_ROWS*4];count=0;
                    }
                }
                start=x;last=height;
            }
        }
        if(count>0)batches.add(Arrays.copyOf(rows,count));
        if(loaded){
            if(cache.size()>=8)cache.remove(cache.keySet().iterator().next());
            cache.put(key,batches);
        }
        return batches;
    }
    private static void compile(int program,int type,String file)throws IOException{
        int shader=glCreateShader(type);
        if(shader==0)throw new IOException("No shader available");
        try{
            glShaderSource(shader,PortalSurface.resource(file));
            glCompileShader(shader);
            if(glGetShaderi(shader,35713)==0)throw new IOException(glGetShaderInfoLog(shader));
            glAttachShader(program,shader);
        }finally{glDeleteShader(shader);}
    }
    private int uniform(String name)throws IOException{
        int id=glGetUniformLocation(program,name);
        if(id<0)throw new IOException("Missing ground uniform "+name);
        return id;
    }
    private void prepare()throws IOException{
        if(program!=0)return;
        program=glCreateProgram();
        if(program==0)throw new IOException("No ground program available");
        compile(program,35633,"sight.vert");
        compile(program,35632,"sight.frag");
        glLinkProgram(program);
        if(glGetProgrami(program,35714)==0)throw new IOException(glGetProgramInfoLog(program));
        camera=uniform("Camera");base=uniform("Base");tiles=uniform("Tiles[0]");
        heading=uniform("Heading");size=uniform("Size");light=uniform("Light");
        shape=uniform("Shape");style=uniform("Style");
        vao=glGenVertexArrays();
        if(vao==0)throw new IOException("No ground VAO available");
    }
    private static int style(Move move){
        return switch(move){
            case RUNE,FORGE,NOVA,BLOOM,WHIRL,SKY,WEB,FAULT -> 1;
            case TIDE,SURGE,BRINE,RIPPLE,WAVE -> 2;
            case HAMMER,QUAKE,BREAK,AXIS,STAR,SAND,CLEAVE,SCYTHE,ROAR,AXE -> 3;
            default -> 0;
        };
    }

    boolean draw(RenderLevelStageEvent e,ClientLevel world,Battle battle,int deck)throws IOException{
        var mc=Minecraft.m_91087_();
        var rt=mc.m_91385_();
        if(rt.f_83920_<=0||!rt.f_83919_||rt.m_83980_()<=0||!PortalSurface.mainTarget(rt)
                ||rt.f_83915_<1||rt.f_83916_<1||glIsEnabled(3089)||glIsEnabled(2960))return false;
        glGetIntegerv(2978,viewport);
        if(viewport[0]!=0||viewport[1]!=0||viewport[2]!=rt.f_83915_||viewport[3]!=rt.f_83916_)return false;
        var eye=e.getCamera().m_90583_();
        var feet=mc.f_91074_.m_20318_(e.getPartialTick());
        var view=new Matrix4f(RenderSystem.getInverseViewRotationMatrix()).invert();
        new Matrix4f(e.getProjectionMatrix()).mul(view).get(transform);
        try(var state=new PortalSurface.State()){
            prepare();
            glUseProgram(program);glBindVertexArray(vao);
            glUniformMatrix4fv(camera,false,transform);
            glEnable(3042);glBlendEquationSeparate(32774,32774);glBlendFuncSeparate(770,771,0,1);
            glDisable(2884);glEnable(2929);glDepthMask(false);
            int original=glGetInteger(2932);
            try{
                glDepthFunc(515);
                for(Cast c:battle.casts()){
                    var batches=mesh(world,c,deck);
                    if(batches.isEmpty())continue;
                    var m=c.move();
                    glUniform3f(base,(float)(c.x()-eye.f_82479_),(float)(deck+1.006-eye.f_82480_),
                        (float)(c.z()-eye.f_82481_));
                    glUniform3f(heading,(float)c.dx(),(float)c.dz(),(float)cos(m.width));
                    glUniform1i(shape,m.shape.ordinal());glUniform1i(style,style(m));
                    float remaining=min(1,max(0,(c.left()-e.getPartialTick())/max(1,c.total())));
                    glUniform3f(size,(float)m.reach,(float)m.width,remaining);
                    glUniform3f(light,c.contains(feet.f_82479_,feet.f_82481_)?1:0,c.left()<=4?1:0,1-remaining);
                    for(float[] batch:batches){
                        glUniform4fv(tiles,batch);
                        glDrawArrays(4,0,6*(batch.length/4));
                    }
                }
            }finally{glDepthFunc(original);}
        }
        return true;
    }
    @Override public void close(){
        if(vao!=0)glDeleteVertexArrays(vao);
        if(program!=0)glDeleteProgram(program);
        vao=program=0;cache.clear();
    }
}
