package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.frame;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** Read-only briefing. Reuse the encounter plan, including the replay origin, without rolling any spawns. */
final class FieldGuide {
    private static final int EDGE=0xff45586c, SLATE=0xff162334, ROSE=0xffff977b, LILAC=0xffbca8f3;
    private static int tier,origin,seed,currentTier;
    private static boolean city;
    private static Scout scout;

    static boolean allowed(VaultNet.Frame f){
        return f!=null&&f.room()>=0&&f.room()<Arena.COUNT&&f.offer()==0&&!VaultView.walking()
                &&(f.phase()==Journey.Phase.READY.ordinal()||f.phase()==Journey.Phase.OPEN.ordinal()
                ||f.phase()==Journey.Phase.COMPLETE.ordinal());
    }
    static void open(VaultNet.Frame f){
        origin=f.origin();seed=f.seed();
        currentTier=f.room()/3;
        select(currentTier);
    }
    private static void select(int index){
        tier=index;
        int key=abs(seed);
        if(tier==Moon.TIER&&seed!=0){
            if(currentTier<tier)key=Moon.seed(seed);
            else if(currentTier==tier)key=seed;
        }
        var map=key==0?null:Atlas.generate(key,tier);
        city=Moon.city(map);
        scout=map==null?Scout.floor(tier,origin):Scout.floor(map,origin);
    }
    static void turn(int step){select(floorMod(tier+step,Arena.TIERS));}

    // At narrower GUI sizes the space between the two status panels disappears.
    private static int buttonX(int w,VaultNet.Frame f){
        if(w>=308)return (w+14)/2-24;
        return w>=270&&f.atlas()!=null?w-174:w-54;
    }
    private static int buttonY(int w){return w>=308?5:40;}
    private static int buttonHeight(int w){return w>=308?17:14;}
    private static boolean visible(int w,int h,VaultNet.Frame f){return w>=214&&h>=64&&allowed(f);}
    static boolean hit(int w,int h,VaultNet.Frame f){
        if(!visible(w,h,f))return false;
        int x=sx(w,VaultView.u)-buttonX(w,f),y=sy(h,VaultView.v)-buttonY(w);
        return x>=0&&x<48&&y>=0&&y<buttonHeight(w);
    }
    static void button(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(!visible(w,h,f))return;
        int x=buttonX(w,f),y=buttonY(w);
        boolean hot=hit(w,h,f);
        frame(g,x,y,48,buttonHeight(w),hot?0xff323944:INK,hot?GOLD:EDGE);
        label(g,x+10,y+buttonHeight(w)/2-4,"J 敌情",hot?WHITE:GOLD);
    }

    private record Layout(int x,int y,int width,int height){
        static Layout of(int w,int h){
            int a=min(w-8,304),b=min(h-8,190);
            return new Layout((w-a)/2,(h-b)/2,a,b);
        }
        boolean tabs(){return height>=158;}
        int left(int i){return 7+(width-14)*i/Arena.TIERS;}
        int hover(int w,int h){
            int px=sx(w,VaultView.u)-x,py=sy(h,VaultView.v)-y;
            if(px>=width-48&&px<width&&py>=0&&py<19)return -2;
            if(tabs()&&py>=20&&py<36)
                for(int i=0;i<Arena.TIERS;i++)if(px>=left(i)&&px<left(i+1)-2)return i;
            return -1;
        }
    }
    static boolean click(int w,int h){
        int i=Layout.of(w,h).hover(w,h);
        if(i>=0)select(i);
        return i!=-2;
    }

    // Reserve nine pixels per CJK glyph. Compact layouts drop decoration before shortening content.
    private static void line(GuiGraphics g,int x,int y,int width,String text,int color){
        int used=0;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            used+=c==' '?4:c<128?6:9;
            if(used>width){
                text=i<2?"":text.substring(0,i-1)+"…";
                break;
            }
        }
        if(!text.isEmpty())label(g,x,y,text,color);
    }
    private static void crest(GuiGraphics g,int x,int y,int color,boolean crowned){
        // A horned mask for the alternate guardian, a crown on this run's guardian.
        for(int s=-1;s<=1;s+=2){
            box(g,x+s*8-1,y-7,3,7,color);
            box(g,x+s*5-1,y-4,3,6,color);
            box(g,x+s*6-1,y+3,3,3,color);
            box(g,x+s*3-1,y+1,3,2,0xff0a1220);
        }
        box(g,x-6,y-2,13,3,color);
        box(g,x-1,y,3,6,color);
        box(g,x-4,y+4,9,3,color);
        box(g,x-2,y+7,5,2,color);
        if(crowned){
            box(g,x-1,y-9,3,7,GOLD);box(g,x-3,y-7,7,3,GOLD);
            box(g,x-1,y-7,3,2,WHITE);
        }
    }
    private static void card(GuiGraphics g,int x,int y,int w,int h,Scout.Foe foe,boolean actual,boolean calm){
        int hue=actual?ROSE:LILAC;
        frame(g,x,y,w,h,actual?0xff2d222b:SLATE,actual?0xffa55f54:EDGE);
        box(g,x+1,y+3,2,h-6,hue);
        int start=x+7;
        if(w>=252){
            crest(g,x+19,y+h/2,hue,actual);
            start=x+36;
        }
        int end=x+w-6,step=(h-3)/3,top=y+(h-2*step-8)/2;
        line(g,start,top,end-start-46,foe.name()+"  ·  "+foe.body(),WHITE);
        String tag=city?(actual?"湖心王庭":"第二水闸"):(actual?"本局首领":"候选首领");
        label(g,end-36,top,tag,actual?GOLD:LILAC);
        label(g,start,top+step,"招式",hue);
        line(g,start+24,top+step,end-start-24,foe.moves(),WHITE);
        label(g,start,top+step*2,"走位",MINT);
        line(g,start+24,top+step*2,end-start-24,calm&&actual?"潮汐已退，横移躲开双轨":foe.tip(),actual?MINT:DIM);
    }
    static void render(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(scout==null||f.origin()!=origin||f.seed()!=seed||f.room()/3!=currentTier)open(f);
        Layout p=Layout.of(w,h);
        int x=p.x,y=p.y,a=p.width,b=p.height,hot=p.hover(w,h);
        box(g,0,0,w,h,0xbb060b14);
        frame(g,x,y,a,b,0xff0d1624,EDGE);
        if(a<152||b<132){
            line(g,x+6,h/2-5,a-12,"请缩小界面比例  J 关闭",GOLD);
            return;
        }
        label(g,x+8,y+6,"敌情",GOLD);
        line(g,x+36,y+6,a>=236?a-146:a-84,"第 "+(tier+1)+" 层  ·  "+(city?"沉月水城":Arena.theme(tier)),WHITE);
        if(a>=236)label(g,x+a-106,y+6,"所在层 "+(f.room()/3+1),MINT);
        label(g,x+a-40,y+6,"J 关闭",hot==-2?WHITE:DIM);
        if(p.tabs()){
            for(int i=0;i<Arena.TIERS;i++){
                int l=x+p.left(i),size=p.left(i+1)-p.left(i)-2;
                frame(g,l,y+20,size,16,i==tier?0xff503b2b:i==hot?0xff33455a:SLATE,
                        i==tier?GOLD:i==hot?WHITE:EDGE);
                label(g,l+size/2-3,y+24,""+(i+1),i==tier?GOLD:WHITE);
                if(i==f.room()/3)box(g,l+size/2-5,y+34,10,2,MINT);
            }
        }
        int hall=y+(p.tabs()?42:19),routes=hall+12;
        var plan=scout.route();
        boolean calm=city&&currentTier==tier&&Moon.gates(f.visited())==2;
        if(city){
            label(g,x+9,hall,"码头",DIM);
            line(g,x+34,hall,a/2-35,scout.party(),WHITE);
            label(g,x+a/2+3,hall,"首闸",GOLD);
            line(g,x+a/2+28,hall,a/2-33,plan.hunt(),WHITE);
            line(g,x+9,routes,a-18,calm?"双闸已开  ·  湖心王庭潮汐已封印":plan.rooms(),MINT);
        }else{
            label(g,x+9,hall,"前厅",DIM);
            line(g,x+34,hall,a-43,scout.party(),WHITE);
            label(g,x+9,routes,plan==null?"左路":"路线",MINT);
            line(g,x+34,routes,a/2-33,plan==null?scout.left():plan.rooms(),WHITE);
            label(g,x+a/2+3,routes,plan==null?"右路":"猎场",GOLD);
            line(g,x+a/2+28,routes,a/2-33,plan==null?scout.right():plan.hunt(),WHITE);
        }
        int top=routes+13,cell=(y+b-top-16)/2;
        card(g,x+7,top,a-14,cell-3,scout.boss(),true,calm);
        card(g,x+7,top+cell,a-14,cell-3,scout.rival(),false,calm);
        label(g,x+9,y+b-12,"← → 换层",DIM);
        label(g,x+a-64,y+b-12,"游戏不暂停",GOLD);
    }
}
