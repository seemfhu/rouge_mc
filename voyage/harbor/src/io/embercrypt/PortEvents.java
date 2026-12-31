package io.embercrypt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ai.attributes.*;
import static io.embercrypt.PortBook.*;
import static io.embercrypt.PortPlan.*;

/** All interaction and reward validation runs on the logical server.
 * No vanilla containers, item entities or transferable player tags. */
final class PortEvents {
    private static final UUID CURSE_ID=UUID.fromString("26a145d6-700f-4d74-9df8-3420b771e629");
    private static final Map<Journey,PortProps> active=new WeakHashMap<>();
    private static PortProps props(Journey j){
        return active.computeIfAbsent(j,k->new PortProps(new PortPlan(k.atlas(),k.origin),k.origin));
    }
    static int[] pos(Journey j,int spot){
        Spot t=props(j).plan.spots[spot];
        return new int[]{t.u(),t.v()};
    }
    private static FireBuild book(ServerPlayer p){
        Raid raid=Raid.of(p);
        return raid!=null&&raid.kit.blessings instanceof FireBuild b&&b.data!=null?b:null;
    }
    private static boolean port(Journey j){
        return j!=null&&j.phase()!=Journey.Phase.COMPLETE&&j.atlas()!=null&&j.atlas().tier()==0&&Moon.explore(j.atlas())&&!j.inEndless();
    }
    private static boolean ready(ServerPlayer p,Journey j,FireBuild b){
        return b!=null&&b.weapon()==Weapon.SPELL&&b.mode==0&&!b.fighting&&!b.shopping&&
            j.phase()==Journey.Phase.OPEN&&!j.inEndless()&&Raid.valid(p)&&
            !Passage.travelling(p)&&!Passage.revealing(j);
    }
    static void release(ServerPlayer p){
        var hp=p.m_21051_(Attributes.f_22276_);
        if(hp!=null&&hp.m_22111_(CURSE_ID)!=null)hp.m_22120_(CURSE_ID);
    }
    private static void curse(ServerPlayer p){
        var hp=p.m_21051_(Attributes.f_22276_);
        if(hp==null||hp.m_22111_(CURSE_ID)!=null)return;
        hp.m_22118_(new AttributeModifier(CURSE_ID,"EmberCrypt harbor omen",-6,AttributeModifier.Operation.ADDITION));
        if(p.m_21223_()>p.m_21233_())p.m_21153_(Math.max(1,p.m_21233_()));
    }
    static void clear(ServerLevel level,Journey j,VaultWorld world,List<ServerPlayer> team){
        PortProps set=active.remove(j);
        if(set!=null)set.clear(level);
        for(var p:team)release(p);
    }
    private static boolean accessible(Journey j,int id){
        // Off-road exploration and the bounty board are not tied to route
        // selection. Only the little landing actually sits behind a barrier.
        return id!=1||Moon.cleared(j.visited(),1);
    }
    private static int nearby(ServerPlayer p,Journey j,PortPlan plan){
        double x=p.m_20185_(),z=p.m_20189_();
        if(Math.abs(p.m_20186_()-plan.level)>1.25)return 0;
        int nearest=0;
        double best=Double.POSITIVE_INFINITY;
        for(int id=1;id<=8;id++){
            if(!accessible(j,id)||id==1&&(plan.dock==0||plan.dock==BOX)||id==4||id==5)continue;
            Spot t=plan.spots[id];
            double cell=t.distance(x,z),npc=t.propDistance(x,z);
            if(cell>2.6*2.6&&npc>2.4*2.4)continue;
            if(cell<best){best=cell;nearest=id;}
        }
        return nearest;
    }
    static void fill(ServerPlayer p,Journey j,int[] s){
        var b=book(p);
        if(b==null||j==null)return;
        var r=b.port;
        s[21]=r.has(FISH)?1:0;
        s[22]=r.sign;s[23]=r.attempts;s[24]=(int)Math.round(10000*r.chance());
        s[25]=r.result;s[26]=r.has(CAT)?1:0;s[28]=r.has(CHEST)?1:0;
        s[29]=r.free;s[30]=r.extra?1:0;
        s[32]=r.gift(b,0);s[33]=r.gift(b,1);
        s[31]=r.sign!=FAVOR||j.inEndless()?0:r.has(USED)?3:s[32]!=-1?2:1;
        s[34]=any(b)?0:1;
        if(!port(j)||Voyage.onIsland(j))return;
        PortPlan plan=props(j).plan;
        s[20]=plan.dock;
        if(r.has(CAT))s[27]=plan.hidden;
        if(s[10]!=0||s[11]!=0||!ready(p,j,b))return;
        int id=nearby(p,j,plan);
        s[9]=id;
        if(id==0)return;
        Spot t=plan.spots[id];
        s[16]=t.u();s[17]=plan.level;s[18]=t.v();
        s[19]=Math.floor(p.m_20185_())==t.u()&&Math.floor(p.m_20189_())==t.v()?1:0;
    }

    private static boolean any(FireBuild b){
        for(int id:FireCard.BASE)if(b.allowed(id))return true;
        return false;
    }
    static boolean incense(FireBuild b,ServerPlayer p,RandomGenerator rng){
        if(b.coins<3)return false;
        int[] choices=new int[FireCard.BASE.length];
        int n=0;
        for(int id:FireCard.BASE)if(b.allowed(id))choices[n++]=id;
        if(n==0)return false;
        var r=b.port;
        int reward=rng.nextDouble()<r.chance()?choices[rng.nextInt(n)]:-1;
        if(reward>=0&&!b.offering(reward,p,rng))return false;
        r.result=reward+2;
        r.attempts++;
        b.coins-=3;
        b.ledger.spend(3,3);
        return true;
    }
    static boolean activate(FireBuild b,int slot){
        int id=b.port.gift(b,slot);
        if(id<0)return false;
        b.levels[id]++;
        b.port.mark(USED);
        return true;
    }
    static boolean action(ServerPlayer p,Journey j,int action){
        var b=book(p);
        if(j==null||!ready(p,j,b))return false;
        if(action==26||action==27){
            if(!activate(b,action-26))return false;
            b.commit();return true;
        }
        if(!port(j)||Voyage.onIsland(j))return false;
        PortPlan plan=props(j).plan;
        int id=nearby(p,j,plan);
        var r=b.port;
        var rng=ThreadLocalRandom.current();
        switch(action){
            case 20,21,22 -> {
                if(id!=1||r.has(FISH))return false;
                if(action==22){
                    if(plan.dock!=TRADER||b.coins<5)return false;
                    b.coins-=5;b.ledger.spend(0,5);r.free++;
                }else{
                    if(plan.dock!=FISHER)return false;
                    if(action==21){r.mark(KOI);r.free++;}
                    else gold(p,j,b,plan.spots[1],4);
                }
                r.mark(FISH);
            }
            case 23 -> {
                if(id!=2||r.sign!=0)return false;
                r.sign=slip(rng.nextInt(100));
                if(r.sign==CURSE)curse(p);
                if(r.sign==LUCK)r.extra=true;
            }
            case 24 -> {
                if(id!=3)return false;
                b.wounded=p.m_21223_()<p.m_21233_();
                if(!incense(b,p,rng))return false;
            }
            case 25 -> {
                if(id!=6||r.has(CAT)&&r.sign!=CURSE)return false;
                r.mark(CAT);
                if(r.sign==CURSE){r.sign=CLEANSED;release(p);}
            }
            default -> {return false;}
        }
        b.commit();return true;
    }
    private static void gold(ServerPlayer p,Journey j,FireBuild b,Spot t,int amount){
        amount=Math.min(amount,1_000_000-b.coins);
        if(amount<=0)return;
        b.coins+=amount;
        VaultNet.harvest(p,new VaultNet.HarvestCue(t==null?p.m_20185_():t.x()+.5,
            t==null?p.m_20186_():Arena.height(j.id())+1.25,t==null?p.m_20189_():t.z()+.5,
            j.origin,j.seed(),j.id()/3,amount,0));
    }
    static void reward(ServerPlayer p,Journey j,boolean island){
        var b=book(p);
        int key=island?ISLAND:PORT;
        if(b==null||b.port.has(key))return;
        b.port.mark(key);
        gold(p,j,b,null,island?12:6);
        if(island){b.clears++;b.port.free++;}
        else if(port(j)){var plan=props(j).plan;plan.spots[8]=plan.pier;}
        b.commit();
    }
    private static boolean open(ServerPlayer p,PortPlan plan,int id){
        return Math.abs(p.m_20186_()-plan.level)<=1.25&&plan.spots[id].propDistance(p.m_20185_(),p.m_20189_())<=4;
    }
    static void tick(ServerLevel level,Journey j,VaultWorld world,List<ServerPlayer> team){
        if(!port(j)||team.isEmpty())return;
        var scene=props(j);
        var plan=scene.plan;
        boolean koi=false;
        for(var p:team){
            var b=book(p);
            if(b==null)continue;
            var r=b.port;
            if(r.sign==CURSE)curse(p);else release(p);
            if(r.has(KOI))koi=true;
            if(r.has(PORT))plan.spots[8]=plan.pier;
            if(r.has(CHEST))scene.found=true;
            if(plan.dock==BOX&&r.has(FISH))scene.dockBox=true;
            if(!ready(p,j,b))continue;
            if(open(p,plan,plan.hidden))scene.found=true;
            if(plan.dock==BOX&&accessible(j,1)&&open(p,plan,1))scene.dockBox=true;
        }
        // A chest is discovered by the party. Never edit a hand while its
        // player is shopping/drafting. Settle once that player is free.
        if(scene.found||scene.dockBox)for(var p:team){
            var b=book(p);
            if(b==null||b.port.has(CHEST)&&b.port.has(FISH)||!ready(p,j,b))continue;
            if(scene.found&&!b.port.has(CHEST)){
                b.port.mark(CHEST);gold(p,j,b,plan.spots[plan.hidden],6);b.commit();
            }
            if(scene.dockBox&&!b.port.has(FISH)){
                b.port.mark(FISH);gold(p,j,b,plan.spots[1],5);b.commit();
            }
        }
        scene.update(level,world,team,accessible(j,1),koi,Voyage.side(j)==1);
    }
}
