package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.Water;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** The server owns equipment identities. A card only cycles between real choices
 * within its family, and sends the exact id painted on the selected face. */
final class WaterHud {
    private static final int DEEP=0xff0c1a29,EDGE=0xff3e5c71,SEA=0xff163347,ICE=0xff8cd9ff;
    private static final int GEAR_H=112,CARD_H=96;
    private static final Card[] ALL=Card.values();
    private static final Resonance[] PAIRS=Resonance.values();
    private static List<Rack> racks=List.of();
    private static Water cached;
    private static int focus,mouseX=-1,mouseY=-1;

    private enum Family {
        BLADE,BOW,BOOK;
        static Family of(Weapon type){
            return switch(type){case BOW->BOW;case SPELL->BOOK;default->BLADE;};
        }
    }
    private static final class Rack {
        final Family family;
        final List<Loadout.Choice> items=new ArrayList<>();
        int index;
        Weapon.BookView book;
        Rack(Family family){this.family=family;}
        Loadout.Choice choice(){return items.get(index);}
        boolean multiple(){return items.size()>1;}
        void turn(int by){
            index=floorMod(index+by,items.size());
            if(family==Family.BOOK)book=choice().view();
        }
    }
    private static Water current(Frame f){
        var d=VaultNet.water();
        if(f==null||d==null||d.origin()!=f.origin()||d.offer()!=f.offer()){
            racks=List.of();cached=null;return null;
        }
        if(cached==d)return d;
        if(d.offer()<0){
            // Group in server order, so a held weapon is always the first option.
            var map=new LinkedHashMap<Family,Rack>();
            for(var c:d.choices())map.computeIfAbsent(Family.of(c.weapon()),Rack::new).items.add(c);
            boolean same=cached!=null&&cached.origin()==d.origin()&&cached.offer()==d.offer();
            Family selected=same&&focus<racks.size()?racks.get(focus).family:null;
            int next=-1;
            for(var r:map.values()){
                if(same)for(var old:racks)if(old.family==r.family){
                    int id=old.choice().id();
                    for(int i=0;i<r.items.size();i++)if(r.items.get(i).id()==id)r.index=i;
                }
                r.turn(0);
            }
            racks=List.copyOf(map.values());
            for(int i=0;i<racks.size();i++)if(racks.get(i).multiple()){
                if(next<0||racks.get(i).family==selected)next=i;
            }
            focus=max(0,next);
            if(!same)mouseX=mouseY=-1;
        }else racks=List.of();
        cached=d;
        return d;
    }
    private static int count(Water d){
        return d.offer()<0?racks.size():d.cards().size();
    }
    private static boolean hit(int px,int py,int x,int y,int width,int height){
        return px>=x&&px<x+width&&py>=y&&py<y+height;
    }
    private record Deck(int center,int top,int pitch,int size,int height){
        Deck(int w,int h,Water d){
            this(w/2,d.offer()<0?(h-GEAR_H)/2:min(h-CARD_H-30,h/2-CARD_H/2+21),
                min(d.offer()<0?126:120,(w-6)/max(1,count(d))),count(d),d.offer()<0?GEAR_H:CARD_H);
        }
        int left(int i){return center-size*pitch/2+i*pitch+2;}
        int width(){return pitch-4;}
        int footer(){return top+height+5;}
        int bar(){return min(304,pitch*3-6);}
        int refreshLeft(){return center+bar()/2-98;}
        boolean refreshHit(int x,int y){return hit(x,y,refreshLeft(),footer(),98,21);}
        int arrow(int i,int direction){return left(i)+(direction<0?4:width()-22);}
        int turn(int i,int x,int y){
            if(!racks.get(i).multiple())return 0;
            if(hit(x,y,arrow(i,-1),top+20,18,20))return -1;
            return hit(x,y,arrow(i,1),top+20,18,20)?1:0;
        }
        int hover(int x,int y){
            for(int i=0;i<size;i++)if(hit(x,y,left(i),top,width(),height))return i;
            return -1;
        }
    }
    private static void select(Water d,int slot){
        if(slot<0||slot>=count(d))return;
        if(d.offer()<0)VaultNet.act(VaultNet.EQUIP,racks.get(slot).choice().id());
        else if(d.offer()>0)VaultNet.act(slot,d.offer());
    }
    private static boolean affordable(Frame f,Water d){
        return d.offer()>0&&d.refreshPrice()>0&&f.coins()>=d.refreshPrice();
    }
    private static void refresh(Frame f,Water d){
        if(affordable(f,d))VaultNet.act(VaultNet.REROLL,d.offer());
    }
    static void key(int key,Frame f){
        var d=current(f);
        if(d==null||f.phase()==Journey.Phase.COMPLETE.ordinal())return;
        if(f.offer()==0){if(key==66)VaultView.toggle();return;}
        if(key==VaultKeys.REROLL){refresh(f,d);return;}
        if(key>=49&&key<=51)select(d,key-49);
        if(d.offer()>=0||racks.isEmpty())return;
        if(key==263||key==262)racks.get(focus).turn(key==263?-1:1);
        if(key==264||key==265)for(int i=1;i<=racks.size();i++){
            int j=floorMod(focus+(key==264?i:-i),racks.size());
            if(racks.get(j).multiple()){focus=j;break;}
        }
    }
    static boolean click(int w,int h,Frame f){
        var d=current(f);
        if(d==null)return f!=null&&f.offer()!=0;
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        if(f.phase()==Journey.Phase.COMPLETE.ordinal())return false;
        if(f.offer()!=0){
            var deck=new Deck(w,h,d);
            if(d.offer()>0&&deck.refreshHit(x,y)){refresh(f,d);return true;}
            int i=deck.hover(x,y);
            if(i>=0&&d.offer()<0){
                int dir=deck.turn(i,x,y);
                if(dir!=0){focus=i;racks.get(i).turn(dir);return true;}
            }
            select(d,i);return true;
        }
        if(hit(x,y,w-74,7,67,21)){VaultView.toggle();return true;}
        return hit(x,y,7,7,146,42)||hit(x,y,156,7,walletWidth(w),20)||hoverBlessing(d,x,y)!=null;
    }
    static int width(String s){return Minecraft.m_91087_().f_91062_.m_92895_(s);}
    static String fit(String text,int limit){
        if(width(text)<=limit)return text;
        int i=0;
        while(i<text.length()){
            int end=text.offsetByCodePoints(i,1);
            if(width(text.substring(0,end)+"…")>limit)break;
            i=end;
        }
        return text.substring(0,i)+"…";
    }
    static void center(GuiGraphics g,int cx,int y,String s,int color){
        label(g,cx-width(s)/2,y,s,color);
    }
    private static void meter(GuiGraphics g,int x,int y,int w,int h,int fill,int dark,int light){
        box(g,x,y,w,h,0xff263c50);
        box(g,x,y,fill,h,dark);
        box(g,x,y,fill,1,light);
        if(fill>1)box(g,x+fill-1,y,1,h,light);
    }
    private static void status(GuiGraphics g,Frame f,Water d){
        var p=Minecraft.m_91087_().f_91074_;
        int hp=p==null?0:(int)ceil(p.m_21223_()),cap=p==null?1:max(1,(int)ceil(p.m_21233_()));
        frame(g,7,7,146,42,DEEP,EDGE);
        box(g,12,7,61,1,MINT);
        icon(g,1,11,11,14);
        meter(g,28,15,73,6,round(73*min(1f,(float)hp/cap)),0xffdc5268,0xffffa590);
        center(g,126,14,fit(hp+"/"+cap,46),WHITE);
        if(f.endless()>0){
            label(g,13,26,"无尽挑战  ·  第 "+f.endless()+" 层",GOLD);
            label(g,13,37,"构筑锁定  ·  已守住 "+(f.endless()-1)+" 层",MINT);
            return;
        }
        label(g,13,26,"Lv."+d.level(),MINT);
        int xp=min(Blessings.GOAL,d.xp());
        for(int i=0;i<Blessings.GOAL;i++)meter(g,53+i*12,28,10,4,i<xp?10:0,0xff319fab,MINT);
        center(g,129,26,xp+"/"+Blessings.GOAL,ICE);
        if(f.atEntry()){
            boolean crossed=p!=null&&p.m_20189_()-f.origin()-.5<=7.9;
            label(g,13,37,crossed?"等队友走进码头":"沿箭头走进码头开战",GOLD);
            return;
        }
        label(g,13,37,"第 "+(f.room()/3+1)+"/"+Arena.TIERS+" 层",GOLD);
        center(g,81,37,Moon.name(f.node()),WHITE);
        int gates=Moon.gates(f.visited());
        label(g,109,37,"水闸 "+gates+"/2",gates==2?MINT:DIM);
    }
    private static int walletWidth(int w){return min(46,max(0,w-233));}
    private static void wallet(GuiGraphics g,int w,Frame f){
        int span=walletWidth(w);
        if(span<22)return;
        frame(g,156,7,span,20,DEEP,0xff926c3a);
        if(span>=36)PickupHud.coin(g,165,17,.24,255);
        center(g,156+(span+(span>=36?13:0))/2,13,""+f.coins(),GOLD);
    }
    private static void mode(GuiGraphics g,int w,Frame f,int x,int y){
        int a=w-74;
        boolean on=f.hunt()>=0,hot=hit(x,y,a,7,67,21);
        int hue=on?MINT:GOLD;
        frame(g,a,7,67,21,hot?SEA:DEEP,hot?WHITE:EDGE);
        box(g,a+6,14,16,7,on?0xff277e83:0xff504135);
        box(g,a+(on?15:7),15,6,5,hue);
        label(g,a+25,14,on?"自动":"手动",hue);
        frame(g,a+49,11,13,13,DEEP,EDGE);
        label(g,a+53,14,"B",WHITE);
        if(hot){
            int span=min(132,w-163);
            String hint=on?"自动寻路与攻击":span<130?"按住移动":"点击或按住移动 · 自动攻击";
            frame(g,w-7-span,31,span,19,DEEP,EDGE);
            center(g,w-7-span/2,37,fit(hint,span-8),WHITE);
        }
    }
    static int tint(Card c){
        return c.rare()?GOLD:switch(c.group()){
            case "近战"->0xffff9c88;case "弓术"->0xffb2e194;case "奥术"->0xffc0aaff;default->ICE;
        };
    }
    // Left edge available to a rising pickup. Check the highest point once
    // for the whole trajectory so the numbers don't jump aside mid-flight.
    static int pickupMargin(int top){
        if(top<52)return 155;
        var d=VaultNet.water();
        if(d==null)return 3;
        int count=0;
        for(int rank:d.ranks())if(rank>0)count++;
        int columns=min(7,count-7*((top-52)/21));
        return columns<=0?3:8+columns*21;
    }
    private static Card hoverBlessing(Water d,int px,int py){
        int i=0;
        for(Card c:ALL)if(d.ranks().get(c.ordinal())>0){
            if(hit(px,py,7+i%7*21,52+i/7*21,19,19))return c;
            i++;
        }
        return null;
    }
    private static void blessings(GuiGraphics g,int w,Water d,int px,int py){
        var hot=hoverBlessing(d,px,py);
        int i=0;
        for(Card c:ALL){
            int rank=d.ranks().get(c.ordinal());if(rank==0)continue;
            int x=7+i%7*21,y=52+i/7*21,hue=tint(c);
            frame(g,x,y,19,19,c==hot?SEA:DEEP,c==hot?WHITE:c.rare()?GOLD:EDGE);
            icon(g,c.icon,x+2,y+1,15);
            for(int j=0;j<rank;j++)box(g,x+9-(rank*3-1)/2+j*3,y+16,2,1,hue);
            i++;
        }
        if(hot!=null){
            int rank=d.ranks().get(hot.ordinal());
            String line=(hot.rare()?"":"每级 ")+hot.detail;
            var recipes=new ArrayList<String>();
            if(hot.rare())recipes.add("进化 · "+hot.requires());
            else for(Card candidate:ALL){
                if(candidate.requires().contains(hot.title)&&d.ranks().get(candidate.ordinal())==0)
                    recipes.add(candidate.requires()+" → "+candidate.title);
            }
            int span=min(w-12,max(152,width(line)+14));
            int a=min(w-6-span,px+13),height=32+12*recipes.size(),b=min(py-8,g.m_280206_()-height-4);
            frame(g,a,b,span,height,DEEP,tint(hot));
            label(g,a+7,b+6,hot.title+"  ·  "+hot.group()+"  "+rank+"/"+hot.cap,tint(hot));
            label(g,a+7,b+18,fit(line,span-14),WHITE);
            for(int j=0;j<recipes.size();j++)label(g,a+7,b+30+j*12,fit(recipes.get(j),span-14),GOLD);
        }
    }
    private static void passiveTip(GuiGraphics g,int w,Frame f,Water d){
        var stats=f.stats();
        Weapon type=stats.weapon();
        if(stats.interval()==0)return;
        String action=trait(type);
        if(d.ranks().get(Card.TEMPEST.ordinal())>0){
            if(type==Weapon.AXE)action="每击劈向敌群";
            if(type==Weapon.SWORD||type==Weapon.FIST)action=action.replace("3","2");
        }
        if(type==Weapon.SPELL&&d.ranks().get(Card.CHORUS.ordinal())>0)action=action.replace("3","2");
        int x=156,y=32,span=min(w-x-5,136);
        if(span<85)return;
        frame(g,x,y,span,45,DEEP,hue(type));
        int arcane=Blessings.arcaneRanks(d.ranks());
        String heading=role(type)+" · "+(type==Weapon.SPELL?Blessings.form(arcane).title:passive(type));
        center(g,x+span/2,y+6,fit(heading,span-8),hue(type));
        center(g,x+span/2,y+19,fit(action,span-8),WHITE);
        center(g,x+span/2,y+32,fit(type==Weapon.SPELL?Blessings.form(arcane).progress(arcane):"距离 "+stats.distance()+" 格",span-8),DIM);
    }
    private static void tile(GuiGraphics g,int x,int y,int w,int height,int i,int hue,boolean hot){
        frame(g,x+1,y+2,w,height,0xb507101a,0x7307111c);
        frame(g,x,y,w,height,hot?SEA:DEEP,hot?WHITE:EDGE);
        box(g,x+3,y+1,w-6,1,hue);
        box(g,x+2,y+2,w-4,16,(hue&0xffffff)|(hot?0x27000000:0x13000000));
        frame(g,x+5,y+4,13,12,DEEP,hot?WHITE:EDGE);
        center(g,x+11,y+6,""+(i+1),hot?WHITE:hue);
        if(hot)box(g,x+6,y+height-2,w-12,1,hue);
    }
    static int hue(Weapon w){
        return switch(w){case BOW->0xff7de6af;case SPELL->0xffc6aeff;case AXE->0xffff9977;default->GOLD;};
    }
    static String role(Weapon w){
        return switch(w){case BOW->"游侠";case SPELL->"法师";case AXE->"重斧";case SWORD->"剑士";default->"徒手";};
    }
    static String passive(Weapon w){
        return switch(w){case BOW->"猎手本能";case SPELL->"魔力共鸣";case AXE->"崩山";default->"剑势";};
    }
    static String trait(Weapon w){
        return switch(w){
            case BOW->"7格起增伤20%";
            case SPELL->"每3发触发共鸣";
            case AXE->"每2击劈向敌群";
            case FIST->"每3击释放气浪";
            default->"每3击释放剑气";
        };
    }
    static String element(Skill s){
        return switch(s){case FIRE->"火焰";case ICE->"寒冰";case LIGHTNING->"雷电";default->"奥术";};
    }
    private static String inherit(Rack r){
        var c=r.choice();
        return switch(c.weapon()){
            case SPELL->r.book.slots()==0?"追踪飞弹":element(r.book.affinity())+" · "+r.book.slots()+"槽";
            case BOW->{
                int power=EnchantmentHelper.m_44843_(Enchantments.f_44988_,c.icon());
                yield power>0?"力量 "+power+" · 无限箭":"游走 · 无限箭";
            }
            case FIST->"近身减伤12%";
            default->"继承武器攻速";
        };
    }
    private static String hint(Rack r){
        if(r.choice().loan())return "仅本局生效 · 追踪飞弹 · 奥术共鸣";
        return switch(r.choice().weapon()){
            case SPELL->"追踪飞弹 · "+element(r.book.affinity())+"共鸣 · 书内法术加成 +"+r.book.bonus()+"%";
            case BOW->"自动拉开距离 · 继承力量、冲击和火矢";
            case AXE->"追击密集敌群 · 近战减伤 12%";
            case SWORD->"贴身连击 · 近战减伤 12%";
            default->"空手出战 · 使用近战祝福";
        };
    }
    // A HUD-only grimoire, never an inventory item.
    static void basicBook(GuiGraphics g,int x,int y){
        box(g,x+1,y+3,14,12,0xff192441);
        box(g,x+2,y+2,12,12,0xfff8d490);
        box(g,x+2,y+1,12,11,0xff453890);
        box(g,x+3,y+1,2,11,0xff897aea);
        box(g,x+6,y+5,7,3,0xff68cbea);
        box(g,x+8,y+3,3,7,0xff68cbea);
        box(g,x+8,y+5,3,3,0xfff1fffe);
        box(g,x+5,y+12,2,4,0xffd27155);
    }
    private static void equipment(GuiGraphics g,Deck deck,int i,boolean hot,int turn){
        Rack rack=racks.get(i);
        var choice=rack.choice();
        var item=choice.icon();var weapon=choice.weapon();
        int x=deck.left(i),y=deck.top,w=deck.width(),cx=x+w/2,tone=hue(weapon);
        tile(g,x,y,w,deck.height,i,tone,hot);
        center(g,cx,y+6,role(weapon),tone);
        if(rack.multiple()){
            String number=(rack.index+1)+"/"+rack.items.size();
            if(width(number)>w/2-14)number=""+(rack.index+1);
            label(g,x+w-5-width(number),y+6,number,DIM);
            for(int dir=-1;dir<=1;dir+=2){
                int a=deck.arrow(i,dir);
                frame(g,a,y+21,18,18,turn==dir?SEA:DEEP,turn==dir?WHITE:i==focus?tone:EDGE);
                center(g,a+9,y+26,dir<0?"←":"→",turn==dir?WHITE:tone);
            }
        }
        // Stepped, softly coloured backing for transparent item models.
        int rgb=tone&0xffffff;
        box(g,cx-15,y+20,30,21,rgb|0x0d000000);
        box(g,cx-12,y+19,24,23,rgb|0x14000000);
        box(g,cx-9,y+21,18,19,rgb|0x15000000);
        if(choice.loan())basicBook(g,cx-8,y+22);
        else if(item.m_41619_())icon(g,28,cx-8,y+22,16);
        else g.m_280480_(item,cx-8,y+22);
        var name=item.m_41619_()?null:item.m_41786_();
        center(g,cx,y+45,fit(choice.loan()?"基础法术书":name==null?weapon.title:name.getString(),w-8),WHITE);
        box(g,x+8,y+58,w-16,1,EDGE);
        box(g,cx-2,y+57,4,3,tone);
        center(g,cx,y+65,passive(weapon),tone);
        center(g,cx,y+78,fit(trait(weapon),w-6),WHITE);
        box(g,x+5,y+91,w-10,16,rgb|0x10000000);
        center(g,cx,y+95,fit(inherit(rack),w-8),DIM);
    }
    static void detail(GuiGraphics g,int cx,int y,int limit,String text){
        if(width(text)<=limit){center(g,cx,y+7,text,WHITE);return;}
        int split=-1,score=Integer.MAX_VALUE;
        for(int n=1;n<text.length();n++){
            if(Character.isLowSurrogate(text.charAt(n)))continue;
            int left=width(text.substring(0,n).trim()),right=width(text.substring(n).trim());
            if(max(left,right)>limit)continue;
            int cost=abs(left-right)+(text.charAt(n)=='·'||text.charAt(n-1)=='，'?0:24);
            if(cost<score){split=n;score=cost;}
        }
        if(split<0)split=text.offsetByCodePoints(0,text.codePointCount(0,text.length())/2);
        center(g,cx,y,fit(text.substring(0,split).trim(),limit),WHITE);
        center(g,cx,y+12,fit(text.substring(split).replace("·","").trim(),limit),WHITE);
    }
    private static List<Resonance> unlocks(Water d,Card card){
        var result=new ArrayList<Resonance>();
        for(var link:PAIRS)if(link.unlocks(d.ranks(),card))result.add(link);
        return result;
    }
    private static void blessing(GuiGraphics g,Card c,Water d,int x,int y,int w,int i,boolean hot,List<Resonance> links){
        int hue=tint(c),cx=x+w/2,rank=d.ranks().get(c.ordinal()),after=rank+c.gain(rank,d.premium());
        tile(g,x,y,w,CARD_H,i,hue,hot);
        icon(g,c.icon,cx-11,y+6,22);
        label(g,x+w-5-width(c.group()),y+6,c.group(),hue);
        center(g,cx,y+31,fit(c.title+"  "+(c.rare()?"进化":rank+" → "+after),w-6),hue);
        box(g,x+8,y+43,w-16,1,EDGE);
        detail(g,cx,y+49,w-8,c.detail);
        if(!links.isEmpty()){
            String message=links.size()==1?"激活 "+links.get(0).title:"激活 "+links.size()+" 组共鸣";
            center(g,cx,y+72,fit(message,w-6),MINT);
        }
        if(!c.requires().isEmpty())center(g,cx,y+(links.isEmpty()?79:84),fit(c.requires(),w-6),GOLD);
        else for(int n=0;n<c.cap;n++)
            box(g,cx-6*c.cap+12*n+1,y+(links.isEmpty()?82:86),10,3,n<rank?hue:n<after?WHITE:EDGE);
    }
    private static boolean packed(){
        var p=Minecraft.m_91087_().f_91074_;
        if(p==null)return false;
        var bag=p.m_150109_();
        for(int i=0;i<36;i++)if(bag.m_8020_(i).m_41619_())return false;
        return true;
    }
    private static void draftHeader(GuiGraphics g,Deck deck,Water d,int hot,List<List<Resonance>> links){
        int n=Blessings.arcaneRanks(d.ranks());
        String title=d.premium()?"潮汐祝福 · 至多升两级":"选择祝福";
        String next="";
        if(n>0||d.cards().stream().anyMatch(Card::arcane)){
            var form=Blessings.form(n);
            next=form==Blessings.Form.CASCADE?form.title+" · 已觉醒":form.progress(n);
            if(hot>=0){
                Card c=d.cards().get(hot);
                if(c.arcane()){
                    int after=n+c.gain(d.ranks().get(c.ordinal()),d.premium());
                    var upgraded=Blessings.form(after);
                    if(form!=upgraded)next="选中觉醒 → "+upgraded.title;
                    else if(form!=Blessings.Form.CASCADE)next=form.progress(after);
                }
            }
        }
        // Keep the hand and its click targets fixed. At 180px tall the
        // reserved receipt ends at y=19 and this header starts at y=20.
        String note="";
        if(g.m_280206_()>=180&&links.stream().anyMatch(l->!l.isEmpty())){
            var picked=hot<0?List.<Resonance>of():links.get(hot);
            if(picked.isEmpty())note="集齐两张祝福，自动激活共鸣";
            else if(picked.size()==1)note=picked.get(0).title+" · "+picked.get(0).detail;
            else note="同时激活 "+String.join("、",picked.stream().map(l->l.title).toList());
            note=fit(note,g.m_280182_()-24);
        }
        int tw=width(title)+20,pw=next.isEmpty()?0:width(next)+22;
        int a=deck.center-(tw+pw)/2,y=deck.top-(note.isEmpty()?24:34);
        int span=max(tw+pw,width(note)+16);
        frame(g,deck.center-span/2,y,span,note.isEmpty()?19:30,DEEP,EDGE);
        if(!note.isEmpty())center(g,deck.center,y+18,note,MINT);
        center(g,a+tw/2,y+6,title,d.premium()?GOLD:MINT);
        if(pw>0){
            box(g,a+tw,y+4,1,11,EDGE);
            center(g,a+tw+pw/2,y+6,next,next.startsWith("选中")?GOLD:0xffd2bdff);
        }
    }
    private static void draftFooter(GuiGraphics g,Frame f,Deck deck,Water d,int px,int py){
        int x=deck.center-deck.bar()/2,y=deck.footer(),r=deck.refreshLeft();
        frame(g,x,y,r-x-4,21,DEEP,EDGE);
        PickupHud.coin(g,x+11,y+10,.22,255);
        label(g,x+21,y+7,""+f.coins(),GOLD);
        box(g,x+48,y+5,1,11,EDGE);
        boolean hover=deck.refreshHit(px,py),enabled=affordable(f,d);
        String hint=deck.size==3?"1 / 2 / 3  选牌":deck.size==2?"1 / 2  选牌":"1  选牌";
        if(hover)hint=d.refreshPrice()==0?"没有新候选":enabled?"保留品质换牌":"还差 "+(d.refreshPrice()-f.coins())+" 金币";
        center(g,(x+48+r-4)/2,y+7,fit(hint,r-x-59),hover?WHITE:DIM);
        int ink=enabled?hover?WHITE:GOLD:DIM;
        frame(g,r,y,98,21,enabled?hover?0xff745020:0xff49351f:DEEP,enabled?ink:EDGE);
        frame(g,r+5,y+4,14,13,DEEP,enabled?GOLD:EDGE);
        center(g,r+12,y+7,VaultKeys.REROLL_NAME,ink);
        String line=d.refreshPrice()==0?"无可刷新":"刷新  "+d.refreshPrice()+" 金";
        center(g,r+57,y+7,line,ink);
    }
    private static void deal(GuiGraphics g,int w,int h,Frame f,Water d,int px,int py){
        var deck=new Deck(w,h,d);
        boolean equip=d.offer()<0;
        int hot=deck.hover(px,py),cx=w/2,y=deck.top;
        if(deck.size==0){
            frame(g,cx-109,y+10,218,60,DEEP,EDGE);
            center(g,cx,y+20,"请装备法术书",GOLD);
            center(g,cx,y+35,"使用佩戴的法术书请预留一个空位",WHITE);
            center(g,cx,y+49,"/ember leave 离开地牢",DIM);
            return;
        }
        if(equip&&(mouseX!=px||mouseY!=py)){
            mouseX=px;mouseY=py;
            if(hot>=0&&racks.get(hot).multiple())focus=hot;
        }
        List<List<Resonance>> links=equip?List.of():d.cards().stream().map(c->unlocks(d,c)).toList();
        if(equip){
            frame(g,cx-68,y-24,136,18,DEEP,EDGE);
            center(g,cx,y-19,"法术书觉醒",MINT);
        }else draftHeader(g,deck,d,hot,links);
        for(int i=0;i<deck.size;i++){
            if(equip)equipment(g,deck,i,i==hot,deck.turn(i,px,py));
            else blessing(g,d.cards().get(i),d,deck.left(i),y,deck.width(),i,i==hot,links.get(i));
        }
        if(!equip){draftFooter(g,f,deck,d,px,py);return;}
        String note;
        if(hot>=0)note=hint(racks.get(hot));
        else if(racks.get(0).choice().loan())note="基础法术书仅本局生效";
        else if(packed())note="佩戴的法术书需要背包留一格";
        else if(racks.stream().anyMatch(Rack::multiple))note="← → 切换同类  ·  悬停图标查看属性";
        else note="悬停图标查看属性";
        String keys=deck.size==1?"1":deck.size==2?"1 / 2":"1 / 2 / 3";
        String footer=hot>=0?note:keys+" 或点击选择  ·  "+note;
        if(width(footer)>w-24&&hot<0)footer="点击选择 · "+note;
        footer=fit(footer,w-24);
        int span=width(footer)+18;
        frame(g,cx-span/2,y+deck.height+5,span,17,DEEP,EDGE);
        center(g,cx,y+deck.height+10,footer,DIM);
        if(hot>=0&&hit(px,py,deck.left(hot)+deck.width()/2-10,y+20,20,20)){
            var stack=racks.get(hot).choice().icon();
            if(!stack.m_41619_())g.m_280153_(Minecraft.m_91087_().f_91062_,stack,px,py);
        }
    }
    static void render(GuiGraphics g,int w,int h,Frame f){
        var d=current(f);
        if(d==null)return;
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        boolean complete=f.phase()==Journey.Phase.COMPLETE.ordinal();
        if(d.offer()!=0)box(g,0,0,w,h,0x78040d19);
        if(d.offer()==0||d.offer()>0&&h>=224)status(g,f,d);
        if(complete){
            frame(g,w/2-111,h-53,222,45,DEEP,GOLD);
            center(g,w/2,h-44,"沉月水城 · 通关",GOLD);
            center(g,w/2,h-27,"挑战完成 · 等待结算",WHITE);
        }else if(d.offer()!=0)deal(g,w,h,f,d,x,y);
        else{if(f.endless()==0)wallet(g,w,f);mode(g,w,f,x,y);}
        if(d.offer()>0)Harvest.deal(g);
        if(d.offer()==0){
            blessings(g,w,d,x,y);
            if(!complete&&hit(x,y,7,7,146,42))passiveTip(g,w,f,d);
        }
    }
}
