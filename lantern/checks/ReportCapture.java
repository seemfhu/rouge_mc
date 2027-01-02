package io.embercrypt.client;
import io.embercrypt.*;
import static io.embercrypt.FireLedger.*;
import java.nio.file.*;
import net.minecraft.client.gui.Font;
import com.mojang.blaze3d.vertex.PoseStack;
public final class ReportCapture extends Capture {
    ReportCapture(String key){super(key,360,180);}
    final PoseStack matrix=new PoseStack(){
        public void m_85836_(){body.append("<g>");}
        public void m_85837_(double x,double y,double z){body.append("<g transform=\"translate("+x+" "+y+")\">");}
        public void m_85841_(float x,float y,float z){body.append("<g transform=\"scale("+x+" "+y+")\">");}
        public void m_85849_(){body.append("</g></g></g>");}
    };
    public PoseStack m_280168_(){return matrix;}
    static void draw(String key,int px,int py,boolean folded,Path out)throws Exception{
        var f=new VaultNet.Frame(7,Journey.Phase.COMBAT.ordinal(),40,0,0,0,0,0,0,0,0,10,-512,0,0).route(-2098266112|13,1,0);
        var g=new ReportCapture(key);
        if(folded)FireReport.live(null,g.w,g.h,f,g.w-12,35);
        FireReport.live(g,g.w,g.h,f,px,py);
        if(folded)FireReport.live(null,g.w,g.h,f,g.w-12,35);
        g.write(out,key);
        Path p=out.resolve(key+".svg");
        Files.writeString(p, Files.readString(p).replace("width=\"1080\" height=\"540\" viewBox=\"0 0 360 180\"",
                "width=\"420\" height=\"480\" viewBox=\"277 23 84 96\"")
            .replace("<rect width=\"100%\" height=\"100%\"","<rect x=\"277\" y=\"23\" width=\"84\" height=\"96\""));
    }
    public static void main(String[] args)throws Exception{
        var d=Path.of(args[0]);String style=args[1];
        var a=new double[ROWS][N];a[LIVE][FIGHT]=1340;a[LIVE][ACTIVE]=1;
        a[LIVE][DMG+2]=631;a[LIVE][DMG+5]=225;a[LIVE][DMG+44]=104;a[LIVE][DMG+49]=40;
        var field=FireLedger.class.getDeclaredField("latest");field.setAccessible(true);
        field.set(null,new Book(-512,3,21,0,a));
        draw(style,0,0,false,d);draw(style+"Hover",346,47,false,d);draw(style+"Mini",0,0,true,d);
    }
}
