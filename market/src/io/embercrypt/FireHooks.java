package io.embercrypt;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import static io.embercrypt.Journey.Phase.*;

/** Hooks at the normal water-dungeon lifecycle boundaries; room logic and team barriers stay in Dive. */
final class FireHooks {
    private static final UUID RAGE=UUID.fromString("e9fb7d09-573c-4ae2-bc53-068ec8a62d6a");
    private FireHooks(){}
    static float book(net.minecraft.world.entity.player.Player ignored, Weapon.BookView book){
        return 1+Math.max(0,book.bonus())*.01f;
    }
    static boolean market(int tier,int node){
        return FireCard.market(tier,node);
    }
    static boolean eligible(Journey r){
        return r!=null&&!Voyage.onIsland(r)&&!r.inEndless()&&r.phase()==OPEN&&r.atlas()!=null
            &&market(r.atlas().tier(),r.node())&&Moon.cleared(r.visited(),r.node());
    }
    static void attributes(Raid raid,ServerPlayer p,boolean active){
        if(raid.dive==null)return;
        var b=(FireBuild)raid.kit.blessings;
        var speed=p.m_21051_(Attributes.f_22279_);
        if(speed!=null){
            boolean present=speed.m_22111_(RAGE)!=null;
            boolean enabled=active&&b.form==1&&b.lv(20)>0;
            if(present&&!enabled)speed.m_22120_(RAGE);
            if(!present&&enabled)speed.m_22118_(new AttributeModifier(RAGE,"EmberCrypt inferno",.25,AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        if(!active){
            b.market.practice=null;FireCombat.clear(p,b);b.checkpoint();FireMana.clear(p);
            b.manaCache=null;b.fighting=false;
        }
    }
    static void onKill(Dive d,ServerPlayer p){
        var b=(FireBuild)d.kit.blessings;
        b.ledger.kill();b.killBonus(p);
    }
    static void prepare(Dive d,ServerPlayer p,Journey r){
        var b=(FireBuild)d.kit.blessings;
        b.preferences(p,false);
        b.ledger.tick(p,b,r);
        b.advanceRitual();
        int service=MarketEvents.shop(p,r);
        b.stationId(MarketEvents.station(p,r,service));
        b.wounded=p.m_21223_()<p.m_21233_();
        if(b.shopping&&(service==0||service!=b.market.desk)){
            b.act(5,b.ticket(),false,p,ThreadLocalRandom.current());
            d.kit.offer=b.token();d.panel=null;
        }
        if(r.phase()!=COMBAT&&b.fighting){
            FireCombat.clear(p,b);b.fighting=false;b.checkpoint();
        }
    }
    static void action(Dive d,ServerPlayer p,VaultNet.Action msg){
        if(Voyage.voting(p))return;
        if(msg.key()==VaultNet.EQUIP||msg.key()==VaultNet.HUNT){d.legacyAction(p,msg);return;}
        int code=msg.key()-FireView.ACTION;
        if(code<0||code>=20+FireCard.COUNT||d.kit.offer<0)return;
        var r=EmberCrypt.current(p.m_284548_());
        if(r==null||r.inEndless()||r.phase()==COMPLETE)return;
        var b=(FireBuild)d.kit.blessings;
        if(r.phase()==COMBAT){
            if(code==16)b.queue(msg.argument());
            if(code==17)b.act(code,msg.argument(),false,p,ThreadLocalRandom.current());
            return;
        }
        int service=MarketEvents.shop(p,r);
        boolean near=service!=0;
        b.stationId(MarketEvents.station(p,r,service));
        if(b.shopping&&code!=5&&(b.market.desk!=service||!MarketBook.permits(service,code)))return;
        if(b.mode==0&&code==4&&(!near||b.market.practice!=null))return;
        if(b.act(code,msg.argument(),near,p,ThreadLocalRandom.current())){
            if(code==4&&b.shopping)b.market.desk=service;
            if(b.mode==FireBuild.CEREMONY)FireTrails.promote(p,b.form);
            d.kit.offer=b.token();d.panel=null;
        }
    }
    private static FireMana tickMana(ServerPlayer p,FireBuild b,Journey run){
        FireMana mp=FireMana.get(p,b);
        long t=p.m_284548_().m_46467_();
        if(b.ticked!=t){
            b.ticked=t;
            if(run.phase()!=COMPLETE){
                mp.tick();
                if(run.phase()!=COMBAT)for(int i=0;i<b.timers.length;i++)if(b.timers[i]>0)b.timers[i]--;
                if(t%20==0)b.checkpoint();
            }
        }
        return mp;
    }
    // Replaces the legacy echo clock. Pending echoes are never scheduled by the new primary attacks.
    static void start(Awakening unused,ServerPlayer p,Journey r){
        var b=(FireBuild)Raid.of(p).kit.blessings;
        b.fighting=true;
    }
    private static CombatStats stats(ServerPlayer p,FireBuild b,FireMana mp){
        int id=b.recovering?0:b.form;
        float base=FireRates.primary(id,b.levels);
        var rates=FireRates.active(b.form,b.levels,mp.speed(),FireCombat.streak(b),mp.cdr(),b.recovering);
        int interval=Math.max(1,(int)Math.round(20/rates.rate()));
        var result=Criticals.totals(p,new CombatStats(Weapon.SPELL,Doctrine.NONE,
            Math.round(100*base*mp.power()),b.range()*100,interval,b.critChance(),150+b.critDamage(),
            0,0,0,0,true,false));
        b.crit=(float)result.crit()/100f;b.critDmg=result.multiplier()/100f;
        return result;
    }
    static Combat.State attack(Combat ignored,ServerPlayer p,Journey r,Kit k){
        FireBuild b=(FireBuild)k.blessings;
        FireMana mp=tickMana(p,b,r);
        k.canStrike=b.weapon()==Weapon.SPELL;
        if(!k.canStrike||k.offer!=0||r.phase()!=COMBAT||!Raid.valid(p)||!Encounter.inCourt(r,p)||
              p.m_6117_()||p.f_36096_!=p.f_36095_||Passage.travelling(p)||Passage.revealing(r)){
            FireCasting.update(p,0);
            return new Combat.State(null,stats(p,b,mp));
        }
        var guards=Raid.guards(p,r.id(),26);
        FireCombat.tick(p,b,mp,guards);
        var nearest=guards.isEmpty()?null:guards.get(0);
        return new Combat.State(nearest!=null&&nearest.m_6084_()?nearest:null,stats(p,b,mp));
    }
    static void sync(Dive d,ServerPlayer p,Journey r,boolean partyReady){
        if(!partyReady)FireCasting.update(p,0);
        FireBuild b=(FireBuild)d.kit.blessings;
        if(d.kit.offer<0)return;
        FireMana mp=tickMana(p,b,r);
        int offer=d.kit.offer;
        boolean near=MarketEvents.shop(p,r)!=0&&b.market.practice==null;
        int place=r.id()*32+2*r.node()+(near?1:0);
        if(b.lastOffer==offer&&b.lastToken==b.ticket()&&b.lastPlace==place&&b.ticked%(r.phase()==COMBAT?3:10)!=0)return;
        if(offer!=0||r.phase()!=COMBAT)stats(p,b,mp);
        FireView view=new FireView(r.origin,offer,b,mp,near);
        if(r.inEndless()||r.phase()==COMPLETE){view.waiting=view.mode=view.insights=0;view.shopping=false;view.queued=view.deferred=false;}
        view.send(p);
        b.lastOffer=offer;b.lastToken=b.ticket();b.lastPlace=place;
    }
}
