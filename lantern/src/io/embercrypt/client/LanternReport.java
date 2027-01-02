package io.embercrypt.client;

import io.embercrypt.FireCard;
import io.embercrypt.FireLedger;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.gui.GuiGraphics;

import static io.embercrypt.FireLedger.*;
import static io.embercrypt.client.LanternUI.mid;
import static io.embercrypt.client.LanternUI.pad;
import static io.embercrypt.client.LanternUI.panel;
import static io.embercrypt.client.LanternUI.text;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.WaterHud.width;
import static java.lang.Math.*;

/** The server's LIVE row survives a clear and remains separate from the voyage totals. */
final class LanternReport {
    private static final int IVORY=0xfffff0cf, GOLD=0xffffd481, TRACK=0x40fff2d3;
    private static final int[] COLORS={0xffff9860,0xffffcd62,0xffa4daff,0xffe8a3f8};
    private static boolean collapsed;
    private LanternReport(){}

    static boolean folded(){return collapsed;}
    static void fold(boolean value){collapsed=value;}

    private record Card(int x,int top,int span,int head,int foot,int step,int end,
                        boolean active,FireReport.Row data,int count) {}
    // The route menu and click path use the very same geometry as the drawn report.
    private static Card card(int w,int h,Frame f){
        int p=pad(w,h),top=p+24,limit=min(115,h-2*p-24-47);
        int head=limit<94?15:18,foot=limit<94?13:17;
        var book=FireLedger.current();
        boolean ready=book!=null&&book.origin()==f.origin()&&book.at(LIVE)!=null;
        var row=ready?FireReport.row(book,LIVE):null;
        int count=ready?row.compact.length:0;
        int step=min(collapsed?16:20,(limit-head-foot)/4);
        int span=collapsed?29:67;
        return new Card(w-p-span,top,span,head,foot,step,top+head+step*max(1,count),
                        ready&&book.fighting(),row,count);
    }
    static int boundary(int w,int h,Frame f){
        Card c=card(w,h,f);
        return c.end+c.foot+4;
    }

    static boolean live(GuiGraphics g,int w,int h,Frame f,int px,int py){
        if(f==null||f.offer()!=0||FloorTide.active())return false;
        Card c=card(w,h,f);
        int x=c.x,top=c.top,span=c.span,head=c.head,edge=x+span;
        boolean hot=FireHud.in(px,py,x,top,span,head);
        // Only the title captures input. A click beneath it can still move the player.
        if(g==null){
            if(hot)fold(!collapsed);
            return hot;
        }

        var row=c.data;
        var received=FireLedger.current();
        FireReport.Trace.watch(f,received,row!=null?row:FireReport.EMPTY,System.nanoTime());
        boolean active=c.active;
        boolean sync=received==null||received.origin()!=f.origin();
        String title=sync?"同步":row==null?"待战":active?"本战":"上战";
        int count=c.count,step=c.step,foot=c.foot,end=c.end;
        panel(g,x,top,span,end-top+foot);
        if(hot)box(g,x+3,top+2,span-6,head-3,0x38dd964a);
        int ink=hot?IVORY:GOLD;
        if(collapsed)text(g,hot?"展开":title,x+2,top+(head-8)/2,17,ink);
        else if(count>0){
            text(g,title,x+3,top+(head-8)/2,18,ink);
            mid(g,row.totalText,x+39,top+(head-8)/2,33,IVORY);
        }else mid(g,sync?"同步中":title+"伤害",x+(span-8)/2,top+(head-8)/2,span-12,ink);
        box(g,edge-10,top+head/2,5,1,ink);
        if(collapsed)box(g,edge-8,top+head/2-2,1,5,ink);
        g.m_280262_(); // blit uses the immediate path, behind no queued panel fills
        for(int i=0;i<count;i++){
            // The existing ledger groups every source after the third into one share.
            int source=row.visible[i];
            int pc=row.compact[i], color=COLORS[i];
            int y=top+head+i*step+(step-(collapsed?9:13))/2;
            boolean hover=!collapsed&&FireHud.in(px,py,x+1,top+head+i*step,span-2,step);
            if(hover)box(g,x+1,top+head+i*step,span-2,step,0x995d3421);
            icon(g,source,x+3,y,color);
            double ratio=row.amounts[i]/row.total;
            if(collapsed){
                FireReport.gauge(g,edge-13,y,ratio,color);
            }else{
                String percent=pc+"%";
                int right=edge-3-min(21,width(percent));
                if(hover)mid(g,row.amountsText[i],(x+13+right-1)/2,y,right-x-14,GOLD);
                else text(g,FireLedger.label(source),x+13,y,right-x-14,IVORY);
                text(g,percent,right,y,edge-3-right,color);
                box(g,x+4,y+10,span-8,2,TRACK);
                box(g,x+4,y+10,max(1,(int)round((span-8)*ratio)),2,color);
            }
        }
        if(count==0)mid(g,active&&!collapsed?"等待伤害":"—",x+span/2,top+head+(step-9)/2,span-6,IVORY);
        mid(g,FireReport.clock(row!=null?row.a[FIGHT]:0),x+span/2,end+(foot-9)/2,span-3,IVORY);
        return false;
    }

    private static void icon(GuiGraphics g,int source,int x,int y,int color){
        if(source==OTHER){
            for(int i=0;i<4;i++)box(g,x+1+i%2*4,y+1+i/2*4,3,3,color);
            return;
        }
        int n=source-DMG;
        if(n==5){
            // The original sheet's slot 36 is empty. Use a two-tone ember.
            box(g,x+3,y,2,3,0xffffa04b);
            box(g,x+2,y+2,4,6,0xffde5422);box(g,x+1,y+4,7,3,0xffee7424);
            box(g,x+5,y+3,2,2,0xffffa04b);box(g,x+3,y+5,3,3,0xffffe487);
            return;
        }
        int id=n<5?FireHud.FORMS[n]:FireHud.EMBLEMS[n<30?FireCard.TALENTS[(n-6)%6]:n-30];
        CollectionBook.icon(g,id==36?7:id,x,y,9);
    }
}
