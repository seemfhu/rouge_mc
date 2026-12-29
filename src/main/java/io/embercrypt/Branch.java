package io.embercrypt;

import static java.lang.Math.*;

/** The offer is deterministic for a saved run. Replay rotates the combinations. */
public enum Branch {
    HALL("前厅","清除守卫","sea_lantern",0xffaed7e7),
    CAMP("花祠","回满生命 · 药水 +2","pink_stained_glass",0xffffa7bf),
    HUNT("猎场","精英战 · 额外秘宝","red_stained_glass",0xffff8865),
    FORGE("铁砧坊","本局基础伤害 +2","orange_stained_glass",0xffffb363),
    SHOP("行商","用金币选购补给","yellow_stained_glass",0xffffda83),
    STORM("雷殿","雷印 +1 · 技能三选一","blue_stained_glass",0xff81ccff),
    ARCHIVE("藏书阁","技能三选一 · 金币 +8","cyan_stained_glass",0xff58e1db),
    WELL("星泉","回满生命 · 法术 +1","light_blue_stained_glass",0xff97d8ff),
    BARGAIN("血祭坛","契印 · 上限减 1 心","magenta_stained_glass",0xffff7695),
    BOSS("首领厅","击败本层首领","purple_stained_glass",0xffdc9dff);
    public final String title,info,gem;
    public final int color;
    Branch(String title,String info,String gem,int color){this.title=title;this.info=info;this.gem=gem;this.color=color;}
    public boolean fight(){return this==HALL||this==HUNT||this==BOSS;}
    private static final Branch[][] EXTRA={{ARCHIVE,BARGAIN},{WELL,HUNT},{STORM,ARCHIVE}};
    private static final Branch[][] SET={{CAMP,HUNT},{FORGE,SHOP},{HUNT,STORM},{SHOP,CAMP},{FORGE,HUNT}};
    public static Branch at(int id,int side,int origin){
        if(id%3==2)return BOSS;
        if(id%3==0||side==0)return HALL;
        int lap=floorMod(-origin/512,10);
        if(id/3>=5){
            int late=floorMod(id/3-5+lap,3);
            return EXTRA[late][(side>0?1:0)^((lap/2)%2)];
        }
        int floor=(id/3+lap)%5;
        return SET[floor][(side>0?1:0)^(lap%2)];
    }
}
