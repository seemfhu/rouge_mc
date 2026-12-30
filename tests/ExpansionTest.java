package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;
import static io.embercrypt.Arena.*;
import io.embercrypt.Navigation.*;
import io.embercrypt.client.VaultView;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;

public class ExpansionTest {
    static void check(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    static void connected(){
        HashSet<Tile> ground=new HashSet<>();
        var surfaces=new HashMap<Tile,Surface>();
        for(int i=0;i<COUNT;i++){
            ArrayList<Column> joins=new ArrayList<>(room(i));
            if(i<COUNT-1)joins.addAll(bridge(i));
            for(Column c:joins){
                int dx=abs(c.x()),z=c.z()-center(i);
                boolean exit=i%3==0&&(z==arch(0)&&dx<=1||dx==9&&abs(z-arch(1))<=1)
                        ||i%3==1&&z==arch(0)&&abs(dx-ISLE)<=1;
                if(exit||c.walkable()){
                    var k=new Tile(c.x(),c.z());ground.add(k);surfaces.put(k,Surface.level(c.halfSteps()));
                }
            }
        }
        int n=ground.size();
        var q=new ArrayDeque<Tile>();for(int i=0;i<COUNT;i+=3)q.add(new Tile(0,center(i)));
        while(!q.isEmpty()){
            Tile t=q.remove();
            if(ground.remove(t)){
                q.add(t.step(1,0));q.add(t.step(-1,0));q.add(t.step(0,-1));q.add(t.step(0,1));
            }
        }
        check(ground.isEmpty(),"Isolated walkable tiles: "+ground.stream().limit(16).toList());
        System.out.println("Pass: all "+n+" unsealed walkable tiles connected, across "+TIERS+" independent tiers.");
    }
    static void transfer(){
        var bag=new Inventory();
        for(int i=0;i<36;i++)bag.items[i]=new ItemStack(7,64,64);
        var box=new RaidTest.Chest();
        check(Treasure.transfer(box,bag).isEmpty()&&!box.m_7983_(),"No void on full inventory");
        check(bag.items[36].count==0&&bag.items[40].count==0,"No armor or offhand overwrite");
        bag.items[2]=new ItemStack(2,58,64);
        var partial=Treasure.transfer(box,bag);
        check(partial.size()==1&&partial.get(0).count==6&&box.stacks[1].count==6&&bag.items[2].count==64,"Partial merge");
        bag.items[3]=new ItemStack();bag.items[4]=new ItemStack();
        check(Treasure.transfer(box,bag).size()==2&&box.m_7983_(),"Retry after clearing space");
        check(Treasure.transfer(box,bag).isEmpty()&&bag.items[4].count==6,"No double collect");
        var d=new RaidTest.Data();
        Kit k=new Kit(d);
        for(int i=0;i<COUNT;i++){
            if(i%3==2)continue;
            check(k.vault(i)&&k.spring(i),"New rewards");
            k=new Kit(d);
            check(!k.vault(i)&&!k.spring(i),"Rewards reloaded without duplication");
        }
        int bridges=2*TIERS;
        check(k.gold==12*bridges&&k.potions==2+bridges,"Totals");
        check(!k.spring(COUNT-1)&&!k.vault(COUNT-1),"No side rewards beyond the end");
        int prior=k.gold;
        for(int room=0;room<COUNT;room++){
            check(k.chest(room),"Fresh main chest in room "+room);
            k=new Kit(d);
            check(!k.chest(room),"Duplicate chest in room "+room);
        }
        check(k.gold==prior+7*COUNT&&k.potions==2+bridges+COUNT,"Main chest totals");
        var buf=new FriendlyByteBuf(){
            ArrayDeque<Integer> ints=new ArrayDeque<>();
            ArrayDeque<ItemStack> items=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int v){ints.add(v);return this;}
            public int m_130242_(){return ints.remove();}
            public FriendlyByteBuf m_130055_(ItemStack s){items.add(s);return this;}
            public ItemStack m_130267_(){return items.remove();}
        };
        var burst=new VaultNet.Burst(-3,97,-523,partial);
        burst.encode(buf);check(VaultNet.Burst.read(buf).equals(burst),"Burst data");
        System.out.println("Pass (test doubles): full bag, partial transfer, retry, "+(bridges*2)+" stored side rewards and "+COUNT+" main chests, burst payload.");
    }
    static class Walkway extends ClientTest.Terrain {
        int limit=7,spawned;
        public BlockState m_8055_(BlockPos pos){
            boolean safe=abs(pos.m_123341_())<=22&&pos.m_123342_()==Y&&pos.m_123343_()>=-limit&&pos.m_123343_()<=8;
            return new BlockState(){public boolean m_60795_(){return !safe;}};
        }
        public void m_104627_(int id,Entity e){check(id<0,"Local display id");spawned++;}
    }
    static TickEvent.ClientTickEvent tick=new TickEvent.ClientTickEvent();
    static void run(ClientTest.Hero p,int steps){
        for(int i=0;i<steps;i++){
            VaultView.anchor(p.x,98.16,p.z);
            VaultView.tick(tick);p.step();
        }
    }
    static void aim(ClientTest.Hero p,double dx,double dz){
        var c=new Camera(p.x,98.16,p.z,VaultView.halfHeight(),VaultView.aspect());
        var q=c.project(p.x+dx,97,p.z+dz);
        VaultView.pointer((q.x()-ClientTest.u)*800,(q.z()-ClientTest.v)*450);
        ClientTest.u=q.x();ClientTest.v=q.z();
    }
    static void release(){VaultView.mouse(new InputEvent.MouseButton.Pre(){public int getAction(){return 0;}});}
    @SuppressWarnings("unchecked")
    static void hold() throws Exception{
        RuntimeTest.main(new String[0]);
        tick.phase=TickEvent.Phase.END;
        var mc=Minecraft.m_91087_();var p=new ClientTest.Hero();mc.f_91074_=p;
        var w=new Walkway();mc.f_91073_=w;
        VaultView.tick(tick);
        ClientTest.press(p,.5,1.5,true);
        run(p,85);
        check(p.z< -6&&p.z> -7,"Held against edge "+p.z);
        w.limit=45;
        run(p,40);
        check(p.z< -13,"Continue across bridge without a click "+p.z);
        aim(p,5,0);run(p,47);
        check(p.x>9,"Turn while holding "+p.x);
        release();
        run(p,50);double end=p.x;run(p,35);
        check(end<17&&end>13&&abs(end-p.x)<.03,"Release stops updating "+end);
        ClientTest.press(p,p.x-4,p.z,true);
        run(p,5);mc.f_91080_=new Screen();run(p,10);mc.f_91080_=null;
        double menu=p.x;run(p,50);check(abs(menu-p.x)<.05,"Lost button up in menu");
        var queue=VaultNet.class.getDeclaredField("drops");queue.setAccessible(true);
        ((ArrayDeque<VaultNet.Burst>)queue.get(null)).add(new VaultNet.Burst((int)p.x,Y+1,(int)p.z,List.of(new ItemStack(1,1,1),new ItemStack(2,12,64))));
        run(p,4);
        var field=Class.forName("io.embercrypt.client.Spoils").getDeclaredField("flights");field.setAccessible(true);
        check(w.spawned==2&&((List<?>)field.get(null)).size()==2,"Two visible item models");
        run(p,22);check(((List<?>)field.get(null)).isEmpty(),"All visual items removed");
        System.out.println("Pass (test doubles): held steering without repeats, edge wait and bridge resume, turning, release, GUI cancel, temporary 3D loot cleanup.");
    }
    public static void main(String[] args)throws Exception{connected();transfer();hold();}
}
