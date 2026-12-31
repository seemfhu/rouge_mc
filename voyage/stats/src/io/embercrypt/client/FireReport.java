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
    static final String[] NAMES={"全局","花港","长堤","船队","水城","风暴"};
    static final double[] BLANK=new double[N];
    static final int TOP=31, HEADER=14, WIDE=67, NARROW=29, BOTTOM=TOP+HEADER+52+14;
    private static boolean minimised;
    private static int page;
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
        return (sec<600?"0":"")+(sec/60)+":"+(sec%60<10?"0":"")+sec%60;
    }
    static final class Row {
        final double[] a;
        final int[] rank,pct,compact;
        double total;
        Row(double[] data){
            a=data==null?BLANK:data;
            List<Integer> order=new ArrayList<>();
            for(int k=DMG;k<=OTHER&&k<a.length;k++)if(a[k]>0){total+=a[k];order.add(k);}
            order.sort((l,r)->Double.compare(a[r],a[l]));
            rank=order.stream().mapToInt(Integer::intValue).toArray();
            pct=shares(rank.length);
            compact=rank.length>4?shares(4):pct;
        }
        // Round only after merging sources. Distribute residual points in
        // stable order so every complete view sums to 100%, including ties.
        private int[] shares(int count){
            int[] result=new int[count];
            double[] tail=new double[count];
            if(count==0)return result;
            int left=100;
            for(int i=0;i<count;i++){
                double v=a[rank[i]];
                if(i==count-1)for(int j=count;j<rank.length;j++)v+=a[rank[j]];
                double raw=100*v/total;
                int units=Math.min(left,(int)raw);
                result[i]=units;
                tail[i]=raw-units;
                left-=units;
            }
            while(left-->0){
                int chosen=0;
                for(int j=1;j<count;j++)if(tail[j]>tail[chosen])chosen=j;
                result[chosen]++;
                tail[chosen]=-1;
            }
            return result;
        }
        String dps(){return a[FIGHT]>0?num(20*total/a[FIGHT]):"—";}
    }
    static Row row(Book b,int i){
        if(b!=cache){Arrays.fill(lists,null);cache=b;}
        if(lists[i]==null)lists[i]=new Row(i==RUN?b.combined():b.at(i));
        return lists[i];
    }
    static String section(int i){
        if(i==PIRATES)return "河畔海盗";
        if(i==ISLAND)return "海盗老巢";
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
        for(int i=0;i<count&&start+i<r.rank.length;i++){
            int pos=start+i,k=r.rank[pos],tint=COLOR[pos%4],top=y+i*step;
            int right=x+w;
            String percent=r.pct[pos]+"%",value=fit(num(r.a[k]),max(20,w/3));
            int valueX=right-width("100%")-4-width(value);
            label(g,x,top,fit(FireLedger.label(k),max(1,valueX-x-3)),tint);
            label(g,valueX,top,value,PAPER);
            label(g,right-width(percent),top,percent,TEAL);
            box(g,x,top+9,w,1,0x664a676f);
            box(g,x,top+9,max(1,(int)round(w*r.a[k]/r.total)),1,tint);
        }
    }
    public static void render(GuiGraphics g,int w,int h,Frame f){
        FireHud.render(g,w,h,f);
        // VoyageScreen paints its own choice page and handles its real cursor.
        if(f.phase()!=Journey.Phase.COMPLETE.ordinal())
            live(g,w,h,f,sx(w,VaultView.u),sy(h,VaultView.v));
    }
    public static boolean click(int w,int h,Frame f){
        return live(null,w,h,f,sx(w,VaultView.u),sy(h,VaultView.v))||FireHud.click(w,h,f);
    }
    private static int emblem(int source){
        int n=source-DMG;
        if(n<5)return FireHud.FORMS[n];
        if(n==5)return 36;
        int id=n<30?FireCard.TALENTS[(n-6)%6]:n-30;
        return id<FireHud.EMBLEMS.length?FireHud.EMBLEMS[id]:-1;
    }
    private static void symbol(GuiGraphics g,int source,int x,int y,int tone){
        int glyph=emblem(source);
        if(glyph>=0)CollectionBook.icon(g,glyph,x,y,9);
        else for(int i=0;i<4;i++)box(g,x+1+(i%2)*4,y+1+(i/2)*4,3,3,tone);
    }
    private static void elapsed(GuiGraphics g,int x,int y,int span,String text,int color){
        int length=width(text);
        if(length<=span-2){center(g,x+span/2,y,text,color);return;}
        var pose=g.m_280168_();
        float s=(span-3f)/length;
        pose.m_85836_();
        try{
            pose.m_85837_(x+1.5,y+4-4*s,0);
            pose.m_85841_(s,s,1);
            label(g,0,0,text,color);
        }finally{pose.m_85849_();}
    }
    static boolean live(GuiGraphics g,int w,int h,Frame f,int px,int py){
        if(f==null||f.offer()!=0||w<224||h<120||FloorTide.active())return false;
        Book b=FireLedger.current();
        if(b!=null&&b.origin()!=f.origin())b=null;
        int size=minimised?NARROW:WIDE,x=w-7-size,edge=w-7;
        boolean hot=FireHud.in(px,py,x,TOP,size,HEADER);
        // Deliberately leave the body transparent to movement and dragging.
        if(g==null){
            if(hot)minimised=!minimised;
            return hot;
        }
        boolean choice=f.phase()==Journey.Phase.COMPLETE.ordinal();
        boolean ready=b!=null&&b.at(LIVE)!=null;
        boolean combat=ready&&b.fighting()&&!choice;
        String title=!ready?"待战":combat?"本战":"上战";
        int tone=combat?AMBER:TEAL;
        Row r=ready?row(b,LIVE):EMPTY;
        int n=r.compact.length;
        int step=choice?12:13,body=max(1,n)*step;
        int foot=TOP+HEADER+body;
        CollectionBook.frame(g,x,TOP,size,HEADER+body+14,0xc4081824,0x99476d78);
        box(g,x+1,TOP+1,size-2,HEADER-2,hot?0xe4254a55:0xaa193540);
        label(g,x+(minimised?2:4),TOP+3,minimised?title:title+" · 伤害",tone);
        box(g,edge-7,TOP+6,5,1,hot?PAPER:tone);
        if(minimised)box(g,edge-5,TOP+4,1,5,hot?PAPER:tone);
        for(int i=0;i<n;i++){
            int y=TOP+HEADER+1+i*step,source=i==3&&r.rank.length>4?OTHER:r.rank[i];
            int pc=r.compact[i],tint=source==OTHER?COOL:COLOR[i];
            symbol(g,source,x+3,y,tint);
            if(minimised){
                box(g,x+16,y,9,9,0xff344a58);
                int fill=(int)round(9*pc/100.);
                if(fill>0)box(g,x+16,y+9-fill,9,fill,tint);
            }else{
                String number=pc+"%";
                int numberX=edge-3-width(number);
                label(g,x+14,y+1,fit(FireLedger.label(source),numberX-x-16),PAPER);
                label(g,numberX,y+1,number,tint);
                box(g,x+3,y+10,size-6,1,0xb337515b);
                if(pc>0)box(g,x+3,y+10,max(1,round((size-6)*pc/100f)),1,tint);
            }
        }
        if(n==0)center(g,x+size/2,TOP+HEADER+2,minimised?"—":combat?"等待伤害":"—",COOL);
        box(g,x+3,foot,size-6,1,0x88629198);
        elapsed(g,x,foot+3,size,clock(r.a[FIGHT]),combat?PAPER:COOL);
        return false;
    }
    private static final Row EMPTY=new Row(null);
    private static int focus,offset;
    static void start(){focus=RUN;offset=0;page=0;}
    static int next(Book b,int i,int dir){
        for(int n=0;n<LIVE;n++){
            i=floorMod(i+dir,LIVE);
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
            new String[]{"最高有效单击","有效治疗","游商 / 锻造","刷新 / 香火","总伤害","战斗时长","总用时"};
        String[] values=page==0?new String[]{num(r.total)+" / "+r.dps(),num(a[TAKEN])+" / "+num(a[HURTS])+"次",
            clock(a[TIME])+" / "+num(a[KILLS]),num(a[MERCHANT]+a[FORGE]+a[REROLL]+a[INCENSE]),num(a[HEALED])+" / "+num(a[MAX]),
            num(a[MERCHANT])+" / "+num(a[FORGE])+" / "+num(a[REROLL]),clock(a[FIGHT])}:
            new String[]{num(a[MAX]),num(a[HEALED]),num(a[MERCHANT])+" / "+num(a[FORGE]),num(a[REROLL])+" / "+num(a[INCENSE]),num(r.total),clock(a[FIGHT]),clock(a[TIME])};
        for(int i=0;i<numRows;i++)line(g,x+6,t+i*step,half-12,labels[i],values[i],COOL);
        ranks(g,x+half+6,t,half-12,step,r,offset,numRows,false);
        return true;
    }
}

