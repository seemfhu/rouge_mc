package io.embercrypt.client;

import io.embercrypt.*;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.*;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.opengl.GL;
import static io.embercrypt.client.LagoonMap.*;
import static org.lwjgl.opengl.GL33C.*;

public final class LagoonTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static int rgba(ByteBuffer data,int x,int z){
        return data.getInt(((z+HALF)*SCALE*SIZE+(x+HALF)*SCALE)*4);
    }
    static void water(){
        for(int tier=0;tier<Arena.TIERS;tier++){
            Atlas a=Atlas.generate(0x82ed0418,tier);
            int center=a.node(Moon.BOSS).z();
            var raw=MoonCity.build(a);
            var mask=new HashSet<Navigation.Tile>();
            for(var c:raw)if(c.block().equals("water"))mask.add(new Navigation.Tile(c.x(),c.z()-center));
            for(var c:raw)if(c.y()==Arena.Y&&!c.block().equals("air"))mask.remove(new Navigation.Tile(c.x(),c.z()-center));
            var data=bake(a,0);
            check(data.remaining()==1048576&&data.isDirect(),"one 1 MiB atlas");
            int lights=0,moon=0,lake=0;
            for(int z=-HALF;z<HALF;z++)for(int x=-HALF;x<HALF;x++){
                int alpha=rgba(data,x,z)&255;
                check((alpha!=0)==mask.contains(new Navigation.Tile(x,z)),"dry land or water mask, tier "+tier);
                if(alpha>200)lights++;
                if(alpha!=0){if((rgba(data,x,z)&256)!=0)moon++;else lake++;}
            }
            check(moon>10&&lake>10,"both shaded water and open water");
            check(lights>=10,"missing lamp reflections");
            if(tier==2){
                check(bake(a,0).equals(data),"reproducible field");
                int seen=Moon.mark(0,Moon.WEST),west=gates(seen),east=gates(Moon.mark(0,Moon.EAST));
                check(west!=east&&gates(Moon.mark(seen,Moon.EAST))==(west|east),"independent bridges");
                check(gates(Moon.mark(seen,Moon.MARKET))==west,"visiting a shop keeps cache");
                var one=bake(a,west);var other=bake(a,east);var both=bake(a,west|east);
                for(int sign:new int[]{-1,1})for(int x=13;x<=22;x++)for(int z=-2;z<=2;z++){
                    check(rgba(data,sign*x,z)!=0&&rgba(both,sign*x,z)==0,"raised bridge is dry");
                    check((rgba(one,sign*x,z)==0)==(sign<0)&&(rgba(other,sign*x,z)==0)==(sign>0),"correct causeway");
                }
            }
        }
    }
    static class City extends ClientLevel{
        boolean vault=true,loaded=true;
        public ResourceKey<Level> m_46472_(){
            return ResourceKey.m_135785_(null,new ResourceLocation(vault?"embercrypt":"minecraft",vault?"vault":"overworld"));
        }
        public boolean m_46805_(BlockPos b){return loaded;}
    }
    static boolean untilReady(Lagoon pass,RenderLevelStageEvent e,VaultNet.Frame f,int uploads)throws Exception{
        long limit=System.nanoTime()+5_000_000_000L;
        do{
            if(pass.draw(e,f,.86f)&&waterUploads==uploads)return true;
            Thread.sleep(2);
        }while(System.nanoTime()<limit);
        return false;
    }
    static void render()throws Exception{
        var mc=Minecraft.m_91087_();var world=new City();
        mc.f_91074_=new LocalPlayer();mc.f_91073_=world;
        var event=new RenderLevelStageEvent();
        var rt=BloomTest.target(1920,1080);BloomTest.start();
        glDepthFunc(513);glDisable(2929);
        glPixelStorei(3314,17);glPixelStorei(3315,21);glPixelStorei(3316,7);
        var snapshot=Map.copyOf(state);var flags=Set.copyOf(enabled);
        int origin=-28_000_007;
        var f=new VaultNet.Frame(6,1,0,0,0,0,0,0,0,0,0,0,origin,0,0).route(0x82ed0418,Moon.SOUTH,0);
        var a=f.atlas();
        VaultView.anchor(.5,Arena.height(f.room())+2.16,origin+a.node(Moon.BOSS).z()+.5);
        try(var pass=new Lagoon()){
            rt.f_83919_=false;check(!pass.draw(event,f,1),"no depth");rt.f_83919_=true;
            glEnable(3089);check(!pass.draw(event,f,1),"scissor");glDisable(3089);
            glBindFramebuffer(36160,5);check(!pass.draw(event,f,1),"foreign target");glBindFramebuffer(36160,17);
            check(untilReady(pass,event,f,1),"initial async map");
            check(draws==1&&live.size()==3,"only one water draw and one texture");
            check(snapshot.equals(state)&&flags.equals(enabled),"restore GL state and unpack alignment");
            world.loaded=false;check(!pass.draw(event,f,1),"skip unloaded chunks");world.loaded=true;
            int gen=serial;
            check(pass.draw(event,f.route(f.seed(),Moon.WEST,1),1.27f)&&serial==gen&&waterUploads==1,"no re-bake for movement");
            var open=f.route(f.seed(),Moon.WEST,Moon.mark(0,Moon.WEST));
            check(untilReady(pass,event,open,2)&&serial==gen,"replace water after bridge");
            GL.getCapabilities().OpenGL33=false;samplerChanges=0;
            check(pass.draw(event,open,1)&&samplerChanges==0,"GL 3.2");
            GL.getCapabilities().OpenGL33=true;
        }
        check(live.isEmpty()&&depthCopies==0&&colourCopies==0,"no framebuffer copy or resource leak");
        for(int fault:new int[]{3,4,5,9}){
            failAt=fault;boolean thrown=false;
            try(var pass=new Lagoon()){untilReady(pass,event,f,waterUploads+1);}
            catch(IOException|IllegalStateException ex){thrown=true;}
            check(thrown&&live.isEmpty()&&snapshot.equals(state)&&flags.equals(enabled),"rollback "+fault);
        }
        failAt=draws=0;
        var config=FMLPaths.CONFIGDIR.get().resolve("embercrypt-water.txt");
        Files.deleteIfExists(config);
        WaterHudTest.set("latest",f);
        var shiftF9=new InputEvent.Key(){
            public int getKey(){return 298;}public int getModifiers(){return 1;}public int getAction(){return 1;}
        };
        check(Lagoon.setting()==Lagoon.Mode.SOFT,"default");
        VaultBloom.key(shiftF9);Lagoon.logout(null);check(Lagoon.setting()==Lagoon.Mode.CLEAR,"persistent water");
        VaultBloom.key(shiftF9);check(Lagoon.setting()==Lagoon.Mode.OFF,"independent switch");
        Lagoon.render(event);VaultBloom.render(event);
        check(draws==10,"Shift+F9 leaves default bloom alone");VaultBloom.logout(null);
        VaultBloom.key(shiftF9);
        FloorTide.receive(new VaultNet.PassageCue(12,VaultNet.PassageCue.FLOOR,9,origin),System.nanoTime());
        Lagoon.render(event);FloorTide.logout(null);check(live.isEmpty(),"skip clouds");
        for(int i=0;i<1000&&draws==10;i++){Lagoon.render(event);Thread.sleep(2);}
        check(draws==11,"render in vault");
        var early=new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_TRIPWIRE_BLOCKS;}};
        Lagoon.render(early);check(draws==12,"water before particle depth writes");
        Lagoon.render(event);check(draws==12,"no duplicate late water");
        glBindFramebuffer(36160,5);Lagoon.render(early);glBindFramebuffer(36160,17);
        Lagoon.render(event);check(draws==13,"water fallback if early target is foreign");
        world.vault=false;Lagoon.render(event);check(live.isEmpty(),"leave vault");
        Lagoon.logout(null);VaultNet.clear();Files.deleteIfExists(config);
    }
    public static void main(String[] args)throws Exception{
        water();render();
        System.out.println("Pass: eight water masks, lanterns, both bridge orders, loaded sections, far origins, one draw, GL rollback, independent Shift+F9, transition and exit.");
    }
}
