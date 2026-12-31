package io.embercrypt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.embercrypt.FireCard;
import io.embercrypt.FireView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;

/** Exercise the actual paint path using the offline GUI signatures. */
public final class CardStyleCheck extends GuiGraphics {
    private static void require(boolean pass,String msg){
        if(!pass)throw new AssertionError(msg);
    }
    private record Rect(int x,int y,int r,int b) {}
    private final List<Rect> labels=new ArrayList<>();
    private final Map<String,Integer> inks=new HashMap<>();
    private final Set<Integer> fills=new HashSet<>();
    private boolean onlyBorder;
    private int fingerprint,width,height,count,tx,ty;
    private float zoom=1;
    private final PoseStack pose=new PoseStack(){
        public void m_85837_(double x,double y,double z){tx=(int)x;ty=(int)y;}
        public void m_85841_(float x,float y,float z){zoom=x;}
        public void m_85849_(){tx=ty=0;zoom=1;}
    };
    public PoseStack m_280168_(){return pose;}
    public int m_280182_(){return width;}
    public int m_280206_(){return height;}
    public void m_280509_(int x,int y,int r,int b,int color){
        fills.add(color);
        if(onlyBorder){
            require(x>=0&&r<=width&&y>=0&&b<=height&&r>x&&b>y,"flame out of bounds");
            require(x>=width-2||y>=height-2||r<=2||b<=2,"flame over content");
            count++;fingerprint=31*fingerprint+31*x+y;
        }
    }
    public int m_280488_(Font font,String text,int x,int y,int color){
        if(text.isEmpty())return 0;
        x=tx+Math.round(x*zoom);y=ty+Math.round(y*zoom);
        int r=x+Math.round(font.m_92895_(text)*zoom),b=y+Math.round(zoom*8);
        require(x>=0&&y>=0&&r<=width&&b<=height,"outside frame "+text);
        for(Rect old:labels) require(x>=old.r||r<=old.x||y>=old.b||b<=old.y,"overlap "+text+" at "+x+","+y+" vs "+old);
        labels.add(new Rect(x,y,r,b));inks.put(text,color);return 0;
    }
    private void begin(int w,int h){
        width=w;height=h;count=fingerprint=0;
        labels.clear();inks.clear();fills.clear();
    }
    private void tag(String text){
        require(Objects.equals(inks.get(text),CardStyle.tagInk(text)),"wrong color "+text+" "+inks);
    }
    private void verify()throws Exception{
        int[][] groups={FireCard.BASE,FireCard.ECHOES,FireCard.TALENTS,FireCard.MARKS,FireCard.GIFTS};
        var seen=new HashSet<Integer>();
        for(int[] group:groups){
            int tone=CardStyle.tone(group[0]);
            require(seen.add(tone),"duplicate family color");
            for(int id:group)require(CardStyle.tone(id)==tone,"split color "+id);
        }
        require(CardStyle.tagInk("属性")==0xffffffff,"attribute must be white");
        require(!seen.contains(CardStyle.tagInk("法术"))&&!seen.contains(CardStyle.tagInk("火法")),"keyword reuses family color");
        var init=FireView.class.getDeclaredConstructor();init.setAccessible(true);
        FireView v=init.newInstance();v.levels=new int[FireCard.COUNT];
        v.pending=-1;v.price=6;v.waiting=2;v.coins=50;v.token=42;v.power=1;
        int cards=0;
        for(int[] size:new int[][]{{100,109},{126,140},{152,169}}){
            for(int form=1;form<=4;form++)for(int family=0;family<3;family++)
                for(int id:groups[family])for(boolean hot:new boolean[]{false,true}){
                    begin(size[0],size[1]);v.form=form;
                    FireChoice.draw(this,v,id,2,0,0,width,height,hot,family==1);
                    require(fills.contains(CardStyle.tone(id)),"missing family color");
                    tag(family==0?"属性":family==1?"共鸣":"专属");
                    tag(family==0?(FireCard.spell(id)?"法术":"通用"):id==14?"雷法":"火法");
                    cards++;
                }
        }
        v.hand=new int[]{0,1,2,4};v.mode=1;v.form=0;
        for(int w:new int[]{320,441,442,640}){
            begin(w,180);HarborDraft.draft(this,w,height,0,0,v);
            tag("属性");tag("通用");tag("法术");
        }
        var sheet=new io.embercrypt.Tactics.Sheet(1,io.embercrypt.Tactics.BOOK,0,
                List.of(new io.embercrypt.Loadout.Choice(1,io.embercrypt.Weapon.SPELL,new net.minecraft.world.item.ItemStack(1,1,1))),
                List.of(new io.embercrypt.Tactics.Stats(2500,1875,0,0,2900,17500,10000)),
                Collections.nCopies(5,net.minecraft.world.item.ItemStack.f_41583_),List.of(),0);
        var book=new TacticalScreen(sheet,null);
        book.tab=3;v.timers=new int[8];v.form=2;
        for(int w:new int[]{300,442}){
            for(int group=0;group<FireIndex.GROUPS.length;group++){
                book.fireFilter=group;
                List<Integer> keys=FireIndex.rows(v,book.tab,group);
                for(int i=0;i<keys.size();i++){
                    begin(w,148);book.row=i;
                    FireIndex.draw(book,this,0,0,w,height,v);
                    int id=keys.get(i)%64;
                    require(fills.contains(CardStyle.tone(id)),"missing catalogue color");
                    if(FireCard.base(id))tag("属性");
                    if(FireCard.talent(id)||FireCard.gift(id))tag("火法");
                }
            }
            FireShrine.reset();
            for(int f=1;f<=4;f++){
                v.form=f;
                int[] ids=FireShrine.list(v);
                for(int i=0;i<ids.length;i++){
                    begin(w,171);
                    FireShrine.key(v,49+i);
                    FireShrine.draw(this,-1,-1,v,0,0,width,117,123);
                    require(fills.contains(CardStyle.GIFT),"missing gift color");
                    tag("火法");
                }
            }
        }
        onlyBorder=true;
        Set<Integer> frames=new HashSet<>();
        for(int phase=0;phase<3200;phase+=7){
            begin(100,109);CardStyle.flameAt(this,0,0,width,height,phase);
            require(count>=12&&count<=16,"unexpected draw cost "+count);
            frames.add(fingerprint);
        }
        require(frames.size()>120,"frozen flame");
        System.out.println("Five card families, "+cards+" drafts, 4 compact/wide layouts and "+frames.size()+" flame positions verified.");
    }
    public static void main(String[] args)throws Exception{new CardStyleCheck().verify();}
}
