package io.embercrypt;

import net.minecraft.server.level.ServerLevel;

/** Movement permissions are independent of terrain type and of rewards. */
public final class FireGateRules {
    private FireGateRules(){}
    public static boolean fourth(Atlas a){
        return a!=null&&a.tier()==3&&Moon.five(a.seed());
    }
    static boolean allowsReturn(Atlas a){
        return Moon.explore(a)||fourth(a);
    }
    static void landGroup(ServerLevel level,Journey run,int previousRoom){
        if(previousRoom==11&&fourth(run.atlas()))return;
        Passage.landGroup(level,run);
    }
}
