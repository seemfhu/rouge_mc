package io.embercrypt.client;

import io.embercrypt.FireView;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.LanternUI.*;
import static io.embercrypt.client.LanternPage.*;

/** All controls read the same fields as the game and its hotkeys. Brightness
 * previews the illustration only and deliberately leaves vanilla gamma alone. */
final class LanternSettings {
    private LanternSettings(){}
    static boolean lightClouds;
    private static int light=100;
    private static final String[] LABELS={"自动弹出选牌","伤害战报","环境辉光","水面反光","云雾过场","地形升降","界面大小","环境装饰"};
    static boolean show(GuiGraphics g,int w,int h,int mx,int my,FireView v){
        return page(g,w,h,mx,my,null,(gg,x,y)->paint(gg,x,y,v));
    }
    static String value(int i,FireView v){
        return switch(i){
            case 0 -> v==null?"局内":v.autoDraft?"开启":"关闭";
            case 1 -> LanternReport.folded()?"收起":"展开";
            case 2 -> VaultBloom.unavailable?"不可用":VaultBloom.LABEL[VaultBloom.preset];
            case 3 -> Lagoon.setting().label;
            case 4 -> lightClouds?"轻量":"立体";
            case 5 -> !QuayRise.compatible()?"托管":QuayRise.enabled?"开启":"关闭";
            case 6 -> LanternHud.SCALES[LanternHud.zoom]+"%";
            default -> VaultAir.decorations()?"开启":"关闭";
        };
    }
    static void change(int i,FireView v){
        switch(i){
            case 0 -> {if(v!=null)v.act(17);}
            case 1 -> LanternReport.fold(!LanternReport.folded());
            case 2 -> {if(!VaultBloom.unavailable)VaultBloom.preset=(VaultBloom.preset+1)%VaultBloom.LABEL.length;}
            case 3 -> Lagoon.toggle();
            case 4 -> lightClouds=!lightClouds;
            case 5 -> {if(QuayRise.compatible())QuayRise.toggle();}
            case 6 -> LanternHud.zoom=(LanternHud.zoom+1)%LanternHud.SCALES.length;
            case 7 -> VaultAir.toggle();
        }
    }
    private static void reset(){
        light=100;LanternHud.zoom=0;LanternReport.fold(false);lightClouds=false;
        if(!VaultBloom.unavailable)VaultBloom.preset=1;
        for(int i=0;i<3&&Lagoon.setting()!=Lagoon.Mode.SOFT;i++)Lagoon.toggle();
        if(QuayRise.compatible()&&!QuayRise.enabled)QuayRise.toggle();
        if(!VaultAir.decorations())VaultAir.toggle();
    }
    private static boolean paint(GuiGraphics g,int mx,int my,FireView v){
        if(g!=null){
            title(g,"界面设置",v==null?"出征准备":"战斗继续");
            paper(g,19,47,245,209);panel(g,272,47,189,209);
            mid(g,"显示与操作",141,58,200,INK);
            mid(g,"场景预览",366,58,159,AMBER);
            LanternArt.draw(g,"port",282,73,169,95);
            if(light!=100)box(g,282,73,169,95,light<100?((100-light)*255/100)<<24:((light-100)*2<<24)|0xffedc7);
            mid(g,"亮度只影响本页预览",366,176,160,IVORY);
            mid(g,"轻量云雾保留换层遮挡",366,190,160,MUTED);
            mid(g,"地形托管时沿用渲染模组",366,204,160,MUTED);
            text(g,"亮度预览",32,195,72,INK);
            mid(g,light+"%",176,195,46,INK);
        }
        for(int i=0;i<8;i++){
            int x=30+(i%2)*115,y=74+i/2*28;
            if(g!=null)text(g,LABELS[i],x,y+6,59,INK);
            String title=value(i,v);
            boolean enabled=!(i==0&&v==null||i==5&&!QuayRise.compatible()||i==2&&VaultBloom.unavailable);
            if(button(g,x+61,y,48,20,title,title.equals("关闭")||title.equals("收起")?WOOD:JADE,mx,my,enabled)&&g==null){
                if(enabled)change(i,v);return false;
            }
        }
        if(button(g,111,189,36,20,"−",WOOD,mx,my,light>40)&&g==null)light=Math.max(40,light-10);
        if(button(g,205,189,36,20,"+",WOOD,mx,my,light<150)&&g==null)light=Math.min(150,light+10);
        if(button(g,31,220,90,23,"重置显示",WOOD,mx,my,true)&&g==null)reset();
        if(button(g,127,220,123,23,v==null?"返回准备":"返回战斗",RED,mx,my,true)&&g==null)return true;
        if(v!=null){
            if(button(g,288,220,157,23,"潮汐信箱",JADE,mx,my,true)&&g==null)LanternHud.inbox=true;
        }else if(g!=null)mid(g,"进入水城后可调整选牌偏好",366,227,163,AMBER);
        return g==null&&(mx<19||mx>=461||my<5||my>=258);
    }
}
