package io.embercrypt.client;

import io.embercrypt.*;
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
    public int m_280488_(Font font,String s,int x,int y,int color){
        int right=x+font.m_92895_(s);
        check(x>=0&&y>=0&&right<=w&&y+8<=h,"clip "+s);
        for(var a:boxes)check(x>=a[2]||right<=a[0]||y>=a[1]+8||a[1]>=y+8,"overlap "+s+" at "+x+","+y);
        boxes.add(new int[]{x,y,right});labels.put(s,new int[]{x+2,y+4,color});return 0;
    }
    void reset(){labels.clear();boxes.clear();cases++;}
    void set(String key,Object value)throws Exception{
        var a=VaultNet.class.getDeclaredField(key);a.setAccessible(true);a.set(null,value);
    }
    void scene(int token)throws Exception{
        v=FireView.view=new FireView();
        v.origin=42;v.offer=token;v.token=token;v.coins=97;v.price=6;v.level=3;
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
        screen.m_6375_(toggle[0],toggle[1],0);cmd(17);
        for(int tab=1;tab<=4;tab++){
            screen.m_7933_(49+tab,0,0);
            int count=FireHud.rows(v,tab).size();
            for(int i=0;i<count;i++){
                reset();screen.m_88315_(this,-1,-1,0);
                check(screen.total==count&&screen.row==i,"tab count");
                if(tab==2&&i==0){
                    check(labels.containsKey("主击火伤")&&labels.containsKey("主击频率")&&labels.containsKey("施法耗蓝"),"live rates");
                    if(v.form==2)check(labels.containsKey("实际蓄力"),"effective charge");
                    if(v.form>0)check(labels.containsKey("当前续航"),"sustain");
                }
                screen.m_7933_(264,0,0);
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
        draw();click("稍后 K",15);click("返回选牌",14);WaterHud.key(75,f);cmd(15);
        v.shopping=true;draw();WaterHud.key(75,f);cmd(-1);WaterHud.key(74,f);cmd(5);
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
            v.form=i;v.awake=i>0;v.recovering=i>0;
            v.levels[14]=v.levels[15]=v.levels[17]=2;
            v.timers[0]=39;
            draw();tactical(Tactics.BOOK);
            v.recovering=false;v.levels[20]=1;v.speed=1.5f;v.streak=41;v.levels[10]=3;
            tactical(Tactics.BOOK);
            if(i==3)check(FireHud.liveRows(v)[3][1].equals("19.2 /秒"),"rage + haste breath");
            if(i==1)check(FireHud.liveRows(v)[0][1].equals("15.47 发/秒"),"hot barrage");
            v.levels[20]=v.levels[10]=0;v.speed=1.1f;
        }
        tactical(Tactics.PREP);
        reset();new TacticalScreen(null,f).m_88315_(this,-1,-1,0);
        check(labels.keySet().stream().noneMatch(s->s.contains("进化")),"legacy settlement");
        scene(122);
        v.shopping=true;
        draw();click("2  爆裂火球",-1);draw();click("进阶  30 金",7);
        v.form=2;draw();click("觉醒  60 金",10);
        v.awake=true;draw();click("4  焚天箭雨",-1);draw();click("重铸  20 金",9);click("离开 J",5);
        WaterHud.key(74,f);cmd(5);
        WaterHud.key(66,f);cmd(-1);
        v.shopping=false;
        for(int form=1;form<=4;form++){
            v.form=form;
            for(int id=0;id<21;id++){
                v.premium=id%2==0;
                v.hand=new int[]{id,(id+1)%21,(id+2)%21};
                v.levels[id]=id==3?3:0;
                draw();
                click(name(form,id),0);WaterHud.key(51,f);cmd(2);
                check(labels.keySet().stream().noneMatch(s->s.contains("…")),"truncated");
            }
        }
        v.hand=new int[]{0};draw();click("月瞳",0);
        v.hand=new int[]{18,19,20};v.levels[14]=v.levels[15]=v.levels[16]=3;
        draw();click("灼烧",0);
        v.pending=18;draw();click("引雷",11);click("焰涌",12);click("引燃",13);click("返回选牌",14);
        v.offer++;draw();WaterHud.key(49,f);cmd(-1);
        schedule();harvest();
    }
    public static void main(String[] argv)throws Exception{
        for(int[] dims:new int[][]{{320,180},{360,200},{400,240},{640,360}})new HudCheck(dims[0],dims[1]).run();
        System.out.println(cases+" fire GUI checks passed");
    }
}
