package io.embercrypt;

import io.embercrypt.Navigation.*;
import io.embercrypt.client.VaultView;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import static io.embercrypt.Arena.*;
import static io.embercrypt.TierTest.*;
import static java.lang.Math.*;

/** Test the saved columns through the same Level/block lookups as both sides of the game. */
public final class ReliefTest {
    static class Stage extends TierTest.Floor {
        Entity foe;
        public Entity m_6815_(int id){return id==51?foe:null;}
    }
    static int columns,clicks,chases;
    static void travel(Stage world,int room,Point start,Point goal,boolean chase)throws Exception{
        var mc=Minecraft.m_91087_();
        var p=world.hero();
        p.x=start.x();p.z=start.z();
        mc.f_91074_=p;mc.f_91073_=world;
        var frame=TierTest.frame(room,Journey.Phase.COMBAT,0,0);
        if(chase){
            frame=new VaultNet.Frame(room,1,50,3,0,0,0,0,0,0,0,0,0,0,0,0,0,0,
                BookTest.frame(51).stats(),Skill.Panel.EMPTY,1,0,51);
            double foeY=world.y+1+world.surface(goal.tile()).rise();
            world.foe=new CombatTest.Marked(51,goal.x(),room,true){
                public double m_20189_(){return goal.z();}
                public double m_20186_(){return foeY;}
            };
        }
        state.set(null,frame);
        VaultView.tick(tick);
        if(!chase){
            var cam=new Camera(p.x,p.m_20186_()+1.16,p.z,VaultView.halfHeight(),VaultView.aspect());
            var projected=cam.project(goal.x(),world.y+1+world.surface(goal.tile()).rise(),goal.z());
            VaultView.anchor(cam.x(),cam.y(),cam.z());
            check(VaultView.pointer((projected.x()-.18)*800,(projected.z()-.14)*450),"pointer");
            VaultView.mouse(new InputEvent.MouseButton.Pre(){public int getAction(){return 1;}});
            ExpansionTest.release();
        }
        boolean turned=false;
        double y=p.m_20186_();
        for(int t=0;t<160;t++){
            VaultView.anchor(p.x,p.m_20186_()+1.16,p.z);
            VaultView.tick(tick);p.step();world.safe(p,t);
            if(abs(p.z-start.z())>2.5)turned=true;
            check(abs(p.m_20186_()-y)<=.5,"unclear step at "+p.x+" / "+p.z);
            y=p.m_20186_();
        }
        double d=hypot(goal.x()-p.x,goal.z()-p.z);
        check((chase?d<=frame.stats().radius()&&d>1:turned&&d<.45),
              (chase?"hunt":"click")+" "+room+" "+start+" to "+goal+" stopped "+p.x+", "+p.z);
        if(chase)chases++;else clicks++;
    }
    static Stage floor(int room){
        var world=new Stage();world.y=height(room);
        return world;
    }
    static void verify(Stage world){
        for(var e:world.columns.entrySet()){
            Column c=e.getValue();
            Surface expected=c.walkable()?Surface.level(c.halfSteps()):Surface.BLOCKED;
            check(world.surface(e.getKey())==expected,"saved surface "+e.getKey()+" "+c);
            columns++;
        }
    }
    static void rails(int first){
        Stage w=floor(first);
        for(int r=first;r<first+3;r++){
            room(r).forEach(w::build);
            bridge(r).forEach(w::build);
        }
        for(var e:w.columns.entrySet()){
            var t=e.getKey();
            var c=e.getValue();
            int highest=-1;
            boolean exposed=false;
            for(int d:new int[]{-1,1})for(var k:new Tile[]{t.step(d,0),t.step(0,d)}){
                var next=w.columns.get(k);
                if(next==null)exposed=true;
                else if(next.walkable())highest=max(highest,next.halfSteps());
            }
            if(!exposed)continue;
            check(!c.walkable(),"open cliff at "+t);
            if(highest<0)continue;
            // A railing needs 1.5 blocks above its highest neighbour to stop a jump.
            int height=0;
            for(Cell b:c.blocks())if(b.y()>Y&&b.y()<=Y+3){
                int cap=b.block().endsWith("_wall")?3:b.block().endsWith("_slab")?1:2;
                height=max(height,(b.y()-Y-1)*2+cap);
            }
            check(height>=highest+3,"low rail at "+t);
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);tick.phase=TickEvent.Phase.END;
        state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var profiles=new HashSet<Set<Tile>>();
        for(int id=0;id<COUNT;id++){
            var level=floor(id);room(id).forEach(level::build);verify(level);
            if(id%3==0){
                rails(id);
                Set<Tile> profile=new HashSet<>();
                for(Tile t:level.columns.keySet())profile.add(t.step(0,-center(id)));
                check(profiles.add(profile),"duplicated entrance silhouette at "+id);
            }
            for(Tile t:level.columns.keySet())if(level.surface(t).walkable())
                check(level.surface(t)==Surface.FLOOR,"raised room tile "+id+" "+t);
            if(id%3!=1)travel(level,id,new Point(.5,center(id)+5.5),new Point(.5,center(id)-4.5),true);
            if(id%3==2)continue;
            var span=floor(id);bridge(id).forEach(span::build);verify(span);
            for(int side:new int[]{-1,1}){
                int z=center(id)-16;
                for(int i=5;i<=7;i++)for(int j=-1;j<=1;j++){
                    var t=new Tile(side*i,z+j);
                    check(!span.columns.containsKey(t)&&span.surface(t)==Surface.VOID,"hidden floor "+t);
                }
                for(int x:new int[]{4,8})for(int dz=-1;dz<=1;dz++)
                    check(span.surface(new Tile(side*x,z+dz))==Surface.BLOCKED,"unfenced broken pier");
                Point near=new Tile(side*3,z).center(),far=new Tile(side*9,z).center();
                var path=Navigation.route(near,far,span::surface);
                check(path.stream().anyMatch(t->abs(t.tile().z()-z)>=3),"no detour "+id+" "+side+" "+path);
                check(Navigation.route(near,new Tile(side*6,z).center(),span::surface).isEmpty(),"target in void");
                for(boolean reverse:new boolean[]{false,true}){
                    Stage fresh=floor(id);fresh.columns.putAll(span.columns);
                    travel(fresh,id,reverse?far:near,reverse?near:far,false);
                }
            }
        }
        check(!Navigation.permitted(new Tile(0,0),new Tile(1,0),q->q.x()==0?Surface.FLOOR:Surface.HIGH),"full block climb");
        check(!Navigation.permitted(new Tile(0,0),new Tile(1,1),q->q.x()==q.z()?Surface.HALF:Surface.RAMP),"corner clipping");
        System.out.println("Pass (test doubles): "+columns+" physical column probes, flat courts on all tiers, 32 guarded 3x3 gaps, "+clicks+" orthographic click detours and "+chases+" guard chases.");
    }
}
