package io.embercrypt.client;

import io.embercrypt.FireCard;
import io.embercrypt.FireView;
import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.WaterHud.*;
import static io.embercrypt.client.FireHud.*;
import static java.lang.Math.*;

/** A list and a detail pane in the original TacticalScreen. The catalogue is
 * read-only and doesn't need extra keybinds, new screens or server packets. */
final class FireIndex {
    private FireIndex(){}
    static final String[] MINE={"全部","属性","专属","共鸣","铭刻","女神"};
    static final String[] CODEX={"属性","专属","共鸣","铭刻","女神","异常"};
    static final int[][] GROUPS={FireCard.BASE,FireCard.TALENTS,FireCard.ECHOES,FireCard.MARKS,FireCard.GIFTS};
    static final String[][] STATUS={
        {"灼烧","主击可叠加灼烧。重复命中延长持续时间，炽烈魔核将上限提高至15层，持续6秒。","引燃消耗层数追加爆炸伤害"},
        {"削甲","焰涌令敌人护甲降低20%，持续5秒。吐息的熔甲使护甲降低30%，持续3秒。","同时生效时取最高值"},
        {"烙印","烈焰吐息获得炙烤烙印后，喷吐在敌人身上逐层留下印记，每层让后续喷吐增伤10%。","最多5层"},
        {"牵引","炎狱牵引将敌人拉向中心，再引发爆炸。爆裂火球的引力熔核也能聚拢敌人。","首领免疫强制位移"}
    };

    // Talent ids are per-form. Encode the preview form above the card id in
    // catalogue rows only, so a reforge cannot grant another form's talents.
    static List<Integer> rows(FireView v,int tab,int filter){
        var out=new ArrayList<Integer>();
        if(tab==1){
            out.add(v.form);
            for(int f=0;f<=4;f++)if(f!=v.form)out.add(f);
        }else if(tab==2){
            for(int i=0;i<GROUPS.length;i++)if(filter==0||filter==i+1)
                for(int id:GROUPS[i])if(v.lv(id)>0&&(!FireCard.talent(id)||v.form>0))out.add(id);
        }else if(filter==1){
            for(int i=0;i<4;i++){
                int f=(max(1,v.form)-1+i)%4+1;
                for(int id:FireCard.TALENTS)out.add(f*64+id);
            }
        }else if(filter==5){
            for(int i=0;i<STATUS.length;i++)out.add(i);
        }else for(int id:GROUPS[filter])out.add(id);
        return out;
    }
    static int role(FireView v,int key){return key<64?v.form:key/64;}
    static int owned(FireView v,int key){return role(v,key)==v.form?v.lv(key%64):0;}
    static String status(FireView v,int key){
        int id=key%64,n=owned(v,key);
        if(n>0){
            if(!FireCard.active(v.form,id))return "休眠";
            if(FireChoice.converted(v,id))return "已转化";
            return FireCard.cap(id)>1?"Lv."+n:"已得";
        }
        if(FireShrine.blocked(v,id))return "互斥";
        return (FireCard.mark(id)||FireCard.gift(id))&&FireCard.ready(v.form,v.levels,id)?"可取":"";
    }
    static void draw(TacticalScreen s,GuiGraphics g,int x,int y,int w,int h,FireView v){
        boolean spells=s.tab==1,mine=s.tab==2;
        if(!spells){
            String[] filters=mine?MINE:CODEX;
            for(int i=0;i<filters.length;i++){
                int k=i,left=x+w*i/filters.length,span=x+w*(i+1)/filters.length-left-1;
                int group=mine?i-1:i;
                int ink=group>=0&&group<GROUPS.length?CardStyle.tone(GROUPS[group][0]):WHITE;
                s.button(g,left,y,span,15,filters[i],s.fireFilter==i?ink:DIM,s.fireFilter==i,()->{
                    s.fireFilter=k;s.row=0;s.offset=0;
                });
            }
            y+=18;h-=18;
        }
        boolean notes=s.tab==3&&s.fireFilter==5;
        List<Integer> list=rows(v,s.tab,s.fireFilter);
        s.total=list.size();s.visible=max(1,(h-18)/20);
        s.row=max(0,min(s.row,s.total-1));s.offset=s.row/s.visible*s.visible;
        if(s.total==0){
            frame(g,x,y,w,h,BASE,EDGE);
            center(g,x+w/2,y+h/2-10,"尚未获得此类祝福",WHITE);
            center(g,x+w/2,y+h/2+4,"在图鉴中查看来源与配方",DIM);return;
        }
        int left=min(158,max(108,w*36/100)),pitch=min(25,(h-18)/s.visible);
        for(int i=s.offset;i<min(s.total,s.offset+s.visible);i++){
            int row=i,key=list.get(i),id=key%64,top=y+pitch*(row-s.offset),mid=top+(pitch-2)/2;
            boolean over=s.hit(x,top,left,pitch-2,()->s.row=row);
            boolean chosen=i==s.row;
            int tint=spells?HEAT:notes?SKY:CardStyle.tone(id);
            frame(g,x,top,left,pitch-2,chosen?FOCUS:BASE,over?WHITE:chosen?tint:EDGE);
            if(!spells&&!notes)box(g,x+1,top+1,2,pitch-4,tint);
            String title=spells?FireCard.form(id,false):notes?STATUS[id][0]:FireCard.name(role(v,key),id);
            String state=spells?(id==v.form?"当前":id==3?"改造":""):notes?"":status(v,key);
            int right=x+left-5-width(state);
            icon(g,spells?FORMS[id]:notes?EMBLEMS[id+14]:EMBLEMS[id],x+3,mid-7,14);
            label(g,x+20,mid-4,fit(title,right-x-22),chosen?WHITE:DIM);
            label(g,right,mid-4,state,state.equals("休眠")?DIM:state.equals("互斥")?BLAZE:tint);
        }
        int bottom=y+h-16;
        s.button(g,x,bottom,23,16,"<",SKY,false,()->s.browse(-1));
        center(g,x+left/2,bottom+4,(s.row+1)+" / "+s.total,DIM);
        s.button(g,x+left-23,bottom,23,16,">",SKY,false,()->s.browse(1));
        int key=list.get(s.row),id=key%64,role=role(v,key),rank=owned(v,key);
        x+=left+5;w-=left+5;
        frame(g,x,y,w,h,BASE,spells||notes?EDGE:CardStyle.tone(id));
        if(!spells&&!notes&&FireCard.talent(id))CardStyle.flame(g,x,y,w,h,id);
        if(spells&&id==v.form){ledger(g,v,x,y,w,h);return;}
        int cx=x+w/2,tone=spells?HEAT:notes?SKY:CardStyle.tone(id);
        String title,tag,info,foot;
        if(spells){
            title=FireCard.form(id,false);
            tag=FireDesk.MOTIFS[id]+" · 基础值";
            info=FireCard.basic(id);
            foot=id==0?"缺蓝自动回退 · 不与主法术同发":
                id==3?"锻造场 · 烈焰风暴改造 20 金":
                (v.form==0?"法术或火法 "+v.progress+"/5":"锻造场重铸")+" · "+FireDesk.FORGE[id];
        }else if(notes){
            title=STATUS[id][0];tag="异常状态";info=STATUS[id][1];foot=STATUS[id][2];
        }else{
            int shown=max(1,rank);
            title=FireCard.name(role,id)+(FireCard.cap(id)>1?" · "+shown+" 级":"");
            tag=CardStyle.words(role,id);
            info=role==v.form?effect(v,id,shown):FireCard.desc(role,id,shown);
            if(FireCard.gift(id)||FireCard.mark(id)){
                if(rank>0){
                    foot=FireCard.active(v.form,id)?"已生效 · 前置祝福不消耗":
                        "休眠 · 切回"+FireCard.form(FireCard.requiredForm(id),false)+"后生效";
                }else{
                    String site=FireCard.mark(id)?"铭刻 "+FireCard.price(id)+" 金":"女神祝福";
                    tag=site+" · "+(id==24||id==28?"通用":id==25||id==27?"法术":"火法")+" · "+(FireCard.ready(v.form,v.levels,id)?"条件已满足":"需集齐前置");
                    foot=FireCard.recipe(v.form,v.levels,id);
                }
            }else if(FireCard.talent(id)){
                if(role==v.form&&FireChoice.converted(v,id)){
                    tag="聚聚爆 · "+(rank>0?"已转为聚焰":"获得后转为聚焰");
                    foot="原效果暂停 · 每项基础火伤+12、暴击+10%";
                }else foot=rank>0?"重铸时返还 1 次领悟":"晋升后用精英领悟选择";
            }else if(FireCard.resonance(id)){
                foot=rank==0?"共鸣商 · "+FireCard.price(id)+" 金 · 最多装备 3 个":"已装备 · "+time(v,id)+(rank<3?" · 共鸣商升级":" · 满级");
            }else foot=FireCard.spell(id)?"升级三选一 · 重复计入晋升":"升级三选一 · 不计晋升";
        }
        if(!spells&&!notes&&id==32){
            info="保留过度蓄能。其余专属各转火伤+12、暴击+10%。半径7格起，每层再加0.5。无伤聚怪。溢出暴击转1.5倍暴伤";
            if(rank==0)foot=FireShrine.blocked(v,id)?"已选二重日蚀 · 互斥":"火球 · 过度蓄能 + 任一其他专属";
            else if(FireCard.active(v.form,id))foot="已转化 "+io.embercrypt.FireRates.layers(v.levels)+" 项 · 与二重日蚀互斥";
        }
        center(g,cx,y+5,fit(title,w-10),tone);
        CardStyle.tags(g,cx,y+16,w-10,tag);
        int footer=min(3,wrap(foot,w-12).size())*10+4;
        prose(g,cx,y+28,w-12,h-30-footer,info,WHITE);
        box(g,x+7,y+h-footer-1,w-14,1,EDGE);
        prose(g,cx,y+h-footer+1,w-12,footer-1,foot,MINT);
    }
}
