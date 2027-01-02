package io.embercrypt.client;
import io.embercrypt.*;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.LanternUI.*;
import static io.embercrypt.client.LanternPage.*;
import static io.embercrypt.client.VaultHud.box;

/** Read-only local field notes. Visiting a letter cannot buy, claim or teleport. */
final class LanternInbox {
    private static int selected,origin=Integer.MIN_VALUE;
    private static boolean detail;
    private static final String[] FROM={"巫女  ·  花港神社","悬赏所  ·  河畔","游商  ·  沿途栈桥","铁匠  ·  水城北市","渔夫  ·  花港鱼市"};
    private static final String[] TITLE={"神社求签","海岛奇兵","沿途货单","重铸须知","码头来信"};
    private static final String[] ART={"priest","pirate","nomad","smith","fisher"};
    private static final String[][] LINES={
        {"神社有一次免费求签的机会。","若求得凶签，去广场找橘猫。","香火供奉会消耗金币。","每次供奉之后，成功机会会降低。"},
        {"河畔的黑帆正在招募船员。","在码头查看悬赏与登船条件。","结伴出海时等所有队友表态。","击退船长后，从岛上码头回港。"},
        {"路边的游商偶尔会带来刷新券。","靠近后按 J，先核对货单和余金。","免费刷新在下一次合适的选牌生效。","暂存牌组不会丢掉尚未使用的机会。"},
        {"开启水闸后，去北市寻找铁匠。","先看改造后的形态与返还领悟。","神像会按当前形态重算可用祈愿。","在临水试法台可先查看十秒试法。"},
        {"鱼市清场后，去外侧的小码头。","水边可能有渔夫、游商或宝箱。","收网得金币，放生能获免费刷新。","沿荷塘走到尽头，记得查看栈道。"}};
    static void reset(){selected=0;detail=false;}
    static boolean show(GuiGraphics g,int w,int h,int mx,int my){
        var frame=VaultNet.frame();
        if(frame!=null&&origin!=frame.origin()){reset();origin=frame.origin();}
        return page(g,w,h,mx,my,"ship",LanternInbox::paint);
    }
    private static boolean paint(GuiGraphics g,int mx,int my){
        if(g!=null){
            title(g,"潮汐信箱","水城行旅手记");
            panel(g,27,48,161,202);
            paper(g,194,48,259,202);
        }
        for(int i=0;i<TITLE.length;i++){
            int y=56+i*38;
            if(button(g,36,y,143,22,TITLE[i],selected==i?RED:WOOD,mx,my,true)&&g==null){
                selected=i;detail=false;return false;
            }
            if(g!=null)mid(g,FROM[i],107,y+25,140,MUTED);
        }
        int i=selected;
        if(g!=null){
            LanternArt.draw(g,ART[i],382,60,58,58);
            text(g,FROM[i],208,68,165,JADE);
            draw(g,TITLE[i],208,89,158,1.44f,INK,false);
            box(g,208,124,230,1,LINE);
            for(int n=0;n<2;n++)text(g,LINES[i][n+(detail?2:0)],208,136+17*n,229,INK);
            String note="靠近目标后按 J 交互";
            var f=VaultNet.frame();int[] s=PortWire.current();
            if(f!=null&&s[0]==1){
                int npc=HarborMenu.nearby(s);
                if(i==4&&s[28]==1)note="荷塘尽头的宝箱已开启";
                else if(i==1&&!HarborMenu.quest(s).isEmpty())note=HarborMenu.quest(s);
                else if(npc!=0)note="当前附近 · "+HarborMenu.name(s,npc);
                else note="当前第 "+(f.room()/3+1)+" 层 · "+f.coins()+" 金";
            }
            text(g,note,208,184,222,SUB);
        }
        if(button(g,208,209,112,25,detail?"阅读来信":"查看线索",JADE,mx,my,true)&&g==null)detail=!detail;
        if(button(g,328,209,111,25,"返回",RED,mx,my,true)&&g==null)return true;
        return false;
    }
}
