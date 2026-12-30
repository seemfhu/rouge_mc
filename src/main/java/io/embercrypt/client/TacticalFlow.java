package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraftforge.client.event.ScreenEvent;

/** Resolve screen changes on the client tick, outside the vanilla setScreen callback.
 * Listening to the inventory screen also honors remapped inventory keys. */
final class TacticalFlow {
    private TacticalFlow(){}
    private static int retry,request,grace;
    private static Tactics.Sheet pending;
    static void reset(){
        pending=null;retry=request=grace=0;VaultNet.resetSheets();
    }
    private static boolean victory(VaultNet.Frame f){
        return f!=null&&Moon.series(f.seed())&&f.endless()==0&&f.phase()==Journey.Phase.COMPLETE.ordinal();
    }
    static boolean intercept(ScreenEvent.Opening e){
        if(!VaultView.inside()||!(e.getNewScreen() instanceof InventoryScreen||
                e.getNewScreen() instanceof CreativeModeInventoryScreen))return false;
        var f=VaultNet.frame();
        if(f!=null&&!Moon.series(f.seed()))return false;
        e.setCanceled(true);
        if(f!=null&&f.offer()==0&&!victory(f)&&!FloorTide.blocking()&&request==0){
            request=8;VaultNet.decide(Tactics.INSPECT,f.origin(),0);
        }
        return true;
    }
    static void tick(VaultNet.Frame f,boolean inside){
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==null||mc.f_91073_==null){reset();return;}
        if(request>0)request--;
        if(retry>0)retry--;
        var incoming=VaultNet.takeSheet();
        if(incoming!=null){pending=incoming;grace=300;}
        if(mc.f_91080_ instanceof TacticalScreen shown){
            if(!shown.validFor(f,inside)||FloorTide.blocking())mc.m_91152_(null);
            else retry=12;
        }
        if(!inside||!victory(f))retry=0;
        if(pending!=null&&--grace<0)pending=null;
        if(!mc.f_91074_.m_6084_()||FloorTide.active()||
                mc.f_91080_!=null&&!(mc.f_91080_ instanceof TacticalScreen))return;
        if(pending!=null){
            var s=pending;pending=null;
            if(s.mode()==Tactics.PREP||s.mode()==Tactics.FALLEN||s.mode()==Tactics.WON||s.mode()==Tactics.END_WIN){
                if(!inside)TacticalScreen.open(s);
                return;
            }
            if(!inside||f==null||!Moon.series(f.seed())||s.origin()!=f.origin())return;
            if(s.mode()==Tactics.BOOK){
                request=0;
                if(!victory(f)&&f.offer()==0)TacticalScreen.open(s);
            }else if(victory(f)){
                if(s.mode()==Tactics.REPLAY)TacticalScreen.open(s);
                else TacticalScreen.victory(f);
            }
            return;
        }
        if(inside&&victory(f)&&mc.f_91080_==null&&retry==0){
            retry=12;TacticalScreen.victory(f);
        }
    }
}
