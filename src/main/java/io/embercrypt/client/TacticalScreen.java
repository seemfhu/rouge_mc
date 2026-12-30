package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import io.embercrypt.Tactics.Sheet;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.Water;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/** An ordinary, non-pausing Screen. No menu slots, copied inventory or client authority. */
public final class TacticalScreen extends Screen {
    private static final int NIGHT=0xff091626,BASE=0xff102337,EDGE=0xff385871,SEA=0xff194152,
        LIGHT=0xff96d9ff,WARN=0xffff9587,VIOLET=0xffc6b0ff;
    private static final String[] TABS={"装备","祝福","进化","共鸣"},SLOTS={"头","胸","腿","靴","副"};
    private static final Card[] CARDS=Card.values();
    private static final List<Integer> EMPTY_RANKS=java.util.Collections.nCopies(CARDS.length,0);
    private final Sheet data;
    private final Frame won;
    private final boolean book;
    private final List<List<Integer>> groups=new ArrayList<>();
    private final List<Hit> hits=new ArrayList<>();
    private final int[] indices=new int[3];
    private record Hit(int x,int y,int w,int h,Runnable click){
        boolean at(double a,double b){return a>=x&&b>=y&&a<x+w&&b<y+h;}
    }
    private int selected,tab,offset,row,total,visible,charmStart,charmPage=1,px,py;
    private boolean done,leaving;
    private ItemStack hover;
    private Weapon.BookView view;
    private ItemStack lastBook;

    public static void open(Sheet sheet){Minecraft.m_91087_().m_91152_(new TacticalScreen(sheet,null));}
    public static void victory(Frame frame){Minecraft.m_91087_().m_91152_(new TacticalScreen(null,frame));}
    private static int family(Weapon type){
        return switch(type){case BOW->1;case SPELL->2;default->0;};
    }
    TacticalScreen(Sheet s,Frame win){
        super(Component.m_237113_(win!=null?"沉月水城 · 通关":s.mode()>=Tactics.WON?"挑战成功":s.mode()==Tactics.FALLEN?"挑战结束":s.mode()==Tactics.BOOK?"本局构筑":"出征准备"));
        data=s;won=win;book=s!=null&&s.mode()==Tactics.BOOK;
        if(data==null)return;
        // An old lock may still be inspected. Only a book can start a new dive.
        for(int i=0;i<data.choices().size();i++){
            if(!book&&data.choices().get(i).weapon()!=Weapon.SPELL)continue;
            int key=family(data.choices().get(i).weapon());
            List<Integer> target=null;
            for(var group:groups)if(family(data.choices().get(group.get(0)).weapon())==key)target=group;
            if(target==null){target=new ArrayList<>();groups.add(target);}
            target.add(i);
        }
    }
    private boolean fallen(){return data!=null&&data.mode()==Tactics.FALLEN;}
    private boolean receipt(){return data!=null&&(data.mode()==Tactics.WON||data.mode()==Tactics.END_WIN);}
    boolean inspecting(){return book;}
    public boolean validFor(Frame f,boolean inside){
        if(fallen()||receipt())return !inside;
        if(won==null&&data.mode()==Tactics.PREP)return !inside;
        if(!inside||f==null||f.origin()!=(won==null?data.origin():won.origin()))return false;
        boolean complete=f.phase()==Journey.Phase.COMPLETE.ordinal();
        return book?f.offer()==0&&!complete:complete&&f.endless()==0;
    }
    @Override public boolean m_7043_(){return false;}
    private boolean flag(int bit){return data!=null&&(data.flags()&bit)!=0;}
    private int index(int i){return groups.get(i).get(indices[i]);}
    private Loadout.Choice item(int i){return data.choices().get(index(i));}
    private void turn(int i,int by){
        if(i>=groups.size())return;
        selected=i;indices[i]=floorMod(indices[i]+by,groups.get(i).size());
    }
    private void close(){
        done=true;
        if(Minecraft.m_91087_().f_91080_==this)Minecraft.m_91087_().m_91152_(null);
    }
    private void act(int key,int token,int value){
        if(done)return;
        close();VaultNet.decide(key,token,value);
    }
    private void confirm(){
        if(!groups.isEmpty()&&!book)act(Tactics.CONFIRM,data.token(),item(selected).id());
    }
    @Override public void m_7379_(){
        if(done||won!=null)return;
        if(book||fallen()||receipt())close();else act(Tactics.CANCEL,data.token(),0);
    }
    private void leave(){
        if(leaving)act(Tactics.LEAVE,data.origin(),0);
        else leaving=true;
    }
    private void tab(int n){tab=floorMod(n,TABS.length);offset=row=0;leaving=false;}
    private void browse(int amount){
        if(tab==0){
            if(data.charms().size()>charmPage)
                charmStart=floorMod(charmStart/charmPage+amount,(data.charms().size()+charmPage-1)/charmPage)*charmPage;
        }else if(total>0){
            row=floorMod(row+amount,total);offset=row/max(1,visible)*max(1,visible);
        }
    }
    @Override public boolean m_7933_(int key,int scan,int modifiers){
        if(done)return true;
        if(fallen()||receipt()){
            if(key==49)act(Tactics.REENTER,data.origin(),0);
            if(key==50||key==256)close();
            return true;
        }
        if(won!=null){
            if(key==49)act(Tactics.ENDLESS,won.origin(),0);
            if(key==50)act(Tactics.LEAVE,won.origin(),0);
            return true;
        }
        if(key==256){if(leaving)leaving=false;else m_7379_();return true;}
        if(book){
            if(Minecraft.m_91087_().f_91066_.f_92092_.m_90832_(key,scan))close();
            else if(key>=49&&key<49+TABS.length)tab(key-49);
            else if(key==262||key==263||key==258)tab(tab+(key==263?-1:1));
            else if(key==264||key==265)browse(key==264?1:-1);
            else if(leaving&&key==257)leave();
        }else if(key==257||key==335)confirm();
        else if(!groups.isEmpty()){
            if(key>=49&&key<=51&&key-49<groups.size())selected=key-49;
            else if(key==264||key==265||key==258)selected=floorMod(selected+(key==265?-1:1),groups.size());
            else if(key==262||key==263)turn(selected,key==262?1:-1);
        }
        return true;
    }
    @Override public boolean m_6375_(double x,double y,int button){
        if(!done&&button==0)for(Hit hit:hits)if(hit.at(x,y)){hit.click.run();break;}
        return true;
    }
    @Override public boolean m_6050_(double x,double y,double delta){
        if(!done&&won==null&&delta!=0)browse(delta<0?1:-1);
        return true;
    }
    private boolean hit(int x,int y,int w,int h,Runnable click){
        var area=new Hit(x,y,w,h,click);hits.add(area);
        return area.at(px,py);
    }
    private void button(GuiGraphics g,int x,int y,int w,int h,String text,int tone,boolean primary,Runnable click){
        boolean hot=hit(x,y,w,h,click);
        frame(g,x,y,w,h,hot?SEA:primary?0xff153747:BASE,hot?WHITE:primary?tone:EDGE);
        if(primary)box(g,x+4,y+h-2,w-8,1,(tone&0xffffff)|0x44000000);
        center(g,x+w/2,y+(h-8)/2,fit(text,w-4),hot?WHITE:tone);
    }
    private void iconSlot(GuiGraphics g,ItemStack stack,int x,int y,String empty,int tone){
        boolean show=!stack.m_41619_(),hot=show&&px>=x&&py>=y&&px<x+18&&py<y+18;
        frame(g,x,y,18,18,hot?SEA:NIGHT,hot?WHITE:tone);
        if(show){
            g.m_280480_(stack,x+1,y+1);
            if(hot)hover=stack;
            int max=stack.m_41776_();
            if(max>0&&stack.m_41773_()>0)box(g,x+2,y+16,max(1,round(14f*(max-stack.m_41773_())/max)),1,
                stack.m_41773_()>=max*.8?WARN:MINT);
        }else if(!empty.isEmpty())center(g,x+9,y+5,empty,DIM);
    }
    private void avatar(GuiGraphics g,int x,int y,int w,int h){
        frame(g,x,y,w,h,BASE,EDGE);
        int step=(h-4)/4;
        for(int i=0;i<4;i++)iconSlot(g,data.gear().get(i),x+3,y+2+i*step+(step-18)/2,SLOTS[i],EDGE);
        int cx=x+(w+22)/2,feet=y+h-26;
        int size=min((w-23)/2,(h-30)/2);
        for(int i=0;i<6;i++)box(g,cx-size/2-i,feet-size-i*2,size+2*i,size+i*2,0x0e44a8b5);
        box(g,cx-size+1,feet,2*size-2,1,0xff4e9bab);
        var p=Minecraft.m_91087_().f_91074_;
        if(p!=null)InventoryScreen.m_274545_(g,cx,feet,size,(cx-px)*.14f,(feet-size-py)*.13f,p);
        int side=x+w-21;
        if(w>=71)label(g,side-22,y+h-16,"副手",DIM);
        iconSlot(g,data.gear().get(4),side,y+h-21,SLOTS[4],EDGE);
    }
    private void trinkets(GuiGraphics g,int x,int y,int w){
        frame(g,x,y,w,22,BASE,EDGE);
        label(g,x+7,y+7,"饰品",VIOLET);
        int size=data.charms().size();
        if(size==0){label(g,x+37,y+7,"未佩戴",DIM);return;}
        boolean paged=size>(w-39)/20;
        charmPage=max(1,(w-(paged?125:39))/20);
        charmStart=min(charmStart/charmPage,(size-1)/charmPage)*charmPage;
        for(int i=0;i<charmPage&&i+charmStart<size;i++)
            iconSlot(g,data.charms().get(charmStart+i),x+35+i*20,y+2,"",EDGE);
        if(paged){
            button(g,x+w-82,y+2,18,18,"←",MINT,false,()->browse(-1));
            center(g,x+w-43,y+7,(1+charmStart/charmPage)+"/"+(1+(size-1)/charmPage),DIM);
            button(g,x+w-21,y+2,18,18,"→",MINT,false,()->browse(1));
        }
    }
    private static String number(int n){
        if(n%100==0)return Integer.toString(n/100);
        return Double.toString(n/100.0);
    }
    private void stats(GuiGraphics g,int x,int y,int w,int h){
        frame(g,x,y,w,h,BASE,EDGE);
        if(groups.isEmpty()||index(selected)>=data.stats().size()){
            center(g,x+w/2,y+h/2-4,"暂无属性",DIM);return;
        }
        var s=data.stats().get(index(selected));
        String[] titles={"生命","护甲","单击","攻速","暴击","爆伤","法强"};
        int[] values={s.life(),s.armor(),s.attack(),s.speed(),s.crit(),s.multiplier(),s.power()};
        int top=h>=109?19:3;
        if(top>3)center(g,x+w/2,y+6,book?"本局属性":"预计属性",MINT);
        for(int i=0;i<titles.length;i++){
            int step=(h-top-2)/7,k=y+top+(h-top-2)*i/7+(step-8)/2;
            if(i%2==0)box(g,x+2,k-1,w-4,10,0xff142d43);
            label(g,x+5,k,titles[i],DIM);
            String value=number(values[i])+(i>=4?"%":i==3&&w>=86?"/秒":"");
            if(width(value)>w-30)value=Math.round(values[i]/100f)+(i>=4?"%":"");
            label(g,x+w-5-width(value),k,value,i==2||i==3?GOLD:i==6?VIOLET:WHITE);
        }
    }
    private String affinity(ItemStack stack){
        if(stack!=lastBook){lastBook=stack;view=Weapon.book(stack);}
        return element(view.affinity())+"共鸣";
    }
    private void option(GuiGraphics g,int x,int y,int w,int h,int i){
        var c=item(i);var weapon=c.weapon();var stack=c.icon();
        int tone=hue(weapon),n=groups.get(i).size();
        boolean multi=n>1,active=selected==i;
        int edge=x+w-4,mid=y+h/2;
        boolean hot=px>=x&&px<x+w&&py>=y&&py<y+h;
        frame(g,x,y,w,h,active?SEA:hot?0xff193348:BASE,active?tone:hot?WHITE:EDGE);
        if(active)box(g,x+1,y+3,2,h-6,tone);
        int iconX=x+(w>=154&&!book?19:5);
        if(iconX>x+5)label(g,x+7,mid-4,""+(i+1),tone);
        iconSlot(g,stack,iconX,mid-9,weapon==Weapon.FIST?"拳":"",tone);
        if(c.loan())basicBook(g,iconX+1,mid-8);
        var name=stack.m_41619_()?null:stack.m_41786_();
        String title=name==null?weapon.title:name.getString();
        if(multi){
            int by=mid-9;
            if(w>=143&&h>=34){
                by=y+h-20;center(g,edge-18,y+5,(indices[i]+1)+"/"+n,DIM);
            }
            button(g,edge-37,by,18,18,"←",tone,false,()->turn(i,-1));
            button(g,edge-18,by,18,18,"→",tone,false,()->turn(i,1));
            edge-=40;
        }
        int a=iconX+22,limit=edge-a;
        String prefix=role(weapon)+" · ";
        if(limit<width(prefix)+20)prefix="";
        label(g,a,mid-10,fit(c.loan()?"基础法术书":prefix.isEmpty()?role(weapon):prefix+title,limit),tone);
        String perk=c.loan()?"仅本局生效":weapon==Weapon.SPELL?affinity(stack):trait(weapon);
        if(!book&&weapon==Weapon.SPELL&&!c.loan()){
            String attack="奥术飞弹 · "+perk;
            if(width(attack)<=limit)perk=attack;
        }
        if(width(perk)>limit)perk=c.loan()?"局内借用":passive(weapon);
        label(g,a,mid+2,fit(perk,limit),WHITE);
        if(!book)hit(x,y,w,h,()->selected=i);
    }
    private void gear(GuiGraphics g,int x,int y,int w,int h){
        int left=max(56,w*23/100),right=max(72,w*25/100),a=x+left+4,mid=w-left-right-8;
        avatar(g,x,y,left,h);
        stats(g,x+w-right,y,right,h);
        if(book&&groups.isEmpty()){
            frame(g,a,y,mid,h,BASE,EDGE);
            center(g,a+mid/2,y+h/2-4,"装备已移除",DIM);
        }else if(book){
            int header=max(28,h/3);
            option(g,a,y,mid,header,0);
            var weapon=item(0).weapon();
            var f=VaultNet.frame();int cx=a+mid/2,top=y+header+3;
            frame(g,a,top,mid,h-header-3,BASE,EDGE);
            int n=0;
            if(weapon==Weapon.SPELL)for(Card c:CARDS)if(c.arcane())n+=rank(c);
            var form=Blessings.form(n);
            boolean mage=weapon==Weapon.SPELL;
            center(g,cx,top+7,mage?form.title:passive(weapon),hue(weapon));
            String effect=trait(weapon);
            if((weapon==Weapon.SPELL&&rank(Card.CHORUS)>0)||(family(weapon)==0&&rank(Card.TEMPEST)>0))
                effect=weapon==Weapon.AXE?"每击劈向敌群":effect.replace("3","2");
            center(g,cx,top+21,fit(effect,mid-6),WHITE);
            if(mage){
                center(g,cx,top+35,fit(form.progress(n),mid-6),MINT);
                if(h>115)center(g,cx,top+53,fit(switch(form){
                    case MISSILE -> "追踪敌人 · 14 格";
                    case ARROW -> "贯穿 · 主弹威力 +15%";
                    case CASCADE -> "主彗星与两颗落星溅射";
                },mid-6),VIOLET);
            }else{
                if(f!=null)center(g,cx,top+35,fit("距离 "+f.stats().distance()+" 格",mid-6),DIM);
                if(h>115)center(g,cx,top+53,"装备已锁定",MINT);
            }
        }else{
            int step=(h+3)/3;
            if(!groups.isEmpty())option(g,a,y,mid,step-3,0);
            else{
                frame(g,a,y,mid,step-3,BASE,EDGE);
                center(g,a+mid/2,y+(step-12)/2,"没有可用法术书",GOLD);
            }
            for(int i=1;i<=2;i++){
                int top=y+i*step;
                frame(g,a,top,mid,step-3,NIGHT,0xff253e55);
                String kind=i==1?"剑与斧":"弓";
                center(g,a+mid/2,top+(step-11)/2,fit(kind+"  ·  敬请期待",mid-5),DIM);
            }
        }
        trinkets(g,x,y+h+4,w);
    }
    private List<Integer> ranks(){
        Water water=VaultNet.water();
        return water!=null&&water.origin()==(won!=null?won.origin():data.origin())?
            water.ranks():EMPTY_RANKS;
    }
    private int rank(Card c){return ranks().get(c.ordinal());}
    private boolean available(Card c){
        if(c.group().equals("通用"))return true;
        if(groups.isEmpty())return false;
        return c.group().equals(switch(family(item(0).weapon())){
            case 1->"弓术";case 2->"奥术";default->"近战";
        });
    }
    // A recipe is available for a future draft, not automatically granted.
    private String missing(Card recipe){
        var need=new ArrayList<String>();
        for(String part:recipe.requires().split("＋")){
            String[] fields=part.split(" ");
            int amount=fields.length==1?1:Integer.parseInt(fields[1]);
            for(Card c:CARDS)if(c.title.equals(fields[0])&&rank(c)<amount)
                need.add(c.title+(amount>1?" "+rank(c)+"/"+amount:""));
        }
        return String.join(" · ",need);
    }
    private String state(Card recipe){
        return rank(recipe)>0?"已激活":missing(recipe).isEmpty()?"可进化":"未解锁";
    }
    private String effect(Card c){
        int n=rank(c);
        if(n<1||c.rare())return c.detail;
        return switch(c){
            case CHANCE->"暴击率 +"+8*n+"%";
            case CRIT->"暴击伤害 +"+25*n+"%";
            case POWER->"全伤害 +"+12*n+"%";
            case HEART->"生命上限 +"+4*n;
            case MEND->"击杀回复 "+n+" 点生命";
            case HASTE->"攻击间隔缩短 "+8*n+"%";
            case SPARK->"每 "+(rank(Card.STORM)>0?2:3)+" 击落雷 "+3*n+" 点";
            case RING->"每 "+(rank(Card.TIDE)>0?2:4)+" 击冲击波，范围伤害 "+4*n+" 点";
            case SWEEP->"近身横扫 "+3*n+" 点，独敌返 "+n+" 点";
            case HEAVY->"剑气或斧劈主目标 +"+5*n;
            case PARRY->"近战预警减伤 +"+6*n+"%";
            case DRAW->"箭矢基础威力 +"+15*n+"%";
            case SPLIT->"每轮追加 "+n+" 支追击箭";
            case VOLLEY->(rank(Card.SALVO)>0?"每轮":"每 2 轮")+"加射 "+n+" 箭";
            case STAR->"法术基础威力 +"+2*n;
            case BOUNCE->"主弹多弹射 "+n+" 次";
            case DOUBLE->"偶数发副弹威力 +"+25*n+"%";
            case EDGE->"剑气与斧劈范围 +"+n+" 格";
            case LEECH->"每 3 击回复 "+n+" 点生命";
            case FURY->"半血以下近战增伤 "+18*n+"%";
            case RIPOSTE->"预警命中时反击 "+4*n+" 点";
            case SUNDER->"重击使敌易伤 +"+8*n+"% 3 秒";
            case REAP->"敌血低于三成增伤 "+16*n+"%";
            case PIERCE->"箭穿透 +"+n+"，主箭增伤 "+6*n+"%";
            case SIGHT->"远距主箭伤害 +"+15*n+"%";
            case MARK->"连续射中同一敌人增伤 "+12*n+"%";
            case BLAST->"主箭命中爆炸 "+(3*n+2*rank(Card.FRAG))+" 点";
            case CHARGE->"每 "+(rank(Card.SNIPER)>0?2:3)+" 轮主箭威力 +"+40*n+"%";
            case EMBER->"火焰箭灼烧 2 次，每次 +"+2*n;
            case RIME->"共鸣冰锥 "+3*n+" 点并减速";
            case CHAIN->"共鸣闪电连锁 +"+n+" 目标";
            case ORBIT->"共鸣额外发射 "+n+" 颗星弹";
            default->c.detail;
        };
    }
    // Both lists page by the same keyboard, wheel and button controls. Only
    // recipes for the equipped family can be completed in this run.
    private int progress(Resonance link){
        if(link.active(ranks()))return 2;
        return rank(link.first)>0||rank(link.second)>0?1:0;
    }
    private List<Resonance> links(){
        var links=new ArrayList<Resonance>();
        for(Resonance link:Resonance.values())if(available(link.first)&&available(link.second))links.add(link);
        links.sort((a,b)->Integer.compare(progress(b),progress(a)));
        return links;
    }
    private void pair(GuiGraphics g,Resonance link,int x,int y,int w,int h){
        int cx=x+w/2,size=h>=135?26:18,gap=min(w/4,36),top=y+size+11;
        boolean active=link.active(ranks());
        int tone=active?MINT:VIOLET;
        frame(g,x,y,w,h,BASE,EDGE);
        box(g,x+3,y+1,w-6,1,tone);
        for(int sign=-1;sign<=1;sign+=2){
            Card part=sign<0?link.first:link.second;
            int mid=cx+gap*sign;
            frame(g,mid-size/2-1,y+6,size+2,size+2,NIGHT,rank(part)>0?MINT:EDGE);
            icon(g,part.icon,mid-size/2,y+7,size);
            center(g,mid,top,part.title,rank(part)>0?MINT:DIM);
        }
        center(g,cx,y+size/2+3,"＋",tone);
        center(g,cx,top+15,link.title,tone);
        detail(g,cx,top+29,w-8,link.detail);
        if(link==Resonance.STEAM||link==Resonance.OVERLOAD||link==Resonance.WHITEOUT)
            center(g,cx,y+h-29,fit("0.6 秒内命中 · 冷却 1 秒",w-8),LIGHT);
        String missing=rank(link.first)>0?link.second.title:link.first.title;
        String note=active?"已激活 · 自动生效":progress(link)==1?"再选「"+missing+"」激活":"两张各 1 级自动激活";
        center(g,cx,y+h-17,fit(note,w-8),active?MINT:GOLD);
    }
    private void cards(GuiGraphics g,int x,int y,int w,int h){
        boolean evolution=tab==2,resonance=tab==3;
        var list=new ArrayList<Card>();
        var pairs=resonance?links():List.<Resonance>of();
        if(!resonance)for(Card c:CARDS)if(evolution?c.rare()&&available(c):rank(c)>0)list.add(c);
        total=resonance?pairs.size():list.size();visible=max(1,(h-20)/22);
        row=max(0,min(row,total-1));offset=row/visible*visible;
        if(total==0){
            icon(g,4,x+w/2-12,y+h/2-26,24);
            center(g,x+w/2,y+h/2+5,"清场后选择祝福",MINT);return;
        }
        int left=min(176,max(96,w*41/100)),a=x+left+5,right=w-left-5,cx=a+right/2;
        for(int i=offset;i<min(total,offset+visible);i++){
            Resonance link=resonance?pairs.get(i):null;
            Card c=resonance?link.first:list.get(i);
            boolean active=resonance?link.active(ranks()):rank(c)>0;
            int top=y+22*(i-offset),slot=i,tone=resonance?(active?MINT:VIOLET):tint(c);
            boolean hot=hit(x,top,left,20,()->row=slot);
            frame(g,x,top,left,20,i==row?SEA:BASE,hot?WHITE:i==row?tone:EDGE);
            icon(g,c.icon,x+4,top+2,16);
            String s=resonance?(active?"已激活":progress(link)+"/2"):evolution?state(c):c.rare()?"进化":rank(c)+"/"+c.cap;
            label(g,x+24,top+6,fit(resonance?link.title:c.title,left-33-width(s)),tone);
            label(g,x+left-6-width(s),top+6,s,active?WHITE:s.equals("可进化")?MINT:DIM);
        }
        int footer=y+h-18;
        if(total>visible){
            button(g,x,footer,21,18,"←",MINT,false,()->browse(offset-1-row));
            button(g,x+left-21,footer,21,18,"→",MINT,false,()->browse(offset+visible>=total?-row:offset+visible-row));
            center(g,x+left/2,footer+5,(1+offset/visible)+"/"+(1+(total-1)/visible),DIM);
        }
        if(resonance){pair(g,pairs.get(row),a,y,right,h);return;}
        Card current=list.get(row);
        int tone=tint(current);
        frame(g,a,y,right,h,BASE,EDGE);box(g,a+3,y+1,right-6,1,tone);
        int size=h>=135?32:22;
        icon(g,current.icon,cx-size/2,y+7,size);
        int top=y+size+12;
        center(g,cx,top,fit(current.title+" · "+(current.rare()?state(current):current.group()+" "+rank(current)+"/"+current.cap),right-8),tone);
        detail(g,cx,top+14,right-8,effect(current));
        if(current.rare()){
            center(g,cx,y+h-30,current.requires(),WHITE);
            String lacking=missing(current);
            center(g,cx,y+h-15,fit(rank(current)>0?"本局生效":lacking.isEmpty()?"等待选中进化卡":"还缺 "+lacking,right-8),lacking.isEmpty()?MINT:GOLD);
        }else{
            var unlocks=new ArrayList<String>();
            for(Card c:CARDS)if(c.rare()&&c.requires().contains(current.title))unlocks.add(c.title);
            center(g,cx,y+h-18,fit(unlocks.isEmpty()?"已计入本局":"关联进化 · "+String.join(" / ",unlocks),right-8),LIGHT);
        }
    }
    private void footer(GuiGraphics g,int x,int y,int w){
        var notes=new ArrayList<String>();
        if(!book){
            if(flag(Tactics.CHANGED))notes.add("装备已变化，请重新确认");
            if(flag(Tactics.NO_SPACE))notes.add("佩戴书需留一格");
            if(flag(Tactics.LOW))notes.add("耐久偏低");
            if(flag(Tactics.UNARMORED))notes.add("护甲未穿齐");
        }
        String hint=book?"战斗继续，请留意预警":"确认后锁定本局装备";
        if(!book&&!groups.isEmpty()&&item(selected).weapon()==Weapon.SPELL)
            hint="奥术祝福总等级 2 → 魔法箭 · 5 → 星海落瀑";
        else if(!book)hint="法术书信息有变，请重新确认";
        center(g,x+w/2,y,fit(notes.isEmpty()?hint:String.join(" · ",notes),w-4),notes.isEmpty()?DIM:GOLD);
        int bw=min(103,w/2-5),a=x+w/2;
        if(book){
            button(g,a-bw-3,y+12,bw,18,leaving?"确认离开":"退出地牢",WARN,leaving,this::leave);
            button(g,a+3,y+12,bw,18,leaving?"取消":"继续探索",MINT,true,()->{if(leaving)leaving=false;else close();});
        }else{
            button(g,a-bw-3,y+12,bw,18,data.mode()==Tactics.REPLAY?"返回结算":"返回整理",WHITE,false,this::m_7379_);
            if(groups.isEmpty()){
                frame(g,a+3,y+12,bw,18,BASE,EDGE);center(g,a+3+bw/2,y+17,"请先选装",DIM);
            }else button(g,a+3,y+12,bw,18,flag(Tactics.RESUME)?"继续挑战":"确认出征",MINT,true,this::confirm);
        }
    }
    // Offered only after vanilla respawn, never over the death screen.
    private void failure(GuiGraphics g,int w,int h){
        int span=min(w-12,268),x=(w-span)/2,y=h/2-55,cx=w/2;
        frame(g,x,y,span,110,NIGHT,EDGE);
        for(int i=0;i<8;i++)box(g,cx-62+16*i,y+9,12,2,i<data.token()?LIGHT:EDGE);
        icon(g,34,cx-11,y+17,22);
        center(g,cx,y+45,"挑战结束 · 第 "+data.token()+" 层",LIGHT);
        center(g,cx,y+61,"已重生 · 装备保留，祝福重置",DIM);
        int bw=(span-28)/2;
        button(g,cx-bw-3,y+78,bw,21,"1  再战一局",MINT,true,()->act(Tactics.REENTER,data.origin(),0));
        button(g,cx+3,y+78,bw,21,"2  留在主世界",WHITE,false,this::close);
    }
    private void settlement(GuiGraphics g,int w,int h){
        int span=min(w-12,286),x=(w-span)/2,y=h/2-70,cx=w/2;
        frame(g,x,y,span,140,NIGHT,GOLD);
        for(int i=0;i<8;i++)box(g,cx-62+16*i,y+8,12,2,GOLD);
        center(g,cx,y+17,"沉月水城  ·  挑战成功",GOLD);
        boolean extra=data.mode()==Tactics.END_WIN;
        center(g,cx,y+33,extra?"八层通关   ·   无尽守住 "+(data.token()-1)+" 层":"八层通关",LIGHT);
        frame(g,x+13,y+49,span-26,34,SEA,EDGE);
        iconSlot(g,data.gear().get(0),cx-64,y+57,"匣",GOLD);
        center(g,cx+12,y+62,"水城宝匣  ×  "+data.token(),WHITE);
        center(g,cx,y+90,fit(data.flags()>0?"待补发 "+data.flags()+" 个 · 腾出背包空位后自动领取":"奖励已放入背包",span-8),MINT);
        int bw=(span-28)/2;
        button(g,cx-bw-3,y+108,bw,21,"1  再战一局",MINT,true,()->act(Tactics.REENTER,data.origin(),0));
        button(g,cx+3,y+108,bw,21,"2  结束",WHITE,false,this::close);
    }
    private void finish(GuiGraphics g,int w,int h){
        int span=min(w-12,268),x=(w-span)/2,y=h/2-74,cx=w/2;
        frame(g,x,y,span,148,NIGHT,GOLD);
        for(int i=0;i<8;i++)box(g,cx-62+16*i,y+8,12,2,GOLD);
        icon(g,4,cx-13,y+17,26);
        center(g,cx,y+49,"沉月水城 · 八层通关",GOLD);
        var water=VaultNet.water();
        int count=0;
        for(Card c:CARDS)if(rank(c)>0&&c.rare())count++;
        String line=water!=null&&water.origin()==won.origin()?"等级 "+water.level()+"   ·   进化 "+count+"   ·   ":"";
        center(g,cx,y+66,fit(line+"击败 "+won.kills(),span-10),WHITE);
        center(g,cx,y+81,fit("通关宝匣 × 1  ·  无尽每守住一层再得 1 个",span-12),MINT);
        center(g,cx,y+96,VaultNet.waiting()?"已就绪，等待队友":"无尽锁定构筑，倒下仍算通关",DIM);
        int bw=(span-28)/2;
        button(g,cx-bw-3,y+116,bw,21,VaultNet.waiting()?"已就绪":"1  无尽挑战",MINT,true,()->act(Tactics.ENDLESS,won.origin(),0));
        button(g,cx+3,y+116,bw,21,"2  返回结算",WHITE,false,()->act(Tactics.LEAVE,won.origin(),0));
    }
    @Override public void m_88315_(GuiGraphics g,int mx,int my,float tick){
        px=mx;py=my;hover=null;hits.clear();
        int w=g.m_280182_(),h=g.m_280206_();
        box(g,0,0,w,h,0x9302101f);
        if(won!=null){finish(g,w,h);return;}
        if(fallen()){failure(g,w,h);return;}
        if(receipt()){settlement(g,w,h);return;}
        int width=min(w-8,444),height=min(h-8,230),x=(w-width)/2,y=(h-height)/2;
        int margin=width>=340?8:5,header=height>=200?30:22;
        frame(g,x,y,width,height,NIGHT,EDGE);
        box(g,x+3,y+1,width-6,1,0xff43788a);
        int a=x+margin,span=width-2*margin,cy=y+header/2;
        icon(g,book?4:34,a+1,cy-7,14);
        String title=book?"本局构筑":data.mode()==Tactics.REPLAY?"再战准备":"出征准备";
        label(g,a+20,cy-4,title,MINT);
        if(book){
            int pitch=min(62,(span-65)/TABS.length);
            for(int i=0;i<TABS.length;i++){
                int id=i;
                button(g,a+span-(TABS.length-i)*pitch,cy-8,pitch-3,16,TABS[i],i==tab?MINT:WHITE,i==tab,()->tab(id));
            }
        }else{
            String caption=flag(Tactics.RESUME)?"沉月水城 · 继续挑战":"沉月水城 · 八层";
            label(g,a+span-width(caption)-2,cy-4,caption,LIGHT);
        }
        int top=y+header,foot=y+height-35;
        if(tab==0)gear(g,a,top,span,foot-top-30);
        else cards(g,a,top,span,foot-top-4);
        footer(g,a,foot,span);
        if(hover!=null)g.m_280153_(Minecraft.m_91087_().f_91062_,hover,px,py);
    }
}
