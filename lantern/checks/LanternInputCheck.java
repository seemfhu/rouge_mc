package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.gui.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.*;
import static io.embercrypt.client.LanternPreview.*;

/** Drive the same scaled cursor, network channel and entry points as the game. */
public final class LanternInputCheck extends GuiGraphics {
    int screenW,screenH,w,h,p;
    List<String> labels=new ArrayList<>();
    @Override public int m_280182_(){return screenW;}
    @Override public int m_280206_(){return screenH;}
    @Override public int m_280488_(Font font,String text,int x,int y,int color){
        labels.add(text.replace(" ",""));return 0;
    }
    void check(boolean b,String msg){
        if(!b)throw new AssertionError(msg+" "+w+"x"+h+" "+SimpleChannel.last+" "+labels);
    }
    void draw(Frame f){
        labels.clear();
        VaultHud.render(this,f);
    }
    boolean click(Frame f,int x,int y){
        SimpleChannel.last=null;
        VaultView.u=2.*x/w-1;
        VaultView.v=2.*y/h-1;
        return WaterHud.click(screenW,screenH,f);
    }
    boolean atPage(Frame f,int x,int y){
        float scale=Math.min(w/480f,h/270f);
        return click(f,Math.round((w-480*scale)/2+x*scale),Math.round((h-270*scale)/2+y*scale));
    }
    void action(int key,int arg){
        check(new VaultNet.Action(key,arg).equals(SimpleChannel.last),"wrong server action: "+key);
    }
    void test(int width,int height,int zoom)throws Exception{
        LanternHud.tick(null,false);
        set(LanternHud.class,"zoom",zoom);
        set(VaultView.class,"manual",false);set(VaultView.class,"starting",false);
        LanternReport.fold(false);
        Frame f=scene(true);
        screenW=width;screenH=height;
        var l=LanternHud.layout(width,height);
        w=l.w();h=l.h();p=LanternUI.pad(w,h);
        int r=w-p,b=h-p,k=p+Math.max(116,Math.min(168,w*28/100))+18;
        draw(f);
        check(labels.containsAll(List.of("本战","1.0万","4/5","74/92","126/160","K选祝福","自动·开")),"initial state");
        check(!click(f,w/2,h/2)&&!click(f,80,78),"movement blocked");
        check(!click(f,r-16,p+54)&&!LanternReport.folded(),"damage body should pass through");
        check(click(f,r-16,p+30)&&LanternReport.folded(),"collapse");
        draw(f);check(!labels.contains("58%")&&labels.contains("01:24"),"collapsed report");
        check(!click(f,r-55,p+30),"invisible report hit");
        check(click(f,r-16,p+30)&&!LanternReport.folded(),"expand");
        check(click(f,k,b-10),"draft click");action(176,17);
        SimpleChannel.last=null;WaterHud.key(75,f);action(176,17);
        check(click(f,p+15,b-16),"meters");action(176,17);
        check(click(f,r-30,b-10),"inventory");
        check(String.valueOf(SimpleChannel.last).equals("Decision[action=5, token=42, value=0]"),"E inspection");
        check(click(f,r-30,b-10)&&SimpleChannel.last==null,"inspection cooldown");
        check(click(f,r-78,p+10),"toggle");action(11,0);
        check(click(f,r-16,p+9),"settings");
        draw(f);check(labels.contains("界面设置"),"settings not open");
        check(atPage(f,113,84),"draft policy");action(177,17);
        check(atPage(f,228,84)&&LanternReport.folded(),"setting fold");
        check(atPage(f,369,229),"inbox from settings");
        draw(f);check(labels.contains("潮汐信箱"),"mail not drawn");
        check(atPage(f,101,217)&&SimpleChannel.last==null,"mail cannot send gameplay actions");
        draw(f);check(labels.contains("码头来信"),"fisher letter");
        check(atPage(f,376,221),"mail back");
        check(atPage(f,112,168)&&LanternHud.zoom==(zoom+1)%3,"setting scale");
        WaterHud.key(259,f);draw(f);check(!labels.contains("界面设置"),"escape");
        set(LanternHud.class,"zoom",zoom);LanternReport.fold(false);
        var v=FireView.current();v.waiting=0;v.deferred=false;
        draw(f);check(!labels.contains("K选祝福")&&!click(f,k,b-10),"dormant draft captured input");
        v.waiting=2;v.autoDraft=true;
        draw(f);check(click(f,k,b-10)&&SimpleChannel.last==null,"automatic offer sent a packet");
        v.queued=true;draw(f);check(click(f,k,b-10),"cancel queue");action(176,17);
        v.mode=5;check(!LanternHud.active(f),"ceremony");
        v.mode=0;v.origin++;check(!LanternHud.active(f),"stale build");
        v.origin--;set(FireLedger.class,"latest",new FireLedger.Book(43,4,1,0,new double[FireLedger.ROWS][FireLedger.N]));
        draw(f);check(labels.contains("同步中")&&!labels.contains("58%"),"stale battle");
        Frame market=scene(false);
        draw(market);
        int j=b-(h<225?32:38);
        check(click(market,r-21,j),"J area");action(164,17);
        SimpleChannel.last=null;WaterHud.key(74,market);action(164,17);
        check(click(market,p+35,p+43)&&HarborUI.modal(),"gaze");
        draw(market);check(click(market,r-22,p+30)&&!LanternReport.folded(),"dialog priority");
        WaterHud.key(74,market);check(!HarborUI.modal(),"close dialog");
        int[] s=PortWire.current();
        s[5]=1;s[6]=1;s[7]=2;s[13]=14;
        draw(market);
        check(!labels.contains("K选祝福")&&!labels.contains("女神注视"),"vote priority");
        check(click(market,r-25,j)&&HarborUI.modal(),"open vote");
        WaterHud.key(74,market);check(!HarborUI.modal(),"close vote");
        s[5]=0;s[9]=s[35]=0;FireView.current().near=FireView.current().canOpen=false;
        draw(market);check(!labels.contains("J共鸣商"),"stale NPC");
        var finish=new Frame(12,Journey.Phase.COMPLETE.ordinal(),10,0,0,0,0,0,0,0,0,0,42,0,0).route(f.seed(),1,0);
        check(!LanternHud.active(finish),"victory");
        var endless=new Frame(12,Journey.Phase.COMBAT.ordinal(),10,30,0,0,0,0,0,0,0,0,42,0,0).route(f.seed(),1,0);
        draw(endless);check(labels.stream().anyMatch(t->t.contains("无尽"))&&!labels.contains("K选祝福"),"endless");
    }
    void routing()throws Exception{
        set(LanternHud.class,"zoom",0);
        screenW=w=320;screenH=h=180;p=6;
        var f=scene(false);draw(f);
        check(labels.contains("选路"),"compact menu");
        check(click(f,190,117),"open compact route");
        draw(f);check(labels.contains("挑战精英")&&labels.contains("收起选路"),"missing route");
        check(click(f,190,117),"close compact route");
        draw(f);check(!labels.contains("挑战精英"),"route did not close");
        check(click(f,295,15),"open settings");draw(f);
        check(click(f,158,84)&&SimpleChannel.last==null,"settings click leaked");
        check(click(f,2,2)&&SimpleChannel.last==null,"dismiss settings");
        draw(f);check(!labels.contains("界面设置"),"close after outside click");
    }
    public static void main(String[] args)throws Exception{
        set(VaultNet.class,"channel",new SimpleChannel());
        var test=new LanternInputCheck();
        for(int[] size:new int[][]{{320,180},{480,270},{640,360},{853,479},{1920,1080},{400,718}})
            for(int z=0;z<3;z++)test.test(size[0],size[1],z);
        test.routing();
        System.out.println("PASS Lantern inputs: 18 size/zoom combinations, movement, K/J/E, vote, automatic play, popover, compact routes, stale data and endless mode");
    }
}
