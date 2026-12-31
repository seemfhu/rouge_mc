package io.embercrypt;
import java.util.*;

/** A ballot belongs to an exact party. A reconnect, late arrival or departure
 * invalidates the previous consent, including while the clouds are closing. */
final class Sailing {
    static final int OUT=1, HOME=2;
    final Set<UUID> yes=new HashSet<>();
    private Set<UUID> group=Set.of();
    int route,ticks;
    boolean waiting(){return route!=0&&!agreed();}
    boolean agreed(){return route!=0&&yes.equals(group);}
    boolean begin(int request,UUID initiator,Set<UUID> roster){
        if(route!=0||request!=OUT&&request!=HOME||!roster.contains(initiator))return false;
        group=Set.copyOf(roster);route=request;ticks=400;yes.add(initiator);
        return true;
    }
    boolean answer(UUID id,boolean agree){
        if(!waiting()||!group.contains(id))return false;
        if(!agree){cancel();return true;}
        return yes.add(id);
    }
    boolean advance(Set<UUID> roster){
        if(route==0)return false;
        if(!group.equals(roster)||waiting()&&--ticks<=0){cancel();return false;}
        return true;
    }
    void cancel(){route=0;ticks=0;group=Set.of();yes.clear();}
}
