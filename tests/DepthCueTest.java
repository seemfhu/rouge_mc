package io.embercrypt.client;

import io.embercrypt.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.*;
import static io.embercrypt.client.ShadeField.*;
import static io.embercrypt.client.DepthCue.Mode.*;
import static org.lwjgl.opengl.GL33C.*;

public final class DepthCueTest {
    private static final int SEED=0x82ed0418, FAR=-28_000_007;
    private static final int BOTH=(1<<Moon.WEST)|(1<<Moon.EAST);
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static int rgba(Result r,int x,int z,int i,int j){
        return r.pixels().getInt(4*(((z+HALF)*SCALE+j)*SIZE+(x+HALF)*SCALE+i));
    }
    private static double floor(Result r,int x,int z){
        for(Row row:r.rows())if(row.z()==z&&row.x()<=x&&row.x()+row.width()>x)return row.y();
        return -1;
    }
    private static void field(){
        for(int tier=0;tier<Arena.TIERS;tier++){
            var atlas=Atlas.generate(SEED,tier);
            var r=bake(new Key(SEED,tier,BOTH,-1));
            check(r.pixels().remaining()==SIZE*SIZE*4&&r.pixels().isDirect(),"atlas extent");
            int count=0,solid=0,cover=0,shadow=0;
            Set<Navigation.Tile> seen=new HashSet<>();
            for(var row:r.rows()){
                check((row.x()>>4)==((row.x()+row.width()-1)>>4),"chunk strip");
                for(int x=row.x();x<row.x()+row.width();x++){
                    check(seen.add(new Navigation.Tile(x,row.z())),"unique receiver");
                    if(crossing(x,row.z()))check(row.width()==1,"independent bridge segment");
                    count++;
                    if((rgba(r,x,row.z(),4,4)>>>24)>45)shadow++;
                    int edge=rgba(r,x,row.z(),0,4)|rgba(r,x,row.z(),7,4);
                    if((edge&0xff00)!=0)solid++;
                    if((edge&0xff)!=0)cover++;
                }
            }
            check(count>1000&&solid>40&&cover>15&&shadow>180,"shadow and both boundary types on tier "+tier);
            int mx=atlas.node(Moon.MARKET).x(),mz=atlas.node(Moon.MARKET).z()-atlas.node(Moon.BOSS).z();
            check(floor(r,mx,mz-1)==1,"head clearance at hanging light");
            check((rgba(r,mx,mz-1,3,7)&255)!=0,"covered passage");
            check(floor(r,mx+8,mz-1)<0,"beam post obstructs movement");
            check((rgba(r,mx+7,mz-1,7,4)&0xff00)!=0,"solid post at its foot");
            check(floor(r,14,0)==2&&floor(r,-14,0)==2,"raised bridge");
            check(floor(r,11,0)==1&&floor(r,-12,0)==1.5,"causeway half step");
            if(tier==2){
                var open=bake(new Key(SEED,tier,0,-1));
                check(floor(open,14,0)<0&&floor(open,-14,0)<0,"water receives no floor patch");
                check(floor(open,10,36)==1,"south door open");
                var closed=bake(new Key(SEED,tier,0,Moon.SOUTH));
                check(floor(closed,10,36)<0,"south door closed");
            }
        }
    }
    static void key(int modifiers){
        VaultView.key(new InputEvent.Key(){
            public int getKey(){return 297;}public int getModifiers(){return modifiers;}public int getAction(){return 1;}
        });
    }
    static void render()throws Exception{
        Files.deleteIfExists(DepthCue.file());Files.deleteIfExists(DepthCue.lightingFile());
        var mc=Minecraft.m_91087_();
        var level=new GroundSightTest.Tiles();mc.f_91073_=level;
        var f=new VaultNet.Frame(0,Journey.Phase.OPEN.ordinal(),0,0,0,0,0,0,0,0,0,0,FAR,0,0).route(SEED,Moon.SOUTH,0);
        WaterHudTest.set("latest",f);
        int cz=f.atlas().node(Moon.BOSS).z()+FAR;
        VaultView.anchor(.5,98.16,cz+36.5);
        mc.f_91074_=new LocalPlayer(){
            public Vec3 m_20318_(float t){check(t==.5f,"pose interpolation");return new Vec3(.5,97,cz+36.5);}
        };
        var early=new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}};
        var world=new RenderLevelStageEvent();
        var rt=BloomTest.target(1280,720);
        BloomTest.start();glDepthFunc(513);glDisable(2929);
        glPixelStorei(3314,33);glPixelStorei(3315,2);glPixelStorei(3316,9);
        var saved=Map.copyOf(state);var flags=Set.copyOf(enabled);
        check(DepthCue.setting()==GUIDE,"default full");
        key(0);check(DepthCue.setting()==GUIDE,"plain F8 independent");
        key(1);DepthCue.logout(null);check(DepthCue.setting()==SHADOW,"persist shadow only");
        key(1);check(DepthCue.setting()==OFF,"off");DepthCue.render(early);
        key(1);check(DepthCue.setting()==GUIDE,"cycle");
        DepthCue.render(world);
        FloorTide.receive(new VaultNet.PassageCue(42,VaultNet.PassageCue.FLOOR,3,FAR),System.nanoTime());
        DepthCue.render(early);FloorTide.logout(null);
        check(live.isEmpty()&&draws==0,"no late overlay or transition");
        try(var pass=new DepthCue()){
            glBindFramebuffer(36160,6);check(!pass.draw(early,f,GUIDE),"foreign target");glBindFramebuffer(36160,17);
            glEnable(2960);check(!pass.draw(early,f,GUIDE),"stencil");glDisable(2960);
            rt.f_83919_=false;check(!pass.draw(early,f,GUIDE),"missing depth");rt.f_83919_=true;
            long limit=System.nanoTime()+8_000_000_000L;
            while(!pass.draw(early,f,GUIDE)&&System.nanoTime()<limit)Thread.sleep(2);
            check(groundBatches>=1&&draws==groundBatches+1&&waterUploads==2,"shadows then occlusion");
            int before=draws;pass.draw(early,f,SHADOW);
            check(draws==before*2-1&&waterUploads==2,"shadow only and reuse");
            before=draws;level.loaded=false;pass.draw(early,f,SHADOW);
            check(draws==before,"skip unloaded sections");level.loaded=true;
            check(saved.equals(state)&&flags.equals(enabled)&&depthCopies==0&&colourCopies==0,"no screen capture, depth state restored");
            check(DepthCue.quality()==DepthCue.Quality.BALANCED,"balanced default");
            key(2);check(DepthCue.quality()==DepthCue.Quality.HIGH&&DepthCue.setting()==GUIDE,"control binding");
            DepthCue.logout(null);
            check(DepthCue.quality()==DepthCue.Quality.HIGH,"quality persistence");
            pass.draw(early,f,GUIDE);
            check(waterUploads==2,"balanced and high share textures");
            key(2);check(DepthCue.quality()==DepthCue.Quality.OFF,"base shadows");
            limit=System.nanoTime()+8_000_000_000L;
            while(waterUploads==2&&System.nanoTime()<limit){pass.draw(early,f,GUIDE);Thread.sleep(5);}
            check(waterUploads==3,"no irradiance in base mode");
            key(2);check(DepthCue.quality()==DepthCue.Quality.LOW,"low mode");
            pass.draw(early,f,GUIDE);
            check(waterUploads==3,"low uses only old atlas");
            key(2);check(DepthCue.quality()==DepthCue.Quality.BALANCED,"quality cycle");
            limit=System.nanoTime()+8_000_000_000L;
            while(waterUploads==3&&System.nanoTime()<limit){pass.draw(early,f,GUIDE);Thread.sleep(5);}
            check(waterUploads==5,"return to balanced");
            var combat=new VaultNet.Frame(0,Journey.Phase.COMBAT.ordinal(),0,0,0,0,0,0,0,0,0,0,FAR,0,0)
                    .route(SEED,Moon.SOUTH,0);
            limit=System.nanoTime()+8_000_000_000L;
            while(waterUploads==5&&System.nanoTime()<limit){pass.draw(early,combat,GUIDE);Thread.sleep(5);}
            check(waterUploads==7,"seal refreshes both maps");
            before=draws;
            pass.draw(early,combat,GUIDE);
            int baseDraws=draws-before;
            var queue=VaultNet.class.getDeclaredField("lights");
            queue.setAccessible(true);
            @SuppressWarnings("unchecked")
            var inbox=(ArrayDeque<VaultNet.Lights>)queue.get(null);
            int loc=VaultNet.LightRay.point(1,2,36);
            var light=new VaultNet.LightRay(loc,loc,VaultNet.Tint.FIRE,0,14);
            inbox.add(new VaultNet.Lights(FAR,SEED,0,combat.node(),List.of(light)));
            before=draws;
            int inputs=groundBatches;
            pass.draw(early,combat,GUIDE);
            // The fixture counts each vec4 array submission. The locator draws
            // once without one. Positions and colors contribute two more.
            check(inbox.isEmpty()&&groundBatches-inputs==baseDraws+1,"spell data reaches shader");
            check(draws-before==baseDraws&&waterUploads==7,"no per-spell draw or texture upload");
            check(saved.equals(state)&&flags.equals(enabled),"illuminated frame rollback");
            failAt=5;boolean caught=false;
            try{pass.draw(early,combat,GUIDE);}catch(IllegalStateException expected){caught=true;}
            failAt=0;
            check(caught&&saved.equals(state)&&flags.equals(enabled),"failure rollback");
        }
        check(live.isEmpty(),"no leaking texture");
        VaultNet.clear();DepthCue.logout(null);Files.deleteIfExists(DepthCue.file());Files.deleteIfExists(DepthCue.lightingFile());
    }
    public static void main(String[] args)throws Exception{
        field();render();
        System.out.println("Pass: eight shadow fields, clearance vs posts, lift and seals, far coordinates, no readback, marker isolation, Shift+F8, Ctrl+F8, shared textures and GL cleanup.");
    }
}
