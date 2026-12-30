package io.embercrypt;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import static io.embercrypt.Tactics.*;
import static io.embercrypt.Journey.Phase.*;

/** One server-issued ticket per diver. No bag edits until the destination is actually reached. */
final class Departure {
    private Departure(){}
    private static int serial;
    private static final Map<ServerPlayer,Draft> browsing=new WeakHashMap<>();
    private static final Map<ServerPlayer,Ticket> accepted=new WeakHashMap<>();
    private static final Map<ServerPlayer,Ticket> votes=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> inspected=new WeakHashMap<>();
    private record Draft(Sheet sheet,Loadout rack,int selected,ItemStack hand,long started){
        boolean valid(ServerPlayer p,int id){
            long age=p.m_284548_().m_46467_()-started;
            var bag=p.m_150109_();
            return age>=0&&age<=6000&&free(p)&&bag.f_35977_==selected&&Preview.same(hand,bag.m_8020_(selected))
                    &&rack.matches(p,id)&&Preview.unchanged(sheet.gear(),Preview.gear(p))
                    &&Preview.unchanged(sheet.charms(),Tactics.charms(p));
        }
    }
    private record Ticket(Draft draft,int id){}
    static void clear(ServerPlayer p){
        browsing.remove(p);accepted.remove(p);votes.remove(p);inspected.remove(p);
    }
    private static boolean free(ServerPlayer p){
        return p.m_6084_()&&!p.m_5833_()&&!p.m_20159_()&&!p.m_6117_()&&p.f_36096_==p.f_36095_
            &&(p.f_36096_==null||p.f_36096_.m_142621_().m_41619_());
    }
    static boolean request(ServerPlayer p,ServerLevel vault){
        if(!free(p)){
            EmberCrypt.say(p,"请先结束物品使用、放下鼠标上的物品并关闭容器。");return false;
        }
        var current=EmberCrypt.current(vault);
        var saved=VaultWorld.waterRecord(vault);
        if(current!=null?!current.modern():saved.m_128451_("layout")!=9)
            return Passage.begin(p,current); // Legacy campaigns don't have a loadout.
        if(current!=null&&(current.defeated||current.phase()==COMPLETE)&&vault.m_6907_().stream().anyMatch(Raid::valid)){
            EmberCrypt.say(p,"上一局仍有队友在场，请等待队伍重开或离场。");return false;
        }
        boolean resume=current!=null?!current.defeated&&current.phase()!=COMPLETE&&
                (current.id()!=0||current.phase()!=READY):saved.m_128441_("room")&&saved.m_128451_("defeated")==0&&
                saved.m_128451_("phase")!=COMPLETE.ordinal()&&(saved.m_128451_("room")!=0||saved.m_128451_("phase")!=READY.ordinal());
        return show(p,PREP,current==null?saved.m_128451_("origin"):current.origin,resume?RESUME:0);
    }
    private static boolean show(ServerPlayer p,int mode,int origin,int flags){
        if(!free(p)||Passage.travelling(p))return false;
        var rack=new Loadout();var choices=rack.choices(p);
        var stats=new ArrayList<Stats>();
        for(var c:choices)stats.add(Preview.stats(p,c,rack.slotFor(c.id()),null));
        int token=serial=serial==Integer.MAX_VALUE?1:serial+1;
        var gear=Preview.gear(p);
        var sheet=new Sheet(token,mode,origin,choices,stats,gear,Tactics.charms(p),flags|Preview.flags(p,gear));
        var inv=p.m_150109_();
        browsing.put(p,new Draft(sheet,rack,inv.f_35977_,inv.m_8020_(inv.f_35977_).m_41777_(),p.m_284548_().m_46467_()));
        VaultNet.present(p,sheet);
        return true;
    }
    private static void changed(ServerPlayer p,Draft d){
        EmberCrypt.say(p,"装备或出征状态已变化，请重新确认。");
        show(p,d.sheet.mode(),d.sheet.origin(),CHANGED|(d.sheet.flags()&RESUME));
    }
    private static void inspect(ServerPlayer p,Journey run){
        var now=p.m_284548_().m_46467_();
        var last=inspected.get(p);
        if(last!=null&&now>=last&&now-last<3)return;
        inspected.put(p,now);
        var raid=Raid.of(p);
        var choice=raid.dive.gear.current(p);
        if(choice==null||raid.kit.offer!=0||run.phase()==COMPLETE)return;
        var gear=Preview.gear(p);
        VaultNet.present(p,new Sheet(0,BOOK,run.origin,List.of(choice),
                List.of(Preview.stats(p,choice,-1,raid.kit)),gear,Tactics.charms(p),Preview.flags(p,gear)));
    }
    static void decide(ServerPlayer p,Decision msg){
        if(!p.m_6084_()||Passage.travelling(p))return;
        if(msg.action()==REENTER){
            // Same checks as a fresh key use. Never bypass the preparation or travel barriers.
            if(p.m_284548_()==p.m_284548_().m_7654_().m_129783_())EmberCrypt.enter(p);
            return;
        }
        if(msg.action()==CANCEL||msg.action()==CONFIRM){
            var draft=browsing.get(p);
            if(draft==null||msg.token()!=draft.sheet.token())return;
            browsing.remove(p);
            if(msg.action()==CANCEL)return;
            var level=p.m_284548_();var run=EmberCrypt.current(level);
            boolean replay=draft.sheet.mode()==REPLAY;
            if(replay){
                if(!Raid.valid(p)||run==null||!run.modern()||run.phase()!=COMPLETE||run.origin!=draft.sheet.origin())return;
            }else if(level!=level.m_7654_().m_129783_())return;
            if(!draft.valid(p,msg.value())){changed(p,draft);return;}
            var ticket=new Ticket(draft,msg.value());
            if(replay){
                votes.put(p,ticket);
                if(!tryReplay(level)&&votes.containsKey(p)){
                    var empty=Collections.nCopies(5,ItemStack.f_41583_);
                    VaultNet.present(p,new Sheet(0,WAIT,run.origin,List.of(),List.of(),empty,List.of(),0));
                }
            }else if(Passage.begin(p,null))accepted.put(p,ticket);
            return;
        }
        if(!Raid.valid(p))return;
        var run=EmberCrypt.current(p.m_284548_());
        if(run==null||!run.modern()||run.origin!=msg.token())return;
        switch(msg.action()){
            case INSPECT->inspect(p,run);
            case LEAVE->EmberCrypt.leave(p);
            case AGAIN->replay(p,run);
        }
    }
    // Passage removes its trip before transport. Keep the ticket in a local so the
    // synchronous dimension-changed event cannot erase the pending selection.
    static Journey travel(ServerPlayer p){
        var ticket=accepted.remove(p);
        if(ticket!=null&&!ticket.draft.valid(p,ticket.id)){changed(p,ticket.draft);return null;}
        var run=EmberCrypt.finishEntry(p);
        if(ticket!=null&&run!=null&&run.modern())admit(p,ticket);
        return run;
    }
    private static void admit(ServerPlayer p,Ticket ticket){
        if(!Raid.of(p).dive.admit(p,ticket.draft.rack,ticket.id))
            EmberCrypt.say(p,"装备在传送时发生变化，请在安全区重新选择。");
    }
    static boolean replay(ServerPlayer p,Journey run){
        if(!free(p)||!Raid.valid(p)||run.phase()!=COMPLETE||Passage.travelling(p)||!run.modern())return false;
        if(run.origin-Atlas.EXPEDITION< -29000000){EmberCrypt.say(p,"路线已到达世界边界。");return false;}
        votes.remove(p);
        // Return the last run's real item before offering a new selection.
        Raid.of(p).dive.gear.release(p);
        return show(p,REPLAY,run.origin,0);
    }
    // True while the party owns the level tick. Keep the completed expedition
    // intact under the closing clouds, including the original equipment slots.
    static boolean tryReplay(ServerLevel level){
        var run=EmberCrypt.current(level);
        if(run==null||run.phase()!=COMPLETE)return false;
        boolean pending=Passage.replaying(run);
        if(!pending&&votes.isEmpty())return false;
        var team=level.m_6907_().stream().filter(Raid::valid).toList();
        if(team.isEmpty()||!run.modern()&&(!pending||level.m_6907_().size()!=1)){
            Passage.cancelFloor(run);return false;
        }
        // Recheck votes and inventory until the actual departure. A disconnect,
        // change of mind or changed loadout cannot leave a teammate behind a veil.
        for(var p:team){
            if(Passage.travelling(p)||!free(p)){
                Passage.cancelFloor(run);return false;
            }
            if(!run.modern())continue;
            var ticket=votes.get(p);
            if(ticket==null||ticket.draft.sheet.origin()!=run.origin){
                Passage.cancelFloor(run);return false;
            }
            if(!ticket.draft.valid(p,ticket.id)){
                Passage.cancelFloor(run);
                votes.remove(p);changed(p,ticket.draft);return false;
            }
        }
        if(!Passage.replayGate(run,team))return true;
        var next=EmberCrypt.restart(level,run);
        if(next==null){Passage.cancelFloor(run);return false;}
        for(var p:team){
            var ticket=votes.remove(p);
            Raid.reset(p);EmberCrypt.land(p,level,0);p.f_19864_=true;
            if(run.modern())admit(p,ticket);
            EmberCrypt.tip(p,run.modern()?"新一局已开启 · 沉月水城":"新一局已开启。祝福重置，背包保留。");
        }
        Passage.finishGroup(run,next);
        return true;
    }
}
