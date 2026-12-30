package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.client.WaterHudTest.*;
import static io.embercrypt.client.TacticalScreenTest.*;

/** Client event routing from an inventory key (including remaps) to read-only views. */
public final class TacticalFlowTest {
    static final class Open extends ScreenEvent.Opening {
        Screen next;
        Open(Screen screen){next=screen;}
        @Override public Screen getNewScreen(){return next;}
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);
        var mc=Minecraft.m_91087_();
        mc.f_91074_=new net.minecraft.client.player.LocalPlayer();
        set("channel",new SimpleChannel());
        var city=new ClientLevel(){
            public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(null,new ResourceLocation("embercrypt","vault"));}
        };
        var overworld=new ClientLevel(){
            public ResourceKey<Level> m_46472_(){return ResourceKey.m_135785_(null,new ResourceLocation("minecraft","overworld"));}
        };
        mc.f_91073_=overworld;
        check(!TacticalFlow.intercept(new Open(new InventoryScreen())),"ordinary bag");
        set("readySheet",sheet(Tactics.PREP,0));
        TacticalFlow.tick(null,false);
        check(mc.f_91080_ instanceof TacticalScreen,"overworld prepare");
        mc.f_91080_.m_7379_();sentDecision(Tactics.CANCEL,77,0);
        mc.f_91073_=city;
        var battle=frame(0,Journey.Phase.COMBAT.ordinal(),1);
        set("latest",battle);
        Open menu=new Open(new InventoryScreen());
        VaultView.opening(menu);
        check(menu.isCanceled(),"inventory closed");
        sentDecision(Tactics.INSPECT,ORIGIN,0);
        check(TacticalFlow.intercept(new Open(new CreativeModeInventoryScreen())),"creative inventory also closed");
        set("readySheet",sheet(Tactics.BOOK,0));
        TacticalFlow.tick(battle,true);
        check(mc.f_91080_ instanceof TacticalScreen,"inventory key opens build");
        TacticalFlow.tick(frame(12,2,0),true);
        check(mc.f_91080_==null,"draft has priority");
        var done=frame(0,Journey.Phase.COMPLETE.ordinal(),0);
        TacticalFlow.tick(done,true);
        var dialog=mc.f_91080_;
        for(int i=0;i<30;i++)TacticalFlow.tick(done,true);
        check(dialog!=null&&dialog==mc.f_91080_,"victory only once");
        dialog.m_7933_(49,0,0);sentDecision(Tactics.AGAIN,ORIGIN,0);
        set("readySheet",sheet(Tactics.REPLAY,0));TacticalFlow.tick(done,true);
        check(mc.f_91080_ instanceof TacticalScreen,"vote loadout");
        TacticalFlow.tick(battle,true);
        check(mc.f_91080_==null,"new run closes the old victory UI");
        mc.f_91073_=overworld;
        set("readySheet",sheet(Tactics.FALLEN,0));TacticalFlow.tick(null,false);
        mc.f_91080_.m_7933_(50,0,0);
        check(mc.f_91080_==null&&SimpleChannel.last==null,"stay after respawn");
        set("readySheet",sheet(Tactics.FALLEN,0));TacticalFlow.tick(null,false);
        mc.f_91080_.m_7933_(49,0,0);sentDecision(Tactics.REENTER,ORIGIN,0);
        System.out.println("Pass: inventory interception, overworld isolation, book priority, single victory dialog, party replay and post-respawn choices.");
    }
}
