package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphics;

/** Run the production painters against representative legal state snapshots. */
public final class TradeShots {
    static String[] names={"神社求签","供奉香火","橘猫解签","女神注视","女神像","鱼市渔夫","隐藏宝箱",
            "沿途游商","北市共鸣商","铭刻台","重铸师","临水试法","海岛奇兵","河畔登船","海盗老巢","长堤","船队","水城双闸"};
    static int[] sites={2,3,6,11,44,1,0,45,43,41,42,49,7,8,10};
    static Frame sample(int page){
        int t=page-26,root=Moon.mark(0,0);
        int seen=t==3?Moon.mark(Moon.mark(root,1),2):t==2?Moon.mark(Moon.mark(root,1),2):root;
        int node=t==3?2:t==2?2:0;
        return new Frame(t*3,Journey.Phase.OPEN.ordinal(),55,0,0,0,0,0,0,0,0,0,-512,0,0)
                .route(Moon.EXPEDITION|13,node,seen);
    }
    static void paint(GuiGraphics g,int page,int w,int h,FireView v){
        if(page>=27){
            var f=sample(page);
            MarketScale.paint(g,w,h,-1,-1,(canvas,width,height,mx,my)->LanternRoutes.paint(canvas,width,height,mx,my,f));
            return;
        }
        int site=sites[page-12];
        MarketScaleCheck.setup(v,site);
        v.form=2;v.max=160;v.regen=11;v.mana=126;v.cdr=0;
        int[] s=PortWire.current();s[1]=109;s[20]=1;s[24]=5000;s[31]=2;s[32]=32;s[39]=site+300;
        if(site==8){s[2]=1;s[3]=2;}
        if(site>=40&&site<=44)FireDesk.market(g,w,h,-1,-1,v);
        else{
            var menu=HarborMenu.build(s,site,55,v.form,0);
            MarketScale.paint(g,w,h,-1,-1,(canvas,width,height,mx,my)->
                LanternHarbor.paint(canvas,width,height,mx,my,site,s,menu,v.coins,v,false));
        }
    }
    public static void main(String[] args)throws Exception{
        var ctor=FireView.class.getDeclaredConstructor();ctor.setAccessible(true);
        var v=ctor.newInstance();
        int count=0;int[] saved=PortWire.current().clone();
        try{
            for(int i=12;i<=29;i++){
                if(i==18)continue;
                final int page=i;
                if(args.length>0)LanternPreview.shot(args[0],page+"-"+names[i-12],480,270,g->paint(g,page,480,270,v));
                for(int[] d:new int[][]{{160,90},{224,120},{320,180},{384,216},{416,234},{480,270},{576,324},{400,800},{1280,300},{1920,1080}}){
                    var g=new MarketScaleCheck.Screen(d[0],d[1]);
                    try{paint(g,page,d[0],d[1],v);g.verifyPose();}
                    catch(AssertionError fail){throw new AssertionError("page "+page+" "+fail.getMessage(),fail);}
                    count++;
                }
            }
            System.out.println("PASS "+count+" projected merchant, altar, market, practice and route views with collision and clipping checks");
        }finally{
            FireDesk.away();LanternHarbor.reset();
            System.arraycopy(saved,0,PortWire.current(),0,saved.length);
        }
    }
}
