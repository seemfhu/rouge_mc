package io.embercrypt.client;
import io.embercrypt.*;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import static io.embercrypt.FireLedger.*;
import static io.embercrypt.client.LanternPreview.*;
/** Illustrative data only. All three frames run the production draw routes. */
public final class SailShots {
    static TacticalScreen prepare(int books,int flags){
        List<Loadout.Choice> choices=new ArrayList<>();
        for(int i=0;i<books;i++)choices.add(new Loadout.Choice(17+i,Weapon.SPELL,ItemStack.f_41583_));
        var stats=new Tactics.Stats(2000,600,200,100,5,150,115);
        var sheet=new Tactics.Sheet(113,Tactics.PREP,0,choices,Collections.nCopies(books,stats),
                Collections.nCopies(5,ItemStack.f_41583_),List.of(),flags);
        return new TacticalScreen(sheet,null);
    }
    static VaultNet.Frame done()throws Exception{
        scene(false);
        var frame=new VaultNet.Frame(12,Journey.Phase.COMPLETE.ordinal(),10,0,0,0,0,0,0,0,0,0,42,0,0)
            .route(Moon.EXPEDITION|13,1,0);
        set(VaultNet.class,"latest",frame);
        var a=new double[ROWS][];
        for(int id:new int[]{RUN,ISLAND,PIRATES,DEEP,LIVE,AREA})a[id]=new double[N];
        a[RUN][TIME]=1386*20;a[RUN][FIGHT]=1203*20;a[RUN][MERCHANT]=35;a[RUN][REROLL]=10;
        a[RUN][TAKEN]=184;a[RUN][KILLS]=78;
        a[RUN][DMG+2]=74692;a[RUN][DMG+5]=26563;a[RUN][DMG+44]=18354;a[RUN][DMG+49]=10953;
        a[PIRATES][DMG+2]=5141;a[ISLAND][DMG+2]=8502;a[DEEP][DMG+2]=3745;
        a[LIVE][FIGHT]=84*20;a[LIVE][DMG+2]=5800;a[LIVE][DMG+5]=2200;
        a[LIVE][DMG+44]=1300;a[LIVE][DMG+49]=700;
        set(FireLedger.class,"latest",new Book(42,5,AREA+29,1,a));FireReport.start();
        return frame;
    }
    public static void main(String[] args)throws Exception{
        int w=480,h=270;
        shot(args[0],"01-出征准备",w,h,g->prepare(1,0).m_88315_(g,0,0,0));
        shot(args[0],"30-通关选择",w,h,g->LanternSail.decision(g,w,h,0,0,done(),"",false,false));
        shot(args[0],"32-返航结算",w,h,g->{
            done();
            LanternSail.returnHome(g,w,h,0,0,42,1,true,"爆裂火球 · 等级 12 · 击败 78");
        });
    }
}
