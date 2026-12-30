package io.embercrypt;

import io.redspace.ironsspellbooks.entity.spells.ChainLightning;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import static java.lang.Math.*;

/** An Iron chain with a dungeon target filter. Iron still owns the bolts, sound,
 * targeting cadence, attack source, school resistance and damage events. */
final class IronSchoolChain extends ChainLightning {
    private static final boolean SUPPORTED=checkApi();
    private static boolean checkApi(){
        try{
            var type=ChainLightning.class;
            return type.getMethod("hasAlreadyZapped",Entity.class).getReturnType()==boolean.class
                &&type.getMethod("doHurt",Entity.class).getReturnType()==void.class;
        }catch(ReflectiveOperationException unavailable){return false;}
    }
    static boolean supported(){return SUPPORTED;}
    private final int origin,room,node;
    private final Mob first;
    private final boolean splash;
    private final Weapon weapon;
    private final float secondary;
    private int strikes;

    IronSchoolChain(ServerPlayer player,Journey run,Mob target,float power,int jumps,boolean storm){
        super(player.m_284548_(),player,target);
        if(m_19749_()!=player)throw new IllegalStateException("Unexpected chain owner");
        first=target;splash=storm;
        origin=run.origin;room=run.id();node=run.node();
        weapon=Raid.of(player).kit.blessings.weapon();
        range=nextUp(storm?4f:10f); // Iron compares strictly below, water ranges include the boundary.
        secondary=jumps>0?5:power;
        if(storm){
            // One fan from the original guard. Never expand the radius around a second guard.
            maxConnections=1;
            for(var m:Raid.guards(player,room,18))if(m!=target&&valid(m))maxConnections++;
            maxConnectionsPerWave=maxConnections;
        }else{
            int links=reachable(player,min(4,max(0,jumps)));
            maxConnections=1+links; // Iron counts the initial contact.
            maxConnectionsPerWave=1;
            // Reserve the jump budget at release. On an isolated boss the entire
            // refund is included in the *one* visible bolt, not a second damage event.
            power+=(jumps-links)*secondary*.4f;
        }
        setDamage(power);
    }

    private int reachable(ServerPlayer p,int limit){
        if(limit==0)return 0;
        var pool=Raid.guards(p,room,18);
        pool.remove(first);
        var from=first;
        for(int i=0;i<limit;i++){
            Mob next=null;double closest=100;
            for(var m:pool){
                double d=from.m_20280_(m);
                if(d<=closest&&from.m_142582_(m)&&valid(m)){closest=d;next=m;}
            }
            if(next==null)return i;
            pool.remove(next);from=next;
        }
        return limit;
    }
    private boolean valid(Entity entity){
        if(!(entity instanceof Mob mob)||!mob.m_6084_()||!(m_19749_() instanceof ServerPlayer p)
            ||!Raid.valid(p)||p.m_284548_()!=m_9236_()||mob.m_9236_()!=m_9236_())return false;
        var r=EmberCrypt.current(p.m_284548_());
        return r!=null&&r.modern()&&r.origin==origin&&r.id()==room&&r.node()==node
            &&r.phase()==Journey.Phase.COMBAT&&Encounter.tagged(mob,r)&&Encounter.inCourt(r,p)
            &&p.m_20280_(mob)<=18*18&&p.m_142582_(mob)&&Raid.of(p).kit.blessings.weapon()==weapon
            &&(!splash||mob==first||first.m_20280_(mob)<=16&&first.m_142582_(mob));
    }
    @Override public boolean hasAlreadyZapped(Entity target){
        // Iron asks this before choosing the nearest next victim. Filtering only
        // the eventual damage event would still waste a link on party members.
        return strikes>=maxConnections||!valid(target)||super.hasAlreadyZapped(target);
    }
    @Override public void doHurt(Entity target){
        // Iron directly dispatches its first contact without querying the filter.
        if((strikes==0&&target!=first)||hasAlreadyZapped(target))return;
        if(strikes++>0)setDamage(secondary);
        super.doHurt(target);
    }
}
