package io.embercrypt.client;
import io.embercrypt.*;
import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.client.LanternPreview.set;

/** Verify the patched Screen entry points with actual pointer coordinates,
 * server decisions and voyage tokens. No renderer or server is launched. */
public final class SailCheck extends GuiGraphics {
    private record Matrix(double x,double y,double sx,double sy){}
    private record Label(String name,double x,double y,double width,double height){}
    private static final Matrix BASE=new Matrix(0,0,1,1);
    private Matrix mat=BASE;
    private final ArrayDeque<Matrix> stack=new ArrayDeque<>();
    private final List<Label> lines=new ArrayList<>();
    private final Set<String> art=new HashSet<>();
    private int width,height;
    private final PoseStack pose=new PoseStack(){
        public void m_85836_(){stack.push(mat);}
        public void m_85849_(){mat=stack.pop();}
        public void m_85837_(double x,double y,double z){mat=new Matrix(mat.x+mat.sx*x,mat.y+mat.sy*y,mat.sx,mat.sy);}
        public void m_85841_(float x,float y,float z){mat=new Matrix(mat.x,mat.y,mat.sx*x,mat.sy*y);}
    };
    private void require(boolean ok,String detail){
        if(!ok)throw new AssertionError(width+"x"+height+" "+detail+" "+lines);
    }
    public PoseStack m_280168_(){return pose;}
    public int m_280182_(){return width;}
    public int m_280206_(){return height;}
    public int m_280488_(Font f,String text,int x,int y,int ink){
        int n=f.m_92895_(text);
        var l=new Label(text,mat.x+x*mat.sx,mat.y+y*mat.sy,n*mat.sx,8*mat.sy);
        require(l.x>-.01&&l.y>-.01&&l.x+l.width<=width+.01&&l.y+l.height<=height+.01,"bounds "+l);
        for(var a:lines){
            if(a.name.equals(text)&&Set.of("沉月水城","风暴平息","凯旋归航").contains(text))continue;
            require(a.x+a.width<=l.x+.01||l.x+l.width<=a.x+.01||a.y+a.height<=l.y+.01||l.y+l.height<=a.y+.01,"collision "+a+" / "+l);
        }
        lines.add(l);return n;
    }
    public void m_280411_(ResourceLocation id,int x,int y,int w,int h,float u,float v,int dx,int dy,int tw,int th){
        art.add(id.toString().replace("embercrypt:textures/gui/lantern/","").replace(".png",""));
        require(x*mat.sx+mat.x>-.01&&y*mat.sy+mat.y>-.01&&(x+w)*mat.sx+mat.x<=width+.01&&(y+h)*mat.sy+mat.y<=height+.01,"image outside");
    }
    private void paint(Screen s){
        lines.clear();art.clear();
        s.m_88315_(this,-1,-1,0);
        require(stack.isEmpty()&&mat.equals(BASE),"unbalanced pose");
    }
    private Label find(String name){
        var a=lines.stream().filter(l->l.name.equals(name)).findFirst();
        require(a.isPresent(),"missing "+name);return a.orElseThrow();
    }
    private void click(Screen s,String name){
        var l=find(name);
        s.m_6375_(Math.floor(l.x+l.width/2),Math.floor(l.y+l.height/2),0);
    }
    private void decision(int key,int token,int value){
        String actual=String.valueOf(SimpleChannel.last);
        require(actual.equals("Decision[action="+key+", token="+token+", value="+value+"]"),"unexpected decision "+actual);
        SimpleChannel.last=null;
    }
    private void launch()throws Exception{
        SimpleChannel.last=null;
        var page=SailShots.prepare(2,15);
        paint(page);
        require(art.containsAll(Set.of("port","mage")),"launch art");
        click(page,"界面设置");paint(page);
        find("界面设置");
        page.m_7933_(257,0,0);require(SimpleChannel.last==null,"confirmation while in settings");
        page.m_7933_(256,0,0);paint(page);
        click(page,"潮汐信箱");paint(page);find("潮汐信箱");
        page.m_7933_(257,0,0);require(SimpleChannel.last==null,"confirmation while in mail");
        page.m_7933_(256,0,0);paint(page);click(page,"▶");paint(page);
        require(page.item(0).id()==18,"selection");
        click(page,"确认出征");decision(Tactics.CONFIRM,113,18);
        click(page,"确认出征");require(SimpleChannel.last==null,"replayed token");
        var none=SailShots.prepare(0,0);paint(none);
        click(none,"请先选装");none.m_7933_(257,0,0);
        require(SimpleChannel.last==null,"empty selection");
        click(none,"返回整理");decision(Tactics.CANCEL,113,0);
    }
    private void sail()throws Exception{
        var frame=SailShots.done();
        var ctor=VoyageScreen.class.getDeclaredConstructor(VaultNet.Frame.class,VaultNet.PassageCue.class);
        ctor.setAccessible(true);
        var s=ctor.newInstance(frame,null);
        s.m_7933_(49,0,0);require(SimpleChannel.last==null,"choice before draw");
        paint(s);require(art.contains("storm"),"storm art");
        click(s,"1  无尽挑战");decision(Tactics.ENDLESS,42,0);
        click(s,"1  无尽挑战");require(SimpleChannel.last==null,"vote cooldown");
        click(s,"2  返航结算");decision(Tactics.LEAVE,42,0);
        click(s,"2  返航结算");require(SimpleChannel.last==null,"double leave");
        var ticket=new VaultNet.PassageCue(112,VaultNet.PassageCue.VICTORY,12,42,1,1,-3003);
        var receipt=ctor.newInstance(frame,ticket);
        FloorTide.clip=new FloorTide.Clip(ticket,System.nanoTime());
        paint(receipt);require(lines.isEmpty(),"receipt before film");
        FloorTide.clip.age=4;paint(receipt);
        require(art.containsAll(Set.of("ship","box")),"return art");
        find("134307");find("× "+Endless.reward(1));
        click(receipt,"河畔海盗");paint(receipt);find("5141");
        click(receipt,"无尽");paint(receipt);find("3745");
        click(receipt,"全局");paint(receipt);find("134307");
        click(receipt,"数据 1/4 ▶");paint(receipt);find("最高单击");
        require(!FloorTide.clip.sent,"paging sent the ticket");
        click(receipt,"2  结束返航");
        require(FloorTide.clip.sent,"missing boarding acknowledgment");
        FloorTide.clip=null;VoyageScreen.logout();SimpleChannel.last=null;
    }
    public static void main(String[]args)throws Exception{
        var g=new SailCheck();
        set(VaultNet.class,"channel",new SimpleChannel());
        int[][] sizes={{320,180},{360,216},{400,240},{480,270},{640,360},{960,540},{180,320},{360,800},{1280,300},{224,120},{160,90},{337,189},{853,479},{1921,1081}};
        for(var size:sizes){
            g.width=size[0];g.height=size[1];g.launch();g.sail();
        }
        System.out.println("PASS departure, settings and mail capture, book selection, no stale confirm, vote, film gate, all report scopes, receipt and action clicks at "+sizes.length+" sizes");
    }
}
