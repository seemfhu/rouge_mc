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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;

public final class TierTest {
    static void check(boolean v,String what){if(!v)throw new AssertionError(what);}
    static class Floor extends ClientTest.Terrain {
        Map<Tile,Column> columns=new HashMap<>();
        static final Map<String,Block> ids=new HashMap<>();
        Map<String,BlockState> states=new HashMap<>();
        Set<Tile> opened=new HashSet<>();
        int y;
        Floor(){BuiltInRegistries.f_256975_=id->ids.computeIfAbsent(id.toString(),k->new Block());}
        void build(Column c){
            Tile t=new Tile(c.x(),c.z());
            Column other=columns.put(t,c);
            if(other!=null&&!other.equals(c))throw new AssertionError("overlap "+t);
        }
        void open(int id,int x){
            for(int j=-1;j<=1;j++){
                opened.add(new Tile(x+j,center(id)-9));
                if(id%3==0)for(int s:new int[]{-1,1})opened.add(new Tile(9*s,center(id)-4+j));
            }
        }
        BlockState state(String name){
            return states.computeIfAbsent(name,id->new BlockState(){
                final Block block=ids.computeIfAbsent(id.contains(":")?id:"minecraft:"+id,k->new Block());
                public boolean m_60795_(){return id.equals("air");}
                public boolean m_60713_(Block b){return block==b;}
            });
        }
        public BlockState m_8055_(BlockPos pos){
            var t=new Tile(pos.m_123341_(),pos.m_123343_());
            int dy=pos.m_123342_()-y;
            var col=columns.get(t);
            if(col!=null&&!(dy>=1&&dy<=3&&opened.contains(t)))
                for(Cell b:col.blocks())if(b.y()==Y+dy)return state(b.block());
            return state("air");
        }
        Navigation.Surface surface(Tile t){return Ground.read(this,t.x(),y,t.z());}
        ClientTest.Hero hero(){
            return new ClientTest.Hero(){
                public double m_20186_(){return Floor.this.y+1+surface(new Tile((int)floor(x),(int)floor(z))).rise();}
            };
        }
        void safe(ClientTest.Hero p,int tick){
            for(double dx:new double[]{-.27,.27})for(double dz:new double[]{-.27,.27}){
                Tile t=new Tile((int)floor(p.x+dx),(int)floor(p.z+dz));
                check(surface(t).walkable(),"collision at "+p.x+","+p.z+" tile "+t+" tick "+tick);
            }
        }
    }
    static VaultNet.Frame frame(int room,Journey.Phase phase,int side,int offer){
        return new VaultNet.Frame(room,phase.ordinal(),30,2,0,offer,0,0,0,0,0,0,0,0,0,side,0,0);
    }
    static Field state;
    static TickEvent.ClientTickEvent tick=new TickEvent.ClientTickEvent();
    static void route(int index,int count)throws Exception{
        // Read the actual right-rail captions. Captions are drawn after the chart.
        var rows=new ArrayList<String>();
        var canvas=new ClientTest.Canvas(){
            public int m_280488_(net.minecraft.client.gui.Font font,String text,int x,int y,int tint){
                if(x==311&&y>=42)rows.add(text+"@"+y);
                return super.m_280488_(font,text,x,y,tint);
            }
        };
        VaultView.draw(new RenderGuiEvent.Post(){public ClientTest.Canvas getGuiGraphics(){return canvas;}});
        check(rows.size()>=count,"missing route buttons "+rows);
        String caption=rows.get(rows.size()-count+index);
        PickerTest.click(314,Integer.parseInt(caption.substring(caption.indexOf('@')+1))+3);
        ExpansionTest.release();
    }
    static void walk(int id,int side,boolean gui)throws Exception{
        var mc=Minecraft.m_91087_();
        Floor level=new Floor();level.y=height(id);
        var p=level.hero();
        int dx=id%3==1?side*ISLE:0;
        p.x=dx+.5;p.z=center(id)+1.5;
        room(id).forEach(level::build);
        if(id%3!=2)transition(id).forEach(level::build);
        mc.f_91073_=level;mc.f_91074_=p;VaultView.tick(tick);
        var f=new VaultNet.Frame(id,OPEN.ordinal(),30,2,0,0,0,0,0,0,0,0,0,0,0,id%3==1?side:0,0,0,
                CombatStats.EMPTY,Skill.Panel.EMPTY,0,0,0);
        state.set(null,f);
        VaultView.anchor(p.x,p.m_20186_()+1.16,p.z);
        if(id%3==0)route(side==1?1:0,2);
        else if(gui)route(0,1); // single route without GUI must start itself
        int to=id+1;
        boolean crossed=false,arrived=false;
        for(int i=0;i<560;i++){
            if(!crossed&&atExit(p.x-.5-dx,p.z-center(id)-.5)){
                crossed=true;
                if(id%3!=2)level.open(id,dx);
                else{
                    level.columns.clear();level.opened.clear();
                    room(to).forEach(level::build);
                    p.x=.5;p.z=center(to)+5.5;p.vx=p.vz=0;level.y=height(to);
                }
                state.set(null,frame(to,READY,0,0));
            }
            VaultView.anchor(p.x,p.m_20186_()+1.16,p.z);
            double oldY=p.m_20186_();
            VaultView.tick(tick);p.step();level.safe(p,i);
            check(abs(p.m_20186_()-oldY)<=.5,"step too high at "+p.x+", "+p.z);
            if(crossed&&to%3==1&&p.z-center(to)-.5<=7.7){
                check(abs(p.x-.5-side*ISLE)<=7.9,"wrong doorway");
                state.set(null,frame(to,READY,side,0));
            }
            if(crossed&&p.z-center(to)-.5<=3.6&&abs(p.x-.5-(to%3==1?side*ISLE:0))<=8.4){
                check(p.z-center(to)-.5>=-8.8&&p.m_20186_()<height(to)+9,"walked past room");
                arrived=true;break;
            }
        }
        check(arrived,"Stalled after "+id+" side "+side+" at "+p.x+", "+p.z+" crossed "+crossed);
        state.set(null,frame(to,COMBAT,0,0));VaultView.tick(tick);
        check(Crossing.next(VaultNet.frame())<0,"no chain skip");
    }
    static void rune(Kit k,int room,Branch branch,Random rng){
        check(k.offerRune(room,branch,rng)&&Rune.room(k.offer)==room&&!Rune.refreshed(k.offer),"rune room "+room);
        if(room>=16)check(k.reroll(rng)&&Rune.room(k.offer)==room&&Rune.refreshed(k.offer),"late reroll");
        check(k.pickRune(0)!=null&&!k.offerRune(room,branch,rng),"one rune per room");
    }
    static Kit sigil(Kit k,RaidTest.Data data,int room,Branch role,Random rng){
        check(k.offerSigil(room,role,rng),"sigil offered in room "+room);
        int offer=k.offer;int before=k.sigils;
        k=new Kit(data);
        check(k.offer==offer&&Sigil.draft(offer)&&!Rune.draft(offer),"persisted sigil");
        check(Sigil.sacrifice(offer)==(role==Branch.BARGAIN)&&!k.reroll(rng),"sacrifice and reroll guard");
        var cards=EnumSet.noneOf(Sigil.class);
        for(int i=0;i<3;i++){
            var card=Sigil.card(offer,i);
            check(card!=null&&!card.owned(before)&&cards.add(card),"distinct new sigils");
        }
        int index=rng.nextInt(3);
        check(k.pickSigil(index)==Sigil.card(offer,index),"sigil chosen");
        k=new Kit(data);
        check(k.has(Sigil.card(offer,index))&&k.offer==0&&!k.offerSigil(room,role,rng),"no sigil replay");
        boolean scar=(before&Sigil.SCAR)!=0||role==Branch.BARGAIN;
        check(((k.sigils&Sigil.SCAR)!=0)==scar,"sacrifice persisted");
        return k;
    }
    static final int SEEDS=8,ROUTES=1<<TIERS;
    static void kits(){
        var rng=new Random(177);
        var visited=EnumSet.noneOf(Branch.class);
        for(int cycle=0;cycle<SEEDS;cycle++)for(int bits=0;bits<ROUTES;bits++){
            int origin=-1024*cycle;
            var data=new RaidTest.Data();
            var k=new Kit(data);k.gold=300;k.style=Doctrine.MIGHT;
            for(int j=0;j<TIERS;j++){
                int id=j*3+1,dir=(bits&(1<<j))!=0?1:-1;
                rune(k,id-1,Branch.HALL,rng);
                var branch=Branch.at(id,dir,origin);
                check(branch!=Branch.at(id,-dir,origin),"same branch");
                visited.add(branch);
                int magic=k.magic,gold=k.gold;
                check(k.service(id,branch,rng),"first reward");
                k=new Kit(data);
                if(branch==Branch.SHOP)check(k.trade(2,rng)&&k.offer!=0,"shop draft");
                if(branch==Branch.HUNT||branch==Branch.SHOP)check(k.pick(0)!=null,"branch pick");
                if(branch==Branch.STORM||branch==Branch.WELL)check(k.magic==magic+1,"skill level");
                if(branch==Branch.ARCHIVE)check(k.gold==gold+8,"archive gold");
                if(branch==Branch.ARCHIVE||branch==Branch.STORM)rune(k,id,branch,rng);
                if(branch==Branch.BARGAIN)k=sigil(k,data,id,branch,rng);
                check(!k.service(id,branch,rng),"duplicate reward");
                if(j<TIERS-1){
                    check(k.award(id+1,rng),"floor award");
                    check(!k.offerSigil(id+1,Branch.BOSS,rng),"relic goes first");
                    check(k.pick(2)!=null&&!k.award(id+1,rng),"one floor pick");
                }else check(!k.award(id+1,rng),"no draft after completion");
                if(j%2==1&&j<TIERS-1)k=sigil(k,data,id+1,Branch.BOSS,rng);
                else check(!k.offerSigil(id+1,Branch.BOSS,rng),"unexpected sigil");
            }
        }
        for(var b:Branch.values())if(b!=Branch.HALL&&b!=Branch.BOSS)check(visited.contains(b),"unreachable "+b);
        var k=new Kit(null);k.offer=VaultNet.SHOP;
        check(!k.trade(2,rng)&&k.gold==0&&k.offer==VaultNet.SHOP,"insufficient gold");
        check(k.trade(3,rng)&&k.gold==0&&k.offer==0,"skip");
        k.gold=24;k.offer=VaultNet.SHOP;check(k.trade(0,rng)&&k.potions==5,"potions");
        k.offer=VaultNet.SHOP;check(k.trade(1,rng)&&k.gold==0&&k.smith==1,"upgrade");
        check(Crossing.next(frame(COUNT-1,COMPLETE,0,0))==-1&&Crossing.next(frame(1,OPEN,1,123))==-1,"blocked offers");
    }
    public static void main(String[]args)throws Exception{
        RuntimeTest.main(new String[0]);tick.phase=TickEvent.Phase.END;
        state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        kits();
        for(int i=0;i<COUNT-1;i++)for(int side:new int[]{-1,1})walk(i,side,i%2==0);
        System.out.println("Pass (test doubles): "+(2*(COUNT-1))+" automatic trips with prebuilt floors and inertial input, "+(SEEDS*ROUTES)+" branch builds, shop, runes, sigils and no duplication.");
    }
}
