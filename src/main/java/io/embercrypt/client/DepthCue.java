package io.embercrypt.client;

import io.embercrypt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import static io.embercrypt.client.ShadeField.*;
import static org.lwjgl.opengl.GL33C.*;

/** Terrain-only depth. Run before the existing floor markers and before
 * entities so a player, an enemy or a spell cannot occlude itself. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class DepthCue implements AutoCloseable {
    private static final DepthCue LIVE=new DepthCue();
    private static final System.Logger LOG=System.getLogger("embercrypt.depthcue");
    private static final int TEX=3553;
    private static boolean failed;
    enum Mode {
        GUIDE("阴影与通行提示"), SHADOW("仅光影"), OFF("关闭");
        final String label;
        Mode(String label){this.label=label;}
    }
    enum Quality {
        LOW("性能",2), BALANCED("均衡",5), HIGH("精致",8), OFF("仅保留原有阴影",0);
        final String label;
        final int limit;
        Quality(String label,int limit){this.label=label;this.limit=limit;}
        boolean lit(){return this==BALANCED||this==HIGH;}
    }
    private static Mode mode;
    private static Quality quality;
    static Path file(){return FMLPaths.CONFIGDIR.get().resolve("embercrypt-depth.txt");}
    static Path lightingFile(){return FMLPaths.CONFIGDIR.get().resolve("embercrypt-lighting.txt");}
    private static <E extends Enum<E>> E read(Path path,E fallback){
        try{
            if(Files.isRegularFile(path))return Enum.valueOf(fallback.getDeclaringClass(),
                    Files.readString(path).strip().toUpperCase(Locale.ROOT));
        }catch(IOException|SecurityException|IllegalArgumentException ignored){}
        return fallback;
    }
    static Mode setting(){
        if(mode==null)mode=read(file(),Mode.GUIDE);
        return mode;
    }
    static Quality quality(){
        if(quality==null)quality=read(lightingFile(),Quality.BALANCED);
        return quality;
    }
    static void toggle(){
        mode=failed?Mode.OFF:Mode.values()[(setting().ordinal()+1)%Mode.values().length];
        failed=false;
        save(file(),mode,"地形辨识 · "+mode.label);
    }
    static void cycleQuality(){
        quality=Quality.values()[(quality().ordinal()+1)%Quality.values().length];
        String hint=setting()==Mode.OFF?" · Shift+F8 开启地形光影":"";
        save(lightingFile(),quality,"沉月光影 · "+quality.label+hint);
    }
    private static void save(Path path,Enum<?> value,String note){
        try{
            Files.createDirectories(path.getParent());
            Files.writeString(path,value.name().toLowerCase(Locale.ROOT)+"\n");
        }catch(IOException|SecurityException ex){note+=" · 仅本次生效";}
        Minecraft.m_91087_().f_91074_.m_5661_(Component.m_237113_(note),true);
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void render(RenderLevelStageEvent e){
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES){PlayerContour.finish();return;}
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS)return;
        PlayerContour.begin(null);
        var f=VaultNet.frame();
        var player=Minecraft.m_91087_().f_91074_;
        if(failed||!VaultView.active()||player==null||f==null||f.room()<0||f.room()>=Arena.COUNT||
                !Moon.series(f.seed())||setting()==Mode.OFF){
            LIVE.close();SpellLights.clear();PlayerContour.release();return;
        }
        if(!player.m_6084_()||VaultView.ground()!=Arena.height(f.room())+1){SpellLights.clear();return;}
        try{
            if(FloorTide.pauseEffects()){
                SpellLights.clear();
                LIVE.schedule(new Plan(Key.from(f),quality().lit()));
                return;
            }
            if(mode==Mode.GUIDE)PlayerContour.begin(player);else PlayerContour.release();
            LIVE.draw(e,f,mode);
        }catch(IOException|RuntimeException|LinkageError ex){
            failed=true;LIVE.close();
            LOG.log(System.Logger.Level.WARNING,"Terrain cues disabled. Shift+F8 to turn off, then retry.",ex);
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        LIVE.close();SpellLights.clear();PlayerContour.reset();failed=false;mode=null;quality=null;
    }

    private record Section(BlockPos probe,List<Row> rows){}
    private final int[] viewport=new int[4];
    private final float[] transform=new float[16],batch=new float[96*4];
    private int program,vao,texture,camera,base,feet,tiles,kind;
    private final float[] points=new float[8*4],colors=new float[8*4];
    private int irradiance,qualityLevel,time,lightCount,sources,radiance;
    private record Plan(Key key,boolean lit){}
    private Plan installed,pending;
    private CompletableFuture<Result> worker;
    private List<Row> rows,walls;
    private List<Section> sections,facades;
    private int center,deck;
    private final BitSet confirmed=new BitSet(5*SIDE),raised=new BitSet(5*SIDE);

    private void prepare()throws IOException{
        if(program!=0)return;
        program=PortalSurface.link(PortalSurface.resource("depthcue.vert"),PortalSurface.resource("depthcue.frag"));
        vao=glGenVertexArrays();texture=atlas();
        if(vao==0||texture==0)throw new IOException("Cannot allocate shadow atlas");
        glUseProgram(program);
        camera=glGetUniformLocation(program,"Camera");base=glGetUniformLocation(program,"Base");
        feet=glGetUniformLocation(program,"Feet");tiles=glGetUniformLocation(program,"Tiles[0]");
        kind=glGetUniformLocation(program,"Kind");
        glUniform1i(glGetUniformLocation(program,"Shade"),0);
        glUniform1f(glGetUniformLocation(program,"Strength"),1);
        glUniform1i(glGetUniformLocation(program,"Irradiance"),1);
        qualityLevel=glGetUniformLocation(program,"Quality");time=glGetUniformLocation(program,"Time");
        lightCount=glGetUniformLocation(program,"LightCount");
        sources=glGetUniformLocation(program,"Sources[0]");radiance=glGetUniformLocation(program,"Radiance[0]");
    }
    private static int atlas()throws IOException{
        int id=glGenTextures();
        if(id==0)throw new IOException("Cannot allocate lighting atlas");
        glBindTexture(TEX,id);
        glTexParameteri(TEX,10241,9729);glTexParameteri(TEX,10240,9729);
        glTexParameteri(TEX,10242,33071);glTexParameteri(TEX,10243,33071);
        return id;
    }
    // Reindex by real section boundaries even when a multiplayer origin is
    // off-grid or the slab above a causeway lies in a different Y section.
    private void index(int cz,int y){
        center=cz;deck=y;confirmed.clear();raised.clear();
        sections=group(rows,false);
        facades=group(walls,true);
    }
    private List<Section> group(List<Row> list,boolean wall){
        var groups=new LinkedHashMap<BlockPos,List<Row>>();
        for(Row r:list){
            // Wall strips start on the positive face of their owning voxel.
            boolean alongZ=wall&&r.width()>0;
            int x=r.x()-(alongZ?1:0),z=r.z()-(wall&&!alongZ?1:0);
            int y=deck+(wall?(int)r.y():(int)Math.ceil(r.y())-1);
            for(int left=Math.abs(r.width());left>0;){
                var block=new BlockPos(x&~15,y&~15,(center+z)&~15);
                int n=Math.min(left,16-((alongZ?center+z:x)&15));
                if(wall){
                    // The draw must track each independently rising bridge cell.
                    for(int i=0;i<n;i++)if(crossing(x+(alongZ?0:i),z+(alongZ?i:0))){
                        n=Math.max(1,i);break;
                    }
                }
                var part=wall?new Row(x+(alongZ?1:0),z+(alongZ?0:1),r.y(),alongZ?n:-n):r;
                groups.computeIfAbsent(block,k->new ArrayList<>()).add(part);
                left-=n;
                if(alongZ)z+=n;else x+=n;
            }
        }
        var result=new ArrayList<Section>();
        groups.forEach((p,b)->result.add(new Section(p,b)));
        return result;
    }
    private void flush(int n){
        glUniform4fv(tiles,batch);
        glDrawArrays(4,0,n/4*6);
    }
    private void surfaces(Minecraft mc,List<Section> groups,int layer){
        var view=VaultView.projection();
        glUniform1i(kind,layer);
        int n=0;
        for(var section:groups){
            var pos=section.probe;
            if(view!=null){
                var at=view.project(pos.m_123341_()+8,deck+1,pos.m_123343_()+8);
                if((Math.abs(at.x())-1)*view.halfHeight()*view.aspect()>12||
                        (Math.abs(at.z())-1)*view.halfHeight()>12)continue;
            }
            if(!mc.f_91073_.m_46805_(pos)||!mc.f_91060_.m_202430_(pos))continue;
            for(var r:section.rows){
                // The server raises two bridge segments per tick. Do not draw
                // the final deck over a segment which is still water.
                if(layer==3){
                    int x=r.x()-(r.width()>0?1:0),z=r.z()-(r.width()<0?1:0);
                    if(crossing(x,z)){
                        int id=(z+2)*SIDE+x+HALF;
                        if(!confirmed.get(id)&&!raised.get(id)){
                            if(Ground.read(mc.f_91073_,x,deck,center+z)==Navigation.Surface.VOID)continue;
                            raised.set(id);
                        }
                    }
                }else if(crossing(r.x(),r.z())){
                    int id=(r.z()+2)*SIDE+r.x()+HALF;
                    if(!confirmed.get(id)){
                        var real=Ground.read(mc.f_91073_,r.x(),deck,center+r.z());
                        if(!real.walkable()||real.rise()+1!=r.y())continue;
                        // Lifts are monotonic. Installing a new gate or room
                        // layout clears this cache, as does changing origin.
                        confirmed.set(id);
                    }
                }
                batch[n++]=r.x();batch[n++]=r.y();batch[n++]=r.z();batch[n++]=r.width();
                if(n==batch.length){flush(n);n=0;}
            }
        }
        if(n>0)flush(n);
    }
    // Coalesce changes while one job is in flight. Never wait on the GL thread.
    private boolean schedule(Plan plan){
        if(worker!=null&&worker.isDone()&&!plan.equals(pending)){worker=null;pending=null;}
        if(!plan.equals(installed)&&worker==null){
            pending=plan;
            worker=CompletableFuture.supplyAsync(()->ShadeField.bake(plan.key,plan.lit));
        }
        return worker!=null&&worker.isDone()&&plan.equals(pending);
    }
    boolean draw(RenderLevelStageEvent e,VaultNet.Frame f,Mode selected)throws IOException{
        var mc=Minecraft.m_91087_();
        var rt=mc.m_91385_();
        if(selected==Mode.OFF||rt.f_83920_<=0||!rt.f_83919_||!PortalSurface.mainTarget(rt)||
                glIsEnabled(3089)||glIsEnabled(2960)||glGetInteger(34854)!=0||glGetInteger(35055)!=0||
                glGetFramebufferAttachmentParameteri(36009,36096,36048)==0)return false;
        glGetIntegerv(2978,viewport);
        if(viewport[0]!=0||viewport[1]!=0||viewport[2]!=rt.f_83915_||viewport[3]!=rt.f_83916_)return false;
        var key=Key.from(f);
        var preset=quality();
        var plan=new Plan(key,preset.lit());
        boolean update=schedule(plan);
        if(!update&&(installed==null||installed.key.seed()!=key.seed()||installed.key.tier()!=key.tier()))return false;
        var eye=e.getCamera().m_90583_();
        var actor=mc.f_91074_.m_20318_(e.getPartialTick());
        int cz=f.origin()+f.atlas().node(Moon.BOSS).z(),y=Arena.height(f.room());
        if(Math.abs(actor.f_82481_-cz)>HALF||Math.abs(actor.f_82479_)>HALF||Math.abs(actor.f_82480_-y)>18)return false;
        new Matrix4f(e.getProjectionMatrix()).mul(e.getPoseStack().m_85850_().m_252922_()).get(transform);
        try(var state=new PortalSurface.State()){
            glActiveTexture(33985);
            int second=GL.getCapabilities().OpenGL33?glGetInteger(35097):0;
            glActiveTexture(33984);
            int sampler=GL.getCapabilities().OpenGL33?glGetInteger(35097):0;
            int depth=glGetInteger(2932);
            try{
                if(sampler!=0)glBindSampler(0,0);
                if(second!=0)glBindSampler(1,0);
                prepare();glBindTexture(TEX,texture);
                if(update){
                    var result=worker.join();
                    PortalSurface.uploadRGBA(SIZE,result.pixels());
                    if(plan.lit){
                        glActiveTexture(33985);
                        if(irradiance==0)irradiance=atlas();else glBindTexture(TEX,irradiance);
                        PortalSurface.uploadRGBA(LIGHT_SIZE,result.lighting());
                    }else if(irradiance!=0){glDeleteTextures(irradiance);irradiance=0;}
                    rows=result.rows();walls=result.walls();
                    installed=plan;pending=null;worker=null;sections=null;
                }
                boolean lit=plan.lit&&installed.lit;
                glActiveTexture(33985);glBindTexture(TEX,lit?irradiance:texture);
                if(sections==null||center!=cz||deck!=y)index(cz,y);
                glUseProgram(program);glBindVertexArray(vao);
                glUniformMatrix4fv(camera,false,transform);
                glUniform3f(base,(float)-eye.f_82479_,(float)(deck-eye.f_82480_),(float)(center-eye.f_82481_));
                glUniform3f(feet,(float)actor.f_82479_,(float)(actor.f_82480_-deck),(float)(actor.f_82481_-center));
                glDisable(2884);glEnable(2929);glDepthMask(false);
                glEnable(3042);glBlendEquationSeparate(32774,32774);glBlendFuncSeparate(1,771,0,1);
                glDepthFunc(515);
                glUniform1i(qualityLevel,lit?(preset==Quality.HIGH?2:1):0);
                glUniform1f(time,(Math.floorMod(mc.f_91073_.m_46467_(),2560)+e.getPartialTick())*.05f);
                int lights=0;
                if(preset.limit>0)lights=SpellLights.sample(f,e.getPartialTick(),center,deck,preset.limit,points,colors);
                else SpellLights.clear();
                glUniform1i(lightCount,lights);
                if(lights>0){glUniform4fv(sources,points);glUniform4fv(radiance,colors);}
                surfaces(mc,sections,selected==Mode.GUIDE&&key.equals(installed.key)?0:2);
                if(lit&&key.equals(installed.key))surfaces(mc,facades,3);
            }finally{
                glDepthFunc(depth);
                if(sampler!=0)glBindSampler(0,sampler);
                if(second!=0)glBindSampler(1,second);
            }
        }
        return true;
    }
    @Override public void close(){
        if(worker!=null)worker.cancel(false);
        worker=null;pending=installed=null;rows=walls=null;sections=facades=null;
        if(texture!=0)glDeleteTextures(texture);
        if(irradiance!=0)glDeleteTextures(irradiance);
        if(vao!=0)glDeleteVertexArrays(vao);
        if(program!=0)glDeleteProgram(program);
        irradiance=texture=vao=program=0;
    }
}
