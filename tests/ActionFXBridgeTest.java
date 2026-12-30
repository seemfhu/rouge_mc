package io.embercrypt;

import io.embercrypt.api.ActionFXBridge;
import io.embercrypt.api.ActionFXBridge.Event;
import io.embercrypt.api.ActionFXBridge.Kind;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Runs without Forge, Iron or an ActionFX installation. */
public class ActionFXBridgeTest {
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }
    private static void emit(Kind kind){
        ActionFXBridge.emit(kind,41,-8.5,98,7,.6,0,-.8,3.25);
    }
    public static void main(String[] args){
        emit(Kind.SLASH);
        var observed=new ArrayList<Event>();
        Consumer<Event> listener=observed::add;
        var first=ActionFXBridge.subscribe(listener);
        var second=ActionFXBridge.subscribe(listener);
        first.close();
        first.close();
        emit(Kind.PYRE);
        check(observed.size()==1&&observed.get(0).equals(
            new Event(Kind.PYRE,41,-8.5,98,7,.6,0,-.8,3.25)),"independent subscriptions and world pose");
        second.close();
        observed.clear();

        int[] failures={0};
        var broken=ActionFXBridge.subscribe(event->{
            failures[0]++;
            throw new NoClassDefFoundError("simulated missing optional renderer");
        });
        try(var nested=ActionFXBridge.subscribe(event->emit(Kind.ECHO));
            var healthy=ActionFXBridge.subscribe(listener)){
            for(var kind:Kind.values())emit(kind);
        }
        emit(Kind.STEAM);
        check(failures[0]==1,"failed renderer detached");
        broken.close();
        check(observed.size()==Kind.values().length,"no recursion or events after unsubscribe");
        for(int i=0;i<observed.size();i++)check(observed.get(i).kind()==Kind.values()[i],"one cue per kind");
        System.out.println("ActionFX bridge: optional listeners, world pose, failure isolation and teardown passed");
    }
}
