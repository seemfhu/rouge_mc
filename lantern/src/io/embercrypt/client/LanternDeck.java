package io.embercrypt.client;

import io.embercrypt.FireView;
import io.embercrypt.FireCard;
import io.embercrypt.VaultKeys;
import net.minecraft.client.gui.GuiGraphics;

import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.FireHud.in;
import static io.embercrypt.client.LanternUI.*;
import static java.lang.Math.*;

/** The offer is server-owned. A local cursor is valid only for the ticket that
 * was drawn. Number keys and card taps never spend that ticket on their own. */
final class LanternDeck {
    private LanternDeck(){}
    private static int origin,offer,token,focus,mode;
    private static boolean bound,recast;
    private static long sent;
    private static final int INK=0xff4e2419,CINNABAR=0xff932b16,LINE=0xffcb9053;
    private static final String[] FISH={"koi1","koi2","koi3"};

    static void insight(GuiGraphics g,int w,int h,int px,int py,FireView v){draw(g,w,h,px,py,v);}
    static void promote(GuiGraphics g,int w,int h,int px,int py,FireView v){draw(g,w,h,px,py,v);}

    private static boolean matches(FireView v){
        return bound&&origin==v.origin&&offer==v.offer&&token==v.token&&mode==v.mode;
    }
    private static void bind(FireView v){
        if(matches(v))return;
        bound=true;origin=v.origin;offer=v.offer;token=v.token;mode=v.mode;focus=0;sent=0;recast=false;
    }
    private static void send(FireView v,int action){
        if(!matches(v)||action<0)return;
        long now=System.nanoTime();
        // Keep the current ticket guarded against an immediate second tap.
        if(sent!=0&&now-sent<450_000_000L)return;
        sent=now;v.act(action);
    }
    private static boolean canRoll(FireView v){
        return v.mode<=2&&v.pending<0&&v.hand.length>0&&(v.price==-1||v.price>0&&v.coins>=v.price);
    }
    private static int[] hand(FireView v){
        return v.pending>=0?v.resonances():v.mode==3?FireDesk.PATHS:v.hand;
    }
    private static int choice(FireView v,int n){
        if(focus<0||focus>=n)return -1;
        return v.pending>=0?11+focus:v.mode==3?5+FireDesk.PATHS[focus]:HarborDraft.action(focus);
    }
    static boolean key(FireView v,int key){
        if(v==null||v.mode==5||v.pending<0&&(v.shopping||v.mode==4))return false;
        if(!matches(v))return true; // A replacement hand must be drawn before it can be selected.
        int n=hand(v).length;
        if(key>=49&&key<=52&&key-49<n)focus=key-49;
        else if(key==257||key==335)send(v,choice(v,n));
        else if(v.pending>=0){
            if(key==259||key==FireHud.SHOP)send(v,14);
        }else if(key==FireHud.DRAFT)send(v,v.mode==2?19:15);
        else if(key==VaultKeys.REROLL&&canRoll(v))send(v,3);
        return true;
    }
    // Minimum logical surface is shared by rendering, hover, and the real click path.
    static void draw(GuiGraphics g,int w,int h,int mx,int my,FireView v){
        if(w<1||h<1)return;
        if(g!=null)bind(v);else if(!matches(v))return;
        double ratio=min(1d,min(w/320d,h/180d));
        int vw=min(672,(int)floor(w/ratio+1e-5)),vh=min(378,(int)floor(h/ratio+1e-5));
        double dx=(w-vw*ratio)/2,dy=(h-vh*ratio)/2;
        if(g!=null)LanternArt.wash(g,v.mode==2||v.mode==3?"lake":"book",0,0,w,h,v.mode==2||v.mode==3?0x461a0714:0x7d281017);
        int px=(int)floor((mx-dx)/ratio),py=(int)floor((my-dy)/ratio);
        if(g==null||ratio==1&&dx==0&&dy==0){page(g,vw,vh,px,py,v);return;}
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_85837_(dx,dy,0);pose.m_85841_((float)ratio,(float)ratio,1);
            page(g,vw,vh,px,py,v);
        }finally{pose.m_85849_();}
    }
    private static void page(GuiGraphics g,int w,int h,int mx,int my,FireView v){
        int[] ids=hand(v);int n=min(ids.length,4);
        boolean swap=v.pending>=0,elite=v.mode==2,promote=v.mode==3;
        int bh=min(34,h/9+1),by=h-bh-max(6,h/25),headH=max(25,h*11/100);
        int tagW=min(145,w/3+8),tagLeft=(w-tagW)/2;
        int cap=min(105,(w-tagW)/2-12);
        String heading=swap?"替换共鸣":promote?"法术晋升":elite?"精英领悟":"选择祝福";
        String sub=swap?"换入 "+FireCard.name(v.form,v.pending)+" · "+FireCard.price(v.pending)+" 金":
            promote?"法术与火法 · "+v.progress+"/5":elite?FireCard.form(v.form,false)+" · 领悟 ×"+v.insights:
            (n==4?"吉签 · 四选一":"基础祝福 · "+n+" 选 1")+(v.form==0?" · "+v.progress+"/5":"");
        if(g!=null){
            button(g,tagLeft,5,tagW,headH,"",RED,-1,-1,true);
            LanternUI.draw(g,heading,w/2,5+headH/4-2,tagW-14,headH>=29?1.35f:1.13f,IVORY,true);
            mid(g,sub,w/2,5+headH-11,tagW-8,AMBER);
            panel(g,w-cap-7,7,cap,19);
            mid(g,v.coins+" 金",w-cap/2-7,12,cap-8,AMBER);
        }
        if(!promote&&!swap&&(!elite||n!=0)){
            if(button(g,7,7,cap,19,elite?"拆为 2 次基础":FireHud.policy(v),elite?WOOD:v.autoDraft?JADE:WOOD,mx,my,true)&&g==null){
                send(v,elite?18:17);return;
            }
        }
        if(n==0){
            int ww=min(294,w-22),x=(w-ww)/2;
            if(g!=null){
                LanternArt.fit(g,"koi2",w/2-40,headH+8,80,by-headH-52);
                paper(g,x,by-46,ww,39,false);
                mid(g,elite?(v.form==0?"晋升后可选择专属祝福":"当前形态的专属祝福已集齐"):"等待队友选择",w/2,by-37,ww-14,INK);
                if(elite)mid(g,v.form==0?"法术或火法 "+v.progress+"/5 · 分解不影响晋升":"保留至重铸后使用，或换取基础祝福",w/2,by-23,ww-15,CINNABAR);
            }
            if(elite){
                int bw=(ww-6)/2;
                if(button(g,x,by,bw,bh,"保留领悟 K",JADE,mx,my,true)&&g==null)send(v,19);
                if(button(g,x+bw+6,by,bw,bh,"拆为 2 次基础",RED,mx,my,true)&&g==null)send(v,18);
            }
            return;
        }
        if(focus>=n)focus=0;
        int pitch=min(186,(w-(w>=440?30:8))/n),start=(w-pitch*n)/2;
        int cardH=max(58,h*21/100),top=by-14-cardH,artY=headH+11;
        for(int i=0;i<n;i++){
            int x=start+pitch*i+3,cw=pitch-6;
            boolean hot=in(mx,my,x,artY,cw,top+cardH+5-artY);
            if(g==null){if(hot){focus=i;return;}continue;}
            int lift=i==focus?max(4,h/60):hot?2:0;
            int id=ids[i],cx=x+cw/2,y=top-lift,artH=y-artY+3;
            int s=min(cw,artH+4),zy=artY+artH-s+(int)round(sin(System.nanoTime()/650000000d+1.65*i)*1.6);
            String name=elite||promote?FISH[i%3]:picture(id);
            LanternArt.fit(g,name,cx-s/2,zy,s,s);
            if((!elite&&!promote&&"spellbook".equals(name))||elite){
                int k=min(24,max(13,s/3)),iy=elite?y-k+1:zy+(s-k)/2;
                panel(g,cx-k/2,iy,k,k);
                CollectionBook.icon(g,FireHud.EMBLEMS[id],cx-k/2+2,iy+2,k-4);
            }
            face(g,v,id,i,x,y,cw,cardH,swap,promote,i==focus);
            if(elite)CardStyle.flame(g,x,y,cw,cardH,i);
        }

        int btnWidth=min(120,(w-16)*26/100),central=min(185,w-btnWidth*2-20);
        int x=(w-central)/2;
        if(button(g,x-6-btnWidth,by,btnWidth,bh,swap?"返回游商":promote?"稍后晋升 K":elite?"保留 K":"稍后再选 K",WOOD,mx,my,true)&&g==null){
            send(v,swap?14:elite?19:15);return;
        }
        String title=promote?FireCard.form(ids[focus],false):FireCard.name(v.form,ids[focus]);
        String verb=swap?"移除":promote?"晋升":elite?"领悟":"选择";
        if(button(g,x,by-2,central,bh+4,verb+" · "+title,RED,mx,my,true)&&g==null){
            send(v,choice(v,n));return;
        }
        int rx=x+central+6;
        if(swap){
            if(g!=null){panel(g,rx,by,btnWidth,bh);mid(g,"确认后扣款",rx+btnWidth/2,by+(bh-8)/2,btnWidth-7,AMBER);}
        }else if(promote){
            if(button(g,rx,by,btnWidth,bh,recast?"查看晋升":"查看重铸",JADE,mx,my,true)&&g==null)recast=!recast;
        }else{
            String amount=v.price<0?"免费刷新":v.price==0?"暂无新牌":v.price>v.coins?"还差 "+(v.price-v.coins)+" 金":"刷新 "+v.price+" 金";
            boolean allowed=canRoll(v);
            String label=allowed&&btnWidth>86?VaultKeys.REROLL_NAME+"  "+amount:amount;
            if(button(g,rx,by,btnWidth,bh,label,WOOD,mx,my,allowed)&&g==null&&allowed)send(v,3);
        }
    }
    static String picture(int id){return switch(id){case 0->"eye";case 4->"spring";case 7->"time";default->"spellbook";};}
    static void paper(GuiGraphics g,int x,int y,int w,int h,boolean selected){
        int edge=selected?0xffffd671:0xff9e6038;
        box(g,x+2,y+2,w-4,h,0x820f0404);
        box(g,x+3,y,w-6,h,edge);box(g,x,y+3,w,h-6,edge);
        int base=selected?0xffffdf99:0xffedbf83;
        box(g,x+3,y+1,w-6,h-2,base);box(g,x+1,y+3,w-2,h-6,base);
        box(g,x+2,y+3,w-4,h-7,selected?0xfffff2ce:0xffffe7bf);
        box(g,x+3,y+3,w-6,h/3,0x40ffffff);
        box(g,x+4,y+h-8,w-8,4,0x21e69248);
        if(selected){
            int xx=x+w-13;
            box(g,xx,y+4,9,9,RED);
            for(int k=0;k<3;k++)box(g,xx+1+k,y+8+k,1,1,IVORY);
            for(int k=0;k<5;k++)box(g,xx+3+k,y+10-k,1,1,IVORY);
        }
    }
    private static void face(GuiGraphics g,FireView v,int id,int i,int x,int y,int w,int h,boolean swap,boolean promote,boolean selected){
        String title,headline,detail,tag;
        int tone=promote?CardStyle.UNIQUE:CardStyle.tone(id);
        if(promote){
            title=FireCard.form(id,false);
            var rates=FireDesk.preview(v,id);
            headline=recast?FireDesk.FORGE[id]:FireDesk.MOTIFS[id];
            detail=recast?(id==1?"改为烈焰吐息 20 金":"北市重铸师 · 返还领悟"):FireDesk.cadence(id,rates);
            tag=recast?"需前往北市":FireHud.value(rates.costPerSecond())+" 蓝/秒";
        }else{
            var body=FireChoice.body(v,id,swap);
            title=FireCard.name(v.form,id);
            headline=body.headline();detail=body.detail();
            String rank=id==3&&v.lv(id)>=3?"满级":v.lv(id)+"→"+(v.lv(id)+1)+" 级";
            String link=swap?"":FireChoice.unlock(v,id);
            tag=!link.isEmpty()?link:swap?"移除后替换":FireCard.talent(id)?"火法 · 专属":
                (FireCard.spell(id)?(v.form==0&&v.progress==4?"可晋升":"法术"):"通用")+" · "+rank;
        }
        int cx=x+w/2;
        paper(g,x,y,w,h,selected);
        box(g,x+4,y+4,10,10,WOOD);mid(g,""+(i+1),x+9,y+5,9,tone);
        LanternUI.draw(g,title,cx,y+h/6-3,w-28,w>=122?1.25f:1f,INK,true);
        int line=y+h/3;
        box(g,x+9,line,w-18,1,LINE);
        LanternUI.draw(g,headline,cx,line+3,w-8,w>=132?1.1f:1f,CINNABAR,true);
        int space=h-(line-y)-19,dy=line+14;
        if(FireHud.wrap(detail,w-9).size()>1&&space>=20)FireHud.prose(g,cx,dy-1,w-9,space,detail,INK);
        else mid(g,detail,cx,dy+max(0,(space-9)/2),w-7,INK);
        int tagW=min(w-6,max(46,WaterHud.width(tag)+12)),tx=cx-tagW/2;
        box(g,tx,y+h-6,tagW,13,tone);
        box(g,tx+1,y+h-5,tagW-2,11,FireCard.talent(id)||promote?RED:JADE);
        mid(g,tag,cx,y+h-4,tagW-4,IVORY);
    }
}
