package io.embercrypt.client;

import io.embercrypt.FireCard;
import io.embercrypt.FireView;
import io.embercrypt.LanternPractice;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.LanternCounter.*;
import static io.embercrypt.client.LanternUI.AMBER;
import static io.embercrypt.client.LanternUI.RED;
import static io.embercrypt.client.LanternUI.WOOD;
import static io.embercrypt.client.LanternUI.JADE;
import static io.embercrypt.client.LanternUI.IVORY;
import static io.embercrypt.client.LanternUI.panel;
import static io.embercrypt.client.WaterHud.width;
import static io.embercrypt.client.WaterHud.center;
import static io.embercrypt.client.WaterHud.fit;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.VaultHud.label;
import static io.embercrypt.client.HarborMenu.*;
import static java.lang.Math.*;

/** One server-authored menu per site. Local illustration and preview controls
 * never rewrite option indices, costs or sequence numbers. */
final class LanternHarbor {
    private LanternHarbor(){}
    private static FireView sampled;
    private static LanternPractice.Sample[] samples;
    private static int second=9;
    static void reset(){sampled=null;samples=null;second=9;}

    static void paint(GuiGraphics g,int w,int h,int mx,int my,int id,int[] s,HarborMenu m,int gold,FireView v,boolean wait){
        boolean sign=id==2||id==3, merchant=id>=45&&id<=48;
        String bg=switch(id){
            case 2,3,42,44->"shrine";
            case 10->"storm";
            case 8,9,VOTE->"ship";
            case 41,GAZE,49->"lake";
            case 40->s[38]==53?"ship":"port";
            default->"port";
        };
        String site=switch(id){
            case 1->"鱼市小码头";
            case 2->"神社求签";
            case 3->"神社香炉";
            case 6->"广场西侧";
            case 7->"海岛奇兵";
            case 8->s[3]==2?"河畔登船":"河畔码头";
            case 9,10->"海盗老巢";
            case GAZE->"大吉签";
            case VOTE->"全队表决";
            case 40->s[38]==52?"长堤巡堤站":s[38]==53?"船队补给船":"沉月水城";
            case 44->"风暴之眼";
            case 45,46,47,48->"沿途游商";
            case 50->"长堤灯塔";
            case 51->"船队海盗船";
            default->"沉月北市";
        };
        String art=switch(id){
            case 1->s[20]==1?"fisher":"nomad";
            case 2,3->"priest";
            case 6->"cat";
            case 7,8,10,51->"pirate";
            case 9,VOTE->"ship";
            case GAZE,44->"goddess";
            case 40->s[38]==53?"ship":s[38]==52?"port":"shop";
            case 41->"lake";
            case 42->"smith";
            case 43->"shop";
            case 49->"spellbook";
            case 50->"port";
            default->"nomad";
        };
        if(g!=null){
            String area=sign||id<=8?"第一层 · 花港":id==GAZE?"跨层保留":id==VOTE?"海岛奇兵":
                id==9||id==10?"海盗老巢":s[42]==2?"第二层 · 长堤":s[42]==3?"第三层 · 船队":
                id==44?"风暴之眼":"第四层 · 水城";
            head(g,w,h,bg,m.title,area,gold);
        }
        int margin=w/24,y=43,high=h-y-20,portrait=min(high-10,w*35/100);
        int start=margin,span=w-2*margin;
        int x=start+portrait+max(12,w/22),right=span-(x-start);
        if(sign){x=w/2+5;right=w-margin-x;}
        if(m.options.size()>2||merchant||id==49){x=w*39/100;right=w-margin-x;portrait=min(portrait,x-start-12);}
        if(g!=null){
            int offset=y+(high-portrait)/2-3;
            String plaque=switch(id){
                case 1->s[20]==1?"渔夫":"行商";
                case 2,3->"神社巫女";
                case 6->"橘猫";
                case 7->"悬赏官";
                case 8->"东岸码头";
                case 9,10->"海盗老巢";
                case GAZE->"奇异的力量";
                case 49->v!=null?FireCard.form(v.form,false):"十秒试射";
                default->merchant?"行囊里的余货":m.title;
            };
            portrait(g,art,plaque,start,offset,portrait,portrait);
            if(sign||id==6&&(s[27]!=0||s[28]!=0)){
                int side=min(74,portrait/2),left=min(x-side-7,start+portrait-side/3),top=offset+portrait-side;
                panel(g,left,top,side,side);
                LanternArt.draw(g,sign?(id==2?"sticks":"urn"):"box",left+3,top+3,side-6,side-6);
            }
            paper(g,x,y,right,high);
            int tagW=min(right-42,width(site)+24);
            box(g,x+11,y+10,tagW,16,PINE);
            g.m_280262_();
            CollectionBook.icon(g,m.symbol,x+14,y+12,12);
            label(g,x+28,y+14,fit(site,tagW-19),IVORY);
            String close="J  关闭";
            label(g,x+right-width(close)-11,y+14,close,OCHRE);
        }
        int rows=m.options.size()>=3?2:1;
        int bottom=y+high-35,top=bottom-(rows-1)*26;
        int bodyY=y+33;
        if(id==49&&v!=null&&v.levels!=null&&v.levels.length>=FireCard.COUNT){
            practice(g,mx,my,x+11,bodyY,right-22,top-bodyY-5,v,s[40]);
        }else if(g!=null){
            String lead=m.lead;
            if(id==1&&s[21]==0)lead=s[20]==1?"帮渔夫收网":"行商的货单";
            if(id==2&&s[22]==0)lead="摇签问运";
            if(id==6&&s[27]==0&&s[28]==0)lead=s[22]==4?"凶签尚未解除":"跟着橘猫找宝箱";
            int lh=FireHud.wrap(lead,right-24).size()>1?23:12;
            prose(g,x+12,bodyY,right-24,lh,lead,RUBY);
            divider(g,x+11,bodyY+lh+3,right-22);
            int detailY=bodyY+lh+11;
            String detail=m.detail;
            if(id==1&&s[20]==1&&s[21]==0)detail="帮忙收网可获得 4 金。放生则获得一次基础祝福免费刷新。两项只能选一项。";
            if(id==6&&s[27]==0&&s[28]==0&&s[22]!=4&&s[22]!=5)detail="摸摸橘猫，打听隐藏宝箱的位置。找到后靠近宝箱即可自动开启。";
            if(id==3)detail+="无可用祝福时不会扣费。";
            if(id==40&&s[38]==52)detail+="清理瞭望塔可解除北关侧射。";
            if(id==40&&s[38]==53)detail+="生命降到 35% 时回复 25% 最大生命，每人一次。";
            if(id==51)detail+="约 3.25 秒。";
            if(id==GAZE&&s[31]==1&&v!=null&&v.form>0){
                StringBuilder req=new StringBuilder();
                for(int gift:FireCard.GIFTS)if(FireCard.requiredForm(gift)==v.form){
                    if(req.length()>0)req.append("。");
                    req.append(FireCard.name(v.form,gift)).append(" · ").append(FireShrine.need(v,gift));
                }
                if(req.length()>0)detail=req.toString()+"。可跨层保留。";
            }
            if(id==2&&s[22]==0){
                // PortBook.slip splits the 100 equally likely results at 15, 40 and 85.
                String[] tier={"大吉","吉","平","凶"};
                String[] signText={"女神注视 · 跨层保留","下次基础祝福四选一","无变化","本层生命上限 −6"};
                String[] odds={"15%","25%","45%","15%"};
                int pitch=min(21,(top-detailY-4)/4);
                for(int i=0;i<4;i++){
                    int line=detailY+i*pitch;
                    box(g,x+12,line,24,13,i==0?RUBY:i==1?PINE:WOOD);
                    center(g,x+24,line+2,tier[i],IVORY);
                    label(g,x+41,line+2,fit(signText[i],right-81),INK);
                    label(g,x+right-12-width(odds[i]),line+2,odds[i],OCHRE);
                }
            }else if(merchant&&m.options.stream().noneMatch(c->c.action()>=60||c.action()<=-60)){
                // The server picks one stock item at each site. Other goods remain reference-only.
                int active=id==46&&s[37]==0?0:id-45;
                String[] goods={"刷新券 5 金","定向选牌 8 金","终点护盾 10 金","第五层护盾 15 金"};
                for(int i=0;i<4;i++){
                    int col=(right-18)/2,u=x+10+col*(i%2),row=detailY+18*(i/2);
                    box(g,u,row,col-3,16,i==active?PINE:0xffeed4a0);
                    center(g,u+(col-3)/2,row+4,fit(goods[i],col-7),i==active?IVORY:OCHRE);
                }
                prose(g,x+12,detailY+39,right-24,top-detailY-43,"此处仅售标亮的商品。"+detail,INK);
            }else{
                prose(g,x+12,detailY,right-24,top-detailY-4,detail,INK);
            }
        }
        int count=m.options.size(),cols=count==1?1:2;
        for(int i=0;i<count;i++){
            var opt=m.options.get(i);
            int left=x+10+(right-16)*(i%cols)/cols;
            int size=(right-16)/cols-5;
            int ay=top+26*(i/cols);
            boolean cancel=opt.action()==0;
            if(count==3&&i==2)size=right-21;
            int face=cancel?WOOD:opt.action()==21||opt.action()==5||opt.action()<0?JADE:RED;
            String caption=(i+1)+"  "+opt.title();
            if(button(g,left,ay,size,21,caption,face,mx,my,opt.available()&&(cancel||!wait))){
                HarborUI.submit(m,i,s);
                return;
            }
        }
    }

    private static void practice(GuiGraphics g,int mx,int my,int x,int y,int w,int h,FireView v,int remaining){
        if(sampled!=v){samples=LanternPractice.estimate(v);sampled=v;}
        int pitch=w/10,ay=y+49;
        if(g!=null){
            var row=samples[second];
            label(g,x,y,"满蓝预估  ·  第 "+(second+1)+" 秒",RUBY);
            String status=remaining>0?"实测中  "+remaining+" 秒":"十秒试射";
            label(g,x+w-width(status),y,status,PINE);
            String[] labels={"累计主击","主击伤害","模拟余蓝"};
            for(int i=0;i<3;i++){
                int u=x+w*i/3,d=w/3-2;
                panel(g,u,y+13,d,30);
                center(g,u+d/2,y+18,labels[i],IVORY);
                String value=switch(i){case 0->row.shots()+" 次";case 1->""+row.damage();default->""+row.mana();};
                center(g,u+d/2,y+30,fit(value,d-6),AMBER);
            }
            if(h>=79)label(g,x,ay+22,fit("回退 "+row.fallback()+" 次。未计暴击和共鸣。",w),INK);
            if(h>=92)label(g,x,ay+34,fit("实测取当前蓝量，不扣金，不计战报。",w),PINE);
        }
        for(int i=0;i<10;i++){
            int a=x+pitch*i;
            if(button(g,a,ay,pitch-1,17,""+(i+1),second==i?JADE:WOOD,mx,my,true))second=i;
        }
    }
}
