package io.embercrypt;

import java.lang.reflect.Field;
import java.util.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Journey.Phase.*;
import static java.lang.Math.*;
import io.embercrypt.client.*;
import io.embercrypt.Navigation.Tile;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;

public final class TierTest {
    static void check(boolean v,String what){if(!v)throw new AssertionError(what);}
    static class Floor extends ClientTest.Terrain {
        Set<Tile> floors=new HashSet<>(),obstacles=new HashSet<>();
        int y;
        void build(Column c){
            Tile t=new Tile(c.x(),c.z());floors.add(t);
            if(c.blocks().stream().anyMatch(b->b.y()==Y+1))obstacles.add(t);
        }
        void open(int id,int x){
            for(int j=-1;j<=1;j++){
                obstacles.remove(new Tile(x+j,center(id)-9));
                if(id%3==0)for(int s:new int[]{-1,1})obstacles.remove(new Tile(9*s,center(id)-4+j));
            }
        }
        public BlockState m_8055_(BlockPos pos){
            var t=new Tile(pos.m_123341_(),pos.m_123343_());
            boolean solid=pos.m_123342_()==y?floors.contains(t):pos.m_123342_()==y+1&&obstacles.contains(t);
            return new BlockState(){public boolean m_60795_(){return !solid;}};
        }
        void safe(ClientTest.Hero p,int tick){
            for(double dx:new double[]{-.27,.27})for(double dz:new double[]{-.27,.27}){
                Tile t=new Tile((int)floor(p.x+dx),(int)floor(p.z+dz));
                check(floors.contains(t)&&!obstacles.contains(t),"collision at "+p.x+","+p.z+" tile "+t+" tick "+tick);
            }
        }
    }
    static VaultNet.Frame frame(int room,Journey.Phase phase,int side,int offer){
        return new VaultNet.Frame(room,phase.ordinal(),30,2,0,offer,0,0,0,0,0,0,0,0,0,side,0,0);
    }
    static Field state;
    static TickEvent.ClientTickEvent tick=new TickEvent.ClientTickEvent();
    static void walk(int id,int side,boolean gui)throws Exception{
        var mc=Minecraft.m_91087_();
        var p=new ClientTest.Hero();
        Floor level=new Floor();level.y=height(id);
        int dx=id%3==1?side*ISLE:0;
        p.x=dx+.5;p.z=center(id)+1.5;
        room(id).forEach(level::build);
        mc.f_91073_=level;mc.f_91074_=p;VaultView.tick(tick);
        var f=frame(id,OPEN,id%3==1?side:0,0);state.set(null,f);
        VaultView.anchor(p.x,level.y+2.16,p.z);
        var canvas=new ClientTest.Canvas();
        VaultView.draw(new RenderGuiEvent.Post(){public ClientTest.Canvas getGuiGraphics(){return canvas;}});
        if(gui){
            int sx=200+(id%3==0?side*63:0);
            VaultView.pointer(((sx/200d-1)-.18)*800,((165/120d-1)-.14)*450);
            var click=new InputEvent.MouseButton.Pre(){public int getAction(){return 1;}};
            VaultView.mouse(click);check(click.isCanceled(),"HUD click consumed");ExpansionTest.release();
        }else{
            VaultView.key(new InputEvent.Key(){public int getKey(){return side==1&&id%3==0?77:78;}public int getAction(){return 1;}});
        }
        int age=-1,to=id+1;
        var route=transition(id);
        int last=route.stream().mapToInt(Column::launch).max().orElseThrow()+Journey.LAND;
        boolean arrived=false;
        for(int i=0;i<560;i++){
            if(age<0&&atExit(p.x-.5-dx,p.z-center(id)-.5)){
                age=0;state.set(null,frame(id,RISE,id%3==1?side:0,0));
            }
            if(age>=0){
                for(var c:route)if(c.launch()+Journey.LAND==age)level.build(c);
                if(age==Journey.OPEN_AT&&id%3!=2)level.open(id,dx);
                if(age==last+1){
                    if(id%3==2){p.x=.5;p.z=center(to)+5.5;p.vx=p.vz=0;level.y=height(to);}
                    state.set(null,frame(to,READY,0,0));
                }
                age++;
            }
            VaultView.anchor(p.x,level.y+2.16,p.z);
            VaultView.tick(tick);p.step();level.safe(p,i);
            if(age>last&&to%3==1&&p.z-center(to)-.5<=7.7){
                check(abs(p.x-.5-side*ISLE)<=7.9,"wrong doorway");
                state.set(null,frame(to,READY,side,0));
            }
            if(age>last&&p.z-center(to)-.5<=3.6){
                check(abs(p.x-.5-(to%3==1?side*ISLE:0))<=8.4,"not in room");
                arrived=true;break;
            }
        }
        check(arrived,"Stalled after "+id+" side "+side+" at "+p.x+", "+p.z+" age "+age);
        state.set(null,frame(to,COMBAT,0,0));VaultView.tick(tick);
        check(Crossing.next(VaultNet.frame())<0,"no chain skip");
    }
    static void kits(){
        var rng=new Random(177);
        for(int cycle=0;cycle<10;cycle++)for(int bits=0;bits<32;bits++){
            var data=new RaidTest.Data();
            var k=new Kit(data);k.gold=300;
            for(int j=0;j<5;j++){
                int id=j*3+1,dir=(bits&(1<<j))!=0?1:-1;
                var branch=Branch.at(id,dir,-512*cycle);
                check(branch!=Branch.at(id,-dir,-512*cycle),"same branch");
                check(k.service(id,branch,rng),"first reward");
                k=new Kit(data);check(!k.service(id,branch,rng),"duplicate reward");
                if(branch==Branch.SHOP)check(k.trade(2,rng)&&k.offer!=0,"shop draft");
                if(k.offer!=0)check(k.pick(0)!=null,"branch pick");
                if(j<4){check(k.award(id+1,rng),"floor award");check(k.pick(2)!=null,"floor pick");}
            }
        }
        var k=new Kit(null);k.offer=VaultNet.SHOP;
        check(!k.trade(2,rng)&&k.gold==0&&k.offer==VaultNet.SHOP,"insufficient gold");
        check(k.trade(3,rng)&&k.gold==0&&k.offer==0,"skip");
        k.gold=24;k.offer=VaultNet.SHOP;check(k.trade(0,rng)&&k.potions==5,"potions");
        k.offer=VaultNet.SHOP;check(k.trade(1,rng)&&k.gold==0&&k.smith==1,"upgrade");
        check(Crossing.next(frame(14,COMPLETE,0,0))==-1&&Crossing.next(frame(1,OPEN,1,123))==-1,"blocked offers");
    }
    public static void main(String[]args)throws Exception{
        RuntimeTest.main(new String[0]);tick.phase=TickEvent.Phase.END;
        state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        kits();
        for(int i=0;i<14;i++)for(int side:new int[]{-1,1})walk(i,side,i%2==0);
        System.out.println("Pass (test doubles): 28 automatic trips with progressive floors and inertial input, 320 branch builds, shop, draft, no duplication.");
    }
}
