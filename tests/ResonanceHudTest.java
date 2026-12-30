package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import io.embercrypt.Tactics.Sheet;
import io.embercrypt.VaultNet.Water;
import io.embercrypt.client.TacticalScreenTest.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.client.WaterHudTest.*;

/** The same server ranks drive a draft preview and the build book. View also
 * checks that no two text labels overlap or extend outside the screen. */
public final class ResonanceHudTest {
    private static List<Integer> ranks(Card... known){
        var ranks=new ArrayList<>(Collections.nCopies(Card.values().length,0));
        for(var c:known)ranks.set(c.ordinal(),1);
        return ranks;
    }
    private static void draft(View g,List<Integer> ranks,Card pick)throws Exception{
        set("latest",frame(29,2,0,12));
        set("water",new Water(ORIGIN,29,5,3,true,List.of(),List.of(pick,Card.CHANCE,Card.CRIT),ranks,6));
        VaultView.u=VaultView.v=-1;
        g.labels.clear();g.boxes.clear();VaultHud.render(g,VaultNet.frame());
        int[] key=g.at("1");
        VaultView.u=2d*key[0]/g.w-1;VaultView.v=2d*key[1]/g.h-1;
        g.labels.clear();g.boxes.clear();VaultHud.render(g,VaultNet.frame());
        g.at("刷新  6 金");
        check(g.labels.keySet().stream().noneMatch(s->s.contains("…")),"draft clipped "+g.labels.keySet());
    }
    private static void inspect(View g,int choice,List<Integer> ranks)throws Exception{
        var source=TacticalScreenTest.sheet(Tactics.PREP,0);
        set("latest",frame(0,2,0));
        set("water",new Water(ORIGIN,0,3,5,false,List.of(),List.of(),ranks));
        TacticalScreen.open(new Sheet(77,Tactics.BOOK,ORIGIN,List.of(source.choices().get(choice)),
            List.of(source.stats().get(choice)),source.gear(),source.charms(),0));
        g.show();g.click("共鸣");g.show();
    }
    private static void exercise(View g)throws Exception{
        for(Resonance r:Resonance.values()){
            draft(g,ranks(r.first),r.second);
            g.at("激活 "+r.title);g.at(r.title+" · "+r.detail);
            draft(g,ranks(r.second),r.first);
            g.at("激活 "+r.title);g.at(r.title+" · "+r.detail);
        }
        var steam=Resonance.STEAM;
        draft(g,ranks(Card.EMBER),Card.RIME);
        g.at("激活 "+steam.title);g.at(steam.title+" · "+steam.detail);
        g.at("选中觉醒 → 魔法箭");
        check(g.at("潮汐祝福 · 至多升两级")[1]>=24,"overlaps harvest receipt");
        check(WaterHud.click(g.w,g.h,VaultNet.frame()),"draft click");sent(0,29);
        draft(g,ranks(Card.EMBER,Card.CHAIN),Card.RIME);
        g.at("激活 2 组共鸣");
        check(g.labels.keySet().stream().anyMatch(s->s.contains(steam.title)&&s.contains(Resonance.WHITEOUT.title)),
            "two pair names on hover");
        draft(g,ranks(Card.EMBER,Card.RIME),Card.RIME);
        check(g.labels.keySet().stream().noneMatch(s->s.startsWith("激活")),"no repeat unlock on rank upgrade");
        inspect(g,3,ranks(Card.EMBER,Card.RIME));
        g.at(steam.title);g.at("已激活 · 自动生效");g.at(Card.EMBER.title);g.at(Card.RIME.title);
        g.at("0.6 秒内命中 · 冷却 1 秒");
        g.key(264);g.show();g.at("再选「引雷」激活");
        for(int i=0;i<6;i++){
            check(g.labels.keySet().stream().noneMatch(s->s.contains("…")),"clipped pairing");
            g.key(264);g.show();
        }
        g.key(51);g.show();g.at("进化");g.key(52);g.show();g.at("已激活 · 自动生效");
        g.key(69);
        inspect(g,2,ranks(Card.CHARGE,Card.DRAW));
        g.at(Resonance.LANCE.title);g.at("已激活 · 自动生效");
        check(!g.labels.containsKey(steam.title),"mage pair leaked to bow");
        set("water",new Water(ORIGIN+1,0,0,1,false,List.of(),List.of(),ranks(Card.CHARGE,Card.DRAW)));
        g.show();g.at("两张各 1 级自动激活");g.key(69);
        inspect(g,0,ranks(Card.LEECH,Card.HEAVY));
        g.at(Resonance.BLOOD_EDGE.title);g.at("已激活 · 自动生效");g.key(69);
        for(int choice:new int[]{0,2,3}){
            inspect(g,choice,ranks(Card.values()));
            for(int i=0;i<Resonance.values().length;i++){
                g.at("已激活 · 自动生效");
                check(g.labels.keySet().stream().noneMatch(s->s.contains("…")),"clipped pairing "+g.labels.keySet());
                g.key(264);g.show();
            }
            g.key(69);
        }
        check(SimpleChannel.last==null,"book never issues gameplay commands");
    }
    public static void main(String[] args)throws Exception{
        Minecraft.m_91087_().f_91074_=new LocalPlayer();
        set("channel",new SimpleChannel());
        exercise(new View(256,180));exercise(new View(256,224));exercise(new View(320,240));
        exercise(new View(427,240));exercise(new View(854,480));
        System.out.println("Pass: resonance cards, simultaneous pair and spell previews, build book tabs, class filters, paging and stale data in 5 resolutions.");
    }
}
