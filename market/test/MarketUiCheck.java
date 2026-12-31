package io.embercrypt.client;

import io.embercrypt.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;

public final class MarketUiCheck {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static final class Screen extends GuiGraphics {
        int width,height;
        List<String> labels=new ArrayList<>();
        Screen(int w,int h){width=w;height=h;}
        @Override public int m_280182_(){return width;}
        @Override public int m_280206_(){return height;}
        @Override public int m_280488_(Font font,String text,int x,int y,int color){
            check(x>=0&&y>=0&&x+font.m_92895_(text)<=width&&y+8<=height,"label outside bounds "+text);
            labels.add(text);return 0;
        }
        boolean has(String text){return labels.stream().anyMatch(t->t.contains(text));}
    }
    private static boolean offers(HarborMenu menu,int code){
        return menu.options.stream().anyMatch(c->c.action()==code&&c.available());
    }
    static void menus(int[] s){
        Arrays.fill(s,0);s[0]=1;
        for(int id=40;id<=51;id++){
            s[9]=s[35]=id;
            check(HarborMenu.nearby(s)==id,"not selectable "+id);
            check(!HarborMenu.name(s,id).isEmpty(),"missing site name");
            check(MarketMenu.direct(id,s)==(id<=44),"wrong dispatch");
            var m=HarborMenu.build(s,id,100,2,0);
            check(offers(m,0),"exit");
            if(id<=44)check(offers(m,MarketMenu.DESK),"desk open");
            else if(id!=51)check(offers(m,id),"expected menu action "+id);
            else check(m.options.size()==1,"passive support must not be sold");
        }
        for(int cost:new int[]{5,8,10,15}){
            s[9]=s[35]=cost==5?45:cost==8?46:cost==10?47:48;
            s[37]=1;s[36]=0;
            var poor=HarborMenu.build(s,s[9],cost-1,2,0);
            check(poor.options.stream().filter(HarborMenu.Choice::available).count()==1,"unaffordable");
            s[36]=1;check(HarborMenu.build(s,s[9],100,2,0).options.size()==1,"sold out");
        }
        s[9]=s[35]=46;s[36]=0;s[37]=0;
        check(offers(HarborMenu.build(s,46,5,2,0),46),"5g fallback");
        s[37]=0x1ff;
        Set<Integer> choices=new HashSet<>();
        for(int page=0;page<4;page++){
            var menu=HarborMenu.build(s,46,10,1,100+page);
            check(menu.options.size()<=4,"keyboard reach");
            for(var choice:menu.options)if(choice.action()<=-60&&choice.action()>-100){
                int action=-choice.action();choices.add(action-60);
                check(offers(HarborMenu.build(s,46,8,1,action),action),"confirm");
            }
        }
        check(choices.equals(Set.of(0,1,2,3,4,6,7)),"retired IDs not for sale "+choices);
        s[9]=s[35]=40;s[38]=52;
        var assistance=HarborMenu.build(s,40,0,0,0);
        check(offers(assistance,52)&&offers(assistance,MarketMenu.DESK),"dyke worker");
        s[36]=1;
        check(!offers(HarborMenu.build(s,40,0,0,0),52),"repeat help");
        s[38]=53;
        var medic=HarborMenu.build(s,40,0,0,0);
        check(!offers(medic,53)&&offers(medic,MarketMenu.DESK),"ship assistance is passive");
    }
    static void interact(int[] s){
        Arrays.fill(s,0);s[0]=1;s[1]=100;s[37]=0x1ff;
        var f=new VaultNet.Frame(0,Journey.Phase.OPEN.ordinal(),10,0,0,0,0,0,0,0,0,0,0,0,0);
        for(int id=40;id<=51;id++){
            s[9]=s[35]=id;s[39]=id+300;
            check(!HarborUI.market(true),"legacy button duplicated");
            WaterHud.key(74,f);
            check(HarborUI.modal(),"J preview "+id);
            var screen=new Screen(320,180);
            WaterHud.render(screen,320,180,f);
            check(screen.has(MarketMenu.name(id,s)),"shop preview "+id);
            WaterHud.key(74,f);
            check(!HarborUI.modal(),"close J preview "+id);
        }
        s[9]=s[35]=46;
        VaultView.u=2.*125/320-1;VaultView.v=2.*130/180-1;
        check(WaterHud.click(320,180,f)&&HarborUI.modal(),"trade prompt click");
        WaterHud.render(new Screen(320,180),320,180,f);
        s[39]++; // Moving to a new site cannot reuse the painted offer.
        check(WaterHud.click(320,180,f)&&!HarborUI.modal(),"different site");
        s[9]=s[35]=0;
        check(HarborUI.market(true),"ordinary legacy market");
    }
    static void desks(int[] s)throws Exception{
        var ctor=FireView.class.getDeclaredConstructor();ctor.setAccessible(true);
        FireView v=ctor.newInstance();v.levels=new int[FireCard.COUNT];v.form=2;
        v.shopping=true;v.power=1;v.coins=55;v.speed=1;v.pending=-1;
        var field=FireDesk.class.getDeclaredField("tab");field.setAccessible(true);
        for(int w:new int[]{320,400,640}){
            for(int site:new int[]{0,40,41,42,43,44,40}){
                s[9]=s[35]=site;
                FireDesk.away();
                for(int i=0;i<6;i++){
                    var canvas=new Screen(w,180);
                    FireDesk.market(canvas,w,180,0,0,v);
                    int tab=field.getInt(null);
                    if(site==0||site==40){
                        check(tab==i%3&&!canvas.has("女神像"),"ordinary shop must exclude altar");
                    }else{
                        check(tab==FireDesk.fixedTab(site)&&canvas.has(MarketMenu.name(site)),"locked service "+site);
                    }
                    if(tab==2)for(int id:FireCard.MARKS)
                        check(canvas.has(FireCard.name(v.form,id)),"unified inscription list "+id);
                    FireDesk.key(v,262);
                }
            }
        }
    }
    static void routeHints()throws Exception{
        int west=Moon.mark(0,Moon.WEST),east=Moon.mark(0,Moon.EAST);
        var painter=FireGateMenu.class.getDeclaredMethod("describe",GuiGraphics.class,int.class,int.class,int.class,int.class,int.class,int.class);
        painter.setAccessible(true);
        for(int[] dim:new int[][]{{224,120},{320,180},{640,360}}){
            int w=dim[0],h=dim[1];
            for(int seen:new int[]{0,west,east,Moon.mark(west,Moon.EAST)}){
                for(int id:new int[]{2,3,4,6,7}){
                    var canvas=new Screen(w,h);
                    painter.invoke(null,canvas,w-144,h-20,h,id,seen,0xffffffff);
                    String words=String.join("",canvas.labels);
                    if(id==6&&Moon.gates(seen)==1){
                        check(words.contains("+5 经验")&&words.contains("免费刷新"),"single gate reward");
                        check(words.contains(seen==west?"追身涡":"双带潮汐"),"gate-specific tip");
                    }
                    if(id==6&&Moon.gates(seen)==2)check(words.contains("双闸消潮"),"sealed tide");
                }
            }
        }
    }
    static void eliteRefresh()throws Exception{
        var ctor=FireView.class.getDeclaredConstructor();ctor.setAccessible(true);
        var v=ctor.newInstance();v.levels=new int[FireCard.COUNT];v.form=2;
        v.mode=2;v.price=-1;v.coins=0;v.pending=-1;v.insights=1;v.speed=v.power=1;
        v.hand=new int[]{9,10,11};
        check(HarborDraft.shortcut(v,VaultKeys.REROLL)==3,"elite free reroll key");
        check(HarborDraft.shortcut(v,FireHud.DRAFT)==19,"elite store key");
        for(int w:new int[]{320,400,640}){
            int left=(w-Math.min(468,w-8))/2,rx=w-left-100,y=154;
            var screen=new Screen(w,180);
            FireHud.panel(screen,w,180,rx+5,y+5,v);
            check(screen.has("精英领悟")&&screen.has("免费刷新")&&!screen.has("暂无新牌"),"elite header and free refresh");
            check(screen.has("保留 K")&&screen.has("拆为 2 次基础"),"elite controls");
            check(HarborDraft.eliteFooter(null,rx+5,y+5,left,rx,y,v)==3,"elite free refresh click");
            check(HarborDraft.eliteFooter(null,rx-52,y+5,left,rx,y,v)==19,"elite store click");
            check(HarborDraft.eliteFooter(null,left+6,y+5,left,rx,y,v)==18,"elite split click");
        }
        for(int price:new int[]{0,6}){
            v.price=price;
            check(!HarborDraft.special(v)&&HarborDraft.shortcut(v,VaultKeys.REROLL)==-1,"do not override normal elite pricing");
        }
        v.price=-1;v.hand=new int[0];
        check(!HarborDraft.special(v)&&HarborDraft.shortcut(v,VaultKeys.REROLL)==-1,"stored insight has no hand to refresh");
    }
    public static void main(String[] args)throws Exception{
        int[] s=PortWire.current();
        try{
            menus(s);interact(s);desks(s);routeHints();eliteRefresh();
            System.out.println("Market UI checks passed: J and click previews, merchant actions, seven lockable attributes, grouped inscriptions, altar isolation, route warnings and free elite refresh controls across three GUI sizes.");
        }finally{Arrays.fill(s,0);FireDesk.away();}
    }
}
