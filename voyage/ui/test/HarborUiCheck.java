package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import java.util.ArrayList;
import static io.embercrypt.client.HarborMenu.*;
import static io.embercrypt.client.HarborUI.*;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;

/** Offline test, using the same FriendlyByteBuf stub as the build checks. */
public final class HarborUiCheck {
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void choices(HarborMenu m,int... actions){
        var actual=m.options.stream().filter(Choice::available).mapToInt(Choice::action).toArray();
        require(Arrays.equals(actual,actions),"Unexpected menu "+m.title+" "+Arrays.toString(actual));
    }
    static void events(int[] s){
        s[9]=1;s[20]=0;require(nearby(s)==0,"empty dock");
        s[20]=3;require(nearby(s)==0,"proximity chest");
        s[20]=1;choices(build(s,1,0,0,0),20,21,0);
        s[20]=2;choices(build(s,1,4,0,0),0);choices(build(s,1,5,0,0),22,0);
        s[21]=1;choices(build(s,1,5,0,0),0);
        choices(build(s,2,0,0,0),23,0);
        s[22]=4;choices(build(s,2,0,0,0),0);require(leadSign(s).contains("−6"),"curse text");
        s[26]=1;choices(build(s,6,0,0,0),25,0);
        s[22]=5;choices(build(s,6,0,0,0),0);
        s[24]=5000;choices(build(s,3,2,0,0),0);choices(build(s,3,3,0,0),24,0);
        require(chance(s).equals("50%"),"incense rate");
        s[34]=1;choices(build(s,3,100,0,0),0);
        s[31]=1;choices(build(s,GAZE,0,2,0),0);
        s[31]=2;s[32]=29;s[33]=32;choices(build(s,GAZE,0,2,0),-26,-27,0);
        choices(build(s,GAZE,0,2,26),26,0);
        choices(build(s,GAZE,0,2,27),27,0);
        s[31]=3;choices(build(s,GAZE,0,2,0),0);
        choices(build(s,7,0,0,0),1,0);
        choices(build(s,8,0,0,0),2,0);
        s[3]=2;choices(build(s,8,0,0,0),0);
        s[2]=1;choices(build(s,8,0,0,0),3,0);
        choices(build(s,9,0,0,0),4,0);choices(build(s,10,0,0,0),7,0);
        s[5]=1;choices(build(s,VOTE,0,0,0),5,6,0);
        s[8]=1;choices(build(s,VOTE,0,0,0),6,0);
    }
    static void court(int[] s){
        Arrays.fill(s,0);s[0]=1;
        require(!pauseRoutes()&&!island()&&navTop()==16,"mainland");
        s[5]=1;require(pauseAdvance()&&!market(true),"voting");
        s[5]=0;s[11]=1;require(pauseAdvance(),"transition");
        s[11]=0;s[4]=1;s[15]=224;
        require(pauseRoutes()&&pauseAdvance()&&navTop()>=266&&navBottom()<=224,"pier movement");
        var cam=new Navigation.Camera(9.5,98,266.5,9.5,16./9);
        require(direction(cam,320,180,s).steps()==24,"island pier bearing");
        s[4]=2;s[10]=1;
        require(pauseRoutes()&&!pauseAdvance(),"boss auto combat");
        require(battleX(17,null)==0&&battleZ(-34,null)==224,"boss center");
        require(arena(true,18,0)&&!arena(true,18,18),"dodge radius");
        s[4]=3;s[10]=0;require(pauseAdvance(),"manual return");
        require(direction(cam,320,180,s).steps()==4,"return pier bearing");
        s[4]=0;s[3]=1;s[10]=1;require(pauseRoutes()&&!pauseAdvance(),"riverside auto combat");
        Arrays.fill(s,0);
    }
    static void rays(int[] s){
        for(int z:new int[]{-42,266,-14520488})for(double span:new double[]{9,19,25.5,30})
            for(double aspect:new double[]{1.0,16./9,21./9}){
                var cam=new Navigation.Camera(1.5,98,z+.5,span/2,aspect);
                s[16]=2;s[17]=97;s[18]=z;
                var p=cam.project(2.5,97.03,z+.5);
                require(hit(cam,p.x(),p.z(),s),"tile center");
                var q=cam.project(2.5,97.03,z+1.02);
                require(!hit(cam,q.x(),q.z(),s),"adjacent tile");
            }
    }
    static final class Packet extends FriendlyByteBuf {
        final int[] values=new int[76];int index;
        Packet(int cards){values[6]=-1;values[61]=cards;values[62]=1;values[63]=2;values[64]=3;values[65]=4;}
        @Override public int m_130242_(){return values[index++];}
    }
    static final class Canvas extends GuiGraphics {
        final int w,h;
        final ArrayList<String> drawn=new ArrayList<>();
        Canvas(int w,int h){this.w=w;this.h=h;}
        @Override public int m_280182_(){return w;}
        @Override public int m_280206_(){return h;}
        @Override public int m_280488_(Font f,String text,int x,int y,int color){
            require(x>=0&&x+f.m_92895_(text)<=w&&y>=0&&y+8<=h,"text out of frame: "+text);
            drawn.add(text);
            return 0;
        }
        boolean has(String word){return drawn.stream().anyMatch(text->text.contains(word));}
    }
    static void buttons(int[] s){
        Arrays.fill(s,0);
        int w=320,h=180;
        var canvas=new Canvas(w,h);
        var f=new VaultNet.Frame(0,Journey.Phase.OPEN.ordinal(),10,0,0,0,0,0,0,0,0,0,0,0,0);
        s[0]=1;s[1]=100;s[20]=1;s[9]=1;
        WaterHud.key(74,f);require(modal(),"J opens");
        WaterHud.render(canvas,w,h,f);
        require(canvas.has("渔夫")&&canvas.has("放生"),"fisher menu");
        WaterHud.key(74,f);require(!modal(),"J closes");
        s[5]=1;s[6]=1;s[7]=2;s[13]=20;
        WaterHud.key(74,f);WaterHud.render(canvas,w,h,f);
        require(modal()&&canvas.has("同意")&&canvas.has("拒绝"),"vote");
        WaterHud.key(51,f);require(!modal(),"vote minimises");
        s[5]=0;s[31]=2;s[32]=29;s[33]=32;
        VaultView.u=2.*172/w-1;VaultView.v=2.*55/h-1;
        require(WaterHud.click(w,h,f)&&modal(),"click gaze");
        WaterHud.render(canvas,w,h,f);WaterHud.key(50,f);WaterHud.render(canvas,w,h,f);
        require(canvas.has("聚聚爆")&&canvas.has("使用"),"second blessing detail");
        WaterHud.key(50,f);require(!modal(),"defer gaze");
        Arrays.fill(s,0);
    }
    static void draft()throws Exception{
        var decoder=FireView.class.getDeclaredMethod("read",FriendlyByteBuf.class);
        decoder.setAccessible(true);
        FireView hand=(FireView)decoder.invoke(null,new Packet(4));
        require(hand.hand.length==4&&hand.hand[3]==4&&HarborDraft.special(hand),"four-card decode");
        require(HarborDraft.action(3)==10,"fourth card is not refresh");
        for(int w:new int[]{320,400,441,442,640}){
            var canvas=new Canvas(w,180);
            FireHud.panel(canvas,w,180,0,0,hand);
            require(canvas.has("免费刷新")&&canvas.has("魔力源泉"),"four-card layout "+w);
        }
        hand.hand=new int[]{1,2,3};require(HarborDraft.special(hand),"free reroll");
        hand.price=0;require(!HarborDraft.special(hand),"normal hand unchanged");
        for(int n:new int[]{-1,5}){
            try{decoder.invoke(null,new Packet(n));throw new AssertionError("invalid card count "+n);}
            catch(InvocationTargetException e){require(e.getCause() instanceof IllegalArgumentException,"packet validation");}
        }
    }
    public static void main(String[] args)throws Exception{
        int[] s=PortWire.current();
        try{
            events(s);court(s);rays(s);buttons(s);draft();
            System.out.println("Harbor UI checks passed: events, votes, combat bounds, 36 orthographic views, J/click, four-card packet and five GUI sizes");
        }finally{Arrays.fill(s,0);}
    }
}
