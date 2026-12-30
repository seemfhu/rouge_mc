package io.embercrypt;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static io.embercrypt.Bestiary.*;
import static io.embercrypt.Journey.Phase.*;

/** Hold the last court. Room, terrain, equipment and blessing ledger stay
 * fixed. Only the challenge counters advance, never an Atlas array index. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class Endless {
    private static final Bestiary[] GUARDS={HERALD,MAUL,BOWMAN,IMP,REAPER,WARDEN,SEER,LANCER};
    private static final Bestiary[] ELITES={LOCKKEEPER,SNIPER,ORACLE,CINDER,RANGER,DUELIST,WRAITH};
    static final int PACK=5;
    private static final int VANILLA_MAX=1024;
    private int floor,pack,slain;

    int floor(){return floor;}
    static long count(int floor){return 5L+2L*floor;}
    private int last(){return (int)((count(floor)-1)/PACK);}
    private int size(){return pack==0?(int)(count(floor)-(long)last()*PACK):PACK;}
    private static boolean court(Journey run){
        return run!=null&&run.modern()&&!run.defeated&&run.id()==Arena.COUNT-1&&
            run.node()==Moon.BOSS&&Moon.cleared(run.visited(),Moon.BOSS);
    }
    static boolean start(ServerLevel level,Journey run){
        if(!court(run)||run.phase()!=COMPLETE||run.endless()!=0||!EmberCrypt.vault(level)
                ||EmberCrypt.current(level)!=run||Passage.replaying(run)||Passage.revealing(run))return false;
        var team=level.m_6907_().stream().filter(Raid::valid).toList();
        if(team.isEmpty())return false;
        for(var p:team){
            if(Passage.travelling(p)||p.f_36096_!=p.f_36095_||!Raid.of(p).dive.gear.maintain(p))return false;
        }
        var world=new VaultWorld(level,run);
        run.endurance.floor=1;
        run.travel.reset();
        run.switchTo(READY,world);
        world.district(run,false);
        for(var p:team){
            if(!Encounter.inCourt(run,p))EmberCrypt.land(p,level,run.id());
            EmberCrypt.tip(p,"§d无尽挑战  §f守住湖心王庭 · 构筑已锁定");
        }
        return true;
    }
    static void withdraw(ServerPlayer p,Journey run){
        if(!Passage.travelling(p))Passage.victory(p,run);
    }
    static boolean finish(ServerLevel level,Journey run){
        if(!court(run)||!run.inEndless()||EmberCrypt.current(level)!=run||!EmberCrypt.vault(level))return false;
        var world=new VaultWorld(level,run);
        run.endurance.stop(run,world);
        int x=run.x(),y=Arena.height(run.id()),z=run.origin+run.z();
        for(var m:level.m_45976_(Mob.class,new AABB(x-32,y-32,z-32,x+33,y+33,z+33)))
            if(Encounter.tagged(m,run)&&m.m_19880_().contains("ec_endless"))m.m_146870_();
        return true;
    }
    private void stop(Journey run,Journey.Port world){
        run.switchTo(COMPLETE,world);
        world.district(run,true);
    }
    void save(CompoundTag tag){
        if(floor==0)return;
        tag.m_128405_("endless",floor);
        tag.m_128405_("endlessPack",pack);
        tag.m_128405_("endlessSlain",slain);
    }
    void restore(Journey run,CompoundTag tag){
        if(!court(run)||run.phase()!=READY&&run.phase()!=COMBAT&&run.phase()!=COMPLETE)return;
        floor=Math.max(0,tag.m_128451_("endless"));
        if(floor==0)return;
        pack=Math.max(0,Math.min(last(),tag.m_128451_("endlessPack")));
        slain=run.phase()==COMBAT?Math.max(0,Math.min(size(),tag.m_128451_("endlessSlain"))):0;
    }
    // A missing mob (Peaceful mode, rejected summons or an external purge)
    // must never turn into an endless stream of free settlement credit.
    void killed(Journey run,Journey.Port port){
        if(run.phase()==COMBAT&&slain<size()){slain++;port.save(run.id(),COMBAT);}
    }
    void tick(Journey run,Journey.Port port,boolean inside,int age){
        if(!inside)return;
        if(run.phase()==READY){
            if(age<(pack==0?30:10))return;
            port.spawn(run.id());
            port.message("§d无尽 "+floor+" 层  §f第 "+(pack+1)+" / "+(last()+1)+" 波");
            run.switchTo(COMBAT,port);
        }else if(age>=10&&age%5==0&&!port.alive(run.id())){
            if(slain<size()){stop(run,port);return;}
            slain=0;
            if(pack==last()){
                port.chime(run.id());
                if(floor==Integer.MAX_VALUE){stop(run,port);return;}
                floor++;pack=0;
            }else pack++;
            run.switchTo(READY,port);
        }
    }
    List<Bestiary> party(Journey run){
        // Rotate leaders, with a full boss pack at the end of every floor.
        int offset=(run.seed()&65535)+floor+pack;
        var squad=new ArrayList<Bestiary>(PACK);
        squad.add(pack==last()?Bestiary.boss(Math.floorMod(floor-1,Arena.TIERS),run.origin,(floor&8)!=0):
                ELITES[Math.floorMod(offset,ELITES.length)]);
        for(int i=1;i<size();i++)squad.add(GUARDS[Math.floorMod(offset+i,GUARDS.length)]);
        return squad;
    }
    double health(Bestiary kind){
        return switch(kind.rank){
            case GUARD -> 90.+16.*floor;
            case ELITE -> 260.+40.*floor;
            case BOSS -> 520.+80.*floor;
        };
    }
    int base(Bestiary kind){return (int)Math.min(VANILLA_MAX,health(kind));}
    // The vanilla max_health attribute clamps at 1024. Above that point
    // project post-mitigation damage into a normalized health bar instead.
    private static double scale(Journey run,Bestiary kind){
        return Math.max(1,run.endurance.health(kind)/VANILLA_MAX);
    }
    static int display(Journey run,Mob m,float hp){
        if(run.inEndless()&&m.m_19880_().contains("ec_endless")){
            var kind=Bestiary.identify(m.m_19880_());
            if(kind!=null)return (int)Math.ceil(hp*scale(run,kind));
        }
        return (int)Math.ceil(hp);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent e){
        if(e.isCanceled()||!(e.getAmount()>0)||!(e.getEntity() instanceof Mob m)
                ||!(m.m_9236_() instanceof ServerLevel level)||!EmberCrypt.vault(level))return;
        var run=EmberCrypt.current(level);
        if(run==null||!run.inEndless()||run.phase()!=COMBAT||!Encounter.tagged(m,run)
                ||!m.m_19880_().contains("ec_endless"))return;
        var kind=Bestiary.identify(m.m_19880_());
        if(kind!=null)e.setAmount((float)(e.getAmount()/scale(run,kind)));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void protect(LivingAttackEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!EmberCrypt.vault(p.m_284548_()))return;
        var run=EmberCrypt.current(p.m_284548_());
        if(Passage.extracting(p)||run!=null&&run.modern()&&(run.phase()==COMPLETE||run.inEndless()&&
                (Passage.travelling(p)||Passage.returning(p,run))))e.setCanceled(true);
    }
}
