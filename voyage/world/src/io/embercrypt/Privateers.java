package io.embercrypt;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import static io.embercrypt.Battle.Move.*;

/** Uses the existing guard tags, spell damage pipeline, XP, targeting, hit
 * warnings and pathing. The ship and the hub do not become new Atlas nodes. */
final class Privateers {
    private static final String MARK="ec_corsair";
    private static final Battle.Move[] FIRST={CLEAVE,BOLT,CINDERS,THRUST};
    private static final Battle.Move[] SECOND={WHIRL,CINDERS,BOLT,WAVE,CLEAVE};
    final int side,x,z,size;
    private int age,empty,spawned;
    private final Set<UUID> deaths=new HashSet<>();
    void killed(Mob m){
        if(m.m_19880_().contains(MARK))deaths.add(m.m_20148_());
    }
    boolean confirmed(){return spawned>0&&deaths.size()==spawned;}
    private boolean reinforcements;
    Privateers(Journey j,int type,int count){
        side=type;size=count;
        var pier=j.atlas().node(5);
        x=type==1?pier.x():0;z=j.origin+(type==1?pier.z():Landing.CENTER);
    }
    static Battle.Move move(Bestiary enemy,int phase,int index,boolean surge,Journey j){
        if(enemy!=Bestiary.SEA||Voyage.side(j)!=2)return enemy.pattern(phase,index,surge);
        Battle.Move[] moves=phase>1?SECOND:FIRST;
        return moves[Math.floorMod(index,moves.length)];
    }
    private List<Mob> guards(ServerLevel l,Journey j){
        List<Mob> live=new ArrayList<>();
        for(var m:l.m_45976_(Mob.class,new AABB(x-32,88,z-32,x+33,110,z+33))){
            var tags=m.m_19880_();
            if(m.m_6084_()&&tags.contains(MARK)&&tags.contains("ec_run_"+j.origin))live.add(m);
        }
        return live;
    }
    void remove(ServerLevel level,Journey j){
        for(var m:guards(level,j))m.m_146870_();
    }
    private boolean spawn(ServerLevel level,VaultWorld w,Journey j,Bestiary kind,String name,int dx,int dz,int health){
        int px=x+dx,pz=z+dz;
        // Search a small offset if a decorative prop or random layout covers the spawn.
        boolean valid=false;
        outer:for(int r=0;r<=5;r++)for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++){
            if(Math.max(Math.abs(a),Math.abs(b))!=r||Math.max(Math.abs(dx+a),Math.abs(dz+b))>8)continue;
            if(!Ground.read(level,px+a,96,pz+b).walkable())continue;
            px+=a;pz+=b;valid=true;break outer;
        }
        if(!valid)return false;
        int hp=Math.min(1000,health+(int)Math.round(health*.55*(size-1)));
        String cmd=kind.stationed(j.id(),j.origin,px,pz,level,hp,false)
            .replace(kind.title(),name)
            .replace("Tags:[","Tags:[\""+MARK+"\",\"ec_node_"+j.node()+"\",");
        if(kind==Bestiary.SEA)cmd=cmd.replace("minecraft:drowned","minecraft:vindicator");
        // Avoid scientific notation at the far end of long-running saves.
        int split=cmd.indexOf(" {");
        if(split>0){
            String[] words=cmd.substring(0,split).split(" ");
            if(words.length==5)cmd=words[0]+" "+words[1]+" "+words[2]+" "+words[3]+" "+
                java.math.BigDecimal.valueOf(pz+.5).toPlainString()+cmd.substring(split);
        }
        if(w.run(cmd)<=0)return false;
        spawned++;
        return true;
    }
    boolean start(ServerLevel l,VaultWorld w,Journey j){
        remove(l,j);
        if(side==2)return spawn(l,w,j,Bestiary.SEA,"黑帆船长",0,-6,290);
        return spawn(l,w,j,Bestiary.DUELIST,"海盗头目",0,-3,66)
            &&spawn(l,w,j,Bestiary.BLADE,"海盗刀手",-4,1,26)
            &&spawn(l,w,j,Bestiary.BLADE,"海盗刀手",4,1,26)
            &&spawn(l,w,j,Bestiary.BOWMAN,"海盗弩手",-5,-4,22)
            &&spawn(l,w,j,Bestiary.BOWMAN,"海盗弩手",5,-4,22);
    }
    boolean cleared(ServerLevel level,VaultWorld w,Journey j){
        age++;
        if(age%4!=0)return false;
        var mobs=guards(level,j);
        if(mobs.isEmpty())return ++empty>=(confirmed()?2:10);
        empty=0;
        if(side==2&&!reinforcements)for(var m:mobs){
            if(Bestiary.identify(m.m_19880_())==Bestiary.SEA&&m.m_21223_()<=.5f*m.m_21233_()){
                reinforcements=true;
                spawn(level,w,j,Bestiary.BOWMAN,"黑帆弩手",-7,0,24);
                spawn(level,w,j,Bestiary.DUELIST,"黑帆副手",7,0,46);
                break;
            }
        }
        return false;
    }
}
