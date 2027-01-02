package io.embercrypt.client;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.resources.ResourceLocation;
import io.embercrypt.*;
import static io.embercrypt.FireLedger.*;

public final class ReportHudCheck extends GuiGraphics {
    int w,h,icons;
    boolean receipt;
    int tx,ty;
    float scale=1;
    final com.mojang.blaze3d.vertex.PoseStack pose=new com.mojang.blaze3d.vertex.PoseStack(){
        public void m_85837_(double x,double y,double z){tx=(int)x;ty=(int)y;}
        public void m_85841_(float x,float y,float z){scale=x;}
        public void m_85849_(){tx=ty=0;scale=1;}
    };
    @Override public com.mojang.blaze3d.vertex.PoseStack m_280168_(){return pose;}
    List<String> labels=new ArrayList<>();
    List<int[]> regions=new ArrayList<>();
    void check(boolean ok,String why){
        if(!ok)throw new AssertionError(why+" "+w+"x"+h+" "+labels);
    }
    void clear(){labels.clear();regions.clear();icons=0;}
    @Override public int m_280488_(Font f,String s,int x,int y,int ink){
        int width=Math.round(f.m_92895_(s)*scale); x+=tx; y+=ty;
        check(x>=0&&y>=0&&x+width<=w&&y+8<=h,s+" out of viewport "+x+","+y);
        for(var r:regions)check(x+width<=r[0]||x>=r[1]||y+8<=r[2]||y>=r[3],s+" text collision "+x+","+y);
        regions.add(new int[]{x,x+width,y,y+8});labels.add(s);return 0;
    }
    @Override public void m_280411_(ResourceLocation id,int x,int y,int width,int height,float u,float v,int dx,int dy,int tx,int ty){
        if(receipt){
            var layout=LanternSail.layout(w,h,true);
            check(x>=layout.left()&&x+width<=layout.left()+layout.width()&&y>=FireReport.tabY(w,h)&&y+height<=FireReport.footY(w,h),"receipt icon outside");
        }else check(x>=w-74&&x+width<=w-7&&y>=45&&y+height<=FireReport.BOTTOM,"icon outside");
        icons++;
    }
    static VaultNet.Frame frame(int room,Journey.Phase phase,int node,int seen){
        return new VaultNet.Frame(room,phase.ordinal(),40,0,0,0,0,0,0,0,0,10,99,0,0).route(-2098266112|13,node,seen);
    }
    static int percent(List<String> words){return words.stream().filter(t->t.endsWith("%"))
        .mapToInt(t->Integer.parseInt(t.substring(0,t.length()-1))).sum();}
    void set(Book b)throws Exception{
        var v=FireLedger.class.getDeclaredField("latest");v.setAccessible(true);v.set(null,b);
    }
    void hud()throws Exception{
        var fight=frame(9,Journey.Phase.COMBAT,1,0);
        var open=frame(9,Journey.Phase.OPEN,1,0);
        var choice=frame(12,Journey.Phase.COMPLETE,1,0);
        clear();set(null);
        FireReport.live(this,w,h,open,0,0);
        check(labels.contains("00:00")&&labels.get(0).contains("待战"),"waiting");
        double[][] a=new double[ROWS][N];
        for(int k=0;k<9;k++)a[LIVE][DMG+k]=11-k;
        a[LIVE][ACTIVE]=1;a[LIVE][FIGHT]=1320;
        set(new Book(99,4,33,0,a));clear();
        FireReport.live(this,w,h,fight,0,0);
        check(labels.contains("其他")&&labels.contains("01:06")&&icons==3&&percent(labels)==100,"expanded");
        check(labels.contains("爆裂火球"),"truncated four-character name");
        check(labels.stream().noneMatch(t->t.contains("DPS")),"legacy left");
        check(!FireReport.live(null,w,h,fight,w-14,45)&&!FireReport.live(null,w,h,fight,w-14,30),"body stole input");
        check(FireReport.live(null,w,h,fight,w-74,31),"header hit");
        a[LIVE][ACTIVE]=0;set(new Book(99,4,33,0,a));clear();
        FireReport.live(this,w,h,open,0,0);
        check(labels.equals(List.of("上战","01:06"))&&icons==3,"compact retained");
        check(!FireReport.live(null,w,h,open,w-37,35),"compact invisible input");
        check(FireReport.live(null,w,h,open,w-36,44),"compact header");
        clear();FireReport.live(this,w,h,choice,0,0);
        check(labels.get(0).contains("上战")&&percent(labels)==100,"endless vote");
        a[RUN][DMG]=4000;a[RUN][DMG+2]=6000;a[DEEP][DMG]=2000;a[DEEP][DMG+2]=18000;
        a[WAVE][DMG+2]=1000;a[RUN][INCENSE]=2000;
        set(new Book(99,5,WAVE,7,a));FireReport.start();clear();
        receipt=true;check(FireReport.summary(this,99,w,h,0,0),"receipt");
        check(labels.contains("80%")&&labels.contains("20%")&&percent(labels)==100,"combined share");
        var layout=LanternSail.layout(w,h,true);
        int next=layout.left()+layout.width()-12,y=layout.top()+8;
        for(var r:a)for(int k=0;k<=OTHER;k++)r[k]=10000+k*130;
        set(new Book(99,5,WAVE,7,a));
        for(int i=0;i<45;i++){
            clear();
            check(FireReport.summary(null,99,w,h,next,y),"next area");
            check(FireReport.summary(null,99,w,h,layout.cx(),FireReport.metricY(w,h)+5),"metric switch");
            check(FireReport.summary(null,99,w,h,next,FireReport.footY(w,h)+5),"rank page");
            FireReport.summary(this,99,w,h,0,0);
        }
        check(!FireReport.summary(null,99,w,h,layout.cx(),VoyageScreen.line(h)+5),"replay intercepted");receipt=false;
    }
    void routes(){
        int seen=0x7f7f;
        for(int room=0;room<=9;room+=3){
            var f=frame(room,Journey.Phase.OPEN,6,seen);
            clear();VoyageBar.show(this,w,h,f,0,0);
            check(!labels.isEmpty(),"no routes "+room);
            for(int[] r:regions)check(r[2]>=FireReport.BOTTOM,"route overlaps");
            check(VoyageBar.show(null,w,h,f,w-45,48)==-1,"old button ghost");
            var r=regions.get(0);
            check(VoyageBar.show(null,w,h,f,r[0],r[2])==(labels.contains("选路")?9:7),"lift "+room);
            if(room==9){
                check(labels.contains("前往第五层")||labels.contains("选路"),"fourth");
                if(labels.contains("选路")){
                    clear();VoyageBar.show(this,w,h,f,0,0);
                    check(labels.contains("前往第五层"),"compact menu");
                    r=regions.get(1);
                    check(VoyageBar.show(null,w,h,f,r[0],r[2])==7,"compact lift");
                }
            }
        }
    }
    void test()throws Exception{
        for(int[] s:new int[][]{{320,180},{384,216},{640,360},{854,480}}){
            w=s[0];h=s[1];hud();routes();
        }
        Random rnd=new Random(11);
        for(int trial=0;trial<5000;trial++){
            var a=new double[N];
            int count=1+rnd.nextInt(OTHER-DMG+1);
            for(int k=0;k<count;k++)a[DMG+k]=1+rnd.nextInt(100);
            var r=new FireReport.Row(a);
            check(Arrays.stream(r.pct).sum()==100&&Arrays.stream(r.compact).sum()==100&&r.compact.length<=4,"rounding");
        }
        System.out.println("PASS HUD: compact + expanded, 4 sizes, 180 receipt switches, title-only hits, 4 floors, sailing input, 5000 distributions");
    }
    public static void main(String[] args)throws Exception{new ReportHudCheck().test();}
}

