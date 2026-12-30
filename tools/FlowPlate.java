package io.embercrypt.client;

import io.embercrypt.*;
import java.awt.*;
import java.io.File;
import javax.imageio.ImageIO;
import static io.embercrypt.Moon.*;

/** Offline overview with real HUD layout. The camera is pulled back to show the whole floor. */
public final class FlowPlate extends BookPlate {
    private static final int WIDTH=548,HEIGHT=308;
    FlowPlate()throws Exception{super(WIDTH,HEIGHT);}
    public int m_280182_(){return WIDTH;}
    public int m_280206_(){return HEIGHT;}
    public static void main(String[] args)throws Exception{
        var view=new FlowPlate();
        var g=view.g;
        int w=WIDTH*S,h=HEIGHT*S;
        g.setColor(new Color(0x091421));g.fillRect(0,0,w,h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        var image=MoonPlate.survey();
        int border=76,wide=image.getWidth()*(h-border)/image.getHeight();
        g.drawImage(image,196,border/2,wide,h-border,null);
        var stats=new CombatStats(Weapon.SWORD,Doctrine.MIGHT,900,325,12,20,150,0,0,0,1300,false,false);
        int spells=Skill.ICE.bit()|Skill.GLACIER.bit();
        var slot=new Skill.Panel(Skill.ICE,spells,4,-1,0,0,false,false,Skill.Status.OFF,Skill.GLACIER,
                Discipline.ICE,2,spells,Spec.HAIL,Spec.NONE,false,0);
        int visited=0;
        for(int i:new int[]{SOUTH,WALK_W,WEST,WALK_E,EAST})visited=mark(visited,i);
        var run=new VaultNet.Frame(7,2,54,3,Relics.THUNDER.bit()|Relics.CORE.bit(),0,0,0,0,0,0,13,0,0,0,0,0,1,
                stats,slot,0x11,0,0,0,1<<(2*Formation.WINGS.ordinal())).route(seed(291),EAST,visited);
        VaultView.u=.90;VaultView.v=.32;
        VaultHud.render(view,run);
        g.dispose();
        ImageIO.write(view.surface,"jpg",new File(args[0]));
    }
}
