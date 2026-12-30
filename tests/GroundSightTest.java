package io.embercrypt.client;

import java.util.*;
import io.embercrypt.*;
import net.minecraft.world.phys.Vec3;
import io.embercrypt.Battle.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

public final class GroundSightTest {
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    static final int DECK=Arena.Y;
    static final class Tiles extends ClientLevel {
        int reads;
        boolean loaded=true,stepped;
        final Map<String,Block> ids=new HashMap<>();
        Tiles(){BuiltInRegistries.f_256975_=k->ids.computeIfAbsent(k.toString(),s->new Block());}
        public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(null,new ResourceLocation("embercrypt","vault"));}
        public boolean m_46805_(BlockPos p){return loaded;}
        BlockState state(String name){
            return new BlockState(){
                final Block self=ids.computeIfAbsent("minecraft:"+name,s->new Block());
                public boolean m_60795_(){return name.equals("air");}
                public boolean m_60713_(Block b){return self==b;}
            };
        }
        public BlockState m_8055_(BlockPos p){
            reads++;
            int x=p.m_123341_(),dy=p.m_123342_()-DECK;
            if(stepped){
                if(x==-2)return state("air");
                if(x==-1)return state("stone");
                if(x==1&&dy==1)return state("smooth_sandstone_slab");
                if(x==2&&dy==1)return state("moss_carpet");
                if(x==3&&dy==0)return state("chiseled_stone_bricks");
                if(x==3&&dy==1)return state("stone");
            }
            return state(dy==0?"stone":"air");
        }
    }
    private static Battle fight(Cast c){return new Battle(0,0,Moon.SOUTH,-1,0,0,1,0,List.of(c));}
    private static void set(String field,Object value)throws Exception{
        var target=VaultNet.class.getDeclaredField(field);target.setAccessible(true);target.set(null,value);
    }
    private static void meshes(){
        var tiles=new Tiles();
        try(var ground=new GroundSight()){
            double x=.375,z=-28499535.308;
            for(Move move:Move.values()){
                var c=new Cast(1,move,x,z,.8,.6,18,25);
                var mesh=ground.mesh(tiles,c,DECK);
                int reads=tiles.reads;
                check(mesh==ground.mesh(tiles,new Cast(1,move,x,z,.8,.6,7,25),DECK)&&reads==tiles.reads,
                    "countdown reuses geometry");
                // An empty or overly aggressive coarse rejection would erase some
                // genuinely dangerous pixels, especially along diagonal lanes.
                boolean[][] land=new boolean[52][52];
                for(float[] batch:mesh){
                    check(batch.length<=384&&batch.length%4==0,"GL uniform budget");
                    for(int i=0;i<batch.length;i+=4){
                        for(int j=0;j<batch[i+3];j++){
                            int u=(int)round(x+batch[i])+j,v=(int)round(z+batch[i+2])-((int)floor(z));
                            check(!land[26+u][26+v],"non-overlapping floor triangles");
                            land[26+u][26+v]=true;
                        }
                    }
                }
                for(double u=-21;u<=21;u+=.25)for(double v=-21;v<=21;v+=.25)
                    if(c.contains(x+u,z+v))check(land[26+(int)floor(x+u)][26+(int)(floor(z+v)-floor(z))],"missed "+move);
            }
            var sample=new Cast(1,Move.QUAKE,.5,.5,1,0,3,23);
            tiles.stepped=true;
            check(GroundSight.rise(tiles,-2,DECK,0)<0&&GroundSight.rise(tiles,-1,DECK,0)<0,"wall or void");
            double[] heights={0,.5,.0625,1};
            for(int i=0;i<4;i++)check(GroundSight.rise(tiles,i,DECK,0)==heights[i],"rise "+i);
            var level=new Tiles();level.loaded=false;
            check(ground.mesh(level,sample,DECK).isEmpty(),"no unloaded terrain");
            level.loaded=true;
            check(!ground.mesh(level,sample,DECK).isEmpty(),"retry as chunks load");
        }
    }
    private static void anchor(){
        double x=.123,z=-28499535.308;
        var attack=new Cast(1,Move.RUNE,x,z,1,0,3,26);
        var battle=fight(attack);
        for(double d:new double[]{0,2.2499,2.25,2.2501}){
            var standing=GroundSight.locate(x+d,z,97,97,battle);
            var jump=GroundSight.locate(x+d,z,98.2,97,battle);
            check(standing.risk()==attack.contains(x+d,z)&&standing.risk()==jump.risk(),"horizontal hit check");
            check(!standing.airborne()&&jump.airborne()&&jump.sole()==98.2
                &&jump.ground()==standing.ground()&&jump.x()==x+d&&jump.z()==z,"world jump");
        }
        check(GroundSight.locate(x,z,97,Double.NaN,null)==null,"no invented floor over void");
        check(!GroundSight.locate(x,z,97.0625,97,null).airborne(),"no jump on carpet");
        check(!GroundSight.locate(x,z,97,97,fight(new Cast(1,Move.RUNE,x,z,1,0,0,26))).risk(),"expired hazard");
    }

    private static void states()throws Exception{
        var mc=Minecraft.m_91087_();
        var world=new Tiles();
        var hero=new LocalPlayer(){
            double lift;
            public double m_20185_(){return 6;}
            public double m_20186_(){return DECK+1;}
            public double m_20189_(){return 7;}
            public Vec3 m_20318_(float t){
                check(t==.5f,"partial tick");
                return new Vec3(.23,DECK+1+lift,.63);
            }
        };
        mc.f_91073_=world;mc.f_91074_=hero;
        var frame=new VaultNet.Frame(0,1,0,0,0,0,0,0,0,0,0,0,0,0,0).route(0x82ed0123,Moon.SOUTH,0);
        set("latest",frame);
        var battle=fight(new Cast(2,Move.RUNE,.5,.5,1,0,3,26));
        set("battle",battle);
        var terrain=new RenderLevelStageEvent(){
            public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}
        };
        var event=new RenderLevelStageEvent();
        var rt=BloomTest.target(1152,720);BloomTest.start();glDepthFunc(513);glDisable(2929);
        var saved=Map.copyOf(state);var flags=Set.copyOf(enabled);
        GroundSight.render(terrain);GroundSight.render(event);
        check(groundBatches==2&&draws==2&&depthCopies==0&&colourCopies==0,"one cast + floor, no duplicate late pass");
        check(abs(lastSightTiles[0]+1.23)<.0001&&abs(lastSightTiles[2]+1.63)<.0001,"interpolated floor and danger chevrons");
        check(flags.equals(enabled)&&saved.equals(state),"restore depth, texture, blend and program");
        hero.lift=1.2;
        set("battle",null);
        GroundSight.render(event);
        check(groundBatches==3&&draws==5,"jump has ground, tether and sole even without battle");
        hero.lift=0;
        set("latest",null);
        rt.f_83919_=false;GroundSight.render(terrain);GroundSight.render(event);rt.f_83919_=true;
        check(groundBatches==4&&draws==6,"active depth attachment without main texture, frame or GUI");
        glEnable(2960);GroundSight.render(terrain);glDisable(2960);
        GroundSight.render(event);
        check(groundBatches==5,"retry on world stage after stencil");
        attachmentType=0;GroundSight.render(terrain);GroundSight.render(event);attachmentType=5890;
        check(groundBatches==5,"no floating cue without depth");
        world.loaded=false;GroundSight.render(event);world.loaded=true;
        check(groundBatches==5,"no imaginary floor while loading");
        GroundSight.logout(null);check(live.isEmpty(),"world release");
        for(int fault=3;fault<=5;fault++){
            failAt=fault;
            try(var sight=new GroundSight()){
                boolean failed=false;
                try{sight.draw(event,world,battle,DECK);}catch(java.io.IOException|IllegalStateException ex){failed=true;}
                check(failed,"injected failure "+fault);
            }
            check(flags.equals(enabled)&&saved.equals(state)&&live.isEmpty(),"rollback "+fault);
        }
        failAt=0;
        VaultNet.clear();GroundSight.logout(null);
    }
    public static void main(String[] args)throws Exception{
        meshes();anchor();states();
        System.out.println("Pass: 47 cast meshes at distant coordinates, depth-tested floor, slabs/carpet, ground and airborne markers, exact risk, world stages, interpolation and GL state restoration.");
    }
}
