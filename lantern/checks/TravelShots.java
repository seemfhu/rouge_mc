package io.embercrypt.client;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import static io.embercrypt.client.LanternPreview.*;
public final class TravelShots {
    public static void main(String[] args)throws Exception{
        final int w=480,h=270;
        var f=scene(true);
        shot(args[0],"02-战斗视野",w,h,g->WaterHud.render(g,w,h,f));
        LanternReport.fold(true);
        shot(args[0],"02b-收起战报",w,h,g->WaterHud.render(g,w,h,f));
        LanternReport.fold(false);
        set(LanternHud.class,"owner",f.origin());
        set(LanternHud.class,"settings",true);
        shot(args[0],"03-界面设置",w,h,g->WaterHud.render(g,w,h,f));
        set(LanternHud.class,"inbox",true);
        shot(args[0],"04-潮汐信箱",w,h,g->WaterHud.render(g,w,h,f));
        LanternHud.close();
        Frame port=new Frame(0,Journey.Phase.OPEN.ordinal(),55,0,0,0,0,0,0,0,0,12,42,0,0).route(f.seed(),1,0);
        int[] s=PortWire.current();s[28]=0;s[31]=0;
        set(VaultNet.class,"latest",port);
        LanternHud.tick(port,true);s[28]=1;LanternHud.tick(port,true);
        for(int i=0;i<12;i++)LanternHud.tick(port,true);
        shot(args[0],"18-隐藏宝箱",w,h,g->WaterHud.render(g,w,h,port));
        Frame end=new Frame(12,Journey.Phase.COMBAT.ordinal(),55,3,0,0,0,0,0,0,0,12,42,0,0).route(f.seed(),1,0);
        set(VaultNet.class,"latest",end);
        LanternHud.tick(end,true);
        shot(args[0],"31-无尽挑战",w,h,g->WaterHud.render(g,w,h,end));
    }
}
