package io.embercrypt;

import io.embercrypt.Battle.Cast;
import io.embercrypt.Battle.Move;
import java.util.List;

/** Use the existing cast wire format, collision test and GroundSight's purple
 * DISC shader. Native WHIRL is a pair of 23-tick (or shorter) circles. A
 * single 30-tick WHIRL identifies the locked vortex even after countdown. */
public final class TideChoice {
    private TideChoice() {}
    private static final int WINDUP=30;

    static boolean westOnly(int seen) {
        return Moon.gates(seen)==1 && Moon.first(seen)==Moon.WEST;
    }

    // Encounter.step already reserves SURGE every third cast, only in the
    // single-gate court. By then the normal wave's target is the court centre.
    // Capture the actual target once here, before the 30-tick warning starts.
    static List<Cast> lock(int entity,Move move,double sx,double sz,double tx,double tz,
                           int phase,int index,int room,int node,int seen,double px,double pz) {
        if (move==Move.SURGE && room>=9 && room<=11 && node==Moon.BOSS && westOnly(seen)) {
            return List.of(new Cast(entity,Move.WHIRL,px,pz,1,0,WINDUP,WINDUP));
        }
        return Patterns.lock(entity,move,sx,sz,tx,tz,phase,index);
    }

    private static boolean vortex(Cast cast) {
        return cast.move()==Move.WHIRL && cast.total()==WINDUP;
    }
    public static String title(Cast cast) {
        return vortex(cast) ? "追身涡" : cast.move().title;
    }
    public static String hint(Cast cast) {
        return vortex(cast) ? "离开紫圈" : cast.move().hint;
    }
}
