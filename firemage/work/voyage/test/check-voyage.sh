#!/usr/bin/env bash
# Exercise actual patched server tickets, client screens and network decisions with the signature API.
set -euo pipefail
dir=$(mktemp -d work/voyage/test/tmp.XXXXXX)
trap 'rm -rf "$dir"' EXIT
cp="${1:-build/overlay:reference/base.jar}:source/build/api"
cat >"$dir/DepartureCheck.java" <<'JAVA'
package io.embercrypt;

import net.minecraft.server.level.*;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.*;

public final class DepartureCheck {
    static VaultNet.PassageCue cue;
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        var field=VaultNet.class.getDeclaredField("channel");field.setAccessible(true);
        field.set(null,new SimpleChannel(){
            public <M> void send(PacketDistributor.PacketTarget viewer,M msg){cue=(VaultNet.PassageCue)msg;}
        });
        ServerPlayer a=new ServerPlayer(),b=new ServerPlayer();
        Passage.Wait home=new Passage.Wait(4,12,10,65);
        home.exit=new Passage.Exit(10,12,0,false);
        home.join(b);check(home.remaining==65&&cue.riseHalf()==0);
        var held=new Passage.Wait(4,12,10,65);
        held.exit=new Passage.Exit(10,12,8,true);
        Passage.trips.put(a,held);held.join(a);
        check(cue.riseHalf()==-3001&&cue.x()==8&&cue.token()==held.token);
        var renew=new Tactics.Decision(Tactics.AGAIN,held.token,-3001);
        held.remaining=10;
        Departure.decide(b,renew);check(held.remaining==10);
        Departure.decide(a,new Tactics.Decision(Tactics.AGAIN,held.token+1,-3001));check(held.remaining==10);
        for(int i=0;i<5000;i++){
            if(i%40==0)Departure.decide(a,renew);
            check(!held.ready());
        }
        Passage.covered(a,held.token+1);check(!held.ready());
        Passage.covered(a,held.token);check(held.ready());
        check(held.exit.cleared()==8);
        System.out.println("PASS Voyage server: separate frozen scores, long wait, peer and stale token refused, actual ACK released");
    }
}
JAVA
cat >"$dir/VoyageCheck.java" <<'JAVA'
package io.embercrypt.client;
import io.embercrypt.*;
import io.embercrypt.VaultNet.*;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.player.*;
import net.minecraft.client.multiplayer.*;
import net.minecraft.world.item.*;
import net.minecraftforge.network.simple.SimpleChannel;
public final class VoyageCheck {
    static final Minecraft mc=Minecraft.m_91087_();
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    static void set(Class<?> owner,Object obj,String key,Object value)throws Exception{
        var f=owner.getDeclaredField(key);f.setAccessible(true);f.set(obj,value);
    }
    static void back(VoyageScreen s,String field)throws Exception{
        set(VoyageScreen.class,s,field,System.nanoTime()-4_000_000_000L);
    }
    static final class G extends GuiGraphics {
        final int w,h;
        Map<String,int[]> labels=new LinkedHashMap<>();
        G(int w,int h){this.w=w;this.h=h;}
        public int m_280182_(){return w;} public int m_280206_(){return h;}
        public int m_280488_(Font f,String s,int x,int y,int ink){
            int end=x+f.m_92895_(s);
            require(x>=0&&y>=0&&y+8<h&&end<=w);
            for(var p:labels.values())require(end<=p[0]||x>=p[2]||y>=p[1]+8||p[1]>=y+8);
            labels.put(s,new int[]{x,y,end});return 0;
        }
        void press(VoyageScreen s,String key){
            var pos=labels.get(key);if(pos==null)throw new AssertionError("missing "+key+" in "+labels.keySet());
            s.m_6375_(pos[0]+1,pos[1]+3,0);
        }
    }
    static String sent(){return String.valueOf(SimpleChannel.last);}
    static Frame f=new Frame(12,Journey.Phase.COMPLETE.ordinal(),40,0,0,0,0,0,0,0,0,99,10,0,0);
    static void prep()throws Exception{
        VoyageScreen.logout();mc.f_91080_=null;FloorTide.clip=null;SimpleChannel.last=null;
        mc.f_91074_=new LocalPlayer();mc.f_91073_=new ClientLevel();
        set(VaultNet.class,null,"channel",new SimpleChannel());set(VaultNet.class,null,"latest",f);
    }
    static VoyageScreen start(boolean endless,int token)throws Exception{
        if(endless){
            FloorTide.receive(new PassageCue(token,4,12,10,8,0,-3001),System.nanoTime());
            VoyageScreen.watch(f,true);
        }else VoyageScreen.victory(f);
        var s=(VoyageScreen)mc.f_91080_;
        require(!s.m_7043_());SimpleChannel.last=null;
        s.m_7933_(51,0,0);require(SimpleChannel.last==null);
        back(s,"opened");
        set(VoyageScreen.class,s,"fallback",true);
        return s;
    }
    static void exercise(int w,int h,boolean endless,boolean again,int token)throws Exception{
        prep();
        var s=start(endless,token);
        G g=new G(w,h);s.m_88315_(g,-1,-1,0);
        require(g.labels.keySet().stream().anyMatch(k->k.contains("水城宝匣 × "+Endless.reward(endless?8:0))));
        require(g.labels.containsKey("1  无尽挑战")==!endless);
        g.press(s,again?"2  再战一局":"3  结束返航");s.m_7933_(49,0,0);
        VoyageScreen.watch(f,true);require(SimpleChannel.last==null);
        back(s,"leaving");VoyageScreen.watch(f,true);require(SimpleChannel.last==null);
        s.m_88315_(g,-1,-1,0);VoyageScreen.watch(f,true);
        if(!endless){
            require(sent().contains("action=4"));require(FloorTide.clip==null&&mc.f_91080_==s);
            FloorTide.receive(new PassageCue(token,4,12,10),System.nanoTime());
        }
        var clip=FloorTide.clip;
        require(clip!=null&&clip.token==token&&clip.sent&&clip.probed&&clip.mode==4&&VoyageScreen.renderMode(clip)==2);
        require(sent().contains("token="+token));require(mc.f_91080_==null);
        FloorTide.receive(new PassageCue(token,3,12,10),System.nanoTime());require(clip.arrived);
        SimpleChannel.last=null;
        VoyageScreen.open(new Tactics.Sheet(Endless.reward(endless?8:0),endless?7:6,10,List.of(),List.of(),
                Collections.nCopies(5,ItemStack.f_41583_),List.of(),0));
        require(mc.f_91080_==null);require(sent().contains("action=6")==again);
    }
    public static void main(String[] args)throws Exception{
        int n=0;
        for(int[] size:new int[][]{{320,180},{427,240},{768,320}})
            for(boolean endless:new boolean[]{false,true})for(boolean again:new boolean[]{false,true})
                exercise(size[0],size[1],endless,again,++n);
        prep();var s=start(false,90);var g=new G(320,180);s.m_88315_(g,12,5,0);
        g.press(s,"1  无尽挑战");require(sent().contains("action=7"));require(mc.f_91080_==s);
        VoyageScreen.watch(new Frame(12,0,0,1,0,0,0,0,0,0,0,99,10,0,0),true);
        require(mc.f_91080_==null);
        System.out.println("PASS Voyage client: "+n+" menu/curtain/arrival/receipt paths, no early click, actual controls, endless vote");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -proc:none -source 17 -target 17 -cp "$cp" -d "$dir" "$dir"/*.java
for t in io.embercrypt.DepartureCheck io.embercrypt.client.VoyageCheck;do java -XX:TieredStopAtLevel=1 -Xverify:all -cp "$dir:$cp" "$t";done
