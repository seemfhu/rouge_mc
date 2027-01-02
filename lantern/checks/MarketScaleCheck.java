package io.embercrypt.client;

import io.embercrypt.*;
import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.simple.SimpleChannel;

/** Against the actual patched FireDesk with repository compile-time Forge stand-ins. */
public final class MarketScaleCheck {
    static void expect(boolean cond,String label){ if(!cond)throw new AssertionError(label); }
    static final class Channel extends SimpleChannel {
        int count;
        int key,token;
        @Override public <M> void sendToServer(M value){
            count++;
            var action=(VaultNet.Action)value;
            key=action.key();
            token=action.argument();
        }
    }
    static final class Poses extends PoseStack {
        int depth, pushes;
        double scale=1,dx,dy;
        record Matrix(double scale,double x,double y){}
        final ArrayDeque<Matrix> stack=new ArrayDeque<>();
        @Override public void m_85836_(){stack.push(new Matrix(scale,dx,dy));if(++depth==1)pushes++;}
        @Override public void m_85837_(double x,double y,double z){
            expect(depth>0&&z==0,"invalid translation");
            dx+=x*scale;dy+=y*scale;
        }
        @Override public void m_85841_(float x,float y,float z){
            expect(depth>0&&x>0&&x==y&&Float.isFinite(x)&&z==1,"invalid uniform scale");
            scale*=x;
        }
        @Override public void m_85849_(){
            expect(depth-->0,"pop imbalance");
            var m=stack.pop();scale=m.scale;dx=m.x;dy=m.y;
        }
    }
    record Region(String text,double x,double y,double width,double height) {
        int mx(){return (int)Math.round(x+width/2);}
        int my(){return (int)Math.round(y+height/2);}
        boolean hit(Region other){
            double e=1e-4;
            return x+width>other.x+e&&other.x+other.width>x+e&&y+height>other.y+e&&other.y+other.height>y+e;
        }
    }
    static class Screen extends GuiGraphics {
        final int w,h;
        final Poses poses=new Poses();
        final ArrayList<Region> labels=new ArrayList<>();
        Screen(int w,int h){this.w=w;this.h=h;}
        @Override public int m_280182_(){return w;}
        @Override public int m_280206_(){return h;}
        @Override public PoseStack m_280168_(){return poses;}
        void inspect(String tag,int x,int y,int width,int height){
            Region r=new Region(tag,poses.dx+x*poses.scale,poses.dy+y*poses.scale,width*poses.scale,height*poses.scale);
            expect(r.x>=-.001&&r.y>=-.001&&r.x+r.width<=w+.001&&r.y+r.height<=h+.001,"offscreen "+w+"x"+h+" "+r);
            if(tag==null||tag.isEmpty())return;
            for(var prior:labels)if(prior.hit(r))throw new AssertionError("overlap "+w+"x"+h+" "+r+" "+prior);
            labels.add(r);
        }
        @Override public void m_280509_(int x,int y,int x2,int y2,int c){inspect(null,x,y,x2-x,y2-y);}
        @Override public int m_280488_(Font f,String s,int x,int y,int c){inspect(s,x,y,f.m_92895_(s),8);return 0;}
        @Override public void m_280411_(ResourceLocation id,int x,int y,int width,int height,float u,float v,int sx,int sy,int tx,int ty){
            if(id.toString().startsWith("embercrypt:textures/gui/lantern/")){
                expect(tx>0&&ty>0&&u>=0&&v>=0&&u+sx<=tx&&v+sy<=ty,"invalid art sampling "+id);
                inspect(null,x,y,width,height);return;
            }
            int i=(int)(u/16+v/16*8);
            expect(i<35||i>39,"blank atlas cell "+i);
            inspect("icon"+i,x,y,width,height);
        }
        Region word(String text){return labels.stream().filter(r->r.text.startsWith(text)).findFirst().orElseThrow(()->new AssertionError(text+" missing "+labels));}
        void verifyPose(){
            expect(poses.depth==0&&poses.stack.isEmpty()&&poses.scale==1&&poses.dx==0&&poses.dy==0,"leaked transform");
        }
        void verify(){
            verifyPose();
            expect(poses.pushes==((w<416||h<234||w>576||h>324)?1:0),"unexpected transform count");
        }
    }
    static final Channel channel=new Channel();
    static void click(FireView v,int w,int h,int x,int y,int code){
        int before=channel.count;
        FireDesk.market(null,w,h,x,y,v);
        expect(channel.count==before+(code>=0?1:0),"wrong action count "+w+"x"+h+" "+code);
        if(code>=0)expect(channel.key==160+code&&channel.token==v.token,"wrong action "+code+" vs "+channel.key);
    }
    static void setup(FireView v,int site){
        var s=PortWire.current();
        Arrays.fill(s,0);s[0]=1;s[9]=s[35]=site;FireDesk.away();
        v.mode=4;v.shopping=true;v.form=2;v.coins=55;v.pending=-1;v.token=379;
        v.levels=new int[FireCard.COUNT];v.timers=new int[8];v.hand=new int[0];
        v.speed=v.power=1;v.progress=5;v.crit=.16f;v.critDmg=1.5f;
        v.levels[0]=2;v.levels[4]=2;v.levels[6]=2;v.levels[7]=1;v.levels[9]=1;v.levels[10]=1;
    }
    static Screen draw(FireView v,int w,int h){
        Screen g=new Screen(w,h);
        int before=channel.count;
        FireDesk.market(g,w,h,-1,-1,v);
        g.verify();expect(channel.count==before,"draw sent a transaction");
        return g;
    }
    static void check(FireView v,int w,int h,int site){
        setup(v,site);
        var g=draw(v,w,h);
        var leave=g.word("离开");
        click(v,w,h,-1,-1,-1);
        click(v,w,h,w-1,h-1,-1);
        click(v,w,h,leave.mx(),leave.my(),5);
        if(site==40||site==43){
            var buy=g.word("购买");
            click(v,w,h,buy.mx(),buy.my(),20+FireCard.ECHOES[0]);
            Region row=g.word("焰涌");
            click(v,w,h,row.mx(),row.my(),-1);
            click(v,w,h,buy.mx(),buy.my(),20+FireCard.ECHOES[1]);
            v.coins=0;
            click(v,w,h,buy.mx(),buy.my(),-1);
            v.coins=55;
        }
        if(site==40){
            Region tab=g.word("重铸");
            click(v,w,h,tab.mx(),tab.my(),-1);
            var next=draw(v,w,h);
            Region buy=next.word("重铸  ");
            click(v,w,h,buy.mx(),buy.my(),6);
            Region marks=next.word("铭刻");
            click(v,w,h,marks.mx(),marks.my(),-1);
            draw(v,w,h).word("1  碎瞳");
        }
        if(site==44){
            Region select=g.word("只看可选");
            click(v,w,h,select.mx(),select.my(),-1);
            draw(v,w,h).word("只看可选 开");
        }
        if(w>=416&&h>=234&&w<=576&&h<=324){
            setup(v,site);
            Screen baseline=new Screen(w,h);
            FireDesk.marketBase(baseline,w,h,-1,-1,v);
            expect(baseline.labels.equals(g.labels),"ordinary GUI changed");
        }
    }
    public static void main(String... args)throws Exception {
        var c=FireView.class.getDeclaredConstructor();c.setAccessible(true);
        var v=c.newInstance();
        var last=FireView.class.getDeclaredField("last");last.setAccessible(true);
        var net=VaultNet.class.getDeclaredField("channel");net.setAccessible(true);
        var old=last.get(null);var oldNet=net.get(null);int[] state=PortWire.current().clone();
        try{
            last.set(null,v);net.set(null,channel);
            int count=0;
            for(int[] d:new int[][]{{144,80},{180,320},{224,120},{240,108},{267,120},{300,135},{319,143},{319,180},{320,143},{427,120},{640,104},{320,144},{320,174},{320,180},{400,180},{416,234},{480,240},{480,270},{576,324},{640,360},{853,479},{1920,1080}})
                for(int site=40;site<=44;site++){check(v,d[0],d[1],site);count++;}
            class TestFault extends Error {}
            setup(v,40);
            Screen fail=new Screen(224,120){
                @Override public void m_280509_(int x,int y,int x2,int y2,int c){throw new TestFault();}
            };
            try{FireDesk.market(fail,224,120,1,1,v);throw new AssertionError("no fault");}
            catch(TestFault expected){fail.verify();}
            int before=channel.count;
            FireDesk.market(null,0,1,0,0,v);FireDesk.market(null,1,0,0,0,v);
            expect(before==channel.count,"zero-size interaction");
            System.out.println("PASS "+count+" market layouts, live hit targets, disabled buttons, exact packet counts, regular-size parity, pose recovery");
        }finally{
            FireDesk.away();
            System.arraycopy(state,0,PortWire.current(),0,state.length);
            last.set(null,old);net.set(null,oldNet);
        }
    }
}
