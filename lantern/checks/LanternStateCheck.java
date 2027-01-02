package io.embercrypt.client;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import static io.embercrypt.client.LanternPreview.*;
import net.minecraft.client.gui.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.*;
/** Enters the new HUD, checks each client switch and tests a real, nested UI event cycle. */
public final class LanternStateCheck extends GuiGraphics {
    final List<String> words=new ArrayList<>();
    @Override public int m_280488_(Font f,String s,int x,int y,int ink){words.add(s);return 0;}
    static void ok(boolean truth,String msg){if(!truth)throw new AssertionError(msg);}
    void inspect(Frame f){
        words.clear();WaterHud.render(this,480,270,f);
    }
    void run()throws Exception{
        set(VaultNet.class,"channel",new SimpleChannel());
        var f=scene(true);var v=FireView.current();int[] s=PortWire.current();
        LanternReport.fold(false);
        VaultView.u=2.*435/480-1;VaultView.v=2.*61/270-1;
        inspect(f);ok(words.contains("5800")&&words.contains("58%")&&words.contains("1.0万"),"first hover "+words);
        ok(!WaterHud.click(480,270,f),"pass through");
        SimpleChannel.last=null;
        for(int i=1;i<8;i++){
            String a=LanternSettings.value(i,v);
            int mx=112+(i%2)*115,my=84+(i/2)*28;
            LanternSettings.show(null,480,270,mx,my,v);
            ok(!a.equals(LanternSettings.value(i,v)),"switch "+i+" "+a);
        }
        ok(SimpleChannel.last==null,"client preference sent a packet");
        LanternSettings.show(null,480,270,55,230,v);
        ok(!LanternReport.folded()&&!LanternSettings.lightClouds&&LanternHud.zoom==0,"reset");
        var harbor=new Frame(0,Journey.Phase.OPEN.ordinal(),55,0,0,0,0,0,0,0,0,0,42,0,0).route(f.seed(),1,0);
        set(VaultNet.class,"latest",harbor);
        s[28]=1;LanternHud.tick(harbor,true);inspect(harbor);ok(!words.contains("获得 6 金"),"stale treasure");
        s[28]=0;LanternHud.tick(harbor,true);s[28]=1;LanternHud.tick(harbor,true);inspect(harbor);
        ok(words.contains("获得 6 金"),"no treasure");
        for(int i=0;i<84;i++)LanternHud.tick(harbor,true);
        inspect(harbor);ok(!words.contains("获得 6 金"),"treasure not dismissed");
        for(int wave:new int[]{1,2,3,25,5000}){
            var end=new Frame(12,Journey.Phase.COMBAT.ordinal(),55,wave,0,0,0,0,0,0,0,12,42,0,0).route(f.seed(),1,0);
            set(VaultNet.class,"latest",end);
            inspect(end);
            ok(words.contains("本波出战 "+LanternWave.size(wave)+" 只"),"wrong wave "+wave+" "+words);
        }
        System.out.println("PASS live Lantern HUD hover and click-through, effects controls, treasure transitions and 5 wave sizes");
    }
    public static void main(String[] args)throws Exception{new LanternStateCheck().run();}
}
