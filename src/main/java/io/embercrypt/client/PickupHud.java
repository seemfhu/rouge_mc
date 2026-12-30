package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import static java.lang.Math.*;
import static io.embercrypt.client.VaultHud.*;

/** World-anchored pickup art. Like the danger overlay this uses the camera's exact projection. */
final class PickupHud {
    enum Kind {
        GOLD("金币",0xffffcd44), POTION("药水",0xffff8acf), SMITH("伤害",0xffff9954),
        MAGIC("法术",0xff70e9ff), RELIC("",0xffcca0ff), XP("经验",0xff71ffdb);
        final String title;
        final int tint;
        Kind(String title,int tint){this.title=title;this.tint=tint;}
    }
    private static final Relics[] RELICS=Relics.values();
    private static final int LIFE=25;
    private static int tint(int rgb,int alpha){return (rgb&0xffffff)|(alpha<<24);}
    /** Short ease-out. Never bounce a fading receipt back towards the player. */
    static int lift(double progress,int height){
        double t=min(1,max(0,progress));
        return (int)round(height*t*(2-t));
    }
    private static void spark(GuiGraphics g,int x,int y,int d,int color){
        box(g,x-d,y,2*d+1,1,color);box(g,x,y-d,1,2*d+1,color);
        box(g,x,y,1,1,tint(0xffffff,color>>>24));
    }
    // Lit rim, warm bevel, punched square and a moving specular highlight.
    static void coin(GuiGraphics g,int x,int y,double spin,int alpha){
        int w=1+(int)round(3*abs(cos(spin))),rim=tint(0x813a09,alpha);
        box(g,x-w,y-3,2*w+1,7,rim);box(g,x-w+1,y-4,2*w-1,9,rim);
        box(g,x-w+1,y-3,2*w-1,6,tint(0xffac15,alpha));
        box(g,x-w,y-2,1,4,tint(0xffd340,alpha));
        box(g,x-w+1,y-4,2*w-1,1,tint(0xffed71,alpha));
        box(g,x-w+1,y+3,2*w-1,1,tint(0xe17b09,alpha));
        if(w>=3){
            box(g,x-w+2,y-2,2*w-3,5,tint(0xffdf42,alpha));
            box(g,x-1,y-1,3,3,tint(0xc46b09,alpha));
            box(g,x,y-1,1,2,tint(0x884014,alpha));
            box(g,x-1,y+2,3,1,tint(0xfffa99,alpha));
        }
        box(g,x+(int)round((w-1)*sin(spin))-1,y-3,2,1,tint(0xffffd8,alpha));
    }
    // A luminous, cut crystal. Its moving facet is readable even beside a gold coin.
    static void shard(GuiGraphics g,int x,int y,double spin,int a){
        int w=1+(int)round(2*abs(cos(spin)));
        box(g,x-w-1,y-2,w*2+3,5,tint(0x23ffe2,a/4));
        box(g,x-2,y-5,5,11,tint(0x40d9ff,a/4));
        for(int j=-4;j<=4;j++){
            int r=(w*(4-abs(j))+2)/4;
            box(g,x-r,y+j,r*2+1,1,tint(0x123c5a,a));
            box(g,x-r+1,y+j,r*2-1,1,tint(j<=0?0x70ffdf:0x1dc6d1,a));
        }
        int glint=(int)round((w-1)*sin(spin)*.65);
        box(g,x+glint,y-2,1,4,tint(0xedfff7,a));
        box(g,x-1,y,3,1,tint(0xedfff7,a));
    }
    private static void icon(GuiGraphics g,Kind kind,int relic,int x,int y,double spin,int a){
        switch(kind){
            case GOLD -> coin(g,x,y,spin,a);
            case XP -> shard(g,x,y,spin,a);
            case POTION -> {
                box(g,x-2,y-5,5,3,tint(0x572943,a));box(g,x-1,y-5,3,1,tint(0xffbe62,a));
                box(g,x-3,y-2,7,6,tint(0x502044,a));box(g,x-2,y+4,5,1,tint(0x502044,a));
                box(g,x-1,y-3,3,2,tint(0xeadbff,a));box(g,x-2,y-1,5,5,tint(0xe93489,a));
                box(g,x-2,y-1,5,2,tint(0xff8ad6,a));box(g,x-2,y-1,1,3,tint(0xfff1fc,a));
                box(g,x-1,y+3,3,1,tint(0xff70c6,a));
            }
            case RELIC -> CollectionBook.icon(g,relic-1,x-6,y-6,12);
            case MAGIC,SMITH -> {
                for(int i=-4;i<=4;i++){
                    int r=4-abs(i);
                    box(g,x-r,y+i,2*r+1,1,tint(0x182438,a));
                    box(g,x-r+1,y+i,2*r-1,1,tint(kind.tint,a));
                }
                box(g,x-1,y-1,2,2,tint(0xffffff,a));
            }
        }
    }
    static void token(GuiGraphics g,Camera cam,LootArc arc,double age,Kind kind,int relic,double px,double py,double pz){
        int w=g.m_280182_(),h=g.m_280206_();
        var pos=arc.sample(age,px,py,pz);
        var q=cam.project(pos.x(),pos.y(),pos.z());
        int x=sx(w,q.x()),y=sy(h,q.z());
        if(x< -10||x>w+10||y< -10||y>h+10)return;
        int alpha=(int)min(255,255*(LootArc.END-age));
        if(age<=LootArc.PULL){
            int depth=sy(h,cam.project(pos.x(),arc.floor()+.04,pos.z()).z());
            int r=age<6?2:4;
            box(g,x-r,depth,2*r+1,2,0x780d1018);
            int j=(int)(age-LootArc.LAND);
            if(j>=0&&age>=LootArc.LAND&&j<3){
                for(int side=-1;side<=1;side+=2)box(g,x+side*(5+j),depth-2-j,2,1,tint(kind.tint,225-j*60));
            }
        }else{
            for(int i=3;i>0;i--){
                var tail=arc.sample(age-.6*i,px,py,pz);
                var t=cam.project(tail.x(),tail.y(),tail.z());
                int radius=4-i;
                box(g,sx(w,t.x())-radius,sy(h,t.z())-radius,radius*2+1,radius*2+1,tint(kind.tint,132-32*i));
            }
        }
        double spin=age*.52+arc.index()*1.18;
        icon(g,kind,relic,x,y,age>=8&&age<12?.12:spin,alpha);
        if((age+arc.index()*3)%9<2.5)spark(g,x+3,y-4,1,tint(kind==Kind.XP?0x9efffa:0xfff2ab,alpha));
    }

    private static final class Line {
        final Kind kind;
        final int relic;
        int amount,age;
        Line(Kind kind,int relic){this.kind=kind;this.relic=relic;}
        String text(){
            if(kind==Kind.RELIC)return "+1 "+RELICS[relic-1].name;
            if(kind==Kind.GOLD||kind==Kind.XP)return "+"+amount;
            return "+"+amount+" "+kind.title;
        }
    }
    private record Stack(ItemStack item,int count){}
    private final List<Line> lines=new ArrayList<>();
    private final List<Stack> stacks=new ArrayList<>();
    private int bagAge,flash;
    void clear(){lines.clear();stacks.clear();flash=0;}
    boolean empty(){return lines.isEmpty()&&stacks.isEmpty();}
    void tick(){
        lines.removeIf(line->++line.age>=LIFE);
        if(flash>0)flash--;
        if(!stacks.isEmpty()&&++bagAge>=max(25,14*((stacks.size()+2)/3)))stacks.clear();
    }
    private void add(Kind kind,int amount,int relic){
        if(amount<=0)return;
        // Combine a kill chain, but never re-count an older, fading award.
        for(Line l:lines)if(l.kind==kind&&l.relic==relic&&l.age<=8){
            l.amount+=amount;l.age=0;return;
        }
        if(lines.size()>=3)lines.remove(0);
        var line=new Line(kind,relic);line.amount=amount;lines.add(line);
    }
    void gain(VaultNet.Burst b){
        add(Kind.GOLD,b.gold(),0);add(Kind.POTION,b.potions(),0);
        add(Kind.SMITH,b.smith(),0);add(Kind.MAGIC,b.magic(),0);
        if(b.relic()!=0)add(Kind.RELIC,1,b.relic());
        if(!b.items().isEmpty()){
            if(bagAge>8)stacks.clear();
            bagAge=0;
            for(var item:b.items()){
                if(item.m_41619_())continue;
                int i=0;
                while(i<stacks.size()&&!ItemStack.m_150942_(stacks.get(i).item,item))i++;
                if(i<stacks.size())stacks.set(i,new Stack(item,stacks.get(i).count+item.m_41613_()));
                else if(stacks.size()<27)stacks.add(new Stack(item,item.m_41613_()));
            }
        }
        flash=7;
    }
    void draw(GuiGraphics g,Camera cam,double x,double y,double z,double partial){
        int w=g.m_280182_(),h=g.m_280206_();
        if(w<128||h<112)return;
        var top=cam.project(x,y+2.15,z);
        int cx=sx(w,top.x()),cy=sy(h,top.z());
        if(flash>0){
            var centre=cam.project(x,y+.95,z);
            int popY=sy(h,centre.z());
            double r=7+(7-flash+partial)*1.65;
            for(int i=0;i<6;i++){
                double angle=PI*i/3+.25;
                spark(g,cx+(int)round(cos(angle)*r),popY+(int)round(sin(angle)*r),
                    flash>3?2:1,tint(0xffdd6b,flash*35));
            }
        }
        // Keep floating receipts over the hero, left of the right-hand route
        // panel. Only the final completion banner still spans the centre.
        int topEdge=43,buttonTop=h,buttonBottom=h,right=w-1;
        var f=VaultNet.frame();
        if(f!=null){
            if(f.phase()==Journey.Phase.COMPLETE.ordinal()){
                buttonTop=VaultHud.buttonY(h)-9;buttonBottom=buttonTop+37;
            }else if(Crossing.next(f)>=0){
                var band=AtlasHud.row(w,h,f);
                if(band!=null)right=min(band.x()-3,w-(Moon.city(f.atlas())?133:123));
            }
            if(f.phase()==Journey.Phase.COMBAT.ordinal()&&w<394)topEdge=59;
        }
        int space=14*lines.size(),row=0;
        double t0=lines.isEmpty()?0:lines.get(0).age+partial;
        int dy=lift(t0/LIFE,16);
        int base=max(topEdge+space-14,min(cy-15-dy,buttonTop-15));
        if(base+13>=buttonTop)base=buttonBottom+space-11;
        for(Line l:lines){
            double t=l.age+partial;
            int alpha=(int)min(255,max(8,(LIFE-t)*51));
            int yy=base-row*14;
            String text=l.text();
            int width=Minecraft.m_91087_().f_91062_.m_92895_(text)+19;
            int left=max(1,min(right-width,cx-width/2));
            if(l.kind!=Kind.GOLD&&l.kind!=Kind.XP){
                box(g,left+2,yy,width-4,12,tint(0x0a101b,alpha*3/4));
                box(g,left,yy+2,width,8,tint(0x101726,alpha*3/4));
            }
            icon(g,l.kind,l.relic,left+7,yy+6,0,alpha);
            label(g,left+15,yy+2,text,tint(t<2?0xfffbd5:l.kind.tint,alpha));
            row++;
        }
        if(!stacks.isEmpty()){
            int start=3*min(bagAge/14,(stacks.size()-1)/3),n=min(3,stacks.size()-start);
            int y0=min(h-30,cy+28)-(int)(min(bagAge+partial,18)*.36);
            if(y0+18>buttonTop&&y0<buttonBottom+2)y0=buttonBottom+2;
            if(!lines.isEmpty()&&y0<base+14)y0=base+14;
            if(y0+16>h)return;
            int x0=max(2,min(right-36*n,cx-18*n));
            for(int i=0;i<n;i++){
                var s=stacks.get(start+i);
                int x0i=x0+36*i;
                box(g,x0i,y0,35,16,0xbd0e1523);
                g.m_280480_(s.item,x0i,y0);
                label(g,x0i+16,y0+4,"+"+s.count,MINT);
            }
        }
    }
}
