package io.embercrypt;

import static io.embercrypt.Arena.*;
import static java.lang.Math.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Blocks;

/** Chests grant personal run currency only. Never touch old chest contents or the player's bag. */
final class Treasure {
    private static final Map<ServerLevel,Map<BlockPos,Long>> LIDS=new WeakHashMap<>();
    private BlockPos last;
    private long nextCheck;
    static void closeLids(ServerLevel level){
        var lids=LIDS.get(level);
        if(lids!=null)lids.entrySet().removeIf(e->{
            if(level.m_46467_()<e.getValue())return false;
            level.m_7696_(e.getKey(),Blocks.f_50087_,1,0);
            return true;
        });
    }
    static void lightCrossing(ServerLevel level,Journey run){
        long now=level.m_46467_();
        if(now%4!=0)return;
        if(run.atlas()!=null){
            for(var b:run.bonuses()){
                if(b.source()!=run.node()||run.phase()!=Journey.Phase.OPEN)continue;
                double x=b.x()+.5,z=run.origin+b.z()+.5;
                int y=height(run.id());
                for(var p:level.m_6907_())if(hypot(p.m_20185_()-x,p.m_20189_()-z)<22){
                    if(b.spring())level.m_8767_(ParticleTypes.f_123804_,x,y+4.35,z,4,.25,.12,.25,.02);
                    else if(level.m_7702_(new BlockPos(b.x(),y+1,run.origin+b.z())) instanceof Container)
                        level.m_8767_(ParticleTypes.f_123810_,x,y+2.35,z,2,.35,.18,.35,.018);
                    break;
                }
            }
            return;
        }
        if(run.id()%3==0)return;
        int deck=height(run.id());
        int junction=run.id()-1;
        double z=run.origin+center(junction)-15.5;
        for(var p:level.m_6907_()){
            if(abs(p.m_20189_()-z)>20)continue;
            if(level.m_8055_(new BlockPos(-ISLE,deck,(int)floor(z))).m_60795_())return;
            double angle=(now%80)*PI/40;
            for(int i=0;i<3;i++){
                double a=angle+2*PI*i/3;
                double x=.5-ISLE+cos(a)*1.12,b=z+sin(a)*1.12;
                level.m_8767_(ParticleTypes.f_123804_,x,deck+4.45,b,4,.08,.18,.08,0);
                level.m_8767_(ParticleTypes.f_123769_,x,deck+1.13,b,3,.18,.04,.18,.04);
            }
            if(level.m_7702_(new BlockPos(ISLE,deck+1,(int)floor(z))) instanceof Container)
                level.m_8767_(ParticleTypes.f_123810_,ISLE+.5,deck+2.35,z,2,.35,.18,.35,.018);
            return;
        }
    }
    void visit(ServerPlayer p,Journey run,Kit kit){
        var level=p.m_284548_();
        if(p.f_36096_!=p.f_36095_||kit.offer!=0)return;
        int deck=height(run.id());
        double x=p.m_20185_()-.5,z=p.m_20189_()-run.origin-.5;
        if(abs(p.m_20186_()-(deck+1))>1.6)return;
        if(run.atlas()!=null){
            for(var b:run.bonuses()){
                if((run.visited()&(1<<b.source()))==0||b.source()==run.node()&&run.phase()!=Journey.Phase.OPEN)continue;
                double distance=hypot(x-b.x(),z-b.z());
                if(distance>2.65)continue;
                var pos=new BlockPos(b.x(),deck+1,run.origin+b.z());
                if(b.spring()){
                    spring(p,run,kit,pos,b.source());
                }else if(distance<=2.15)collect(p,run,kit,pos,true,b.source(),deck);
                return;
            }
            boolean city=Moon.city(run.atlas());
            for(var n:run.atlas().nodes())if((!city||n.index()==Moon.SOUTH||n.index()==Moon.BOSS)
                    &&(run.visited()&(1<<n.index()))!=0&&hypot(x-n.x()+3,z-n.z()-5)<=2.15){
                collect(p,run,kit,new BlockPos(n.x()-3,deck+1,run.origin+n.z()+5),false,n.index(),deck);
                return;
            }
            last=null;return;
        }
        int crossing=(int)round((-z-16)/GAP);
        boolean between=crossing>=0&&crossing%3!=2&&crossing/3==run.id()/3&&crossing<run.id()&&abs(z-center(crossing)+16)<3;
        if(between&&hypot(x+ISLE,z-center(crossing)+16)<=2.65){
            spring(p,run,kit,new BlockPos(-ISLE,deck+1,run.origin+center(crossing)-16),crossing);
        }
        int id=(int)round((5-z)/GAP);
        boolean treasury=between&&hypot(x-ISLE,z-center(crossing)+16)<=2.15;
        int cx=id%3==1?(x<0?-ISLE:ISLE):0;
        if(!treasury&&(id<0||id>run.id()||id/3!=run.id()/3||hypot(x-cx+3,z-center(id)-5)>2.15
                ||id==run.id()&&id%3==1&&cx!=run.x())){
            last=null;return;
        }
        BlockPos pos=new BlockPos(treasury?ISLE:cx-3,deck+1,run.origin+(treasury?center(crossing)-16:center(id)+5));
        collect(p,run,kit,pos,treasury,treasury?crossing:id,deck);
    }
    private void spring(ServerPlayer p,Journey run,Kit kit,BlockPos pos,int key){
        var level=p.m_284548_();
        if(level.m_8055_(pos).m_60795_())return;
        var before=Rewards.before(kit);
        if(!kit.spring(key))return;
        before.send(p,run,kit,pos.m_123341_()+.5,pos.m_123342_(),pos.m_123343_()+.5,List.of());
        p.m_5634_(8);
        level.m_8767_(ParticleTypes.f_175830_,p.m_20185_(),pos.m_123342_()+1,p.m_20189_(),40,.7,.9,.7,.03);
        EmberCrypt.tip(p,"§a翡翠泉庭  §f恢复至多 4 颗心");
    }
    private void collect(ServerPlayer p,Journey run,Kit kit,BlockPos pos,boolean treasury,int key,int deck){
        var level=p.m_284548_();
        boolean approach=!pos.equals(last);
        if(!approach&&level.m_46467_()<nextCheck)return;
        if(!level.m_8055_(pos).m_60713_(Blocks.f_50087_)||!(level.m_7702_(pos) instanceof Container))return;
        last=pos;nextCheck=level.m_46467_()+15;
        var before=Rewards.before(kit);
        boolean reward=treasury?kit.vault(key):kit.chest(key);
        if(reward){
            before.send(p,run,kit,pos.m_123341_()+.5,deck+1,pos.m_123343_()+.5,List.of());
            level.m_7696_(pos,Blocks.f_50087_,1,1);
            LIDS.computeIfAbsent(level,w->new HashMap<>()).put(pos,level.m_46467_()+16);
            level.m_8767_(ParticleTypes.f_175830_,pos.m_123341_()+.5,deck+2.25,pos.m_123343_()+.5,24,.45,.55,.45,.035);
        }
    }
}
