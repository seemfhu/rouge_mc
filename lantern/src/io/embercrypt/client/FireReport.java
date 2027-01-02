package io.embercrypt.client;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import static io.embercrypt.FireLedger.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/** Report data is shared by the live panel, fallback HUD and return receipt.
 * Only the server's RUN + DEEP aggregates constitute a global report. */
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
        final int[] rank,pct,compact,visible;
        final double[] amounts;
        final String[] amountsText;
        final String totalText;
        double total;
        Row(double[] data){
            a=data==null?BLANK:data;
            List<Integer> order=new ArrayList<>();
            for(int k=DMG;k<=OTHER&&k<a.length;k++)if(a[k]>0){total+=a[k];order.add(k);}
            order.sort((l,r)->Double.compare(a[r],a[l]));
            rank=order.stream().mapToInt(Integer::intValue).toArray();
            pct=shares(rank);
            // Group only the fourth slot. Keep the catch-all once, even
            // when the server's own OTHER bucket ranked among the top three.
            visible=new int[min(4,rank.length)];
            amounts=new double[visible.length];
            amountsText=new String[visible.length];
            int shown=0;
            for(int source:rank){
                if(rank.length>4&&(source==OTHER||shown==3)){
                    visible[3]=OTHER;
                    amounts[3]+=a[source];
                }else{
                    visible[shown]=source;
                    amounts[shown++]=a[source];
                }
            }
            compact=rank.length>4?shares(amounts):pct;
            totalText=liveNumber(total);
            for(int i=0;i<amounts.length;i++)amountsText[i]=liveNumber(amounts[i]);
        }
        private int[] shares(int[] sources){
            double[] values=new double[sources.length];
            for(int i=0;i<sources.length;i++)values[i]=a[sources[i]];
            return shares(values);
        }
        // Distribute rounding residuals after grouping, using stable order.
        private int[] shares(double[] values){
            int count=values.length;
            int[] result=new int[count];
            double[] tail=new double[count];
            if(count==0)return result;
            int left=100;
            for(int i=0;i<count;i++){
                double raw=100*values[i]/total;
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
    /** Log transitions instead of polling the console every render frame.
     * This only observes snapshots received on the client. No player ID,
     * coordinates, raw origin, seed or individual inventory data are logged. */
    static final class Trace {
        private static int origin,area,wave;
        private static boolean known,battle,damaged,warned;
        private static Book observed;
        private static long gap;
        private static void note(String event,Frame f,Book b,Row r){
            System.out.println("[EC-REPORT] event="+event+" match="+(b!=null&&b.origin()==f.origin())
                    +" phase="+f.phase()+" floor="+(b==null||b.origin()!=f.origin()?1+max(0,f.room())/3:b.floor())
                    +" sources="+r.rank.length+" total="+r.totalText);
        }
        static void watch(Frame f,Book b,Row r,long now){
            if(!known||origin!=f.origin()){
                origin=f.origin();
                known=true;
                battle=damaged=warned=false;
                observed=null;
                gap=0;
            }
            if(b==null||b.origin()!=origin){
                if(gap==0)gap=now;
                if(!warned&&now-gap>=2_000_000_000L){
                    warned=true;
                    note(b==null?"missing":"mismatch",f,b,EMPTY);
                }
                return;
            }
            gap=0;
            warned=false;
            if(b==observed)return;
            observed=b;
            if(b.fighting()){
                boolean start=!battle||area!=b.area()||wave!=b.wave();
                if(start)damaged=false;
                boolean first=!damaged&&r.total>0;
                if(start||first)note(start?(first?"start+hit":"start"):"hit",f,b,r);
                if(first)damaged=true;
                area=b.area();
                wave=b.wave();
                battle=true;
            }else if(battle){
                if(b.at(LIVE)!=null)note("freeze",f,b,r);
                battle=damaged=false;
            }
        }
    }
    private static final int[] LIVE_COLOR={0xffffbb69,0xff85dbc5,0xff96caff,0xffedb9dc};
    static String liveNumber(double n){
        if(n>0&&n<0.01)return "<0.01";
        if(n>=100||n==0)return num(n);
        long cents=round(100*n);
        return cents%100==0?""+(cents/100):""+(cents/100.);
    }
    // A pixel-square indicator, filled bottom up. Keep a partial top row
    // so a nonzero share smaller than 1/18 cannot disappear entirely.
    static void gauge(GuiGraphics g,int x,int y,double ratio,int ink){
        box(g,x,y,9,9,0xff59483e);
        int area=max(1,min(81,(int)round(81*ratio)));
        int full=area/9,part=area%9;
        if(full!=0)box(g,x,y+9-full,9,full,ink);
        if(part!=0)box(g,x,y+8-full,part,1,ink);
    }
    private static void sourceLabel(GuiGraphics g,int x,int y,int room,String name){
        // Four CJK glyphs remain readable even next to 100%. Condense only the x axis.
        int len=width(name);
        if(len<=room||len>room*1.45){
            label(g,x,y,len<=room?name:fit(name,room),0xfffff0db);
            return;
        }
        var pose=g.m_280168_();
        pose.m_85836_();
        try{
            pose.m_85837_(x,y,0);
            pose.m_85841_(room/(float)len,1,1);
            label(g,0,0,name,0xfffff0db);
        }finally{pose.m_85849_();}
    }
    static boolean live(GuiGraphics g,int w,int h,Frame f,int px,int py){
        if(f==null||f.offer()!=0||w<224||h<120||FloorTide.active())return false;
        int size=minimised?NARROW:WIDE,x=w-7-size,edge=w-7;
        boolean hot=FireHud.in(px,py,x,TOP,size,HEADER);
        // Only the header captures input, even when hovering a damage row.
        if(g==null){
            if(hot)minimised=!minimised;
            return hot;
        }
        Book received=FireLedger.current();
        Book b=received!=null&&received.origin()==f.origin()?received:null;
        boolean choice=f.phase()==Journey.Phase.COMPLETE.ordinal();
        boolean ready=b!=null&&b.at(LIVE)!=null;
        boolean combat=ready&&b.fighting()&&!choice;
        String title=!ready?(minimised&&b==null?"同步":"待战"):combat?"本战":"上战";
        int tone=combat?0xffffbf70:0xff9be1cc;
        Row r=ready?row(b,LIVE):EMPTY;
        Trace.watch(f,received,r,System.nanoTime());
        int n=r.compact.length;
        int step=choice?12:13,body=max(1,n)*step;
        int foot=TOP+HEADER+body;
        CollectionBook.frame(g,x,TOP,size,HEADER+body+14,0xde211b1b,0xff8c6441);
        box(g,x+1,TOP+1,size-2,HEADER-2,hot?0xff785034:0xea493126);
        box(g,x+1,TOP,size-2,1,hot?0xffffe6b3:0xffc99759);
        box(g,x+2,TOP+HEADER-1,size-4,1,0xff734e32);
        label(g,x+(minimised?2:3),TOP+3,title,tone);
        if(!minimised)elapsed(g,x+22,TOP+3,size-31,n>0?r.totalText:"伤害",n>0?0xfffff0ce:0xffd8ba91);
        box(g,edge-7,TOP+6,5,1,hot?PAPER:tone);
        if(minimised)box(g,edge-5,TOP+4,1,5,hot?PAPER:tone);
        for(int i=0;i<n;i++){
            int y=TOP+HEADER+1+i*step,source=r.visible[i];
            int pc=r.compact[i],tint=source==OTHER?0xffcac4be:LIVE_COLOR[i];
            boolean hover=!minimised&&FireHud.in(px,py,x+1,y-1,size-2,step);
            if(hover)box(g,x+1,y-1,size-2,step,0x764d3728);
            symbol(g,source,x+3,y,tint);
            double fraction=r.amounts[i]/r.total;
            if(minimised){
                gauge(g,x+16,y,fraction,tint);
            }else{
                String number=pc+"%";
                int numberX=edge-3-width(number);
                if(hover)elapsed(g,x+13,y+1,numberX-x-14,r.amountsText[i],0xffffe1a6);
                else sourceLabel(g,x+13,y+1,numberX-x-14,FireLedger.label(source));
                label(g,numberX,y+1,number,tint);
                box(g,x+3,y+10,size-6,1,0xc45c483a);
                box(g,x+3,y+10,max(1,(int)round((size-6)*fraction)),1,tint);
            }
        }
        if(n==0)center(g,x+size/2,TOP+HEADER+2,minimised?"—":b==null?"同步中":
                !ready?"—":combat?"等待伤害":"暂无伤害",0xffdbc8b1);
        box(g,x+3,foot,size-6,1,0xce845f42);
        String time=clock(r.a[FIGHT]);
        if(!minimised&&width(time)<=37){
            box(g,x+5,foot+6,7,1,0xff976e44);
            box(g,edge-12,foot+6,7,1,0xff976e44);
        }
        elapsed(g,x,foot+3,size,time,combat?0xffffe6bf:0xffded0be);
        return false;
    }
    static final Row EMPTY=new Row(null);
    private static int focus,offset;
    static void start(){focus=RUN;offset=0;page=0;}
    static int next(Book b,int i,int dir){
        for(int n=0;n<LIVE;n++){
            i=floorMod(i+dir,LIVE);
            if(i==RUN||i!=WAVE&&b.at(i)!=null)return i;
        }
        return RUN;
    }
    private static final int[] SCOPES={RUN,PIRATES,ISLAND,DEEP};
    private static final int[] RIBBON={0xffc54b20,0xffc18824,0xff1e817e,0xff85558d};
    private static final String[][] STATS={
        {"总伤害","总承伤","花费","总耗时"},
        {"最高单击","治疗","击杀","受击"},
        {"游商","锻造","刷新","香火"},
        {"战斗时长","每秒伤害","战斗占比","总耗时"}
    };
    static int metricY(int w,int h){
        var l=LanternSail.layout(w,h,true);
        return l.top()+(h>=215?30:22);
    }
    static int tabY(int w,int h){return metricY(w,h)+(h>=215?30:22);}
    static int footY(int w,int h){return VoyageScreen.line(h)-23;}
    static int rows(int w,int h){
        int height=footY(w,h)-tabY(w,h)-(h>=215?27:21);
        return min(5,max(1,height/13));
    }
    private static String receiptValue(double n){
        return n<10000000?Long.toString(round(n)):num(n);
    }
    private static String[] values(Row r){
        var a=r.a;
        return switch(page){
            case 0->new String[]{receiptValue(r.total),receiptValue(a[TAKEN]),num(a[MERCHANT]+a[FORGE]+a[REROLL]+a[INCENSE])+" 金",clock(a[TIME])};
            case 1->new String[]{num(a[MAX]),num(a[HEALED]),num(a[KILLS]),num(a[HURTS])};
            case 2->new String[]{num(a[MERCHANT]),num(a[FORGE]),num(a[REROLL]),num(a[INCENSE])};
            default->new String[]{clock(a[FIGHT]),r.dps(),a[TIME]>0?round(100*a[FIGHT]/a[TIME])+"%":"—",clock(a[TIME])};
        };
    }
    private static void scope(int value){focus=value;page=0;offset=0;}

    static boolean summary(GuiGraphics g,int origin,int w,int h,int mx,int my){
        var b=FireLedger.current();
        if(b==null||b.origin()!=origin)return false;
        if(focus!=RUN&&b.at(focus)==null)scope(RUN);
        var l=LanternSail.layout(w,h,true);
        int left=l.left(),top=l.top(),span=l.width(),high=l.baseline()-top-5;
        int x=left+8,width=span-16,cell=width/4;
        int head=metricY(w,h),tabs=tabY(w,h),tabH=h>=215?21:16,bottom=footY(w,h);
        int count=rows(w,h),list=tabs+tabH+3,step=max(12,(bottom-list)/count);
        var r=row(b,focus);
        if(offset>=r.rank.length||offset%count!=0)offset=0;
        if(g==null){
            if(!FireHud.in(mx,my,left,top,span,high))return false;
            if(my<head){
                scope(next(b,focus,mx<l.cx()?-1:1));
            }else if(my<tabs){
                page=(page+1)%STATS.length;
            }else if(my<tabs+tabH){
                int index=(mx-x)/cell;
                if(mx>=x&&index>=0&&index<SCOPES.length){
                    int scope=SCOPES[index];
                    if(scope==RUN||b.at(scope)!=null)scope(scope);
                }
            }else if(my>=bottom){
                if(mx<l.cx())page=(page+1)%STATS.length;
                else offset=offset+count>=r.rank.length?0:offset+count;
            }
            return true;
        }
        final int ink=LanternDeparture.INK,brown=LanternDeparture.BROWN;
        LanternDeparture.paper(g,left,top,span,high);
        int base=top+(head-top-8)/2;
        LanternUI.mid(g,"◀",x+7,base,12,brown);
        LanternUI.mid(g,"▶",x+width-7,base,12,brown);
        LanternUI.draw(g,focus==RUN?"全程战报":section(focus),l.cx(),base,width-34,h>=215?1.28f:1.03f,ink,true);
        boolean over=FireHud.in(mx,my,x,head,width,tabs-head);
        if(over)box(g,x,head,width,tabs-head-1,0x28c89d61);
        String[] val=values(r);
        for(int i=0;i<4;i++){
            int cx=x+cell*i+cell/2;
            LanternUI.mid(g,STATS[page][i],cx,head+1,cell-2,brown);
            LanternUI.mid(g,val[i],cx,head+(tabs-head)/2+1,cell-2,ink);
            int slot=SCOPES[i];
            boolean enabled=slot==RUN||b.at(slot)!=null;
            boolean on=focus==slot;
            int bx=x+i*cell+1;
            int bg=on?LanternUI.JADE:!enabled?0xff62453c:FireHud.in(mx,my,bx,tabs,cell-2,tabH)?0xffffedbf:0xfff8d69d;
            CollectionBook.frame(g,bx,tabs,cell-2,tabH,bg,on?0xff4f917a:0xffb67940);
            String title=cell<39&&(i==1||i==2)?i==1?"河畔":"老巢":section(slot);
            LanternUI.mid(g,title,cx,tabs+(tabH-8)/2,cell-5,on?LanternUI.IVORY:enabled?ink:LanternUI.MUTED);
        }
        if(r.rank.length==0)LanternUI.mid(g,"本段暂无伤害",l.cx(),(list+bottom-8)/2,width,brown);
        for(int i=0; i<count&&offset+i<r.rank.length; i++){
            int n=i+offset,k=r.rank[n],tint=RIBBON[n%4];
            int y=list+i*step+max(0,(step-13)/2);
            int right=x+width;
            String pc=r.pct[n]+"%",amount=receiptValue(r.a[k]);
            int pctWidth=max(22,width("100%")),amountW=min(57,width/3);
            symbol(g,k,x,y,tint);
            LanternUI.text(g,FireLedger.label(k),x+13,y+1,width-amountW-pctWidth-18,ink);
            LanternUI.mid(g,amount,right-pctWidth-3-amountW/2,y+1,amountW-2,brown);
            LanternUI.mid(g,pc,right-pctWidth/2,y+1,pctWidth,LanternDeparture.RUST);
            box(g,x+13,y+10,width-13,step>=18?2:1,0x503e1e1d);
            box(g,x+13,y+10,max(1,(int)round((width-13)*r.a[k]/r.total)),step>=18?2:1,tint);
        }
        int pages=max(1,(r.rank.length+count-1)/count);
        LanternDeparture.rule(g,x,bottom,width);
        String extra="数据 "+(page+1)+"/"+STATS.length+" ▶";
        String ranks=pages>1?"排行 "+(offset/count+1)+"/"+pages+" ▶":focus==RUN?"含无尽挑战":section(focus);
        LanternUI.mid(g,extra,x+width/4,bottom+4,width/2-3,FireHud.in(mx,my,x,bottom,width/2,15)?LanternDeparture.RUST:brown);
        LanternUI.mid(g,ranks,x+3*width/4,bottom+4,width/2-3,FireHud.in(mx,my,l.cx(),bottom,width/2,15)?LanternDeparture.RUST:brown);
        return true;
    }
}
