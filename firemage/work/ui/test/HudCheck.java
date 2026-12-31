package io.embercrypt.client;

import io.embercrypt.*;
import com.mojang.blaze3d.vertex.PoseStack;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.Water;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import static io.embercrypt.FireCard.*;

public final class HudCheck extends GuiGraphics {
    final int w,h;
    Frame f;
    FireView v;
    static int cases;
    final Map<String,int[]> labels=new LinkedHashMap<>();
    final List<int[]> boxes=new ArrayList<>();
    HudCheck(int w,int h){this.w=w;this.h=h;}
    public int m_280182_(){return w;}
    public int m_280206_(){return h;}
    void check(boolean b,String msg){if(!b)throw new AssertionError(w+"x"+h+" "+msg+" "+labels.keySet());}
    int tx,ty,depth;
    float zoom=1;
    final PoseStack pose=new PoseStack(){
        public void m_85836_(){depth++;}
        public void m_85849_(){depth--;tx=0;ty=0;zoom=1;}
        public void m_85837_(double x,double y,double z){tx=(int)x;ty=(int)y;}
        public void m_85841_(float x,float y,float z){zoom=x;}
    };
    public PoseStack m_280168_(){return pose;}
    public int m_280488_(Font font,String s,int x,int y,int color){
        x=tx+Math.round(x*zoom);
        y=ty+Math.round(y*zoom);
        int height=Math.round(8*zoom);
        check(!s.contains("…")&&!s.endsWith("..."),"truncated "+s);
        int right=x+Math.round(font.m_92895_(s)*zoom);
        check(x>=0&&y>=0&&right<=w&&y+height<=h,"clip "+s);
        for(var a:boxes)check(x>=a[2]||right<=a[0]||y>=a[1]+a[3]||a[1]>=y+height,"overlap "+s+" at "+x+","+y);
        boxes.add(new int[]{x,y,right,height});labels.put(s,new int[]{x+2,y+4,color});return 0;
    }
    void reset(){check(depth==0,"pose stack leaked");labels.clear();boxes.clear();cases++;}
    void set(String key,Object value)throws Exception{
        var a=VaultNet.class.getDeclaredField(key);a.setAccessible(true);a.set(null,value);
    }
    void scene(int token)throws Exception{
        v=FireView.view=new FireView();
        v.mode=token==0?0:1;v.origin=42;v.offer=token;v.token=token;v.coins=97;v.price=6;v.level=3;
        v.mana=99;v.max=100;v.regen=4.5f;v.speed=1.1f;v.power=1.5f;v.cdr=.05f;v.crit=.38f;v.critDmg=1.8f;
        f=new Frame(0,2,97,0,0,token,0,0,0,0,0,1,42,0,0);
        set("latest",f);
        set("water",new Water(42,token,0,3,false,List.of(),List.of(),Collections.nCopies(Blessings.Card.values().length,0)));
    }
    void draw(){reset();WaterHud.render(this,w,h,f);}
    void cmd(int n){check(v.sent==n,"expected "+n+" got "+v.sent);v.sent=-1;}
    void click(String label,int action){
        var pos=labels.get(label);check(pos!=null,"no "+label);
        VaultView.u=2.*pos[0]/w-1;VaultView.v=2.*pos[1]/h-1;
        check(WaterHud.click(w,h,f),"got thru");cmd(action);
    }
    void tactical(int mode){
        ItemStack empty=ItemStack.f_41583_;
        var choices=List.of(new Loadout.Choice(1,Weapon.SPELL,new ItemStack(1,1,1)));
        var stats=List.of(new Tactics.Stats(2500,1875,0,0,2900,17500,10000));
        var data=new Tactics.Sheet(5,mode,42,choices,stats,Collections.nCopies(5,empty),List.of(),0);
        var screen=new TacticalScreen(data,null);
        reset();screen.m_88315_(this,-1,-1,0);
        if(mode!=Tactics.BOOK){check(labels.containsKey("出征准备"),"prep");return;}
        check(labels.containsKey("法强")&&labels.containsKey("咏速"),"stats");
        int[] toggle=labels.get("祝福 · 自动弹出 开");
        check(toggle!=null,"E preference");
        screen.m_6375_(toggle[0],toggle[1],0);cmd(v.offer==0?17:-1);
        for(int tab=1;tab<=3;tab++){
            screen.m_7933_(49+tab,0,0);
            check(screen.tab==tab&&screen.fireFilter==0,"tab reset");
            for(int filter=0;filter<(tab==1?1:6);filter++){
                if(filter>0){
                    int[] pos=labels.get((tab==2?FireIndex.MINE:FireIndex.CODEX)[filter]);
                    check(pos!=null,"no filter "+filter);
                    screen.m_6375_(pos[0],pos[1],0);
                }
                int count=FireIndex.rows(v,tab,filter).size();
                if(tab==3&&filter==1)check(count==24,"all four talent families");
                for(int i=0;i<Math.max(1,count);i++){
                    reset();screen.m_88315_(this,-1,-1,0);
                    check(screen.total==count&&screen.row==i&&screen.fireFilter==filter,"tab count "+tab+" "+filter+" "+i);
                    if(tab==1&&i==0){
                        check(labels.containsKey("主击火伤")&&labels.containsKey("主击频率")&&labels.containsKey("施法耗蓝"),"live rates");
                        if(v.form==2)check(labels.containsKey("实际蓄力"),"effective charge");
                        if(v.form>0)check(labels.containsKey("当前续航"),"sustain");
                    }
                    if(count>0)screen.m_7933_(264,0,0);
                }
            }
        }
    }
    void schedule()throws Exception{
        scene(0);
        v.waiting=2;v.deferred=true;v.hand=new int[]{0,2,4};
        draw();click("待选 ×2  K",16);WaterHud.key(75,f);cmd(16);
        draw();click("Lv.3",16);
        v.near=v.canOpen=true;draw();click("集市 J",4);
        v.near=v.canOpen=false;
        f=new Frame(0,Journey.Phase.COMBAT.ordinal(),97,0,0,0,0,0,0,0,0,1,42,0,0);
        set("latest",f);
        draw();click("战后选 ×2  K",16);
        v.queued=true;draw();click("已预约 ×2  K",16);
        v.queued=false;v.deferred=false;v.autoDraft=false;v.hand=new int[0];
        draw();click("战后选 ×2  K",16);
        scene(76);
        v.hand=new int[]{0,2,4};v.waiting=5;
        draw();click("稍后 K",15);click("自动弹出 开",17);WaterHud.key(75,f);cmd(15);
        v.autoDraft=false;draw();click("自动弹出 关",17);
        v.levels[14]=v.levels[15]=v.levels[16]=2;v.pending=18;
        v.mode=4;v.shopping=true;
        draw();click("返回游商",14);WaterHud.key(75,f);cmd(-1);WaterHud.key(74,f);cmd(14);
        v.pending=-1;draw();WaterHud.key(75,f);cmd(-1);WaterHud.key(74,f);cmd(5);
    }
    void harvest()throws Exception{
        Minecraft mc=Minecraft.m_91087_();
        mc.f_91073_=new ClientLevel(){
            final BlockState air=new BlockState(){public boolean m_60795_(){return true;}};
            public BlockState m_8055_(net.minecraft.core.BlockPos p){return air;}
        };mc.f_91074_=new LocalPlayer();
        scene(0);
        int seed=Moon.EXPEDITION+529;
        f=f.route(seed,0,0);set("latest",f);
        var queue=VaultNet.class.getDeclaredField("harvests");queue.setAccessible(true);
        @SuppressWarnings("unchecked")
        var events=(ArrayDeque<VaultNet.HarvestCue>)queue.get(null);
        events.add(new VaultNet.HarvestCue(0,0,0,42,seed,0,3,2));
        events.add(new VaultNet.HarvestCue(0,0,0,42,seed,0,7,1));
        events.add(new VaultNet.HarvestCue(0,0,0,42,seed,0,11,5));
        events.add(new VaultNet.HarvestCue(0,0,0,43,seed,0,99,100));
        var camera=new Navigation.Camera(0,1.5,0,12,w/(double)h);
        int[] first=null;
        String[] order={"+3","+2","+7","+1","+11","+5"};
        var seen=new LinkedHashSet<String>();
        var dealt=new LinkedHashSet<String>();
        for(int tick=0;tick<=57;tick++){
            Harvest.tick(true);
            reset();Harvest.draw(this,camera,.5f);
            if(tick==0){
                var field=Harvest.class.getDeclaredField("motes");field.setAccessible(true);
                check(!((Collection<?>)field.get(null)).isEmpty(),"motes");
            }
            check(!labels.containsKey("+99")&&!labels.containsKey("+100"),"wrong world");
            if(tick<16)check(labels.isEmpty(),"before arrival");
            if(tick==16){
                first=labels.get("+3");
                check(first!=null&&first[1]<h/2&&first[1]>=h/2-21,"starts above the player");
            }
            for(var e:labels.entrySet()){
                int[] pos=e.getValue();
                int i=Arrays.asList(order).indexOf(e.getKey());
                check(i>=0&&tick>=16+5*i&&tick<31+5*i,"individual timing");
                check(Math.abs(pos[0]-w/2)<=15,"near player");
                if(seen.add(e.getKey())){
                    check(tick==16+5*i&&Math.abs(pos[0]-first[0])<=3&&pos[1]==first[1],"one shared start");
                }
            }
            if(tick==21){
                check(labels.get("+3")[1]==first[1]-12,"rises clear of next receipt");
                check(labels.get("+2")[1]==first[1],"XP anchored at gold start");
            }
            if(tick>=56)check(labels.isEmpty(),"expiry");
            reset();Harvest.deal(this);
            check(labels.size()<=1,"one centered receipt over cards");
            for(var pos:labels.values())check(pos[1]<17&&Math.abs(pos[0]-w/2)<=3,"outside card panel");
            dealt.addAll(labels.keySet());
        }
        check(List.copyOf(seen).equals(Arrays.asList(order))&&seen.equals(dealt),"each receipt shown");

        // A moving orthographic view should carry both receipts along with the hero.
        var shifted=new Navigation.Camera(-3,1.5,3,12,w/(double)h);
        int projected=VaultHud.sx(w,shifted.project(0,1.95,0).x());
        events.add(new VaultNet.HarvestCue(0,0,0,42,seed,0,18,22));
        for(int tick=0;tick<=36;tick++){
            Harvest.tick(true);
            if(tick!=21)continue;
            for(float pt:new float[]{0,.25f,.999f,1}){
                reset();Harvest.draw(this,shifted,pt);
                check(labels.size()==2,"both visible after movement");
                for(var pos:labels.values())check(Math.abs(pos[0]-projected)<=3,"camera follows player");
                check(labels.get("+22")[1]-labels.get("+18")[1]>=11,"icon clearance");
            }
        }

        // Under load the only sums allowed are same-kind, not-yet-drawn
        // receipts. Inspect each pop at its start and preserve both totals.
        for(int i=0;i<100;i++)events.add(new VaultNet.HarvestCue(0,0,0,42,seed,0,31,20));
        long sumGold=0,sumXp=0;
        for(int tick=0;tick<70;tick++){
            Harvest.tick(true);reset();Harvest.draw(this,camera,.5f);
            if(tick>=16&&(tick-16)%5==0&&!labels.isEmpty()){
                var latest=labels.entrySet().stream().max(Comparator.comparingInt(e->e.getValue()[1])).get();
                if(latest.getValue()[1]!=first[1])continue;
                int amount=Integer.parseInt(latest.getKey());
                if((latest.getValue()[2]&0xffffff)==(PickupHud.Kind.GOLD.tint&0xffffff))sumGold+=amount;
                else sumXp+=amount;
            }
            if(tick>=61)check(labels.isEmpty(),"bounded burst latency");
        }
        check(sumGold==3100&&sumXp==2000,"burst total "+sumGold+"/"+sumXp);
        events.add(new VaultNet.HarvestCue(0,0,0,42,seed,0,31,20));
        Harvest.tick(true);Harvest.tick(false);
        for(int tick=0;tick<30;tick++){
            Harvest.tick(true);reset();Harvest.draw(this,camera,.5f);
            check(labels.isEmpty(),"reset");
        }
        Harvest.tick(false);mc.f_91073_=null;mc.f_91074_=null;
    }
    void market()throws Exception{
        scene(122);
        v.mode=4;v.shopping=true;
        draw();click("游商",-1);
        for(int id:ECHOES){
            draw();click(name(0,id),-1);draw();click("购买  20 金",20+id);
        }
        v.levels[23]=1;draw();click("升级  20 金",43);
        v.levels[22]=1;v.levels[14]=1;
        draw();click("焚地",-1);draw();click("选替换  20 金",37);
        v.pending=17;
        draw();click("落雷",11);click("炎狱牵引",12);click("烈焰追猎",13);click("返回游商",14);
        v.pending=-1;
        draw();click("锻造 · 形态",-1);draw();click("请先晋升",-1);
        v.form=2;draw();click("4  烈焰吐息",-1);draw();click("需要烈焰风暴",-1);
        v.form=1;v.levels[27]=1;
        check(FireDesk.preview(v,2).windupTicks()==20,"orb casting preview");
        v.levels[27]=0;draw();click("改造  20 金",8);
        v.form=3;draw();click("1  烈焰风暴",-1);draw();click("还原  5 金",6);
        for(int id:TALENTS)v.levels[id]=1;
        draw();click("2  爆裂火球",-1);draw();click("重铸  30 金",7);
        draw();click("3  焚天箭雨",-1);draw();click("重铸  30 金",9);
        v.coins=9;draw();click("还差 21 金",-1);WaterHud.key(257,f);cmd(-1);v.coins=97;
        click("锻造 · 铭刻",-1);draw();click("条件未满足",-1);
        for(int id:BASE)v.levels[id]=2;
        v.levels[16]=1;
        for(int id:MARKS){
            WaterHud.key(49+id-24,f);cmd(-1);
            draw();click("铭刻  "+price(id)+" 金",20+id);
        }
        v.form=0;draw();WaterHud.key(50,f);cmd(-1);draw();check(labels.keySet().stream().anyMatch(l->l.contains("晋升+1")),"mark progress");
        v.form=3;v.etched=true;draw();click("本站已铭刻",-1);
        click("女神像",-1);draw();click("条件未满足",-1);
        for(int id:MARKS)v.levels[id]=1;
        v.levels[17]=v.levels[18]=1;
        for(int id:GIFTS){
            v.form=requiredForm(id);
            int[] shown=FireShrine.list(v);
            check(shown.length==(v.form==2?2:1),"per-spell filter");
            for(int j=0;j<shown.length;j++){
                check(requiredForm(shown[j])==v.form,"inactive spell hidden");
                if(shown[j]==id)WaterHud.key(49+j,f);
            }
            cmd(-1);draw();click("祈愿",20+id);
        }
        v.prayed=true;draw();click("本站已祈愿",-1);
        v.prayed=false;v.form=0;draw();click("暂无可选",-1);
        WaterHud.key(257,f);cmd(-1);
        v.form=2;
        v.levels[26]=0;
        draw();
        check(labels.containsKey("缺 炽烈魔核"),"missing condition without click");
        click("只看可选 关 F",-1);
        draw();check(Arrays.equals(FireShrine.list(v),new int[]{32}),"available only");
        click("祈愿",52);WaterHud.key(257,f);cmd(52);
        v.levels[32]=1;
        draw();WaterHud.key(257,f);cmd(-1);click("暂无可选",-1);
        click("只看可选 开 F",-1);draw();
        check(labels.containsKey("互斥")&&labels.containsKey("已激活"),"purchased and excluded states");
        WaterHud.key(49,f);draw();click("传说互斥",-1);
        WaterHud.key(50,f);draw();click("已激活",-1);
        v.levels[32]=0;v.levels[29]=1;draw();click("传说互斥",-1);
        v.levels[29]=0;v.levels[13]=0;v.levels[26]=1;draw();
        check(labels.containsKey("缺 过度蓄能"),"talent not ready");
        for(int id:TALENTS)v.levels[id]=0;
        draw();check(labels.containsKey("缺 过度蓄能、其他专属"),"both missing");
        WaterHud.key(70,f);draw();click("暂无可选",-1);
        WaterHud.key(70,f);draw();
        click("离开 J",5);
        WaterHud.key(74,f);cmd(5);WaterHud.key(66,f);cmd(-1);
    }
    void drafts()throws Exception{
        scene(123);v.mode=2;v.insights=1;v.progress=4;v.premium=true;
        draw();click("保留领悟 K",19);click("拆为 2 次基础",18);WaterHud.key(75,f);cmd(19);
        v.mode=3;v.progress=5;v.premium=false;
        draw();click("稍后晋升 K",15);click("普攻专精 · 敬请期待",-1);
        for(int i=0;i<3;i++){
            int form=FireDesk.PATHS[i];
            click((i+1)+"  "+form(form,false),5+form);WaterHud.key(49+i,f);cmd(5+form);
        }
        v.mode=5;v.form=1;draw();WaterHud.key(49,f);cmd(-1);
        for(int form=0;form<=4;form++){
            v.form=form;
            v.mode=form==0?1:2;v.premium=form>0;
            int[] cards=form==0?BASE:TALENTS;
            for(int i=0;i<cards.length;i++){
                int id=cards[i];v.hand=new int[]{id,cards[(i+1)%cards.length],cards[(i+2)%cards.length]};
                v.levels[id]=id==3?3:0;
                draw();click(name(form,id),0);WaterHud.key(51,f);cmd(2);
                if(form>0){click("保留 K",19);click("拆为 2 次基础",18);}
            }
        }
        scene(123);v.form=2;v.mode=2;
        v.levels[9]=1;v.levels[26]=1;v.hand=new int[]{13,11,21};
        draw();check(labels.containsKey("祈愿 · 聚聚爆"),"new gift preview");
        v.levels[13]=1;v.levels[32]=1;v.hand=new int[]{10,11,21};draw();
        check(labels.containsKey("原效果暂停")&&labels.containsKey("聚焰 +1 层"),"future talent conversion");
        check(FireIndex.status(v,9).equals("已转化")&&FireIndex.status(v,13).equals("已得"),"converted and kept");
        v.crit=.8f;v.critDmg=2;
        check("100% / 215%".equals(FireShrine.critical(v,3)),"critical conversion");
        v.levels[10]=v.levels[11]=1;
        tactical(Tactics.BOOK);
        scene(123);
        v.mode=1;v.form=0;v.levels[0]=2;v.levels[1]=1;v.hand=new int[]{1,7,4};v.progress=4;
        draw();
        check(labels.containsKey("铭刻 · 碎瞳")&&labels.containsKey("可晋升 · 4 → 5/5"),"imprint and promotion preview");
        v.progress=0;
        draw();
        check(labels.keySet().stream().anyMatch(t->t.contains("晋升 +1")),"new run progression");
        v.progress=4;v.levels[7]=1;v.levels[6]=1;draw();
        check(labels.containsKey("可晋升 · 迅捷施法"),"dual unlock");
        v.mode=1;v.premium=false;v.hand=new int[]{0};draw();click("月瞳",0);
        v.offer++;draw();WaterHud.key(49,f);cmd(-1);
    }
    void run()throws Exception{
        scene(0);
        v.near=v.canOpen=true;draw();click("集市 J",4);
        for(int i=0;i<3;i++){
            var map=Atlas.generate(Moon.EXPEDITION+529,i);
            check(VoyageBar.tip(map,0,i+1).contains("集市"),"market route");
            check(VoyageBar.tip(map,0,6).contains("集市"),"exit market");
            check(VoyageBar.badge(map,0,6).equals("终点"),"exit label");
        }
        for(int i=0;i<=4;i++){
            v.form=i;v.recovering=i>0;
            v.levels[14]=v.levels[22]=v.levels[23]=2;
            v.timers[0]=39;v.timers[6]=20;v.timers[7]=77;
            draw();tactical(Tactics.BOOK);
            v.recovering=false;v.levels[20]=1;v.speed=1.5f;v.streak=41;v.levels[10]=1;
            tactical(Tactics.BOOK);
            if(i==3)check(FireHud.liveRows(v)[3][1].equals("12 /秒"),"dormant rage");
            if(i==1)check(FireHud.liveRows(v)[0][1].equals("15.47 发/秒"),"hot barrage");
            v.levels[20]=v.levels[10]=0;v.speed=1.1f;
        }
        v.form=3;
        for(int id:GIFTS)v.levels[id]=1;
        for(int id:MARKS)v.levels[id]=1;
        for(int id:TALENTS)v.levels[id]=1;
        for(int id:BASE)v.levels[id]=cap(id);
        tactical(Tactics.BOOK);
        tactical(Tactics.PREP);
        reset();new TacticalScreen(null,f).m_88315_(this,-1,-1,0);
        check(labels.keySet().stream().noneMatch(s->s.contains("进化")),"legacy settlement");
        market();drafts();schedule();harvest();
    }
    public static void main(String[] argv)throws Exception{
        for(int[] dims:new int[][]{{320,180},{360,200},{400,240},{640,360}})new HudCheck(dims[0],dims[1]).run();
        System.out.println(cases+" fire GUI checks passed");
    }
}
