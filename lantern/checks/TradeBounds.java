package io.embercrypt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import java.util.ArrayDeque;

/** Validate physical bounds after the same nested scale operations as the game. */
class TradeBounds extends GuiGraphics {
    record Tx(double x,double y,double sx,double sy){}
    Tx at=new Tx(0,0,1,1);
    ArrayDeque<Tx> stack=new ArrayDeque<>();
    final PoseStack pose=new PoseStack(){
        @Override public void m_85836_(){stack.push(at);}
        @Override public void m_85849_(){at=stack.pop();}
        @Override public void m_85837_(double x,double y,double z){at=new Tx(at.x+x*at.sx,at.y+y*at.sy,at.sx,at.sy);}
        @Override public void m_85841_(float x,float y,float z){at=new Tx(at.x,at.y,at.sx*x,at.sy*y);}
    };
    @Override public PoseStack m_280168_(){return pose;}
    boolean fits(int x,int y,int w,int h){
        double x0=at.x+x*at.sx,y0=at.y+y*at.sy;
        return x0>=-.001&&y0>=-.001&&x0+w*at.sx<=m_280182_()+.001&&y0+h*at.sy<=m_280206_()+.001;
    }
}
