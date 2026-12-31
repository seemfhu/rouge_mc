package io.embercrypt.client;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import static io.embercrypt.FireLedger.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/** Uses VaultView's actual scaled cursor. The return-voyage buttons always
 * retain their original positions, receipt token and click handling. */
final class FireReport {
    static final int PAPER=0xffedf5f4,TEAL=0xff8ee7d1,AMBER=0xffffcf82,COOL=0xffa8c7df;
    static final int[] COLOR={0xfff1ab63,0xff8bdcca,0xff8cb9ff,0xffd4a4ff};
    static final String[] NAMES={"本局","花港","长堤","船队","水城","风暴"};
    static final double[] BLANK=new double[N];
    private static boolean minimised,inspect;
    private static int scope,page;
    private static Book cache;
    private static final Row[] lists=new Row[ROWS];
    private FireReport(){}
    static String num(double n){
        if(n>=1e12)return String.format(Locale.ROOT,"%.1e",n);
        if(n>=1e8)return (round(n/1e7)/10.)+"亿";
        if(n>=10000)return (round(n/1000)/10.)+"万";
        return ""+round(n);
    }
    static String clock(double ticks){
        long sec=(long)ticks/20;
        return (sec/60)+":"+(sec%60<10?"0":"")+sec%60;
    }
    static final class Row {
        final double[] a;
        final int[] rank;
        double total;
        Row(double[] data){
            a=data==null?BLANK:data;
            List<Integer> order=new ArrayList<>();
            for(int k=DMG;k<a.length;k++)if(a[k]>0){total+=a[k];order.add(k);}
            order.sort((l,r)->Double.compare(a[r],a[l]));
            rank=order.stream().mapToInt(Integer::intValue).toArray();
        }
        String dps(){return a[FIGHT]>0?num(20*total/a[FIGHT]):"—";}
    }
    static Row row(Book b,int i){
        if(b!=cache){Arrays.fill(lists,null);cache=b;}
        if(lists[i]==null)lists[i]=new Row(b.at(i));
        return lists[i];
    }
    static String section(int i){
        if(i==DEEP)return "无尽";
        if(i==WAVE)return "本波";
        if(i<AREA)return NAMES[i];
        return NAMES[1+(i-AREA)/7]+" · 区"+((i-AREA)%7+1);
    }
    static void line(GuiGraphics g,int x,int y,int w,String name,String value,int color){
        value=fit(value,w*2/3);int right=x+w-width(value);
        label(g,x,y,fit(name,max(1,right-x-3)),color);label(g,right,y,value,PAPER);
    }
    static void ranks(GuiGraphics g,int x,int y,int w,int step,Row r,int start,int count,boolean grouped){
        if(r.rank.length==0){label(g,x,y,"等待伤害",COOL);return;}
        double used=0;
        for(int i=0;i<count&&start+i<r.rank.length;i++){
            int pos=start+i,k=r.rank[pos],tint=COLOR[pos%4];
            boolean other=grouped&&i==count-1&&r.rank.length>count;
            double val=other?max(0,r.total-used):r.a[k];
            used+=val;
            double pct=val/r.total;
            int top=y+i*step;
            line(g,x,top,w,other?"其他":FireLedger.label(k),num(val)+" "+round(pct*100)+"%",tint);
            box(g,x,top+9,w,1,0x664a676f);box(g,x,top+9,max(1,(int)round(w*pct)),1,tint);
        }
    }
    public static void render(GuiGraphics g,int w,int h,Frame f){
        FireHud.render(g,w,h,f);
        live(g,w,h,f,0,0);
    }
    public static boolean click(int w,int h,Frame f){
        return live(null,w,h,f,sx(w,VaultView.u),sy(h,VaultView.v))||FireHud.click(w,h,f);
    }
    static boolean live(GuiGraphics g,int w,int h,Frame f,int px,int py){
        Book b=FireLedger.current();
        if(b==null||f==null||f.origin()!=b.origin()||f.offer()!=0||f.phase()==Journey.Phase.COMPLETE.ordinal()
            ||w<280||h<158||FloorTide.active())return false;
        boolean fight=f.phase()==Journey.Phase.COMBAT.ordinal();
        if(fight)inspect=false;
        boolean mini=fight?minimised:!inspect;
        int size=mini?43:min(139,max(110,w/4)),x=w-7-size-(fight?0:75),y=mini?6:40;
        if(mini&&fight)y=40;
        if(!fight&&!mini&&w<395)y=max(42,h-102);
        if(mini){
            if(g==null){
                if(!FireHud.in(px,py,x,y,size,15))return false;
                if(fight)minimised=false;else inspect=true;
                return true;
            }
            CollectionBook.frame(g,x,y,size,15,0xbc081821,0x99427079);
            center(g,x+size/2,y+4,"战报 +",TEAL);
            return false;
        }
        int which=scope==0?b.area():scope==1?b.floor():b.endless()?DEEP:RUN;
        if(b.endless()&&scope==1)which=RUN;
        Row r=row(b,which);double[] a=r.a;
        int count=min(5,max(2,(h-y-59)/13)),height=48+13*count;
        if(g==null){
            if(!FireHud.in(px,py,x,y,size,height))return false;
            if(py<y+16){
                if(px>=x+size-22){if(fight)minimised=true;else inspect=false;}
                else scope=(scope+1)%3;
            }
            return true;
        }
        CollectionBook.frame(g,x,y,size,height,0xc4091724,0x99446574);
        box(g,x+3,y+15,size-6,1,0x605daaba);
        label(g,x+5,y+4,fit(section(which)+"  ▸",size-26),TEAL);
        label(g,x+size-14,y+4,"−",PAPER);
        line(g,x+5,y+20,size-10,clock(a[FIGHT]),"DPS "+r.dps(),COOL);
        line(g,x+5,y+32,size-10,"总伤害",num(r.total),AMBER);
        ranks(g,x+5,y+45,size-10,13,r,0,count,true);
        return false;
    }
    private static int focus,offset;
    static void start(){focus=RUN;offset=0;page=0;inspect=false;}
    static int next(Book b,int i,int dir){
        for(int n=0;n<ROWS;n++){
            i=floorMod(i+dir,ROWS);
            if(i==RUN||i!=WAVE&&b.at(i)!=null)return i;
        }
        return RUN;
    }
    static boolean summary(GuiGraphics g,int origin,int w,int h,int mx,int my){
        Book b=FireLedger.current();
        if(b==null||b.origin()!=origin)return false;
        int y=max(6,min(24,h/16))+46,span=min(w-14,432),x=(w-span)/2;
        int room=VoyageScreen.line(h)-19-y;
        if(room<60)return false;
        int step=min(15,(room-17)/4),numRows=min(7,(room-17)/step);
        int high=17+numRows*step;y+=(room-high)/2;
        Row r=row(b,focus);double[] a=r.a;
        if(g==null){
            if(!FireHud.in(mx,my,x,y,span,high))return false;
            if(my<y+15){
                if(mx<x+span/2){focus=next(b,focus,mx<x+31?-1:1);page=0;offset=0;}
                else if(mx>=x+span-62)offset=offset+numRows>=r.rank.length?0:offset+numRows;
                else page=1-page;
            }
            return true;
        }
        CollectionBook.frame(g,x,y,span,high,0xe4091929,0xff517986);
        int half=span/2;
        label(g,x+7,y+4,"◀",TEAL);label(g,x+half-16,y+4,"▶",TEAL);
        center(g,x+half/2,y+4,fit(section(focus)+" · "+clock(a[FIGHT]),half-38),AMBER);
        label(g,x+half+6,y+4,page==0?"更多数据 ▸":"基础数据 ▸",TEAL);
        if(r.rank.length>numRows)label(g,x+span-54,y+4,"排行 "+(1+offset/numRows)+"/"+((r.rank.length+numRows-1)/numRows),TEAL);
        box(g,x+3,y+14,span-6,1,0x8851707b);box(g,x+half,y+2,1,high-4,0x8851707b);
        int t=y+17;
        String[] labels=page==0?new String[]{"总伤害 / DPS","承伤 / 受击","用时 / 击杀","消耗金币","治疗 / 最高单击","游商 / 锻造 / 刷新","战斗时长"}:
            new String[]{"最高有效单击","有效治疗","游商 / 锻造","刷新开支","总伤害","战斗时长","总用时"};
        String[] values=page==0?new String[]{num(r.total)+" / "+r.dps(),num(a[TAKEN])+" / "+num(a[HURTS])+"次",
            clock(a[TIME])+" / "+num(a[KILLS]),num(a[MERCHANT]+a[FORGE]+a[REROLL]),num(a[HEALED])+" / "+num(a[MAX]),
            num(a[MERCHANT])+" / "+num(a[FORGE])+" / "+num(a[REROLL]),clock(a[FIGHT])}:
            new String[]{num(a[MAX]),num(a[HEALED]),num(a[MERCHANT])+" / "+num(a[FORGE]),num(a[REROLL]),num(r.total),clock(a[FIGHT]),clock(a[TIME])};
        for(int i=0;i<numRows;i++)line(g,x+6,t+i*step,half-12,labels[i],values[i],COOL);
        ranks(g,x+half+6,t,half-12,step,r,offset,numRows,false);
        return true;
    }
}
