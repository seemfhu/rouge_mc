package io.embercrypt.client;
import java.util.*;
import net.minecraft.client.gui.*;
import io.embercrypt.*;
import static io.embercrypt.FireLedger.*;
public class ReportHudCheck extends GuiGraphics{
    int w,h;
    Set<String> labels=new HashSet<>();
    public int m_280488_(Font f,String s,int x,int y,int ink){
        if(x<0||y<0||x+f.m_92895_(s)>w||y+8>h)throw new AssertionError(s+" "+x+" "+y+" "+w+"x"+h);
        labels.add(s);return 0;
    }
    void test()throws Exception{
        var v=FireLedger.class.getDeclaredField("latest");v.setAccessible(true);
        double[][] a=new double[ROWS][N];
        for(var r:a)for(int i=0;i<r.length;i++)r[i]=10000+i*130;
        var b=new Book(99,4,33,0,a);v.set(null,b);
        var f=new VaultNet.Frame(9,Journey.Phase.COMBAT.ordinal(),40,0,0,0,0,0,0,0,0,10,99,0,0);
        for(int[] s:new int[][]{{320,180},{384,216},{640,360},{854,480}}){
            w=s[0];h=s[1];FireReport.start();labels.clear();
            FireReport.live(this,w,h,f,0,0);
            if(labels.stream().noneMatch(t->t.contains("DPS")))throw new AssertionError("live "+labels);
            int x=w-7-Math.min(139,Math.max(110,w/4));
            if(!FireReport.live(null,w,h,f,x+8,42)||!FireReport.live(null,w,h,f,w-14,43))throw new AssertionError("collapse");
            if(!FireReport.live(null,w,h,f,w-15,44))throw new AssertionError("open");
            int y=Math.max(6,Math.min(24,h/16))+46;
            int span=Math.min(w-14,432),room=VoyageScreen.line(h)-19-y,step=Math.min(15,(room-17)/4);
            y+=(room-17-Math.min(7,(room-17)/step)*step)/2+5;
            for(int i=0;i<45;i++){
                if(!FireReport.summary(this,99,w,h,0,0))throw new AssertionError("receipt");
                if(!FireReport.summary(null,99,w,h,w/2-45,y))throw new AssertionError("next area");
                FireReport.summary(null,99,w,h,w/2+20,y);
                FireReport.summary(null,99,w,h,(w+span)/2-20,y);
                FireReport.summary(this,99,w,h,0,0);
            }
            if(FireReport.summary(null,99,w,h,w/2,VoyageScreen.line(h)+5))throw new AssertionError("replay intercepted");
        }
        System.out.println("PASS 4 report HUD sizes: toggle, 180 scope changes, paging, sailing controls");
    }
    public static void main(String[] args)throws Exception{new ReportHudCheck().test();}
}
