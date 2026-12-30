package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import io.embercrypt.VaultNet.*;
import static io.embercrypt.VaultNet.PassageCue.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import static java.lang.Math.*;

/** Exercise the same queue, animation clock and draw calls used by the live overlay. */
public final class PickupTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static final Minecraft mc=Minecraft.m_91087_();
    static final Camera cam=new Camera(.5,98.16,.5,9.5,1.67);
    static final Hero hero=new Hero();
    static ArrayDeque<Burst> mail;
    static final class Hero extends LocalPlayer {
        int sounds;
        public double m_20185_(){return .5;}
        public double m_20186_(){return 97;}
        public double m_20189_(){return .5;}
        public void m_5496_(SoundEvent s,float v,float p){sounds++;}
    }
    static final class Stage extends ClientLevel {
        int spawned;
        final BlockState floor=new BlockState();
        final BlockState air=new BlockState(){public boolean m_60795_(){return true;}};
        public BlockState m_8055_(BlockPos pos){
            // Void on the left and a one-block obstruction ahead.
            if(pos.m_123341_()<0)return air;
            return pos.m_123342_()==96||pos.m_123342_()==97&&pos.m_123343_()==1?floor:air;
        }
        public void m_104627_(int id,Entity e){check(id<0,"local entity");spawned++;}
    }
    record Caption(String text,int x,int y,int color){}
    static final class Screen extends GuiGraphics {
        final List<Caption> labels=new ArrayList<>();
        int boxes,items,icons,widest;
        int w=400,h=240;
        public int m_280182_(){return w;}
        public int m_280206_(){return h;}
        public void m_280509_(int x,int y,int r,int b,int c){check(x<r&&y<b,"empty rect");boxes++;widest=max(widest,r-x);}
        public void m_280480_(ItemStack stack,int x,int y){items++;}
        public void m_280411_(net.minecraft.resources.ResourceLocation key,int x,int y,int w,int h,float u,float v,int rw,int rh,int tw,int th){icons++;}
        public int m_280488_(Font font,String text,int x,int y,int c){
            check(x>=0&&y>=0&&x+font.m_92895_(text)<=w&&y+9<=h,"caption bounds "+text);
            labels.add(new Caption(text,x,y,c));return 0;
        }
        Caption find(String name){return labels.stream().filter(l->l.text.equals(name)).findFirst().orElseThrow(()->new AssertionError(labels+" missing "+name));}
        Screen draw(){Spoils.draw(this,cam,.35f);return this;}
        boolean empty(){return boxes+icons+items+labels.size()==0;}
    }
    static void frame(int origin,int seed,int phase,int offer)throws Exception{
        var latest=VaultNet.class.getDeclaredField("latest");latest.setAccessible(true);
        latest.set(null,new Frame(0,phase,99,2,0,offer,0,0,0,0,0,0,origin,0,0).route(seed,0,1));
    }
    static Burst reward(int gold,int bottles,ItemStack... stacks){
        return new Burst(1.5,97,-2.5,List.of(stacks),0,0,0,gold,bottles,0,0,0);
    }
    static void waitTicks(int t){for(int i=0;i<t;i++)Spoils.tick(true);}
    static void trajectory(Stage floor){
        var b=new Burst(.5,97,.5,List.of(),0,0,0,7,0,0,0,0);
        for(int i=0;i<12;i++){
            var a=LootArc.from(floor,b,i,12);
            var start=a.sample(0,0,0,0);
            var hit=a.sample(8,0,0,0);
            var settle=a.sample(12,0,0,0);
            check(start.x()==.5&&a.sample(4,0,0,0).y()>start.y(),"upward throw");
            check(hit.x()>=0&&Math.floor(hit.z())!=1&&abs(hit.y()-97.19)<1e-6,"solid and unobstructed");
            check(hit.equals(settle)&&a.sample(10,0,0,0).y()>hit.y(),"bounce and settle");
            var end=a.sample(20,4.7,98,-7.2);
            check(abs(end.x()-4.7)<1e-6&&abs(end.z()+7.2)<1e-6&&abs(end.y()-98.93)<1e-6,"follows moving player");
        }
    }
    static void chain(Stage stage)throws Exception{
        frame(0,0,1,0);waitTicks(1);
        check(new Screen().draw().empty(),"a balance sync is not a pickup");
        mail.add(reward(7,1,new ItemStack(4,2,64),new ItemStack(4,7,64),new ItemStack(9,1,1)));
        mail.add(reward(4,0));
        waitTicks(9);
        var fan=new Screen().draw();
        check(fan.boxes>15&&fan.labels.isEmpty()&&stage.spawned==3,"coins and models before absorption");
        waitTicks(11);
        check(new Screen().draw().labels.isEmpty()&&hero.sounds==0,"no premature totals");
        waitTicks(1);var popup=new Screen().draw();
        var text=popup.find("+11");popup.find("+1 药水");popup.find("+9");popup.find("+1");
        check(popup.items==2&&hero.sounds==1,"two physical stack types and a single sound");
        waitTicks(21);
        var rise=new Screen().draw().find("+11");
        check(rise.y()<text.y()&&(rise.color()>>>24)<255,"rise and fade");
        waitTicks(12);
        check(new Screen().draw().empty(),"expired");
    }
    static void blocked()throws Exception{
        frame(0,0,2,VaultNet.SHOP);mail.add(reward(2,0));waitTicks(60);
        check(new Screen().draw().empty()&&hero.sounds==1,"reward overlay takes precedence");
        frame(0,0,2,0);waitTicks(8);VaultView.guide=true;waitTicks(30);
        check(new Screen().draw().empty(),"guide suppresses");
        VaultView.guide=false;waitTicks(12);
        new Screen().draw().find("+2");
        waitTicks(30);
        mail.add(reward(12,0));waitTicks(6);frame(-1024,17,1,0);waitTicks(1);
        mail.add(reward(5,0));waitTicks(24);
        check(new Screen().draw().empty()&&hero.sounds==2,"different seed and stale receipts");
        frame(0,0,1,0);mail.add(reward(6,1));waitTicks(5);
        Spoils.tick(false);waitTicks(19);
        check(new Screen().draw().empty(),"dimension cleanup");
        mail.add(new Burst(.5,97,.5,List.of(),0,0,0,0,0,2,1,Relics.HEART.ordinal()+1));
        waitTicks(21);
        var h=new Screen().draw();
        h.find("+2 伤害");h.find("+1 法术");h.find("+1 生命琥珀");check(h.icons>0,"relic icon");
    }
    static void passagesAndCrowds()throws Exception{
        frame(0,0,1,0);waitTicks(30);
        int sounds=hero.sounds;
        for(int mode:new int[]{ENTRY,VICTORY,FLOOR}){
            FloorTide.receive(new PassageCue(mode,mode,0,0),System.nanoTime());
            mail.add(reward(9,0));
            waitTicks(21);
            check(new Screen().draw().empty()&&hero.sounds==sounds,"wait until uncover");
            FloorTide.receive(new PassageCue(mode,CANCEL,0,0),System.nanoTime());
            waitTicks(20);new Screen().draw().find("+9");
            waitTicks(30);
            check(hero.sounds==++sounds&&new Screen().draw().empty(),"one sound only");
        }
        for(int i=0;i<32;i++)mail.add(reward(21,0));
        waitTicks(21);new Screen().draw().find("+672");
        check(hero.sounds==sounds+1,"burst throttle");
    }
    static void floatingGold()throws Exception{
        frame(0,0,1,0);
        var hud=new PickupHud();
        hud.gain(reward(17,0));
        int prev=Integer.MAX_VALUE;
        for(int t=0;t<25;t++){
            var g=new Screen();
            hud.draw(g,cam,.5,97,.5,.5f);
            int y=g.find("+17").y();
            check(g.widest<=9&&y<=prev,"coin glyph and rising digits only");
            prev=y;hud.tick();
        }
        check(hud.empty(),"floating amount expires");
    }
    static void layout()throws Exception{
        frame(0,37,2,0);
        for(int height:new int[]{144,168,204,240,300}){
            var g=new Screen();g.w=320;g.h=height;
            var hud=new PickupHud();hud.gain(reward(7,1,new ItemStack(2,48,64)));
            var band=AtlasHud.row(g.w,g.h,VaultNet.frame());
            check(band!=null,"fork buttons");
            for(int i=0;i<23;i++){
                g.labels.clear();hud.draw(g,cam,.5,97,.5,.5f);
                g.find("+7");g.find("+1 药水");g.find("+48");
                for(var c:g.labels)check(c.x()+c.text().length()*9<=band.x()||c.y()+9<=band.y()||c.y()>=band.bottom(),
                        "route and pickup overlap "+height+" "+c);
                hud.tick();
            }
        }
    }
    @SuppressWarnings("unchecked")
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);VaultNet.clear();
        var drops=VaultNet.class.getDeclaredField("drops");drops.setAccessible(true);
        mail=(ArrayDeque<Burst>)drops.get(null);
        var stage=new Stage();mc.f_91073_=stage;mc.f_91074_=hero;
        trajectory(stage);chain(stage);blocked();layout();passagesAndCrowds();floatingGold();
        System.out.println("Pass (client doubles): grounded drops, magnetic tracking, coin rolls, actual stack counts, modal deferral, pickup sound, fade, five route layouts, session cleanup, cloud and lift deferral and 32 simultaneous rewards.");
    }
}
