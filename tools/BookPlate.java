package io.embercrypt.client;

import io.embercrypt.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Offline render of the real collection overlay using example run data. */
public class BookPlate extends GuiGraphics {
    static final int S=3,W=316,H=204;
    final BufferedImage surface=new BufferedImage(W*S,H*S,BufferedImage.TYPE_INT_RGB);
    final BufferedImage atlas;
    final Graphics2D g=surface.createGraphics();
    BookPlate()throws Exception{
        atlas=ImageIO.read(new File("src/main/resources/assets/embercrypt/textures/gui/relics.png"));
        g.setColor(new Color(0x1a2737));g.fillRect(0,0,W*S,H*S);
        g.setFont(new Font("Noto Sans CJK SC",Font.BOLD,8*S));
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    public void m_280509_(int x,int y,int xx,int yy,int color){
        g.setColor(new Color(color,true));g.fillRect(x*S,y*S,(xx-x)*S,(yy-y)*S);
    }
    public int m_280488_(net.minecraft.client.gui.Font font,String text,int x,int y,int color){
        g.setColor(new Color(0x000000));g.drawString(text,x*S+1,(y+7)*S+2);
        g.setColor(new Color(color,true));g.drawString(text,x*S,(y+7)*S);return 0;
    }
    public void m_280411_(ResourceLocation loc,int x,int y,int w,int h,float u,float v,int rw,int rh,int tw,int th){
        g.drawImage(atlas,x*S,y*S,(x+w)*S,(y+h)*S,(int)u,(int)v,(int)u+rw,(int)v+rh,null);
    }
    public static void main(String[] args)throws Exception{
        int mask=Relics.EDGE.bit()|Relics.EMBER.bit()|Relics.LUCK.bit()|Relics.FOCUS.bit()|Relics.HEART.bit()|Relics.THUNDER.bit();
        var stats=new CombatStats(Weapon.SWORD,Doctrine.HAWK,900,325,12,40,200,0,0,0,1700,false,false);
        var slot=new Skill.Panel(Skill.FIRE,31,4,76,18,0,true,false);
        var f=new VaultNet.Frame(9,2,51,3,mask,0,0,0,0,0,0,30,0,0,0,0,2,1,stats,slot,0x159,0,-1,0x51);
        VaultView.u=VaultView.v=-1;
        var screen=new BookPlate();
        VaultHud.spellPicker(screen,W,H,new Skill.Panel(Skill.FIRE,Skill.ALL,4,76,18,0,true,false,Skill.Status.READY,Skill.ICE));
        ImageIO.write(screen.surface,"png",new File(args[0]+4+".png"));
        for(int i=0;i<4;i++){
            var draw=new BookPlate();
            CollectionBook.page(i);
            CollectionBook.render(draw,W,H,f);
            ImageIO.write(draw.surface,"png",new File(args[0]+i+".png"));
        }
        // Sixth floor, six picks including the first triple.
        var run=new VaultNet.Frame(17,0,51,3,mask,0,0,0,0,0,0,52,0,0,0,0,2,1,
                stats,slot,0x159,0,-1,0x51,0x126);
        for(int tab=4;tab<=5;tab++){
            var page=new BookPlate();
            CollectionBook.page(tab);
            CollectionBook.render(page,W,H,run);
            ImageIO.write(page.surface,"png",new File(args[0]+(tab==4?5:7)+".png"));
        }
        // RAIN unlocks a triple and two pairs alongside STAR and LANCE.
        var cards=new BookPlate();
        int offer=0x10000000|(10<<12)|0x521;
        VaultView.u=0;VaultView.v=-72d/H;
        VaultHud.formationChoices(cards,W,H,new VaultNet.Frame(10,2,51,3,mask,offer,0,0,0,0,0,30,0,0,0,1,2,1,
                stats,slot,0x159,0,-1,0x51,0x12));
        ImageIO.write(cards.surface,"png",new File(args[0]+6+".png"));
    }
}
