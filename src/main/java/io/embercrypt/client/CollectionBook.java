package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import static io.embercrypt.client.VaultHud.*;

/** Fixed GUI-pixel slots. Selection, hover, and painting share the same grid. */
final class CollectionBook {
    private static final ResourceLocation SHEET=new ResourceLocation("embercrypt","textures/gui/relics.png");
    private static final Relics[] ITEMS=Relics.values();
    private static final Rune[] RUNES=Rune.values();
    private static final RelicSet[] SETS=RelicSet.values();
    private static final Formation[] STARS=Formation.values();
    private static final Fusion[] FUSIONS=Fusion.values();
    private static final String[] NAMES={"遗物","套装","技能强化","契印","星阵","组合"};
    private static final int[] TABS={10,55,100,157,202,247,292};
    private static final int[] last=new int[NAMES.length];
    private static int tab;
    private static final int EDGE=0xff49576b,DEEP=0xff101625,SLATE=0xff1b2637,FAINT=0xff77879b;
    static void icon(GuiGraphics g,int id,int x,int y,int size){
        g.m_280411_(SHEET,x,y,size,size,(id%8)*16f,(id/8)*16f,16,16,128,96);
    }
    static int spell(Skill s){return s==Skill.SHOCK?3:s.ordinal()>=5?32+s.ordinal()-5:22+s.ordinal();}
    static void frame(GuiGraphics g,int x,int y,int w,int h,int fill,int line){
        box(g,x+2,y,w-4,h,line);box(g,x,y+2,w,h-4,line);
        box(g,x+1,y+1,w-2,h-2,fill);
    }
    private static int pitch(int w){return Math.max(16,Math.min(20,(w-256)/4));}
    static int railHit(int w,int h,VaultNet.Frame f){
        int x=sx(w,VaultView.u)-6,y=sy(h,VaultView.v)-42;
        int step=pitch(w);
        if(x<0||x>=2*step||y<0)return -1;
        int i=0;
        for(var r:ITEMS)if(r.owned(f.relics())){
            if(x/step==i%2&&y/step==i/2)return r.ordinal();
            i++;
        }
        return -1;
    }
    static boolean bookHit(int w,int h){
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        return x>=6&&x<63&&y>=3&&y<40;
    }
    static boolean huntHit(int w,int h){
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        return x>=65&&x<134&&y>=21&&y<40;
    }
    static void rail(GuiGraphics g,int w,int h,VaultNet.Frame f){
        int step=pitch(w),index=0,hot=railHit(w,h,f);
        for(var r:ITEMS)if(r.owned(f.relics())){
            int x=6+index%2*step,y=42+index/2*step;
            index++;
            var set=RelicSet.of(r);
            boolean focus=r.ordinal()==hot;
            frame(g,x,y,step-1,step-1,focus?0xff3b4151:DEEP,focus?WHITE:set.level(f.relics())>0?set.color:EDGE);
            icon(g,r.ordinal(),x+2,y+2,step-4);
            if(set.level(f.relics())>0)box(g,x+step-6,y+step-6,3,3,set.color);
        }
        if(hot>=0&&f.offer()==0){
            var r=ITEMS[hot];int y=Math.min(h-38,sy(h,VaultView.v)-12);
            frame(g,49,y,112,30,DEEP,r.color);
            label(g,55,y+5,r.name+"  ·  查看",r.color);
            label(g,55,y+17,r.detail,WHITE);
        }
    }
    static void open(int id,VaultNet.Frame f){
        tab=0;
        if(id<0)for(Relics r:ITEMS)if(r.owned(f.relics())){id=r.ordinal();break;}
        last[0]=Math.max(0,id);
    }
    static void page(int n){
        if(n<0||n>=NAMES.length)return;
        if(n==5&&tab!=5)last[5]=-1;
        tab=n;
    }
    static void cycleStar(int direction){
        if(tab!=5)return;
        last[4]=Math.floorMod(last[4]+direction,STARS.length);
        last[5]=-1;
    }
    private static int hover(int dx,int dy){
        if(dx<0||dy<0)return -1;
        if(tab==5)return dx<120&&dy/16<Fusion.forStar(STARS[last[4]]).size()?dy/16:-1;
        int cell=tab==0?24:tab==1?23:tab==2?39:30,cols=tab==0?5:tab==1?1:tab==2?3:4;
        int col=tab==1?0:dx/cell,row=dy/cell;
        if(col>=cols||dx>=(tab==1?120:cols*cell)||row>=(tab==0?3:tab==1?5:2))return -1;
        return row*cols+col;
    }
    static boolean click(int w,int h){
        int x=sx(w,VaultView.u)-w/2+151,y=sy(h,VaultView.v)-h/2+94;
        if(x<0||x>=302||y<0||y>=188||x>=274&&y<26)return false;
        if(y>=29&&y<47)for(int i=0;i<NAMES.length;i++){
            if(x>=TABS[i]&&x<TABS[i+1]){page(i);return true;}
        }
        int slot=hover(x-11,y-56);
        if(slot>=0)last[tab]=slot;
        else if(tab==0&&x>=145&&y>=139&&y<173){
            last[1]=RelicSet.of(ITEMS[last[0]]).ordinal();tab=1;
        }else if(tab==4&&x>=11&&x<128&&y>=148&&y<169){
            page(5);
        }else if(tab==5&&y>=56&&y<75){
            if(x>=147&&x<166)cycleStar(-1);
            else if(x>=270&&x<289)cycleStar(1);
        }
        return true;
    }
    private static void levels(GuiGraphics g,int x,int y,int n,int c){
        for(int j=0;j<3;j++)box(g,x+9*j,y,7,2,j<n?c:EDGE);
    }
    // Recipes are ordered with triples first. Break ties in their favour.
    static Fusion nearest(Formation star,int ranks){
        Fusion best=null;
        for(var f:Fusion.forStar(star)){
            if(best==null||f.missing(ranks)<best.missing(ranks))best=f;
            if(best.active(ranks))break;
        }
        return best;
    }
    private static void formations(GuiGraphics g,int a,int b,int r,int id,int ranks){
        var star=STARS[id];var recipe=nearest(star,ranks);
        int rank=star.rank(ranks),found=0,pairs=0,triples=0;
        for(var f:FUSIONS)if(f.active(ranks)){
            if(f.triple())triples++;else pairs++;
        }
        for(var item:STARS){
            int i=item.ordinal(),u=a+i%4*30,v=b+i/4*30,n=item.rank(ranks);
            if(n>0)found++;
            frame(g,u,v,27,27,i==id?0xff34445d:SLATE,
                  i==id?WHITE:recipe.contains(item)?GOLD:n>0?item.color:EDGE);
            icon(g,item.icon,u+4,v+2,19);
            if(n==0)box(g,u+1,v+1,25,21,0x980a1020);
            levels(g,u+1,v+23,n,item.color);
        }
        label(g,a,b+63,"已激活  "+found+" / 8",MINT);
        label(g,a,b+77,"双阵 "+pairs+"/16",DIM);
        label(g,a+63,b+77,"三阵 "+triples+"/8",GOLD);
        frame(g,a,b+92,117,21,0xff3a3029,GOLD);
        label(g,a+7,b+98,"6   查看组合",GOLD);label(g,a+99,b+98,"›",WHITE);
        icon(g,star.icon,r,b,24);
        label(g,r+29,b+2,star.title,star.color);
        label(g,r+93,b+2,rank+" / 3 级",GOLD);
        label(g,r+29,b+15,star.trigger,DIM);
        label(g,r,b+30,rank>0?"当前  "+star.benefit(rank):"尚未获得",rank>0?MINT:DIM);
        label(g,r,b+43,rank<3?"下级  "+star.benefit(rank+1):"已达上限",rank<3?WHITE:GOLD);
        for(int j=0;j<star.detail.length();j+=14)
            label(g,r,b+57+12*(j/14),star.detail.substring(j,Math.min(star.detail.length(),j+14)),DIM);
        boolean ready=recipe.active(ranks);
        box(g,r,b+82,142,1,ready?GOLD:EDGE);
        label(g,r,b+88,(recipe.triple()?"三阵  ":"双阵  ")+recipe.title,ready?GOLD:WHITE);
        label(g,r+94,b+88,ready?"已激活":"缺 "+recipe.missing(ranks)+" 阵",ready?MINT:DIM);
        label(g,r,b+102,recipe.effect,ready?WHITE:DIM);
    }
    private static void combinations(GuiGraphics g,int a,int b,int r,int selected,int ranks){
        Formation star=STARS[last[4]];
        var list=Fusion.forStar(star);
        var recipe=selected<0?nearest(star,ranks):list.get(selected);
        for(int i=0;i<list.size();i++){
            var item=list.get(i);
            int v=b+i*16,missing=item.missing(ranks),size=item.parts.size();
            boolean on=item==recipe;
            int tint=item.triple()?GOLD:0xff97d5ff;
            frame(g,a,v,119,15,on?0xff30415a:SLATE,on?WHITE:missing==0?tint:EDGE);
            label(g,a+5,v+3,item.triple()?"三阵":"双阵",tint);
            label(g,a+31,v+3,item.title,on||missing==0?WHITE:DIM);
            label(g,a+90,v+3,(size-missing)+"/"+size,missing==0?MINT:DIM);
        }
        // Browse all seven recipes for one star without losing the selected star on page 5.
        for(int i=0;i<2;i++){
            int x=r+123*i;
            frame(g,x,b,19,19,SLATE,EDGE);
            label(g,x+5,b+5,i==0?"←":"→",GOLD);
        }
        icon(g,star.icon,r+25,b,18);
        label(g,r+45,b+5,star.title,star.color);
        label(g,r+96,b+5,(star.ordinal()+1)+"/8",DIM);
        box(g,r,b+22,142,1,EDGE);
        boolean active=recipe.active(ranks);
        label(g,r,b+28,recipe.title,recipe.triple()?GOLD:WHITE);
        label(g,r+84,b+28,active?"已激活":"尚缺 "+recipe.missing(ranks)+" 阵",active?MINT:DIM);
        for(int i=0;i<recipe.parts.size();i++){
            Formation part=recipe.parts.get(i);
            int v=b+41+i*16,level=part.rank(ranks);
            icon(g,part.icon,r,v,15);
            label(g,r+20,v+3,part.title,level>0?part.color:DIM);
            label(g,r+94,v+3,level>0?level+" 级":"缺少",level>0?MINT:0xffffa290);
        }
        box(g,r,b+92,142,1,active?GOLD:EDGE);
        label(g,r,b+100,recipe.effect,WHITE);
    }
    static void render(GuiGraphics g,int w,int h,VaultNet.Frame f){
        int x=w/2-151,y=h/2-94;
        int mx=sx(w,VaultView.u)-x,my=sy(h,VaultView.v)-y;
        int hot=hover(mx-11,my-56),id=hot>=0?hot:last[tab];
        box(g,0,0,w,h,0xb4090c17);
        frame(g,x-2,y-2,306,192,0xff080c14,0xff080c14);
        frame(g,x,y,302,188,DEEP,0xffad8150);
        box(g,x+6,y+1,290,1,0xffffdc9a);
        icon(g,27,x+10,y+6,18);
        label(g,x+33,y+11,"烬石图鉴",GOLD);
        label(g,x+106,y+11,"第 "+(1+f.room()/3)+" 层   ·   "+f.stats().style().title,DIM);
        label(g,x+234,y+11,"I  收起",DIM);label(g,x+282,y+11,"×",WHITE);
        for(int i=0;i<NAMES.length;i++){
            int tx=x+TABS[i],width=TABS[i+1]-TABS[i]-2;boolean on=tab==i;
            box(g,tx,y+29,width,18,on?0xff43332c:SLATE);
            box(g,tx,y+46,width,1,on?GOLD:EDGE);
            label(g,tx+5,y+34,""+(i+1),on?GOLD:FAINT);
            label(g,tx+(i==2?14:17),y+34,NAMES[i],on?GOLD:WHITE);
        }
        box(g,x+138,y+55,1,115,EDGE);
        int a=x+11,b=y+56,r=x+147,mask=f.relics();
        if(tab==0){
            for(var item:ITEMS){
                int i=item.ordinal(),u=a+i%5*24,v=b+i/5*24;
                boolean found=item.owned(mask);
                frame(g,u,v,22,22,i==id?0xff354356:SLATE,i==id?WHITE:found?item.color:EDGE);
                icon(g,i,u+3,v+3,16);
                if(!found)box(g,u+1,v+1,20,20,0x980a1020);
                else box(g,u+15,v+18,5,2,item.color);
            }
            label(g,a,b+81,"已收集  "+Integer.bitCount(mask)+" / 15",GOLD);
            box(g,a,b+96,118,3,EDGE);box(g,a,b+96,118*Integer.bitCount(mask)/15,3,MINT);
            label(g,a,b+105,"锻造 +"+f.smith()+"   雷印 "+f.magic(),DIM);
            var item=ITEMS[id];var set=RelicSet.of(item);
            icon(g,id,r,b,32);label(g,r+37,b+5,item.name,item.color);
            label(g,r+37,b+19,item.owned(mask)?"本局已装备":"尚未获得",item.owned(mask)?MINT:DIM);
            label(g,r+2,b+41,item.detail,WHITE);label(g,r+2,b+55,item.extra,DIM);
            box(g,r,b+72,142,1,EDGE);
            label(g,r+2,b+80,set.title+"  "+set.count(mask)+"/3",set.color);
            label(g,r+2,b+94,set.level(mask)==2?set.full:set.pair,set.level(mask)>0?MINT:FAINT);
            label(g,r+2,b+107,"查看套装  ›",GOLD);
        }else if(tab==1){
            for(var set:SETS){
                int i=set.ordinal(),v=b+i*23;
                frame(g,a,v,119,21,i==id?0xff303d50:SLATE,i==id?set.color:EDGE);
                icon(g,set.pieces.get(0).ordinal(),a+3,v+3,16);
                label(g,a+24,v+6,set.title,set.color);
                label(g,a+88,v+6,set.count(mask)+"/3",set.level(mask)>0?MINT:DIM);
            }
            var set=SETS[id];
            label(g,r,b+1,set.title,set.color);
            label(g,r+78,b+1,set.level(mask)>0?"已激活":"未激活",set.level(mask)>0?MINT:FAINT);
            for(int i=0;i<3;i++){
                var piece=set.pieces.get(i);int v=b+16+i*19;
                icon(g,piece.ordinal(),r,v,16);
                label(g,r+20,v+4,piece.name,piece.owned(mask)?WHITE:DIM);
                label(g,r+90,v+4,piece.owned(mask)?"已得":"缺少",piece.owned(mask)?MINT:FAINT);
            }
            box(g,r,b+77,142,1,EDGE);
            label(g,r,b+85,"2 件  "+set.pair,set.level(mask)>0?MINT:DIM);
            label(g,r,b+101,"3 件  "+set.full,set.level(mask)>1?GOLD:DIM);
        }else if(tab==5){
            combinations(g,a,b,r,id,f.formations());
        }else if(tab==4){
            formations(g,a,b,r,id,f.formations());
        }else if(tab==3){
            var seals=Sigil.values();
            for(Sigil item:seals){
                int i=item.ordinal(),u=a+(i%4)*30,v=b+(i/4)*30;
                boolean found=item.owned(f.sigils());
                frame(g,u,v,27,27,i==id?0xff43332c:SLATE,i==id?WHITE:found?item.color:EDGE);
                icon(g,item.icon,u+4,v+4,19);
                if(!found)box(g,u+1,v+1,25,25,0x9609101a);
                else box(g,u+9,v+23,9,2,GOLD);
            }
            label(g,a,b+66,"已刻印  "+Integer.bitCount(f.sigils()&Sigil.MASK)+" / 8",GOLD);
            label(g,a,b+82,"二、四、六层首领掉落",DIM);
            label(g,a,b+99,(f.sigils()&Sigil.SCAR)!=0?"血契 · 上限减 1 心":"血祭坛可额外刻印",0xfffe9b9f);
            var seal=seals[id];
            icon(g,seal.icon,r,b,24);
            label(g,r+30,b+3,seal.title,seal.color);
            label(g,r+30,b+16,seal.owned(f.sigils())?"本局已激活":"尚未获得",seal.owned(f.sigils())?MINT:DIM);
            label(g,r,b+36,seal.first,WHITE);label(g,r,b+49,seal.second,MINT);
            box(g,r,b+64,142,1,EDGE);
            String desc=seal.description;
            for(int j=0;j<desc.length();j+=14)label(g,r,b+72+13*(j/14),desc.substring(j,Math.min(desc.length(),j+14)),DIM);
            if(seal==Sigil.MINT&&seal.owned(f.sigils()))label(g,r,b+100,"当前等级 +"+Math.min(f.coins()/30,3),GOLD);
        }else{
            for(var rune:RUNES){
                int i=rune.ordinal(),u=a+i%3*39,v=b+i/3*39;
                frame(g,u,v,36,36,i==id?0xff354356:SLATE,i==id?rune.color:EDGE);
                icon(g,16+i,u+6,v+3,24);
                levels(g,u+6,v+30,rune.rank(f.runes()),rune.color);
            }
            var slot=f.skills();var rune=RUNES[id];int rank=rune.rank(f.runes());
            icon(g,spell(slot.skill()),a,b+85,23);
            label(g,a+27,b+89,slot.skill().title+"  "+slot.rank()+" 级",slot.skill().color);
            label(g,a+27,b+103,"O  更换法术",DIM);
            label(g,r,b+4,rune.title,rune.color);label(g,r+85,b+4,rank+" / 3 级",GOLD);
            label(g,r,b+24,rune.detail,WHITE);
            label(g,r,b+40,rank>0?"当前  "+rune.benefit(rank):"尚未获得",rank>0?MINT:DIM);
            label(g,r,b+55,rank<3?"下级  "+rune.benefit(rank+1):"已达上限",GOLD);
            box(g,r,b+72,142,1,EDGE);
            String hint=rune.hint();
            int end=hint.indexOf('。')+1;
            if(end==0||end>14)end=Math.min(14,hint.length());
            label(g,r,b+83,hint.substring(0,end),DIM);
            if(hint.length()>end)label(g,r,b+97,hint.substring(end),DIM);
        }
        label(g,x+12,y+175,tab==5?"← → 切换星阵   ·   三阵每 5 秒轮放":"悬停预览   ·   点击固定   ·   右键关闭",DIM);
        label(g,x+227,y+175,"战斗继续",0xffff9e76);
    }
}
