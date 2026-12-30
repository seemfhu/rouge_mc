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
    private static final Formation[] STARS=Formation.values();
    private static final String[] NAMES={"遗物","技能","契印"};
    private static final int[] last=new int[NAMES.length];
    private static int tab,recipeIndex=-1;
    private static boolean recipes,specs;
    private static final int EDGE=0xff49576b,DEEP=0xff101625,SLATE=0xff1b2637,FAINT=0xff77879b;
    static void icon(GuiGraphics g,int id,int x,int y,int size){
        if(id>=48){Crests.draw(g,Spec.read(id-47),x,y,size);return;}
        g.m_280411_(SHEET,x,y,size,size,(id%8)*16f,(id/8)*16f,16,16,128,96);
    }
    static int spell(Skill s){
        return switch(s){
            case SHOCK -> 3;
            case FIRE, ICE, ARCANE, HEAL -> 22+s.ordinal();
            case BLOOD, HOLY, LIGHTNING -> 32+s.ordinal()-5;
            case POISON -> 11;
            case FLARE -> 7;
            case COMET -> 40;
            case GLACIER -> 46;
            case BLOOM -> 2;
            case CHAIN -> 17;
            default -> 47+Spec.of(s).ordinal();
        };
    }
    static void frame(GuiGraphics g,int x,int y,int w,int h,int fill,int line){
        box(g,x+2,y,w-4,h,line);box(g,x,y+2,w,h-4,line);
        box(g,x+1,y+1,w-2,h-2,fill);
    }
    static int railHit(int w,int h,VaultNet.Frame f){return RelicPanel.railHit(w,h,f);}
    static boolean bookHit(int w,int h){
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        return x>=6&&x<63&&y>=3&&y<40;
    }
    static boolean huntHit(int w,int h){
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        return x>=65&&x<134&&y>=21&&y<40;
    }
    static void open(int id,VaultNet.Frame f){
        tab=0;recipes=specs=false;
        if(id<0)for(Relics relic:ITEMS)if(relic.owned(f.relics())){id=relic.ordinal();break;}
        last[0]=Math.max(0,id);
        if(f.skills().path()!=Discipline.NONE){last[1]=-1;return;}
        last[1]=0;
        for(var skill:STARS)if(skill.rank(f.formations())>0){last[1]=RUNES.length+skill.ordinal();break;}
    }
    static void page(int n){
        if(n<0||n>=NAMES.length)return;
        tab=n;recipes=specs=false;
    }
    static boolean back(){
        if(!recipes&&!specs)return false;
        recipes=specs=false;return true;
    }
    private static Formation selected(){return STARS[last[1]-RUNES.length];}
    static void cycleStar(int direction){
        if(specs){SpecPanel.turn(direction);return;}
        if(!recipes)return;
        last[1]=RUNES.length+Math.floorMod(selected().ordinal()+direction,STARS.length);
        recipeIndex=-1;
    }
    private static int hover(int dx,int dy,int mask){
        if(dx<0||dy<0)return -1;
        if(tab==0)return RelicPanel.hover(dx,dy,mask);
        if(recipes)return dx<119&&dy%16<15&&dy/16<Fusion.forStar(selected()).size()?dy/16:-1;
        if(tab==2)return dx<120&&dy<60&&dx%30<27&&dy%30<27?dy/30*4+dx/30:-1;
        if(dy>=35&&dy<54&&dx<120&&dx%20<18)return dx/20;
        int row=dy-73;
        if(row>=0&&row<42&&row%21<20&&dx<120&&dx%30<28)
            return RUNES.length+row/21*4+dx/30;
        return -1;
    }
    static boolean click(int w,int h){
        if(specs){
            if(SpecPanel.backHit(w,h))return back();
            return SpecPanel.click(w,h);
        }
        int x=sx(w,VaultView.u)-w/2+151,y=sy(h,VaultView.v)-h/2+94;
        if(x<0||x>=302||y<0||y>=188||x>=274&&y<26)return false;
        if(y>=29&&y<47&&x>=10&&x<292){page((x-10)/94);return true;}
        int dx=x-11,dy=y-56;
        var f=VaultNet.frame();
        if(f==null)return false;
        if(tab==1&&!recipes&&f.skills().path()!=Discipline.NONE&&specHit(x,y)){
            specs=true;SpecPanel.open();return true;
        }
        int slot=hover(dx,dy,f.relics());
        if(recipes){
            if(slot>=0)recipeIndex=slot;
            else if(dy>=0&&dy<19){
                if(x>=147&&x<166)cycleStar(-1);
                if(x>=270&&x<289)cycleStar(1);
            }
        }else if(slot>=0)last[tab]=slot;
        else if(tab==0){
            int link=RelicPanel.setLink(dx,dy,last[0]);
            if(link>=0)last[0]=link;
        }else if(tab==1){
            if(dx>=0&&dx<118&&dy>=0&&dy<20){
                if(f.skills().path()!=Discipline.NONE&&dx<54){last[1]=-1;return true;}
                VaultView.openSpells();return false;
            }
            if(last[1]>=RUNES.length&&dx>=136&&dx<278&&dy>=93&&dy<114){
                recipes=true;recipeIndex=-1;
            }
        }
        return true;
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
    private static String time(int ticks){
        return ticks%20==0?ticks/20+" 秒":ticks/20+"."+(ticks%20)/2+" 秒";
    }
    private static void levels(GuiGraphics g,int x,int y,int length,int n,int color){
        for(int i=0;i<3;i++)box(g,x+i*(length+1),y,length,2,i<n?color:0xff41536d);
    }
    private static void skills(GuiGraphics g,int a,int b,int r,int id,VaultNet.Frame f){
        var slot=f.skills();
        if(slot.path()!=Discipline.NONE){
            var path=slot.path();
            frame(g,a,b,52,20,id<0?0xff35445a:SLATE,id<0?path.color:EDGE);
            icon(g,path.icon,a+4,b+2,16);
            label(g,a+24,b+6,path.title,path.color);
            frame(g,a+55,b,63,20,SLATE,EDGE);
        }else{
            if(id<0)id=0;
            frame(g,a,b,118,20,SLATE,EDGE);
            label(g,a+5,b+6,"主动",DIM);
            icon(g,spell(slot.skill()),a+26,b+2,16);
            if(slot.reserve()!=null)icon(g,spell(slot.reserve()),a+44,b+2,16);
        }
        label(g,a+65,b+6,"O  换法术",GOLD);
        label(g,a,b+24,"技能强化",DIM);
        for(var rune:RUNES){
            int i=rune.ordinal(),x=a+20*i,y=b+35,n=rune.rank(f.runes());
            frame(g,x,y,18,19,i==id?0xff394961:SLATE,i==id?WHITE:n>0?rune.color:EDGE);
            icon(g,16+i,x+2,y+1,14);
            if(n==0)box(g,x+1,y+1,16,14,0x980a1020);
            levels(g,x+2,y+16,4,n,rune.color);
        }
        int owned=0;
        for(Formation skill:STARS){
            int i=skill.ordinal(),x=a+i%4*30,y=b+73+i/4*21,n=skill.rank(f.formations());
            if(n>0)owned++;
            boolean chosen=id==RUNES.length+i;
            frame(g,x,y,28,20,chosen?0xff394961:SLATE,chosen?WHITE:n>0?skill.color:EDGE);
            icon(g,skill.icon,x+6,y+1,16);
            if(n==0)box(g,x+1,y+1,26,16,0x980a1020);
            else if(f.passives().ticks(skill)>0){
                int span=f.hunt()>=0?skill.cooldown(n):skill.minimum(n);
                int h=Math.min(16,(f.passives().ticks(skill)*16+span-1)/span);
                box(g,x+1,y+17-h,26,h,0x99091221);
            }
            levels(g,x+1,y+17,8,n,skill.color);
        }
        label(g,a,b+60,"被动技能",DIM);
        label(g,a+85,b+60,owned+" / 8",MINT);
        if(id<0){PathPanel.talent(g,r,b,slot);return;}
        if(id<RUNES.length){
            var rune=RUNES[id];int n=rune.rank(f.runes());
            icon(g,16+id,r,b,22);
            label(g,r+27,b+2,rune.title,rune.color);label(g,r+95,b+2,n+" / 3 级",GOLD);
            label(g,r+27,b+15,rune.detail,DIM);
            label(g,r,b+34,n>0?"当前  "+rune.benefit(n):"尚未获得",n>0?MINT:DIM);
            label(g,r,b+48,n<3?"下级  "+rune.benefit(n+1):"已达上限",GOLD);
            box(g,r,b+64,142,1,EDGE);
            String hint=rune.hint();
            int end=hint.indexOf('。')+1;
            if(end==0||end>14)end=Math.min(14,hint.length());
            label(g,r,b+74,hint.substring(0,end),WHITE);
            if(hint.length()>end)label(g,r,b+86,hint.substring(end),WHITE);
            label(g,r,b+103,"主法术  "+slot.skill().title+"  "+slot.rank()+" 级",DIM);
            return;
        }
        Formation skill=STARS[id-RUNES.length];
        int rank=skill.rank(f.formations()),ticks=f.passives().ticks(skill);
        boolean auto=f.hunt()>=0||skill.timed();
        icon(g,skill.icon,r,b,22);
        label(g,r+27,b+2,skill.title,skill.color);label(g,r+95,b+2,rank+" / 3 级",GOLD);
        label(g,r+27,b+15,"免法力  ·  "+(auto?"自动 ":"B 自动 ")+skill.interval(rank),DIM);
        int span=auto?skill.cooldown(rank):skill.minimum(rank);
        String state=rank==0?"未获得":f.phase()!=1?"待战":ticks>0?time(ticks):auto?"就绪":"待触发";
        label(g,r,b+29,rank>0?"当前  "+skill.benefit(rank):"初始  "+skill.benefit(1),rank>0?MINT:DIM);
        label(g,r+97,b+29,state,ticks>0?GOLD:rank>0?MINT:DIM);
        box(g,r,b+41,142,2,EDGE);
        if(rank>0)box(g,r,b+41,142*(span-Math.min(span,ticks))/span,2,skill.color);
        label(g,r,b+48,rank==0?"分路房可获得":rank<3?"下级  "+skill.benefit(rank+1):"已达上限",WHITE);
        label(g,r,b+62,skill.trigger+(skill.timed()?"":" · 最快 "+time(skill.minimum(rank))),DIM);
        label(g,r,b+76,skill.detail,DIM);
        int active=0;
        for(var effect:Fusion.forStar(skill))if(effect.active(f.formations()))active++;
        frame(g,r,b+93,142,21,0xff3a3029,GOLD);
        label(g,r+7,b+99,"查看组合",GOLD);
        label(g,r+78,b+99,active+" / 7     ›",GOLD);
    }
    private static void combinations(GuiGraphics g,int a,int b,int r,int selected,int ranks){
        Formation star=selected();
        var list=Fusion.forStar(star);
        var recipe=selected<0?nearest(star,ranks):list.get(selected);
        for(int i=0;i<list.size();i++){
            var item=list.get(i);
            int v=b+i*16,missing=item.missing(ranks),size=item.parts.size();
            boolean on=item==recipe;
            int tint=item.triple()?GOLD:0xff97d5ff;
            frame(g,a,v,119,15,on?0xff30415a:SLATE,on?WHITE:missing==0?tint:EDGE);
            label(g,a+5,v+3,item.triple()?"三重":"双重",tint);
            label(g,a+31,v+3,item.title,on||missing==0?WHITE:DIM);
            label(g,a+90,v+3,(size-missing)+"/"+size,missing==0?MINT:DIM);
        }
        // Browse all seven recipes for one star without losing the selected star on the skills page.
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
        label(g,r+84,b+28,active?"已激活":"尚缺 "+recipe.missing(ranks)+" 项",active?MINT:DIM);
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
    private static boolean specHit(int x,int y){return x>=153&&x<222&&y>=5&&y<24;}
    static void render(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(specs){SpecPanel.details(g,w,h,f);return;}
        int x=w/2-151,y=h/2-94;
        int mx=sx(w,VaultView.u)-x,my=sy(h,VaultView.v)-y;
        int hot=hover(mx-11,my-56,f.relics()),id=hot>=0?hot:recipes?recipeIndex:last[tab];
        box(g,0,0,w,h,0xb4090c17);
        frame(g,x-2,y-2,306,192,0xff080c14,0xff080c14);
        frame(g,x,y,302,188,DEEP,0xffad8150);
        box(g,x+6,y+1,290,1,0xffffdc9a);
        icon(g,27,x+10,y+6,18);
        label(g,x+33,y+11,"烬石图鉴",GOLD);
        if(tab==1&&!recipes&&f.skills().path()!=Discipline.NONE){
            label(g,x+93,y+11,"第 "+(1+f.room()/3)+" 层",DIM);
            boolean over=specHit(mx,my);
            frame(g,x+153,y+5,69,19,over?0xff534233:0xff382d29,over?WHITE:GOLD);
            var major=f.skills().major();
            if(major==Spec.NONE)icon(g,f.skills().path().icon,x+158,y+7,15);
            else Crests.draw(g,major,x+158,y+7,15);
            label(g,x+177,y+10,"专精  ›",GOLD);
        }else label(g,x+106,y+11,"第 "+(1+f.room()/3)+" 层   ·   "+f.stats().style().title,DIM);
        label(g,x+234,y+11,"I  收起",DIM);label(g,x+282,y+11,"×",WHITE);
        for(int i=0;i<NAMES.length;i++){
            int tx=x+10+94*i,width=92;boolean on=tab==i;
            box(g,tx,y+29,width,18,on?0xff43332c:SLATE);
            box(g,tx,y+46,width,1,on?GOLD:EDGE);
            label(g,tx+10,y+34,""+(i+1),on?GOLD:FAINT);
            label(g,tx+(recipes&&on?24:36),y+34,recipes&&on?"‹ 返回技能":NAMES[i],on?GOLD:WHITE);
        }
        if(tab!=0)box(g,x+138,y+55,1,115,EDGE);
        int a=x+11,b=y+56,r=x+147;
        if(tab==0)RelicPanel.render(g,a,b,r,id,f);
        else if(recipes)combinations(g,a,b,r,id,f.formations());
        else if(tab==1)skills(g,a,b,r,id,f);
        else{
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
        }
        if(recipes){
            int ticks=f.passives().fusionTicks();
            label(g,x+12,y+175,"← → 换技能  ·  右键返回",DIM);
            label(g,x+137,y+175,ticks>0?"三重  "+time(ticks):"三重每 5 秒",GOLD);
        }else label(g,x+12,y+175,"悬停预览   ·   点击固定   ·   右键关闭",DIM);
        label(g,x+227,y+175,"战斗继续",0xffff9e76);
    }
}
