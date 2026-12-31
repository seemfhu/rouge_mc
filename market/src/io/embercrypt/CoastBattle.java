package io.embercrypt;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** One instance per expedition. No summoned actors, block updates or changes to the combat AI. */
final class CoastBattle {
    private static final int WARNING=30, FIRST=10, CYCLE=108;
    private int room=-1, elapsed, support;
    private boolean board;
    private final Set<UUID> rescued=new HashSet<>();

    void reset(){
        room=-1;
        elapsed=support=0;
        board=false;
        rescued.clear();
    }

    // Journey switches to READY on arrival. Record the previous node *before*
    // COMBAT, even if the group walked back through an already cleared ship.
    int arrive(int tier,int node,int visited){
        if(node!=room){
            support=tier==2&&node==6&&room>=2&&room<=4&&Moon.cleared(visited,room)?room:0;
            room=node;
            elapsed=0;
            board=false;
        }
        return support;
    }

    void tick(Journey j,List<ServerPlayer> team,VaultWorld w){
        int tier=j.atlas().tier();
        if(tier!=1&&tier!=2)return;
        arrive(tier,j.node(),j.visited());
        if(j.phase()!=Journey.Phase.COMBAT||team.isEmpty()||Passage.revealing(j)
                ||Moon.cleared(j.visited(),room))return;
        if(tier==2){
            if(support!=0)flagship(j,team,w,++elapsed);
            return;
        }
        if(room!=1&&room!=4&&room!=6)return;
        ++elapsed;
        if(room==6&&elapsed==FIRST){
            for(var p:team)if(((FireBuild)Raid.of(p).kit.blessings).market.used(2,1<<8)){
                board=true;
                break;
            }
        }
        var band=forecast(room,elapsed,board,Moon.cleared(j.visited(),3));
        if(band==null||band.age()%5!=0)return;
        double x=j.x()+.5,z=j.origin+j.z()+.5;
        band.draw(w,x,MarketPlan.level(j.atlas())+.12,z);
        if(band.age()==0){
            for(var p:team)if(present(j,p))EmberCrypt.tip(p,band.label());
        }else if(band.age()==WARNING){
            for(var p:team)if(present(j,p)&&band.inside(p.m_20185_()-x,p.m_20189_()-z)){
                // Use vanilla damage resolution (armor, barriers, invulnerability) and
                // a bounded, self-expiring movement effect. No player velocity edits.
                if(band.volley())w.run("damage "+p.m_20148_()+" 3 minecraft:arrow");
                else w.run("effect give "+p.m_20148_()+" minecraft:slowness 1 1 true");
            }
            if(!band.volley())for(var mob:guards(j,team)){
                if(Encounter.tagged(mob,j)&&band.inside(mob.m_20185_()-x,mob.m_20189_()-z))
                    j.encounter.chill(mob,32,true);
            }
        }
    }

    private static boolean present(Journey j,ServerPlayer p){
        return Raid.valid(p)&&!Passage.travelling(p)&&Encounter.inCourt(j,p)&&p.m_21223_()>0;
    }

    private static List<Mob> guards(Journey j,List<ServerPlayer> team){
        // An ally still at the landing need not be close enough to see this patrol.
        for(var p:team)if(present(j,p))return Raid.guards(p,j.id(),26.0);
        return List.of();
    }

    /** Stripes are local to the court. Warnings and hits share the very same bounds. */
    record Band(boolean volley,int age,double low,double high){
        boolean inside(double x,double z){
            double along=volley?z:x, cross=volley?x:z;
            return Math.abs(along)<=7.5&&cross>=low&&cross<=high;
        }
        String label(){
            if(volley)return "侧翼齐射 · 避开橙色箭道";
            return high<0?"挡浪板生效 · 中线安全":"横浪将至 · 避开蓝色浪带";
        }
        void draw(VaultWorld w,double x,double y,double z){
            if(age==WARNING){
                particles(w,volley?"crit":"splash",x,y+.35,z,(high+low)/2,(high-low)*.22,95);
                return;
            }
            String dye=volley?"dust 1 0.36 0.08 1.2":"dust 0.08 0.76 1 1.2";
            particles(w,dye,x,y,z,low,.025,34);
            particles(w,dye,x,y,z,high,.025,34);
            // A moving crest fills the threatened side, leaving the escape lane empty.
            double t=age/(double)WARNING;
            double front=high>=7?high-(high-low)*t:low+(high-low)*t;
            particles(w,volley?"dust 1 0.8 0.2 1.5":"dust 0.7 1 1 1.5",x,y+.11,z,front,.20,39);
        }
        private void particles(VaultWorld w,String kind,double x,double y,double z,double offset,double width,int n){
            double cx=x+(volley?offset:0),cz=z+(volley?0:offset);
            // Large party origins must stay plain decimals for Brigadier's Vec3 parser.
            w.run("particle minecraft:"+kind+" "+cx+" "+y+" "+BigDecimal.valueOf(cz).toPlainString()
                    +(volley?" "+width+" 0.035 3.2":" 3.2 0.035 "+width)+" 0 "+n+" normal");
        }
    }

    static Band forecast(int node,int tick,boolean board,boolean towerCleared){
        if(tick<FIRST||node!=1&&node!=4&&node!=6)return null;
        int cycle=(tick-FIRST)/CYCLE,t=(tick-FIRST)%CYCLE;
        boolean north=(cycle&1)==0;
        if(t<=WARNING){
            boolean protectedFirst=node==6&&cycle==0&&board;
            return north?new Band(false,t,-7.5,protectedFirst?-1.5:1.0):new Band(false,t,-1.0,7.5);
        }
        // Broken pier has a returning tide. The northern gate instead takes a
        // staggered flanking volley until the team has cleared the watchtower.
        int back=t-48;
        if(back<0||back>WARNING)return null;
        if(node==4)return north?new Band(false,back,-1.0,7.5):new Band(false,back,-7.5,1.0);
        if(node==6&&!towerCleared)return new Band(true,back,-2.5,2.5);
        return null;
    }

    boolean firstAid(UUID id,float hp,float max){
        return support==3&&hp>0&&hp<=max*.35f&&rescued.add(id);
    }

    static boolean affected(int from,Bestiary kind){
        return kind!=null&&(from==2||from==4&&kind.stop>=4.0);
    }

    private void flagship(Journey j,List<ServerPlayer> team,VaultWorld w,int tick){
        if(support==3){
            for(var p:team)if(present(j,p)){
                if(tick==1)EmberCrypt.tip(p,"船医支援 · 生命降至 35% 时急救一次");
                float max=p.m_21233_();
                if(firstAid(p.m_20148_(),p.m_21223_(),max)){
                    p.m_5634_(max*.25f);
                    EmberCrypt.tip(p,"船医急救 · 恢复 25% 最大生命");
                    w.run("execute at "+p.m_20148_()+" run particle minecraft:heart ~ ~1 ~ 0.3 0.3 0.3 0 5");
                }
            }
            return;
        }
        if(tick!=8)return; // allow Encounter to register its actors first
        for(var p:team)if(present(j,p))
            EmberCrypt.tip(p,support==2?"货船支援 · 缆网阻敌":"海盗支援 · 牵制远程守卫");
        for(Mob mob:guards(j,team)){
            if(!Encounter.tagged(mob,j)||!affected(support,Bestiary.identify(mob.m_19880_())))continue;
            j.encounter.chill(mob,support==2?40:65,true);
            w.run("execute at "+mob.m_20148_()+" run particle minecraft:crit ~ ~1 ~ 0.35 0.35 0.35 0.08 14");
        }
    }
}
