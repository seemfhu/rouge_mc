package io.embercrypt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Exercise the actual mod entry point in scaled GUI coordinates, including nested font scaling. */
public final class LanternLayoutCheck extends GuiGraphics {
    private static final int[][] SIZES={
        {320,180},{384,216},{400,240},{480,270},{640,360},{960,540},
        {180,320},{360,800},{1280,300},{224,120},{160,90},{337,189},{853,479},{1921,1081}
    };
    private record Transform(double x,double y,double sx,double sy) {}
    private record Rect(String text,double x,double y,double r,double b) {}
    private static final Transform IDENTITY=new Transform(0,0,1,1);
    private static final double EPS=.001;
    private final ArrayDeque<Transform> stack=new ArrayDeque<>();
    private final List<Rect> words=new ArrayList<>();
    private final List<String> labels=new ArrayList<>();
    private Transform matrix=IDENTITY;
    private int w,h,icons,cases;
    private String context;
    private void require(boolean passed,String reason){
        if(!passed)throw new AssertionError(context+" "+reason+" "+labels);
    }
    private final PoseStack pose=new PoseStack(){
        @Override public void m_85836_(){stack.push(matrix);}
        @Override public void m_85849_(){require(!stack.isEmpty(),"pose underflow");matrix=stack.pop();}
        @Override public void m_85837_(double x,double y,double z){
            matrix=new Transform(matrix.x+x*matrix.sx,matrix.y+y*matrix.sy,matrix.sx,matrix.sy);
        }
        @Override public void m_85841_(float x,float y,float z){
            require(x>0&&y>0&&Float.isFinite(x)&&Float.isFinite(y),"invalid scale");
            matrix=new Transform(matrix.x,matrix.y,x*matrix.sx,y*matrix.sy);
        }
    };
    @Override public int m_280182_(){return w;}
    @Override public int m_280206_(){return h;}
    @Override public PoseStack m_280168_(){return pose;}
    private Rect bounds(String what,int x,int y,int width,int height){
        double left=matrix.x+x*matrix.sx,top=matrix.y+y*matrix.sy;
        Rect rect=new Rect(what,left,top,left+width*matrix.sx,top+height*matrix.sy);
        if(!(rect.x>=-EPS&&rect.y>=-EPS&&rect.r<=w+EPS&&rect.b<=h+EPS))
            require(false,"outside viewport "+rect);
        return rect;
    }
    @Override public void m_280411_(ResourceLocation id,int x,int y,int width,int height,float u,float v,int du,int dv,int tw,int th){
        bounds(id.toString(),x,y,width,height);
        icons++;
    }
    @Override public void m_280509_(int x,int y,int x2,int y2,int color){
        bounds("fill",Math.min(x,x2),Math.min(y,y2),Math.abs(x2-x),Math.abs(y2-y));
    }
    @Override public int m_280488_(Font font,String text,int x,int y,int ink){
        // A settings popover intentionally obscures the world HUD. Check the two planes separately.
        if(text.equals("界面设置"))words.clear();
        int length=font.m_92895_(text);
        var r=bounds(text,x,y,length,8);
        for(var other:words){
            if(r.x<other.r-EPS&&r.r>other.x+EPS&&r.y<other.b-EPS&&r.b>other.y+EPS)
                require(false,"text overlap "+other+" "+r);
        }
        words.add(r);labels.add(text.replace(" ",""));
        return x+length;
    }
    private void has(String text){
        if(!labels.contains(text))require(false,"missing "+text);
    }
    private void render(boolean combat,boolean folded,int zoom,int variant)throws Exception{
        context=w+"x"+h+" zoom="+zoom+" combat="+combat+" folded="+folded+" variant="+variant;
        labels.clear();words.clear();icons=0;
        Frame f=LanternPreview.scene(combat);
        var v=FireView.current();
        LanternPreview.set(LanternHud.class,"zoom",zoom);
        LanternReport.fold(folded);
        LanternHud.close();
        // Empty space. No tooltips, whose text may intentionally cover the controls below them.
        VaultView.u=0;VaultView.v=-.40;
        if(variant==1){
            v.mana=0;v.max=10240;v.xp=0;v.recovering=true;v.level=12345;
            v.waiting=9999;v.queued=combat;
            for(int i=0;i<3;i++){
                int id=FireCard.ECHOES[i];
                v.levels[id]=1;v.timers[FireCard.timer(id)]=21+i*81;
            }
            Minecraft.m_91087_().f_91074_=new LocalPlayer(){
                @Override public float m_21223_(){return .2f;}
                @Override public float m_21233_(){return 10000;}
            };
        }else if(variant==2){
            LanternPreview.set(LanternHud.class,"owner",f.origin());
            LanternPreview.set(LanternHud.class,"settings",true);
        }else if(variant==3){
            v.charge=100;v.mana=v.max;v.waiting=0;
            LanternPreview.set(FireLedger.class,"latest",null);
        }
        WaterHud.render(this,w,h,f);
        require(stack.isEmpty()&&matrix.equals(IDENTITY),"HUD leaked matrix");
        has("生命");has("法力");has("经验");has("设置");has("E构筑");
        has(variant==1?"1/10000":"74/92");
        has(variant==1?"0/10240":variant==3?"160/160":"126/160");
        has(variant==1?"0/5":"4/5");
        if(variant==3){
            has("00:00");has("吟唱100%");
            require(labels.stream().noneMatch(t->t.startsWith("K")),"stale draft");
        }else{
            has("01:24");
            if(!folded){has("58%");has("22%");has("13%");has("7%");}
            else require(!labels.contains("58%"),"still showing expanded percentages");
            // The burn emblem is drawn using fills, not the relic texture sheet.
            require(icons>=(variant==1?6:4),"missing report or resonance icon");
            if(variant!=1){has("等级12");has("K选祝福");}
        }
        if(variant==2){has("界面设置");has("返回战斗");has(new String[]{"100%","115%","85%"}[zoom]);}
        if(!combat)has("J共鸣商");
        cases++;
    }
    private void run()throws Exception{
        for(var size:SIZES){
            w=size[0];h=size[1];
            for(int zoom=0;zoom<3;zoom++)for(int mode=0;mode<4;mode++)for(int variant=0;variant<4;variant++)
                render((mode&1)!=0,(mode&2)!=0,zoom,variant);
        }
        System.out.println("PASS Lantern layout: "+cases+" frames, "+SIZES.length+" viewports, 3 zoom levels, combat, market, settings, folded/expanded reports, metrics, icons, text and pose balance");
    }
    public static void main(String[] args)throws Exception{new LanternLayoutCheck().run();}
}
