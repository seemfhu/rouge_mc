package io.embercrypt;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.Moon.*;
import static java.lang.Math.*;

/** Shared combat, independent walks. Only a fresh crossing may change the
 * party checkpoint. A teammate standing still must never pull the party back. */
final class MoonParty {
    private static final class Step {
        int last=-1,pending=-1;
        int dryX,dryZ;
        boolean dry,landed;
    }
    private final Map<ServerPlayer,Step> tracks=new WeakHashMap<>();
    void reset(){tracks.clear();}
    void landed(ServerPlayer p){tracks.computeIfAbsent(p,k->new Step()).landed=true;}
    private static int at(Atlas a,double x,double z){
        for(var n:a.nodes())if(within(n,x,z))return n.index();
        return -1;
    }
    private static boolean gathered(Journey run,int site,List<ServerPlayer> team){
        var n=run.atlas().node(site);
        for(var p:team)if(abs(p.m_20185_()-.5-n.x())>7.9||abs(p.m_20189_()-.5-run.origin-n.z())>7.9)return false;
        return true;
    }
    private static boolean confined(Journey run){
        return run.phase()!=OPEN||run.node()==BOSS;
    }
    private static boolean guard(Journey r,Step step,ServerPlayer p,ServerLevel level,double x,double z,int deck){
        double dx=abs(x-r.x()),dz=z-r.z();
        boolean approach=r.atEntry()&&dx<=3.45&&dz>7.9&&dz<=MoonCity.ENTRY_Z+2.5;
        boolean escape=confined(r)&&!approach&&(dx>9.65||abs(dz)>9.65);
        boolean wet=p.m_20186_()<deck+.55;
        if(wet||escape||abs(x)>58||abs(z-r.atlas().node(BOSS).z())>57){
            Passage.cancel(p);
            if(wet&&!escape&&!confined(r)&&step.dry&&Ground.read(level,step.dryX,deck,step.dryZ).walkable()){
                p.f_19789_=0;p.m_20334_(0,0,0);
                double rise=Ground.read(level,step.dryX,deck,step.dryZ).rise();
                p.m_8999_(level,step.dryX+.5,deck+1.08+rise,step.dryZ+.5,p.m_146908_(),p.m_146909_());
            }else EmberCrypt.land(p,level,r.checkpoint());
            step.dry=false;step.pending=step.last=-1;
            return true;
        }
        if(!confined(r)&&p.m_20186_()<=deck+2.2){
            int tx=(int)floor(p.m_20185_()),tz=(int)floor(p.m_20189_());
            if(!step.dry||tx!=step.dryX||tz!=step.dryZ){
                var tile=Ground.read(level,tx,deck,tz);
                if(tile.walkable()&&abs(p.m_20186_()-deck-1-tile.rise())<.2){
                    step.dryX=tx;step.dryZ=tz;step.dry=true;
                }
            }
        }
        return false;
    }
    void tick(ServerLevel level,Journey run,VaultWorld port){
        port.lift();
        int id=run.id(),deck=Arena.height(id);
        boolean inside=false,near=false,ready=true;
        var team=new ArrayList<ServerPlayer>();
        for(var p:List.copyOf(level.m_6907_()))if(Raid.valid(p))team.add(p);
        tracks.keySet().retainAll(team);
        if(team.isEmpty())return;
        // A death in overtime is a victory. Retry outstanding trips on relog,
        // without re-opening the first ending or its replay vote.
        if(run.endless()>0){
            for(var p:team)if(run.phase()==COMPLETE||Passage.returning(p,run))Endless.withdraw(p,run);
            if(run.phase()==COMPLETE)return;
            team.removeIf(Passage::travelling);
            if(team.isEmpty()){Endless.finish(level,run);return;}
        }
        if(run.modern())for(var member:team)ready&=Raid.of(member).dive.prepare(member,run);
        for(var p:team){
            Step step=tracks.computeIfAbsent(p,k->new Step());
            double x=p.m_20185_()-.5,z=p.m_20189_()-run.origin-.5;
            if(run.inEndless()&&Passage.travelling(p))continue;
            // A player already in this dimension when upgrading may still be
            // standing on the old spawn, inside the combat trigger.
            if(run.atEntry()&&!step.landed){
                EmberCrypt.land(p,level,id);ready=false;continue;
            }
            if(guard(run,step,p,level,x,z,deck)){ready=false;continue;}
            double dx=abs(x-run.x()),dz=z-run.z();
            var raid=Raid.of(p);
            if(!run.modern()&&(run.phase()==READY||run.phase()==OPEN))raid.kit.offerPath();
            if(run.modern())raid.water(p,run,ready);
            boolean chosen=run.modern()?ready:raid.update(p,run,dx<=9&&abs(dz)<10);
            ready&=chosen;
            if(chosen&&Encounter.inCourt(run,p))inside=true;
            if(chosen&&run.node()==BOSS&&dx<=2.5&&dz<=-4.5&&dz>=-8.5)near=true;
            int spot=at(run.atlas(),x,z);
            if(confined(run)||spot==run.node())step.pending=-1;
            else if(step.last!=spot)step.pending=spot;
            step.last=spot;
        }
        // All receipts and pending drafts are processed before any party mutation.
        if(ready&&!confined(run))for(var p:team){
            Step step=tracks.get(p);int n=step.pending;
            if(n<0||n==run.node())continue;
            boolean battle=run.atlas().node(n).role().fight()&&!cleared(run.visited(),n);
            if(battle&&!gathered(run,n,team)){
                if(level.m_46467_()%50==0)for(var member:team)
                    EmberCrypt.tip(member,"§b"+name(n)+"  §f全员进入内圈后开战，离开可取消");
                continue;
            }
            if(run.arrive(port,p.m_20185_()-.5,p.m_20189_()-run.origin-.5)){
                for(var s:tracks.values()){
                    if(s.pending==n||battle)s.pending=-1;
                    if(battle)s.dry=false;
                }
                return;
            }
        }
        if(!ready&&run.modern()){Passage.cancelFloor(run);return;}
        // One player cannot lock a teammate outside the southern gate.
        if(run.atEntry())inside&=gathered(run,Moon.SOUTH,team);
        boolean fighting=run.phase()==COMBAT;
        run.encounter.tick(level,run,port);
        run.tick(port,inside&&(run.phase()!=READY||ready),Passage.gate(level,run,near&&ready));
        if(run.modern()&&fighting!=(run.phase()==COMBAT))
            for(var member:team)Raid.travelSpeed(member,run.phase()!=COMBAT);
        if(id!=run.id()&&id%3==2)Passage.landGroup(level,run);
    }
}
