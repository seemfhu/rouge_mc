package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import static io.embercrypt.Navigation.Surface.*;
import static io.embercrypt.Weapon.*;
import static java.lang.Math.*;

public final class WaterStyleTest {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private static final Grid LAND=p->FLOOR;
    private static Point p(double x,double z){return new Point(x+.5,z+.5);}
    private static final Point CENTER=p(0,0);
    private static double reach(Weapon w){return switch(w){case BOW,SPELL->14;case AXE->3;default->3.25;};}
    private static Point move(Weapon w,Point at,Point foe,List<Point> others,boolean visible,Battle battle,Grid map){
        var read=new HashSet<Tile>();
        var result=WaterStyle.route(w,reach(w),at,foe,others,CENTER,visible,battle,t->{
            check(read.add(t),"read a column twice");
            return map.at(t);
        });
        check(read.size()<=361,"unbounded search");
        Point last=at;
        for(var step:result){
            check(abs(step.x()-.5)<=9&&abs(step.z()-.5)<=9,"left arena");
            check(Navigation.permitted(last.tile(),step.tile(),map),"clipped terrain");
            check(WaterDodge.clear(step,battle),"walked into danger");
            last=step;
        }
        return last;
    }
    private static Point step(Weapon w,Point at,Point target){
        return move(w,at,target,List.of(),true,null,LAND);
    }
    static void planning(){
        Point close=p(2,0),far=p(7,0);
        check(step(SWORD,CENTER,far).distance(far)<3.25,"sword enters reach");
        check(step(SWORD,CENTER,close).equals(CENTER),"sword holds");
        var others=List.of(p(4,3),p(4,2));
        var axe=move(AXE,CENTER,close,others,true,null,LAND);
        check(axe.distance(close)<3&&axe.distance(others.get(0))<4,"axe cleaves a group");
        var bow=step(BOW,CENTER,close);
        check(bow.distance(close)>6&&abs(bow.z()-.5)<1,"bow backpedals");
        bow=step(BOW,bow,close);
        check(bow.distance(close)>=7.5&&step(BOW,bow,close).equals(bow),"bow stable firing band");
        var book=step(SPELL,CENTER,close);
        check(abs(book.z()-.5)>1&&book.distance(close)>5&&book.distance(close)<8.5,"mage sidesteps");
        check(step(SPELL,book,close).equals(book),"mage settles after casting step");
        var flank=p(-4,0);
        var kite=move(BOW,CENTER,close,List.of(flank),true,null,LAND);
        check(kite.distance(flank)>4&&kite.distance(close)>4,"kite avoids another foe");
        check(step(BOW,p(-8,0),p(9,0)).distance(p(9,0))<14,"bow walks into range");
        check(step(BOW,p(-9,-9),p(-8,-9)).distance(p(-8,-9))>4,"escape corner");
        var danger=new Battle(0,0,0,-1,0,0,1,0,List.of(new Battle.Cast(1,Battle.Move.RUNE,-3,0,1,0,17,26)));
        var avoid=move(BOW,CENTER,close,List.of(),true,danger,LAND);
        check(!avoid.equals(CENTER),"can flank a blocked retreat");
        Grid wall=t->t.x()==2&&abs(t.z())<3?BLOCKED:FLOOR;
        check(move(SWORD,CENTER,far,List.of(),false,null,wall).distance(far)<reach(SWORD),"around wall");
        Grid hole=t->t.x()==0&&t.z()==0?FLOOR:VOID;
        check(move(BOW,CENTER,close,List.of(),true,null,hole).equals(CENTER),"no safe path");
    }

    private static final class Hero extends LocalPlayer{
        double x=.5,z=.5,vx,vz;
        float yaw;
        public double m_20185_(){return x;}
        public double m_20189_(){return z;}
        public double m_20186_(){return Arena.Y+1;}
        public float m_146908_(){return yaw;}
        public void m_146922_(float f){yaw=f;}
        void walk(float manual){
            var keys=new Input();keys.f_108567_=manual;
            VaultView.movement(new MovementInputUpdateEvent(){public Input getInput(){return keys;}});
            double a=toRadians(yaw);
            vx+=.098*(-sin(a)*keys.f_108567_+cos(a)*keys.f_108566_);
            vz+=.098*(cos(a)*keys.f_108567_+sin(a)*keys.f_108566_);
            x+=vx;z+=vz;vx*=.546;vz*=.546;
            check(abs(x-.5)<9.49&&abs(z-.5)<9.49,"coasting outside the court");
        }
    }
    private static void set(String field,Object value)throws Exception{
        var f=VaultNet.class.getDeclaredField(field);f.setAccessible(true);f.set(null,value);
    }
    // Use the real input transform and pursuit loop, including manual takeover.
    private static void client(Weapon w,double dx)throws Exception{
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        var hero=new Hero();
        var enemy=new Mob(){
            public double m_20185_(){return .5+dx;}
            public double m_20189_(){return .5;}
            public double m_20186_(){return Arena.Y+1;}
            public int m_19879_(){return 7;}
        };
        var level=new ClientLevel(){
            public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(null,new ResourceLocation("embercrypt","vault"));}
            public Entity m_6815_(int id){return id==7?enemy:null;}
            public BlockState m_8055_(BlockPos t){
                return new BlockState(){public boolean m_60795_(){return t.m_123342_()!=Arena.Y;}};
            }
        };
        var mc=Minecraft.m_91087_();mc.f_91073_=level;mc.f_91074_=hero;
        BuiltInRegistries.f_256975_=k->new Block();
        var stats=new CombatStats(w,Doctrine.NONE,750,(int)(reach(w)*100),15,0,150,0,-2,0,0,false,false);
        var old=new VaultNet.Frame(0,1,0,0,0,0,7,20,20,0,0,0,0,0,0);
        var f=new VaultNet.Frame(0,1,0,0,0,0,7,20,20,0,0,0,0,0,0,0,0,0,stats,old.skills(),0,0,7)
            .route(0x82ed4455,Moon.SOUTH,1);
        set("latest",f);
        double moved=0;
        for(int i=0;i<78;i++){
            VaultView.tick(tick);hero.walk(0);
            if(i>62)moved+=hypot(hero.vx,hero.vz);
        }
        check(moved<.02,"oscillation at ideal position "+w+" "+moved);
        double d=sqrt(hero.m_20280_(enemy));
        switch(w){
            case SWORD,AXE -> check(d<reach(w),"never swung");
            case BOW -> check(d>7&&d<11.2,"did not kite");
            case SPELL -> check(d>4.8&&d<8.6&&abs(hero.z-.5)>1,"did not flank");
            default -> throw new AssertionError(w);
        }
        // A fresh warning at a previously safe firing position pre-empts combat movement.
        Point at=new Point(hero.x,hero.z);
        var first=new Battle.Cast(7,Battle.Move.RUNE,at.x(),at.z(),1,0,26,26);
        var warning=new Battle(0,0,Moon.SOUTH,-1,0,0,1,0,List.of(first));
        set("battle",warning);
        var walk=WaterDodge.escape(f,warning,at,LAND);
        Point previous=walk.get(walk.size()-1);
        VaultView.tick(tick);hero.walk(0);
        // The next actor warns on the destination of the first dodge.
        var second=new Battle.Cast(8,Battle.Move.RUNE,previous.x(),previous.z(),1,0,26,26);
        set("battle",new Battle(0,0,Moon.SOUTH,-1,0,0,1,0,List.of(first,second)));
        for(int i=0;i<21;i++){VaultView.tick(tick);hero.walk(0);}
        check(at.distance(new Point(hero.x,hero.z))>2.25,"ignored dodge "+w);
        check(previous.distance(new Point(hero.x,hero.z))>2.25,"ignored second warning "+w);
        set("battle",null);
        hero.x=.5;hero.z=.5;hero.vx=hero.vz=0;
        hero.walk(1);
        for(int i=0;i<9;i++){VaultView.tick(tick);hero.walk(0);}
        check(hypot(hero.x-.5,hero.z-.5)<.4,"auto overrides manual move");
        for(int i=0;i<32;i++){VaultView.tick(tick);hero.walk(0);}
        check(hypot(hero.x-.5,hero.z-.5)>1,"failed to resume");
        VaultNet.clear();
    }
    public static void main(String[] args)throws Exception{
        planning();
        for(var w:List.of(SWORD,AXE,BOW,SPELL))client(w,w==BOW||w==SPELL?2:7);
        System.out.println("Pass: sword reach, axe clusters, bow spacing, caster sidesteps, terrain, red zones, controls, inertial recovery.");
    }
}
