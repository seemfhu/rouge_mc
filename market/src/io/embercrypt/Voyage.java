package io.embercrypt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.*;
import static io.embercrypt.Journey.Phase.*;

/** One side trip per Journey. The mainland phase, node and visited mask are
 * never advanced by a side win. Only the server can grant a reward or warp. */
final class Voyage {
    static final int Z=Landing.CENTER;
    private static final Map<Journey,Voyage> RUNS=new WeakHashMap<>();
    private final Map<UUID,int[]> sent=new HashMap<>();
    private final Map<UUID,Long> requests=new HashMap<>();
    private final MarketEvents markets=new MarketEvents();
    private final Sailing sailing=new Sailing();
    private final Landing terrain=new Landing();
    private Privateers fight;
    private int quest,pirates,island,retry;
    private boolean initialized,props,ready,covered,interrupted;
    private int serial=ThreadLocalRandom.current().nextInt(1,1<<29);
    private static UUID id(ServerPlayer p){return p.m_20148_();}
    private static FireBuild book(ServerPlayer p){return (FireBuild)Raid.of(p).kit.blessings;}
    private static Set<UUID> ids(List<ServerPlayer> players){
        Set<UUID> ids=new HashSet<>();for(var p:players)ids.add(id(p));
        return ids;
    }
    private static boolean port(Journey j){return j.atlas()!=null&&j.atlas().tier()==0&&Moon.explore(j.atlas())&&!j.inEndless();}
    static int side(Journey j){var v=RUNS.get(j);return v==null||v.fight==null?0:v.fight.side;}
    static void death(Journey j,net.minecraft.world.entity.Mob mob){
        var v=RUNS.get(j);
        if(v!=null&&v.fight!=null)v.fight.killed(mob);
    }
    static boolean onIsland(Journey j){var v=RUNS.get(j);return v!=null&&v.island!=0;}
    static boolean detached(Journey j){return side(j)!=0||onIsland(j);}
    static boolean atSea(Journey j){return side(j)==2||StormCourt.arena(j);}
    static int x(Journey j){var f=RUNS.get(j).fight;return f==null?0:f.x;}
    static int z(Journey j){var f=RUNS.get(j).fight;return f==null?Z:f.z-j.origin;}
    static void release(ServerPlayer p){
        PortEvents.release(p);
        var j=EmberCrypt.current(p.m_284548_());
        var v=RUNS.get(j);
        if(v==null)return;
        v.sent.remove(id(p));v.requests.remove(id(p));
        if(v.sailing.route!=0)v.cancel(j);
        if(team(p.m_284548_()).stream().noneMatch(mate->mate!=p)){
            v.markets.clear(p.m_284548_());
            if(!v.props)return;
            var level=p.m_284548_();
            PortEvents.clear(level,j,new VaultWorld(level,j),List.of(p));
            v.props=false;
        }
    }
    static boolean voting(ServerPlayer p){
        var v=RUNS.get(EmberCrypt.current(p.m_284548_()));
        return v!=null&&v.sailing.route!=0;
    }
    private static boolean near(ServerPlayer p,int x,int z,double range){
        return Math.abs(p.m_20186_()-97)<2&&Math.hypot(p.m_20185_()-x-.5,p.m_20189_()-z-.5)<=range;
    }
    private static List<ServerPlayer> team(ServerLevel l){
        return l.m_6907_().stream().filter(Raid::valid).filter(p->!Passage.travelling(p)).toList();
    }
    private static void warp(ServerPlayer p,int x,int z){
        p.m_20334_(0,0,0);p.f_19789_=0;
        p.m_8999_(p.m_284548_(),x+.5,97,z+.5,p.m_146908_(),p.m_146909_());p.f_19864_=true;
    }
    private static boolean prepared(List<ServerPlayer> team){
        for(var p:team)if(Raid.of(p).kit.offer!=0||book(p).mode!=0||book(p).shopping||book(p).weapon()!=Weapon.SPELL)return false;
        return !team.isEmpty();
    }
    private void remember(List<ServerPlayer> players){
        for(var p:players){
            var b=book(p);
            if(b.port.bounty)quest=1;
            if(b.port.has(PortBook.PORT))pirates=2;
        }
        for(var p:players)if(book(p).port.has(PortBook.ISLAND)){quest=pirates=2;break;}
        initialized=true;
    }
    static void action(ServerPlayer p,int action,int seq){
        if(!Raid.valid(p)||Passage.travelling(p))return;
        var level=p.m_284548_();
        Journey j=EmberCrypt.current(level);
        var v=RUNS.get(j);
        if(v==null||j.phase()!=OPEN||Passage.revealing(j)||j.inEndless()||v.sailing.agreed())return;
        var old=v.sent.get(id(p));
        if(old==null||old[1]!=seq||old[10]!=0||old[11]!=0)return;
        long now=level.m_46467_();
        if(now-v.requests.getOrDefault(id(p),-100L)<3)return;
        v.requests.put(id(p),now);
        var party=team(level);
        if(v.sailing.waiting()){
            if(action==5||action==6)v.sailing.answer(id(p),action==5);
            v.sent.remove(id(p));return;
        }
        if(action>=40){
            if(MarketEvents.action(p,j,action,old))v.sent.remove(id(p));
            return;
        }
        if(action>=20){
            int[] current=v.state(j,p,party.size());
            if(action==26||action==27){
                int k=action+6;
                if(old[k]<0||old[k]!=current[k])return;
            }else if(old[9]==0||old[9]!=current[9])return;
            if(PortEvents.action(p,j,action))v.sent.remove(id(p));
            return;
        }
        if(!port(j)||!prepared(party))return;
        int[] current=v.state(j,p,party.size());
        int spot=current[9];
        if(spot==0||spot!=old[9])return;
        switch(action){
            case 1 -> {
                if(spot!=7||v.quest!=0)return;
                v.quest=1;
                for(var mate:party){var b=book(mate);b.port.bounty=true;b.commit();}
            }
            case 2 -> {if(spot==8&&v.pirates==0)v.begin(level,j,new VaultWorld(level,j),party,1);}
            case 3 -> {if(spot==8&&v.quest==1&&v.pirates==2)v.sailing.begin(Sailing.OUT,id(p),ids(party));}
            case 4 -> {if(spot==9&&(v.island==3||v.interrupted))v.sailing.begin(Sailing.HOME,id(p),ids(party));}
            case 7 -> {if(spot==10&&v.island==1)v.begin(level,j,new VaultWorld(level,j),party,2);}
        }
        v.sent.remove(id(p));
    }
    private int[] state(Journey j,ServerPlayer p,int count){
        int[] s=new int[PortWire.SIZE];
        s[0]=1;s[2]=quest;s[3]=pirates;s[4]=island;
        s[5]=sailing.waiting()?sailing.route:0;s[6]=sailing.yes.size();s[7]=count;
        s[8]=sailing.yes.contains(id(p))?1:0;
        s[10]=j.phase()==COMBAT?1:0;s[11]=sailing.agreed()||Passage.revealing(j)?1:0;
        s[12]=book(p).port.has(PortBook.ISLAND)?1:0;
        s[13]=s[5]==0?0:(sailing.ticks+19)/20;s[15]=j.origin+Z;
        PortEvents.fill(p,j,s);
        MarketEvents.fill(p,j,s);
        if(island!=0&&s[10]==0&&s[11]==0&&s[5]==0&&j.phase()==OPEN){
            boolean returning=island==3||interrupted&&near(p,5,s[15]+42,3.6);
            int x=returning?5:2,z=s[15]+(returning?42:19);
            if(near(p,x,z,3.6)){
                s[9]=returning?9:10;s[16]=x;s[17]=97;s[18]=z;
                s[19]=(int)Math.floor(p.m_20185_())==x&&(int)Math.floor(p.m_20189_())==z?1:0;
            }
        }
        return s;
    }
    private void sync(Journey j,List<ServerPlayer> players){
        for(var p:players){
            int[] s=state(j,p,players.size()),old=sent.get(id(p));
            if(old!=null){
                s[1]=old[1];
                if(Arrays.equals(s,old)&&p.m_284548_().m_46467_()%100!=0)continue;
            }
            // The practice countdown, like a vote timer, must not expire a live request.
            if(old!=null&&s[35]==49&&old[35]==49&&s[40]>0&&old[40]>0){
                int[] normalized=old.clone();normalized[40]=s[40];old=normalized;
            }
            // A changing countdown does not invalidate a vote in flight.
            if(old==null||!Arrays.equals(old,s)&&(s[5]==0||old[5]!=s[5]||old[8]!=s[8]))s[1]=++serial;
            sent.put(id(p),s);PortWire.post(p,s);
        }
    }
    private void begin(ServerLevel l,Journey j,VaultWorld w,List<ServerPlayer> team,int type){
        if(fight!=null||j.phase()!=OPEN||retry>0||!prepared(team))return;
        var mobs=new Privateers(j,type,team.size());
        if(!mobs.start(l,w,j)){
            mobs.remove(l,j);retry=60;if(type==2)interrupted=true;
            for(var p:team)EmberCrypt.tip(p,"未找到安全的出战位置，请稍后重试");
            return;
        }
        fight=mobs;interrupted=false;j.encounter.reset();j.phase=COMBAT;
        if(type==1)pirates=1;else island=2;
        for(var p:team){
            Raid.travelSpeed(p,false);
            if(!near(p,mobs.x,mobs.z,type==1?8.6:18.8))rally(l,p,mobs);
        }
    }
    private static void rally(ServerLevel level,ServerPlayer p,Privateers mobs){
        for(int dz=mobs.side==1?5:14;dz>=0;dz--)for(int dx:new int[]{0,-1,1,-2,2}){
            if(Ground.read(level,mobs.x+dx,96,mobs.z+dz).walkable()){
                warp(p,mobs.x+dx,mobs.z+dz);return;
            }
        }
    }
    private void win(Journey j,List<ServerPlayer> team){
        boolean boss=fight.side==2;
        if(!fight.confirmed()){
            // Missing, despawned or externally removed mobs do not count as kills.
            if(boss){island=1;interrupted=true;}else pirates=0;
            retry=160;fight=null;j.encounter.reset();j.phase=OPEN;
            for(var p:team){
                Raid.travelSpeed(p,true);
                if(boss)warp(p,9,j.origin+Z+42);
                else {int[] pos=PortEvents.pos(j,8);warp(p,pos[0],pos[1]);}
                EmberCrypt.tip(p,boss?"挑战中断，可在码头返港或重新挑战":"战斗中断，未确认击杀");
            }
            return;
        }
        if(boss){quest=2;island=3;}else pirates=2;
        fight=null;j.encounter.reset();j.phase=OPEN;
        for(var p:team){
            Raid.travelSpeed(p,true);
            PortEvents.reward(p,j,boss);
        }
    }
    private void cancel(Journey j){
        if(covered)Passage.cancelFloor(j);
        sailing.cancel();covered=false;
    }
    private void crossing(ServerLevel level,Journey j,List<ServerPlayer> team){
        if(!sailing.agreed()||!prepared(team))return;
        if(sailing.route==Sailing.OUT&&!ready)return;
        if(!covered){Passage.cancelFloor(j);covered=true;}
        if(!Passage.group(j,team,j.id(),j.origin))return;
        boolean out=sailing.route==Sailing.OUT;
        island=out?1:0;interrupted=false;
        int[] dest=out?new int[]{9,j.origin+Z+42}:PortEvents.pos(j,8);
        for(var p:team){warp(p,dest[0],dest[1]);j.travel.landed(p);}
        covered=false;sailing.cancel();
        // Send island bounds before ARRIVE so terrain verification uses the new view.
        sync(j,team);
        Passage.finishGroup(j,j);
    }
    static boolean tick(ServerLevel level,Journey j,VaultWorld world){
        if(!j.modern()||j.atlas()==null)return false;
        var v=RUNS.computeIfAbsent(j,k->new Voyage());
        return v.update(level,j,world,team(level));
    }
    private boolean update(ServerLevel level,Journey j,VaultWorld world,List<ServerPlayer> team){
        if(team.isEmpty()){cancel(j);return detached(j);}
        Set<UUID> roster=ids(team);
        sent.keySet().retainAll(roster);requests.keySet().retainAll(roster);
        markets.tick(level,j,world,team);
        if(!port(j)||j.phase()==COMPLETE){
            if(props){PortEvents.clear(level,j,world,team);props=false;quest=pirates=0;}
            sync(j,team);return false;
        }
        if(!initialized){
            remember(team);
            // A dedicated server restart restores the persisted mainland checkpoint,
            // never the transient combat phase. Discard interrupted side actors.
            if(j.phase()==OPEN){
                new Privateers(j,1,1).remove(level,j);
                for(var p:team)if(p.m_20189_()>j.origin+100){
                    new Privateers(j,2,1).remove(level,j);
                    int[] dock=PortEvents.pos(j,8);warp(p,dock[0],dock[1]);
                }
            }
        }
        if(retry>0)retry--;
        if(island==0){PortEvents.tick(level,j,world,team);props=true;}
        if(sailing.route!=0&&!sailing.advance(roster))cancel(j);
        if(sailing.route!=0&&!prepared(team))cancel(j);
        if(!ready&&quest==1&&(pirates==2||fight==null&&j.phase()==OPEN))ready=terrain.build(world);
        if(fight==null&&sailing.route==0&&j.phase()==OPEN&&prepared(team)&&retry==0){
            var n=j.atlas().node(5);
            for(var p:team){
                if(island==1&&near(p,0,j.origin+Z,16)){begin(level,j,world,team,2);break;}
                if(island==0&&quest==1&&pirates==0&&near(p,n.x(),j.origin+n.z(),8.5)){
                    begin(level,j,world,team,1);break;
                }
            }
        }
        sync(j,team);
        if(island==0&&fight==null&&sailing.route==0)return false;
        // Side encounters borrow the real Dive/Encounter loop, but not Journey.tick
        // or the automatic mainland gate. No second clock advances in parallel.
        boolean go=true;
        for(var p:team)go&=Raid.of(p).dive.prepare(p,j);
        for(var p:team){
            if(fight!=null){
                if(p.m_20186_()<96.7||(fight.side==1?!Encounter.inCourt(j,p):!near(p,fight.x,fight.z,19.3)))rally(level,p,fight);
            }else if(island!=0&&(p.m_20186_()<96.7||Math.abs(p.m_20185_())>50||Math.abs(p.m_20189_()-j.origin-Z)>55))
                warp(p,9,j.origin+Z+42);
            Raid.of(p).water(p,j,go&&!sailing.agreed());
        }
        if(fight!=null&&go){
            j.encounter.tick(level,j,world);
            if(fight.cleared(level,world,j))win(j,team);
        }else if(go)crossing(level,j,team);
        return true;
    }
}
