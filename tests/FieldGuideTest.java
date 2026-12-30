package io.embercrypt;

import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.PickerTest.*;

public class FieldGuideTest {
    static VaultNet.Frame frame(int room,int phase,int offer,int origin){
        return new VaultNet.Frame(room,phase,0,0,0,offer,0,0,0,0,0,0,origin,0,0);
    }
    static class Small extends AimTest.Hud {
        public int m_280182_(){return 240;}
        public int m_280206_(){return 168;}
        public int m_280488_(Font font,String text,int x,int y,int color){
            int width=text.chars().map(c->c==' '?4:c<128?6:9).sum();
            check(x+width<=m_280182_()&&y+9<=m_280206_(),"small screen: "+text);
            return super.m_280488_(font,text,x,y,color);
        }
    }
    static boolean pause(){
        var e=new ScreenEvent.Opening(){public Screen getNewScreen(){return new PauseScreen();}};
        VaultView.opening(e);
        return e.isCanceled();
    }
    static void contents(AimTest.Hud hud,int tier,int origin){
        hud.draw();
        var s=Scout.floor(tier,origin);
        check(hud.has(Arena.theme(tier))&&hud.has("不暂停")&&hud.has("本局首领")&&hud.has("候选首领"),"tier "+tier);
        check(hud.has(s.left())&&hud.has(s.right())&&hud.has(s.party()),"floor roster "+tier);
        for(var b:new Scout.Foe[]{s.boss(),s.rival()})
            check(hud.has(b.body())&&hud.has(b.name())&&hud.has(b.moves())&&hud.has(b.tip()),"profile "+b.name());
        check(hud.lines.indexOf(s.boss().tip())<hud.lines.indexOf(s.rival().tip()),"run boss first");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var client=Minecraft.m_91087_();client.f_91073_=new ClientTest.Terrain();client.f_91074_=new ClientTest.Hero();
        var state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        int origin=-1024;
        state.set(null,frame(7,2,0,origin));VaultView.tick(tick);
        var hud=new AimTest.Hud();hud.draw();
        check(hud.has("J 敌情")&&!pause(),"briefing entry");
        SimpleChannel.last=null;
        press(74);contents(hud,2,origin);
        for(int n=0;n<Arena.TIERS;n++){
            press(262);int tier=(n+3)%Arena.TIERS;
            contents(hud,tier,origin);
            contents(new Small(),tier,origin);
        }
        press(263);contents(hud,1,origin);
        click(74,53);contents(hud,0,origin);
        check(SimpleChannel.last==null,"preview sends no actions");
        check(pause()&&!pause(),"consume only first escape");
        hud.draw();check(hud.has("J 敌情"),"pause closes");
        click(207,13);contents(hud,2,origin);
        press(256);hud.draw();check(hud.has("J 敌情"),"escape key closes");
        press(74);press(74);hud.draw();check(hud.has("J 敌情"),"J toggles");
        press(74);
        var menu=new ScreenEvent.Opening(){public Screen getNewScreen(){return new Screen();}};
        VaultView.opening(menu);hud.draw();
        check(!menu.isCanceled()&&hud.has("J 敌情"),"do not intercept vanilla menus");
        press(73);press(74);hud.draw();check(hud.has("遗物")&&!hud.has("本局首领"),"keep collection");
        press(73);press(79);press(74);hud.draw();check(hud.has("选择法术"),"keep picker");
        press(79);press(74);
        state.set(null,frame(7,2,VaultNet.STYLE,origin));VaultView.tick(tick);press(74);hud.draw();
        check(hud.has("本局战法")&&!pause(),"rewards first");
        state.set(null,frame(0,0,0,0));VaultView.tick(tick);press(74);contents(hud,0,0);
        state.set(null,frame(0,1,0,0));VaultView.tick(tick);press(74);hud.draw();
        check(!hud.has("敌情")&&!hud.has("本局首领")&&!pause(),"no combat overlay");
        for(int seed:new int[]{7,841,-553}){
            state.set(null,frame(0,0,0,origin).route(seed,0,1));
            VaultView.tick(tick);press(74);
            for(int t=0;t<Arena.TIERS;t++){
                var map=Atlas.generate(t==Moon.TIER?Moon.seed(seed):Math.abs(seed),t);
                var guide=Scout.floor(map,origin);
                var hunt=map.nodes().stream().filter(n->n.role()==Branch.HUNT).findFirst().orElseThrow();
                var elite=Bestiary.mapParty(map,origin,Branch.HUNT).get(0);
                for(var pane:new AimTest.Hud[]{hud,new Small()}){
                    pane.draw();
                    check(!pane.has("左路")&&!pane.has("右路")&&pane.has(guide.party()),"atlas roster");
                    if(Moon.city(map)){
                        check(pane.has("沉月水城")&&pane.has("首闸")&&pane.has(guide.route().hunt()),"city squad");
                        check(pane.has("沉月君主")&&pane.has("双带潮汐")&&pane.has("镇闸统领")
                            &&pane.has("第二水闸")&&!pane.has("候选首领"),"lake and optional gate");
                        continue;
                    }
                    check(pane.has(map.nodes().size()+" 间 · "+map.rows()+" 段"),"atlas dimensions");
                    check(pane.has((hunt.row()+1)+"段 · "+elite.title()),"hunt location");
                    check(pane.has(Bestiary.mapParty(map,origin,Branch.BOSS).get(0).title())
                        &&pane.has(Bestiary.mapBoss(map,origin,true).title()),"map boss and rival");
                }
                press(262);
            }
            press(74);
        }
        int cleared=Moon.mark(Moon.mark(0,Moon.EAST),Moon.WEST);
        for(int seed:new int[]{71,Moon.seed(71)}){
            state.set(null,frame(7,2,0,origin).route(seed,Moon.WEST,cleared));
            VaultView.tick(tick);press(74);hud.draw();
            if(seed<0)check(hud.has("潮汐已封印")&&!hud.has("双带潮汐"),"both sluices cleared");
            else check(hud.has("候选首领")&&!hud.has("沉月水城"),"preserve a legacy third floor");
            press(74);
        }
        System.out.println("Pass (HUD doubles): field guide, 24 seeded floor previews at two sizes, hunts and legacy route roster.");
    }
}
