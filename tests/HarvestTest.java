package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import io.embercrypt.VaultNet.*;
import io.embercrypt.client.PickupTest.*;
import java.util.ArrayDeque;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import static io.embercrypt.client.PickupTest.*;

/** Run the production ticker and projection with a synthetic client and real receipt queue. */
public final class HarvestTest {
    static final int SEED=0x82ed000b;
    static ArrayDeque<HarvestCue> cues;
    static HarvestCue kill(int gold,int xp){return new HarvestCue(4.5,97,-1.5,0,SEED,0,gold,xp);}
    static void city(int room,int offer)throws Exception{
        var f=new Frame(room,1,100,0,0,offer,0,0,0,0,0,0,0,0,0);
        WaterHudTest.set("latest",f.route(SEED,0,1));
    }
    static void waitFor(int ticks){for(int i=0;i<ticks;i++)Harvest.tick(true);}
    static Screen view(){
        var g=new Screen();Harvest.draw(g,cam,.5f);return g;
    }
    static final class Project extends GuiGraphics {
        int coin,shard,boxes;
        public void m_280509_(int x,int y,int r,int b,int color){
            boxes++;
            if((color&0xffffff)==0xffed71)coin=(x+r)/2;
            if((color&0xffffff)==0x40d9ff)shard=(x+r)/2;
        }
        Project paint(Camera camera){Harvest.draw(this,camera,.5f);return this;}
    }
    static void battle()throws Exception{
        city(0,0);waitFor(1);
        check(view().empty(),"wallet sync is not an award");
        cues.add(kill(2,1));waitFor(6);
        var a=new Project().paint(cam);
        var b=new Project().paint(new Camera(2.5,cam.y(),cam.z(),cam.halfHeight(),cam.aspect()));
        check(a.coin!=0&&a.shard!=0&&a.coin>b.coin+14&&a.shard>b.shard+14,"both sprites anchored in world space");
        waitFor(10);
        check(view().labels.isEmpty()&&hero.sounds==0,"flight before receipt");
        waitFor(1);
        var gain=view();
        var coin=gain.find("+2");
        var shard=gain.find("+1");
        check(coin.color()==PickupHud.Kind.GOLD.tint&&shard.color()==PickupHud.Kind.XP.tint&&
            coin.x()+mc.f_91062_.m_92895_(coin.text())+12<shard.x(),"compact colour-coded numerical pair");
        check(hero.sounds==1,"one pickup sound");
        int y=coin.y();
        for(int i=0;i<21;i++){
            waitFor(1);
            var receipt=view();
            var next=receipt.find("+2");
            check(receipt.widest<=9&&receipt.labels.size()==2,"no rectangle beyond individual glyphs");
            check(next.y()<=y&&receipt.find("+1").y()==next.y(),"both amounts rise together without bouncing");
            y=next.y();
        }
        var last=view().find("+2");
        check(last.y()<=coin.y()-15&&(last.color()>>>24)<255,"numbers rise and fade");
        waitFor(6);check(view().empty(),"expired");
    }
    static void draft()throws Exception{
        cues.add(kill(3,1));waitFor(4);
        city(0,123);cues.add(kill(0,2));waitFor(1);
        check(view().labels.isEmpty()&&view().boxes>0,"particles are below the draft");
        for(int[] size:new int[][]{{256,180},{320,240},{427,240},{854,480}}){
            var g=new Screen();g.w=size[0];g.h=size[1];
            Harvest.deal(g);
            check(g.labels.size()==2&&g.labels.stream().allMatch(c->c.text().equals("+3"))&&
                g.labels.get(0).color()!=g.labels.get(1).color()&&g.widest<=9,"equal amounts stay distinct without a panel");
            for(var label:g.labels)check(label.x()>g.w-127&&label.y()+9<=20,"receipt clear of cards");
        }
        check(hero.sounds==2,"one sound for both receipts");
        waitFor(6);var compact=new Screen();Harvest.deal(compact);
        check(compact.find("+3").y()<9,"numbers lift inside the card-safe area");
        city(0,0);waitFor(11);
        view().find("+3");check(hero.sounds==2,"fast pick never replays rewards");
        waitFor(10);check(view().empty(),"draft cleanup");
    }
    static void sessions()throws Exception{
        mc.f_91080_=new PauseScreen();
        for(int i=0;i<48;i++)cues.add(kill(6,1));
        waitFor(40);check(view().empty()&&hero.sounds==2,"menu defers");
        mc.f_91080_=null;waitFor(6);
        check(new Project().paint(cam).boxes<1600,"bounded effects");
        waitFor(10);
        var all=view();all.find("+288");all.find("+48");
        check(hero.sounds==3,"burst totals and throttled sound");
        city(3,0);cues.add(kill(1,2));waitFor(20);
        check(view().empty()&&hero.sounds==3,"floor change rejects stale cue");
        city(0,0);cues.add(kill(3,2));waitFor(4);
        Harvest.tick(false);waitFor(30);
        check(view().empty()&&hero.sounds==3,"dimension cleanup");
        PickupTest.frame(0,0,1,0);cues.add(kill(2,1));waitFor(18);
        check(view().empty()&&cues.isEmpty(),"legacy vault ignores modern receipts");
    }
    static void chain()throws Exception{
        city(0,0);waitFor(1);
        cues.add(kill(2,0));waitFor(6);
        cues.add(kill(0,1));waitFor(11);
        var first=view();
        check(first.labels.size()==1,"gold alone");
        waitFor(5);int y=view().find("+2").y();
        waitFor(1);var merged=view();
        check(merged.labels.size()==2&&merged.find("+2").y()<=y&&merged.find("+1").y()<=y,
            "a merged receipt stays in motion");
        waitFor(26);
        cues.add(kill(0,6));waitFor(17);
        var xp=view();check(xp.labels.size()==1&&xp.find("+6").color()==PickupHud.Kind.XP.tint,"XP alone");
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);VaultNet.clear();
        var mail=VaultNet.class.getDeclaredField("harvests");mail.setAccessible(true);
        cues=(ArrayDeque<HarvestCue>)mail.get(null);
        var stage=new Stage();mc.f_91073_=stage;mc.f_91074_=hero;
        battle();draft();sessions();chain();
        check(stage.spawned==0,"no item or experience-orb entities");
        System.out.println("Pass: projected gold and XP, transparent rising amounts, absorption, instant draft totals, 48 simultaneous gains, sound throttle, world cleanup and no dropped entities.");
    }
}
