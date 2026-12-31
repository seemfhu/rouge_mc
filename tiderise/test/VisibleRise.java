package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Atlas;
import io.embercrypt.Expedition;
import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.MoonCity;
import io.embercrypt.Navigation;
import io.embercrypt.VaultNet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/**
 * Estimate projected ground visibility on the built-in campaign. The route moves at constant
 * speed through the shipped waypoints in OPEN phase. Uncovered deck centres in the frustum
 * are an opportunity to see the animation, not a test of actual GPU draw calls or occlusion.
 */
public final class VisibleRise {
    static final int[][] PATHS={{0,3,6},{0,1,4,6},{0,1,3,6},{0,1,2,6},{0,6}};
    static final int SEED=Moon.EXPEDITION|372, ORIGIN=-128;
    static final double HALF=9.5;
    static final class Tile {
        final int x,z;
        Tile(int x,int z){this.x=x;this.z=z;}
    }
    static final class Column {
        final int x,z;
        float previous;
        final ArrayList<Tile> deck = new ArrayList<>();
        Column(int x,int z){this.x=x;this.z=z;}
    }
    final int deck,fps;
    final Atlas atlas;
    final double aspect,speed;
    final QuayRise.Window window = new QuayRise.Window();
    final Column[] cols=new Column[64];
    long now;
    int frames,moving,visible,clear,peak;
    static VaultNet.Frame frame(int room,int node){
        return new VaultNet.Frame(room,Journey.Phase.OPEN.ordinal(),0,0,0,0,0,0,0,0,0,0,
                     ORIGIN,0,0).route(SEED,node,0);
    }
    VisibleRise(int tier,double aspect,double speed,int fps) {
        this.speed=speed;
        this.fps=fps;
        this.aspect=aspect;
        deck=Arena.height(3*tier);
        atlas=frame(3*tier,0).atlas();
        int z0=(ORIGIN+Expedition.center(atlas)-53)&~15;
        for(int i=0;i<64;i++) cols[i]=new Column((i%8-4)*16,z0+(i/8)*16);
        // MoonCity.build outputs Arena.Y-based geometry; world placement adds deck - Arena.Y.
        int[] top=new int[128*128];
        Arrays.fill(top,Integer.MIN_VALUE);
        for(var cell:MoonCity.build(atlas)){
            int x=cell.x()+64,z=ORIGIN+cell.z()-z0;
            if(x<0||x>=128||z<0||z>=128||cell.block().equals("air"))continue;
            top[z*128+x]=Math.max(top[z*128+x],cell.y());
        }
        for(int i=0;i<top.length;i++)if(top[i]==Arena.Y){
            int x=i%128,z=i/128;
            cols[(z/16)*8+x/16].deck.add(new Tile(x-64,z0+z));
        }
    }
    void advance(VaultNet.Frame scene,double x,double z,boolean count){
        var camera=new Navigation.Camera(x,deck+2.16,z+ORIGIN,HALF,aspect);
        boolean armed=window.prepare(scene,camera,now+=Math.round(1e9/fps));
        boolean rising=false;
        int points=0;
        for(var col:cols){
            float dy=armed?window.sample(col.x,deck&~15,col.z):0;
            float before=col.previous;
            col.previous=dy;
            if(before>=-.05f||dy-before<.001f||dy>=-.05f||col.deck.isEmpty())continue;
            rising=true;
            for(var t:col.deck){
                var p=camera.project(t.x+.5,deck+1+dy,t.z+.5);
                if(Math.abs(p.x())<=1&&Math.abs(p.z())<=1)points++;
            }
        }
        if(!count)return;
        frames++;
        if(rising)moving++;
        if(points>0)visible++;
        if(points>=4)clear++;
        peak=Math.max(peak,points);
    }
    void walk(int[] path){
        var entry=atlas.node(0);
        for(int i=0;i<fps*2;i++)advance(frame(entry.room(),0),entry.x()+.5,entry.z()+.5,false);
        for(int index=1;index<path.length;index++){
            int from=path[index-1],to=path[index];
            var scene=frame(atlas.node(from).room(),from);
            var points=Moon.way(atlas,from,to);
            if(points.size()<2)throw new AssertionError("invalid path");
            for(int i=1;i<points.size();i++){
                var a=points.get(i-1);
                var b=points.get(i);
                int ticks=(int)Math.ceil(a.distance(b)*fps/speed);
                for(int j=1;j<=ticks;j++){
                    double t=(double)j/ticks;
                    advance(scene,a.x()+(b.x()-a.x())*t,a.z()+(b.z()-a.z())*t,true);
                }
            }
        }
    }
    public static void main(String... args){
        Locale.setDefault(Locale.ROOT);
        int fps=args.length>0?Integer.parseInt(args[0]):60;
        for(double ratio:new double[]{2048./921,16./9})for(double speed:new double[]{9,14}){
            int total=0,up=0,projected=0,area=0;
            for(int tier=0;tier<5;tier++){
                var sim=new VisibleRise(tier,ratio,speed,fps);
                sim.walk(PATHS[tier]);
                total+=sim.frames;up+=sim.moving;projected+=sim.visible;area+=sim.clear;
                System.out.printf("floor %d frames %d rising %d in-view %d 4+tiles %d peak %d%n",
                    tier+1,sim.frames,sim.moving,sim.visible,sim.clear,sim.peak);
            }
            System.out.printf("fps=%d aspect=%.3f speed=%.0f frames=%d rising=%d in-view=%d (%.2f%%) 4+tiles=%d (%.2f%%)%n",
                fps,ratio,speed,total,up,projected,100.*projected/total,area,100.*area/total);
        }
    }
}
