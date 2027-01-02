package io.embercrypt.client;

import io.embercrypt.FireCard;
import io.embercrypt.FireRates;
import io.embercrypt.FireView;
import io.embercrypt.VaultNet;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.LanternUI.*;
import static java.lang.Math.*;

/** In-run TacticalScreen. The original screen owns every hit target and the
 * actual exit confirmation. The journal never builds inventory or statistics. */
final class LanternBook {
    private static final int INK=0xff49251a, RUST=0xff8e391f, SEPIA=0xff734532, PAGE=0xffedc18a;
    private static final String[] TABS={"祝福册","随行装备","属性","图鉴"};
    private static final String[] NAMES={"随行装备","法师属性","行旅背包","祝福图鉴"};
    private static final int[] ORDER={2,0,1,3};
    private static final String[] TYPES={"全部","属性","共鸣","专属","铭刻","女神","异常"};
    private static final String[] SLOTS={"头","胸","腿","靴","副"};
    private static final int[] FAMILIES={0,2,1,3,4};
    private static WeakReference<TacticalScreen> owner=new WeakReference<>(null),mailbox=new WeakReference<>(null);
    private static boolean detailed;
    private static int spell,mailWidth,mailHeight;
    private final TacticalScreen s;
    private final GuiGraphics g;
    private final FireView v;
    private final int x,y,w,h,cx,rx,rw,lh,bh;
    private final double scale,dx,dy;
    private final int mx,my;
    private LanternBook(TacticalScreen s,GuiGraphics g,int sw,int sh,int px,int py,FireView v){
        this.s=s;this.g=g;this.v=v;
        scale=min(1.0,min(sw/320.,sh/180.));
        int vw=min(672,(int)floor(sw/scale+.00001)),vh=min(378,(int)floor(sh/scale+.00001));
        dx=(sw-vw*scale)/2;dy=(sh-vh*scale)/2;
        mx=(int)floor((px-dx)/scale);my=(int)floor((py-dy)/scale);
        x=vw>=420?vw/20:6;w=vw-2*x;bh=max(17,vh/14);
        y=vh/8+11+bh+4;h=vh-y-max(5,vh/22);
        cx=x+w*63/100;rx=cx+11;rw=x+w-rx-8;lh=h-14;
    }
    static void openMail(TacticalScreen s){mailbox=new WeakReference<>(s);mailWidth=0;LanternInbox.reset();}
    static boolean mailClick(TacticalScreen s,double x,double y,int button){
        if(mailbox.get()!=s)return false;
        if(button==0&&mailWidth>0&&LanternInbox.show(null,mailWidth,mailHeight,(int)x,(int)y))mailbox.clear();
        return true;
    }
    static boolean mail(TacticalScreen s,GuiGraphics g,int w,int h,int mx,int my){
        if(mailbox.get()!=s)return false;
        mailWidth=w;mailHeight=h;
        LanternInbox.show(g,w,h,mx,my);
        return true;
    }
    static boolean intercept(TacticalScreen s,int key){
        if(mailbox.get()==s){
            if(key==256||key==259||key==69)mailbox.clear();
            return true;
        }
        if(!s.book||owner.get()!=s)return false;
        if(detailed&&key==256){detailed=false;return true;}
        if(key>=49&&key<=52){change(s,ORDER[key-49]);return true;}
        if(key==262||key==263||key==258){
            for(int i=0;i<4;i++)if(ORDER[i]==s.tab){change(s,ORDER[(i+(key==263?3:1))%4]);break;}
            return true;
        }
        return false;
    }
    private static void change(TacticalScreen s,int t){detailed=false;s.tab(t);}
    static boolean draw(TacticalScreen s,GuiGraphics g,int w,int h,int mx,int my){
        if(!s.book||w<1||h<1)return false;
        var frame=VaultNet.frame();
        var v=FireHud.match(frame);
        if(v==null||s.data.origin()!=v.origin)return false;
        if(owner.get()!=s){owner=new WeakReference<>(s);change(s,2);spell=v.form;}
        if(mail(s,g,w,h,mx,my))return true;
        var b=new LanternBook(s,g,w,h,mx,my,v);
        LanternArt.wash(g,"port",0,0,w,h,0x86231014);
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_85837_(b.dx,b.dy,0);pose.m_85841_((float)b.scale,(float)b.scale,1);
            b.paint(frame);
        }finally{pose.m_85849_();}
        return true;
    }
    private boolean hit(int x,int y,int w,int h,Runnable act){
        int left=(int)floor(dx+scale*x),top=(int)floor(dy+scale*y);
        return s.hit(left,top,(int)ceil(dx+scale*(x+w))-left,(int)ceil(dy+scale*(y+h))-top,act);
    }
    private void trigger(int x,int y,int w,int h,String caption,int color,Runnable action){
        if(action!=null)hit(x,y,w,h,action);
        button(g,x,y,w,h,caption,color,mx,my,action!=null);
    }
    private void paint(VaultNet.Frame f){
        int tw=min(167,w*40/100),top=y-bh-5,th=top-7;
        int mid=x+w/2;
        button(g,mid-tw/2,3,tw,th,"",RED,-1,-1,true);
        drawTitle(NAMES[s.tab],mid,th>26?8:3+(th-8)/2,tw-16,th>26?1.28f:1.1f,IVORY);
        if(th>26)mid(g,FireCard.form(v.form,false)+" · 本局构筑",mid,th-8,tw-10,AMBER);
        int outer=(w-tw)/2-5,coins=min(83,outer);
        panel(g,x+w-coins,5,coins,18);mid(g,v.coins+" 金",x+w-coins/2,10,coins-8,AMBER);
        trigger(x,5,min(outer,87),18,s.leaving?"确认离开":"退出地牢",s.leaving?RED:WOOD,s::leave);
        int a=min(69,w*15/100),out=min(86,w*18/100),note=min(61,w*12/100);
        for(int i=0;i<TABS.length;i++){
            int tab=ORDER[i];
            trigger(x+i*a,top,a-2,bh,TABS[i],tab==s.tab?RED:WOOD,()->change(s,tab));
        }
        trigger(x+w-note-out-3,top,note,bh,"信箱",WOOD,()->{s.leaving=false;openMail(s);});
        trigger(x+w-out,top,out,bh,s.leaving?"取消退出":"回到战场",JADE,()->{
            if(s.leaving)s.leaving=false;else s.m_7379_();
        });
        LanternDeck.paper(g,x,y,w,h,false);
        box(g,cx-1,y+2,2,h-5,0xffbc8656);
        box(g,cx+1,y+2,4,h-5,0x44ae6336);
        for(int iy=y+8;iy<y+h-8;iy+=max(12,h/15)){
            box(g,cx-5,iy-2,3,6,SEPIA);box(g,cx+3,iy-2,3,6,SEPIA);
            box(g,cx-4,iy,9,2,0xffca8145);box(g,cx-3,iy,7,1,0xffffdd8c);
        }
        if(s.tab>=2)catalogue();
        else if(s.tab==1&&detailed)spells();
        else profile(f);
    }
    private void drawTitle(String t,int cx,int top,int span,float size,int ink){
        LanternUI.draw(g,t,cx,top,span,size,ink,true);
    }
    private void catalogue(){
        int x=this.x+8,y=this.y+7,w=cx-x-10,filters=s.tab==2?6:7;
        int line=min(20,max(14,lh/10));
        for(int slot=0;slot<filters;slot++){
            int k=slot,left=x+slot*w/filters,span=x+(slot+1)*w/filters-left-1;
            hit(left,y,span,line,()->{s.fireFilter=k;s.row=s.offset=0;});
            boolean active=s.fireFilter==slot,hot=FireHud.in(mx,my,left,y,span,line);
            box(g,left,y,span,line,active?0xff9c6124:0xffcf995f);
            box(g,left+1,y+1,span-2,line-2,active?JADE:hot?0xffffd186:0xffffe9c5);
            mid(g,TYPES[slot],left+span/2,y+(line-8)/2,span-2,active?IVORY:INK);
        }
        var rows=rows(v,s.tab==2,s.fireFilter);
        boolean effects=s.fireFilter==6;
        int top=y+line+4,foot=y+lh-line-2;
        int cols=w<215?2:3,r=min(4,max(1,(foot-top-3)/24));
        int cw=w/cols,ch=(foot-top-3)/r;
        s.total=rows.size();s.visible=cols*r;
        s.row=max(0,min(s.row,s.total-1));s.offset=s.row/s.visible*s.visible;
        int k=s.row/s.visible,pages=max(1,(s.total+s.visible-1)/s.visible);
        if(rows.isEmpty()){
            mid(g,"尚未获得此类祝福",x+w/2,(top+foot)/2-16,w-12,INK);
            trigger(x+w/2-44,(top+foot)/2,88,18,"翻看完整图鉴",JADE,()->change(s,3));
            LanternArt.fit(g,"box",rx,this.y+14,rw,lh-25);
            mid(g,"探索水城，收集祝福",rx+rw/2,this.y+lh-3,rw,SEPIA);
            return;
        }
        for(int i=s.offset;i<min(s.total,s.offset+s.visible);i++){
            int index=i,j=i-s.offset,key=rows.get(i),id=key%64;
            int left=x+j%cols*cw,cy=top+j/cols*ch,span=cw-3,ah=ch-3;
            boolean selected=i==s.row,hot=hit(left,cy,span,ah,()->s.row=index);
            int tone=effects?CardStyle.ATTRIBUTE:CardStyle.tone(id);
            int role=FireIndex.role(v,key);
            String name=effects?FireIndex.STATUS[id][0]:FireCard.name(role,id);
            String status=effects?"状态":FireIndex.status(v,key);
            if(status.isEmpty())status="未得";
            String family=effects?"异常":FireCard.talent(id)?FireCard.form(role,false):TYPES[family(id)];
            box(g,left,cy,span,ah,selected?0xffaa5933:0xffce9452);
            box(g,left+1,cy+1,span-2,ah-2,selected?JADE:hot?0xffffdb9a:0xfffff8e7);
            for(int p=3;p<ah-1;p+=5){
                box(g,left,cy+p,2,2,PAGE);box(g,left+span-2,cy+p,2,2,PAGE);
            }
            int size=min(min(22,ah-4),span/4);
            int center=cy+ah/2;
            box(g,left+4,center-size/2-1,size+2,size+2,WOOD);
            emblem(id,effects,left+5,center-size/2,size);
            int tx=left+size+9,room=span-size-13;
            text(g,name,tx,center-9,room,selected?IVORY:INK);
            text(g,(span<90&&WaterHud.width(family+" "+status)>room*1.28?status:family+" "+status),tx,center+1,room,selected?tone:SEPIA);
        }
        int bw=min(57,(w-70)/2);
        trigger(x,foot,bw,line+2,"上一页",WOOD,k==0?null:()->s.row=s.offset-s.visible);
        mid(g,(k+1)+"/"+pages+" · "+rows.size()+"项",x+w/2,foot+line/2-3,w-2*bw-6,SEPIA);
        trigger(x+w-bw,foot,bw,line+2,"下一页",WOOD,k+1>=pages?null:()->s.row=s.offset+s.visible);
        details(rows.get(s.row),effects);
    }
    private void emblem(int id,boolean effects,int left,int top,int size){
        if(!effects&&(id==0||id==4||id==6||id==7)){
            LanternArt.fit(g,LanternDeck.picture(id),left,top,size,size);
        }else CollectionBook.icon(g,effects?FireHud.EMBLEMS[id+14]:FireHud.EMBLEMS[id],left,top,size);
    }
    private static int family(int id){
        return FireCard.talent(id)?3:FireCard.resonance(id)?2:FireCard.mark(id)?4:FireCard.gift(id)?5:1;
    }
    static List<Integer> rows(FireView v,boolean mine,int filter){
        List<Integer> keys=new ArrayList<>();
        if(filter==6)return FireIndex.rows(v,3,5);
        for(int i=0;i<FAMILIES.length;i++){
            if(filter!=0&&filter!=i+1)continue;
            int family=FAMILIES[i];
            if(mine)keys.addAll(FireIndex.rows(v,2,family+1));
            else keys.addAll(FireIndex.rows(v,3,family));
        }
        return keys;
    }
    private void details(int key,boolean effects){
        int id=key%64,role=FireIndex.role(v,key),rank=FireIndex.owned(v,key);
        String title,tag,info,foot;
        if(effects){
            title=FireIndex.STATUS[id][0];tag="异常状态";info=FireIndex.STATUS[id][1];foot=FireIndex.STATUS[id][2];
        }else{
            int shown=max(1,rank);
            title=FireCard.name(role,id)+(rank>0&&FireCard.cap(id)>1?" · "+shown+" 级":"");
            tag=CardStyle.words(role,id);
            info=role==v.form?FireHud.effect(v,id,shown):FireCard.desc(role,id,shown);
            if(FireCard.gift(id)||FireCard.mark(id)){
                int required=FireCard.requiredForm(id);
                if(rank>0)foot=FireCard.active(v.form,id)?"已生效 · 前置祝福不消耗":"休眠 · 切回"+FireCard.form(required,false)+"后生效";
                else{
                    String site=FireCard.mark(id)?"铭刻 "+FireCard.price(id)+" 金":"女神祝福";
                    tag=site+" · "+(FireShrine.blocked(v,id)?"互斥":FireCard.ready(v.form,v.levels,id)?"条件已满足":"需集齐前置");
                    foot=FireCard.recipe(v.form,v.levels,id);
                }
            }else if(FireCard.talent(id)){
                tag=FireCard.form(role,false)+" · 专属";
                if(role==v.form&&FireChoice.converted(v,id)){
                    tag="聚聚爆 · "+(rank>0?"已转为聚焰":"获得后转为聚焰");
                    foot="原效果暂停 · 每项基础火伤+12、暴击+10%";
                }else foot=rank>0?"重铸时返还 1 次领悟":"晋升后用精英领悟选择";
            }else if(FireCard.resonance(id))foot=rank==0?"共鸣商 · "+FireCard.price(id)+" 金 · 最多装备 3 个":"已装备 · "+FireHud.time(v,id)+(rank<3?" · 共鸣商升级":" · 满级");
            else foot="等级 "+rank+"/"+FireCard.cap(id)+(FireCard.spell(id)?" · 计入晋升":" · 不计晋升");
            if(id==32){
                info="保留过度蓄能。其余专属各转火伤+12、暴击+10%。半径7格起，每层再加0.5。无伤聚怪。溢出暴击转1.5倍暴伤";
                if(rank==0)foot=FireShrine.blocked(v,id)?"已选二重日蚀 · 互斥":"火球 · 过度蓄能 + 任一其他专属";
                else if(FireCard.active(v.form,id))foot="已转化 "+FireRates.layers(v.levels)+" 项 · 与二重日蚀互斥";
            }
        }
        int xx=rx+rw/2,y=this.y+8;
        var body=FireHud.wrap(info,rw);
        var recipe=FireHud.wrap(foot,rw);
        int lines=body.size()+recipe.size();
        // Account for both margins, the nameplate and the footer rule before
        // reserving the optional illustration. Recipes must stay readable.
        int size=max(0,min(lh/4,lh-47-lines*10));
        if(size>=14){
            panel(g,xx-size/2-2,y,size+4,size+4);
            emblem(id,effects,xx-size/2,y+2,size);
            y+=size+8;
        }
        drawTitle(title,xx,y,rw,lh>145?1.25f:1,INK);
        box(g,rx,y+13,rw,13,WOOD);
        mid(g,tag,xx,y+15,rw-4,effects?AMBER:CardStyle.tone(id));
        int start=y+30,end=this.y+lh+6;
        int gap=10;
        for(int k=1;k<=3&&(body.size()+recipe.size())*gap+7>end-start;k++){
            int span=rw*(100+k*9)/100;
            body=FireHud.wrap(info,span);
            recipe=FireHud.wrap(foot,span);
            gap=max(8,10-k);
        }
        int footer=recipe.size()*gap+3;
        int room=end-start-footer-4;
        int line=start+max(0,(room-gap*body.size())/2);
        for(String row:body){
            drawTitle(row,xx,line,rw,gap*.1f,INK);
            line+=gap;
        }
        box(g,rx,end-footer-2,rw,1,0xffcb9053);
        line=end-footer+1;
        for(String row:recipe){
            drawTitle(row,xx,line,rw,gap*.1f,RUST);
            line+=gap;
        }
    }
    private void profile(VaultNet.Frame frame){
        boolean equip=s.tab==0;
        int x=this.x+10,top=y+9,viewW=w*22/100,picH=min(lh-(equip?55:31),viewW*6/5);
        int px=x+(viewW-min(viewW,picH))/2,pw=min(viewW,picH);
        box(g,px-1,top-1,pw+2,picH+2,0xffc87a36);
        LanternArt.draw(g,"mage",px,top,pw,picH);
        drawTitle("火焰法师",x+viewW/2,top+picH+5,viewW,1.08f,INK);
        mid(g,FireCard.form(v.form,false),x+viewW/2,top+picH+17,viewW,RUST);
        int left=x+viewW+6,width=cx-left-10;
        var player=Minecraft.m_91087_().f_91074_;
        String life=player==null?"—":max(0,(int)ceil(player.m_21223_()))+" / "+max(0,(int)ceil(player.m_21233_()));
        var hand=s.groups.isEmpty()?null:s.item(0);
        String book=hand==null?"未携带":hand.loan()?"基础法术书":"随行法术书";
        if(hand!=null&&!hand.loan()&&!hand.icon().m_41619_()&&hand.icon().m_41786_()!=null)book=hand.icon().m_41786_().getString();
        int armor=0;
        for(int i=0;i<min(4,s.data.gear().size());i++)if(!s.data.gear().get(i).m_41619_())armor++;
        String[][] rows=equip?new String[][]{{"主手",book},{"护甲",armor+"/4"},{"形态",FireCard.form(v.form,false)},
                {"领悟",v.insights+" 次"},{"共鸣",v.resonances().length+"/3"},{"成长",v.form==0?v.progress+"/5":"已晋升"}}:
            new String[][]{{"生命",life},{"法力",FireHud.mana(v)},{"暴击",FireHud.pct(v.crit)},{"爆伤",FireHud.pct(v.critDmg)},
                {"通用法强",FireHud.pct(v.power)},{"回蓝",FireHud.decimal(v.regen)+"/秒"},{"冷缩",FireHud.pct(v.cdr)},{"咏速",FireHud.pct(v.speed)}};
        int step=(lh-(equip?26:0))/rows.length;
        for(int i=0;i<rows.length;i++){
            int line=top+step*i+(step-8)/2;
            String title=rows[i][0],value=rows[i][1];
            int label=WaterHud.width(title),span=width-label-3;
            text(g,title,left,line,label,SEPIA);
            text(g,value,left+width-min(span,WaterHud.width(value)),line,span,INK);
            if(i+1<rows.length)box(g,left,line+step/2+4,width,1,0x5d97532a);
        }
        int center=rx+rw/2,btn=y+h-8-bh;
        drawTitle(equip?"装备锁定":"施法节奏",center,top,rw,1.15f,RUST);
        if(equip){
            // The server sheet holds the real armour and charm stacks including durability.
            var items=new ArrayList<ItemStack>();
            if(hand!=null)items.add(hand.icon());
            items.addAll(s.data.gear());items.addAll(s.data.charms());
            int cap=max(1,(cx-x-15)/21);
            s.charmPage=cap;
            if(s.charmStart>=items.size())s.charmStart=0;
            int rowY=y+h-29;
            for(int k=s.charmStart;k<min(s.charmStart+cap,items.size());k++){
                int slot=k-(hand==null?0:1),ix=x+21*(k-s.charmStart);
                ItemStack stack=items.get(k);
                box(g,ix,rowY,19,19,0xffb27951);box(g,ix+1,rowY+1,17,17,WOOD);
                if(stack.m_41619_())mid(g,slot<0?"书":slot<SLOTS.length?SLOTS[slot]:"饰",ix+9,rowY+5,17,AMBER);
                else{
                    g.m_280480_(stack,ix+1,rowY+1);
                    if(FireHud.in(mx,my,ix,rowY,19,19))s.hover=stack;
                    if(stack.m_41776_()>0){
                        int n=max(0,min(16,round(16f*stack.m_41773_()/stack.m_41776_())));
                        box(g,ix+1,rowY+16,16,1,RED);box(g,ix+1,rowY+16,16-n,1,0xff68dfb4);
                    }
                }
            }
            if(items.size()>cap)trigger(cx-25,rowY,18,19,">",WOOD,()->s.charmStart=s.charmStart+cap>=items.size()?0:s.charmStart+cap);
        }
        int notes=btn-27,portraitH=notes-top-15;
        if(portraitH>=16){
            panel(g,rx,top+14,rw,portraitH);
            LanternArt.fit(g,"spellbook",rx+2,top+15,rw-4,portraitH-3);
        }
        if(equip){
            String msg="主手与护甲已锁定。"+(hand!=null&&hand.loan()?"借书仅在本局生效。":"饰品 "+s.data.charms().size()+" 件。");
            FireHud.prose(g,center,notes+2,rw,24,msg,INK);
            trigger(rx,btn,rw,bh,"查看属性",JADE,()->change(s,1));
        }else{
            trigger(rx,btn-21,rw,18,frame.endless()>0?"无尽 · 构筑锁定":FireHud.policy(v),WOOD,frame.endless()>0?null:()->{
                var current=FireHud.match(VaultNet.frame());
                if(current!=null&&current.origin==v.origin&&current.offer==0)current.act(17);
            });
            trigger(rx,btn,rw,bh,"法术详情",JADE,()->{spell=v.form;detailed=true;});
        }
    }
    private void spells(){
        int x=this.x+10,top=y+9,left=cx-x-10;
        int pitch=lh/5;
        for(int i=0;i<5;i++){
            int k=i;
            trigger(rx,top+pitch*i,rw,pitch-3,FireCard.form(i,false)+(i==v.form?" · 当前":""),i==spell?RED:WOOD,()->spell=k);
        }
        if(spell==v.form){
            String[][] rows=FireHud.liveRows(v);
            int step=(lh-bh-4)/rows.length;
            for(int i=0;i<rows.length;i++){
                int yy=top+i*step+(step-8)/2,w=left-49;
                text(g,rows[i][0],x,yy,47,SEPIA);
                text(g,rows[i][1],x+left-min(w,WaterHud.width(rows[i][1])),yy,w,INK);
            }
        }else{
            drawTitle(FireCard.form(spell,false),x+left/2,top,left,1.2f,RUST);
            FireHud.prose(g,x+left/2,top+18,left,lh-bh-41,FireCard.basic(spell),INK);
            mid(g,FireDesk.FORGE[spell],x+left/2,top+lh-bh-20,left,SEPIA);
        }
        trigger(x,y+h-bh-9,left,bh,"返回属性",JADE,()->detailed=false);
    }
}
