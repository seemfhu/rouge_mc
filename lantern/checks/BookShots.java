package io.embercrypt.client;

import io.embercrypt.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.client.LanternPreview.*;

public final class BookShots {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void eliteClicks(int w,FireView v)throws Exception{
        scene(false);
        set(VaultNet.class,"channel",new SimpleChannel());set(FireView.class,"last",v);
        var g=new GuiGraphics();
        int button=Math.min(120,(w-16)*26/100);
        int center=Math.min(185,w-button*2-20),dist=center/2+button/2+6;
        for(int[] choice:new int[][]{{w/2+dist,165,3},{w/2-dist,165,19},{32,14,18}}){
            v.token++;SimpleChannel.last=null;
            FireHud.panel(g,w,180,0,0,v);
            FireHud.panel(null,w,180,choice[0],choice[1],v);
            check(new VaultNet.Action(160+choice[2],v.token).equals(SimpleChannel.last),"elite click "+choice[2]+" at "+w);
        }
    }
    private static void inputs()throws Exception{
        scene(false);var v=FireView.current();set(VaultNet.class,"channel",new SimpleChannel());
        v.mode=1;v.price=-1;v.hand=new int[]{0,4,7,6};
        for(int w:new int[]{240,320,360,480,640,854,1280}){
            int h=w*9/16;
            v.token++;SimpleChannel.last=null;
            var g=new GuiGraphics();
            FireHud.panel(g,w,h,0,0,v);
            LanternDeck.key(v,52);
            check(SimpleChannel.last==null,"numeric shortcut spent a ticket");
            LanternDeck.key(v,257);
            check(new VaultNet.Action(170,v.token).equals(SimpleChannel.last),"fourth card selection");
            SimpleChannel.last=null;LanternDeck.key(v,257);
            check(SimpleChannel.last==null,"repeat accepted");
            v.token++;LanternDeck.key(v,257);
            check(SimpleChannel.last==null,"unpainted ticket accepted");
            FireHud.panel(g,w,h,0,0,v);
            LanternDeck.key(v,VaultKeys.REROLL);
            check(new VaultNet.Action(163,v.token).equals(SimpleChannel.last),"free refresh");
            SimpleChannel.last=null;v.price=6;v.coins=0;v.token++;
            FireHud.panel(g,w,h,0,0,v);LanternDeck.key(v,VaultKeys.REROLL);
            check(SimpleChannel.last==null,"unfunded refresh");
            v.price=-1;
        }
        v.token++;v.mode=3;v.hand=new int[0];v.progress=5;
        LanternDeck.draw(new GuiGraphics(),480,270,0,0,v);
        LanternDeck.draw(null,480,270,393,140,v);check(SimpleChannel.last==null,"click spent a promotion ticket");
        LanternDeck.draw(null,480,270,240,245,v);
        check(new VaultNet.Action(169,v.token).equals(SimpleChannel.last),"arrow rain promotion");
        check(LanternBook.rows(v,false,0).size()==49,"all 49 catalogue entries");
        System.out.println("PASS book: 7 scaled drafts, four-card confirmation, stale/duplicate input, free and unaffordable refresh, promotion, 49 catalogue entries");
    }
    static TacticalScreen screen(){
        var page=new Tactics.Sheet(17,2,42,List.of(new Loadout.Choice(-1,Weapon.SPELL,ItemStack.f_41583_)),
            List.of(new Tactics.Stats(9200,2000,0,100,1600,5000,130)),Collections.nCopies(5,ItemStack.f_41583_),List.of(),0);
        return new TacticalScreen(page,null);
    }
    public static void main(String[] args)throws Exception{
        inputs();
        scene(false);var v=FireView.current();
        int w=480,h=270;
        v.token++;v.mode=1;v.progress=3;v.form=0;v.price=6;v.hand=new int[]{0,4,7};
        v.levels[0]=2;
        shot(args[0],"05-基础选牌",w,h,g->FireHud.panel(g,w,h,0,0,v));
        v.token++;v.mode=2;v.form=2;v.progress=5;v.insights=1;v.hand=new int[]{10,11,12};
        shot(args[0],"06-精英领悟",w,h,g->FireHud.panel(g,w,h,0,0,v));
        v.token++;v.mode=3;v.form=0;v.hand=new int[0];
        shot(args[0],"07-法术晋升",w,h,g->FireHud.panel(g,w,h,0,0,v));
        v.token++;v.mode=0;v.form=2;v.crit=.16f;v.critDmg=.5f;v.cdr=.05f;
        v.levels[1]=2;v.levels[2]=1;v.levels[3]=1;v.levels[9]=1;v.levels[13]=1;
        v.levels[16]=1;v.levels[14]=0;
        var s=screen();
        shot(args[0],"08-行旅背包",w,h,g->s.m_88315_(g,0,0,0f));
        check(s.tab==2&&s.total==11,"owned card view hooked into actual E screen "+s.tab+" / "+s.total);
        String[] scenes={"09-随行装备","10-法师属性","11-祝福图鉴"};
        for(int i=0;i<3;i++){
            s.m_7933_(50+i,0,0);
            shot(args[0],scenes[i],w,h,g->s.m_88315_(g,0,0,0f));
        }
        check(s.total==49&&s.tab==3,"codex key");
        s.m_6375_(274,241,0);
        check(s.row==s.visible,"codex next page");
        System.out.println("PASS E screen routing: real TacticalScreen, inventory tabs and catalogue paging");
    }
}
