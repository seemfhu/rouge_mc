package io.embercrypt.api;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Server-side visual cues for an optional adapter. No adapter is installed by default.
 * Listeners run synchronously on the logical server. Forward the cue to tracking
 * clients and schedule playback on their client threads. Never call a client
 * renderer here, including in single player. These cues carry no damage authority.
 */
public final class ActionFXBridge {
    private ActionFXBridge() {}

    public enum Kind {
        SLASH, CLEAVE, SWEEP, RETURN, PULSE, BLAST, SHATTER, PYRE,
        OVERLOAD, FROST_STORM, STEAM, ECHO, SUNDER, SIPHON, VOLLEY, NOVA
    }

    /**
     * attackerId is the runtime player entity ID in the dungeon.
     * x/y/z are world coordinates of the ground anchor, dx/dy/dz the forward
     * direction. Radius is in blocks and denotes reach for directional attacks.
     */
    public record Event(Kind kind, int attackerId, double x, double y, double z,
                        double dx, double dy, double dz, double radius) {}

    public interface Subscription extends AutoCloseable {
        @Override void close();
    }

    private static final CopyOnWriteArrayList<Registration> listeners=new CopyOnWriteArrayList<>();
    private static final ThreadLocal<Boolean> dispatching=new ThreadLocal<>();

    private static final class Registration implements Subscription {
        final Consumer<Event> listener;
        Registration(Consumer<Event> listener){this.listener=Objects.requireNonNull(listener);}
        @Override public void close(){listeners.remove(this);}
    }

    /** Keep the returned handle and close it on adapter shutdown. Closing twice is safe. */
    public static Subscription subscribe(Consumer<Event> listener){
        var registration=new Registration(listener);
        listeners.add(registration);
        return registration;
    }

    /** For the dungeon's server-side effect dispatcher. Recursive delivery is ignored. */
    public static void emit(Kind kind, int attackerId, double x, double y, double z,
                            double dx, double dy, double dz, double radius){
        if(listeners.isEmpty()||dispatching.get()!=null)return;
        dispatching.set(true);
        try{
            var event=new Event(kind,attackerId,x,y,z,dx,dy,dz,radius);
            for(var registration:listeners){
                try{
                    registration.listener.accept(event);
                }catch(RuntimeException|LinkageError failure){
                    registration.close();
                    System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
                        "Detached failing visual adapter for "+kind,failure);
                }
            }
        }finally{
            dispatching.remove();
        }
    }
}
