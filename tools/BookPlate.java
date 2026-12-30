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
    final BufferedImage surface;
    final BufferedImage atlas;
    final Graphics2D g;
    BookPlate()throws Exception{this(W,H);}
    BookPlate(int width,int height)throws Exception{
        surface=new BufferedImage(width*S,height*S,BufferedImage.TYPE_INT_RGB);g=surface.createGraphics();
        atlas=ImageIO.read(new File("src/main/resources/assets/embercrypt/textures/gui/relics.png"));
        g.setColor(new Color(0x1a2737));g.fillRect(0,0,width*S,height*S);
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
    static VaultNet.Frame example(CombatStats stats,int offer,Skill.Panel slot){
        return new VaultNet.Frame(0,offer==0?1:2,12,3,0,offer,0,0,0,0,0,0,0,0,0,0,0,0,stats,slot);
    }
    static VaultNet.Frame specRun(CombatStats stats,int offer,Spec major,Spec minor){
        int learned=Skill.SHOCK.bit()|Skill.FIRE.bit()|Skill.FLARE.bit()|major.spell.bit()|minor.spell.bit();
        Skill a=major==Spec.NONE?Skill.FIRE:major.spell,b=minor==Spec.NONE?Skill.FLARE:minor.spell;
        int room=offer==0?15:Spec.room(offer);
        int charges=offer==0?2|(1<<21):0;
        var slot=new Skill.Panel(a,learned,1+room/3,-1,0,0,true,false,Skill.Status.READY,b,Discipline.FIRE,
                major==Spec.NONE?1:2,learned,major,minor,false,charges);
        int relics=Relics.EDGE.bit()|Relics.EMBER.bit()|Relics.THUNDER.bit();
        int stars=major==Spec.NONE?0:1<<(2*Formation.WINGS.ordinal());
        return new VaultNet.Frame(room,offer==0?1:2,32,2,relics,offer,0,0,0,0,0,12,0,0,0,0,0,0,
                stats,slot,0x159,0,1,0,stars);
    }
    static void save(String file,VaultNet.Frame f)throws Exception{
        var draw=new BookPlate();
        CollectionBook.render(draw,W,H,f);
        ImageIO.write(draw.surface,"png",new File(file+".png"));
    }
    // GUI coordinates relative to the collection contents.
    static void point(int x,int y){
        VaultView.u=(x+11-151)*2d/W;
        VaultView.v=(y+56-94)*2d/H;
    }
    public static void main(String[] args)throws Exception{
        int mask=Relics.EDGE.bit()|Relics.EMBER.bit()|Relics.LUCK.bit()|Relics.FOCUS.bit()|Relics.HEART.bit()|Relics.THUNDER.bit();
        var stats=new CombatStats(Weapon.SWORD,Doctrine.HAWK,900,325,12,40,200,0,0,0,1700,false,false);
        var slot=new Skill.Panel(Skill.FIRE,31,4,76,18,0,true,false);
        var f=new VaultNet.Frame(9,2,51,3,mask,0,0,0,0,0,0,30,0,0,0,0,2,1,stats,slot,0x159,0,-1,0x51);
        VaultView.u=VaultView.v=-1;
        var screen=new BookPlate();
        var pair=new Skill.Panel(Skill.FIRE,Skill.ALL,4,76,18,0,false,false,Skill.Status.READY,Skill.FLARE,Discipline.FIRE,2,
                Skill.FIRE.bit()|Skill.FLARE.bit(),Spec.PYRE,Spec.NONE,false,0,Skill.PYRE.bit()|Skill.GLACIER.bit()|Skill.COMET.bit());
        var preview=new VaultNet.Frame(4,2,32,2,mask,0,0,0,0,0,0,12,0,0,0,0,0,0,stats,pair);
        ForgePanel.open(preview);
        ForgePanel.draw(screen,W,H,preview);
        ImageIO.write(screen.surface,"png",new File(args[0]+4+".png"));
        CollectionBook.open(-1,f);
        save(args[0]+0,f);
        CollectionBook.open(Relics.values().length,f);
        save(args[0]+1,f);
        var full=new VaultNet.Frame(20,1,51,3,0x7fff,0,0,0,0,0,0,52,0,0,0,0,2,1,
                stats,slot,0x159,0,1,0x51);
        save(args[0]+8,full);
        CollectionBook.page(1);
        save(args[0]+2,f);
        CollectionBook.page(2);
        save(args[0]+3,f);
        // Sixth floor, six picks including the first triple.
        var run=new VaultNet.Frame(17,1,51,3,mask,0,0,0,0,0,0,52,0,0,0,0,2,1,
                stats,new Skill.Panel(Skill.FIRE,Skill.ALL,4,76,18,0,true,false,Skill.Status.READY,Skill.ICE),
                0x159,0,1,0x51,0x126,new VaultNet.Passives(12|(6<<5)|(9<<20),16<<10));
        CollectionBook.open(-1,run);
        CollectionBook.page(1);
        save(args[0]+5,run);
        // The same selection is used when the player opens the recipe details.
        var latest=VaultNet.class.getDeclaredField("latest");latest.setAccessible(true);latest.set(null,run);
        point(171,103);CollectionBook.click(W,H);VaultView.u=VaultView.v=-1;
        save(args[0]+7,run);
        // RAIN unlocks a triple and two pairs alongside STAR and LANCE.
        var cards=new BookPlate();
        int offer=0x10000000|(10<<12)|0x521;
        VaultView.u=0;VaultView.v=-72d/H;
        VaultHud.formationChoices(cards,W,H,new VaultNet.Frame(10,2,51,3,mask,offer,0,0,0,0,0,30,0,0,0,1,2,1,
                stats,slot,0x159,0,-1,0x51,0x12));
        ImageIO.write(cards.surface,"png",new File(args[0]+6+".png"));

        // New run, first growth offer, second picker page, and the talent pane of the skills tab.
        var opening=new BookPlate();
        VaultView.u=VaultView.v=-1;
        PathPanel.choices(opening,W,H,example(stats,VaultNet.PATH,slot));
        ImageIO.write(opening.surface,"png",new File(args[0]+9+".png"));
        int learned=Skill.FIRE.bit()|Skill.SHOCK.bit();
        var first=new Skill.Panel(Skill.FIRE,learned,1,100,12,0,true,false,Skill.Status.READY,null,Discipline.FIRE,1,learned);
        var rewards=new BookPlate();
        VaultView.u=-190d/W;VaultView.v=0;
        PathPanel.choices(rewards,W,H,example(stats,Study.preview(Study.FLARE,Study.TALENT,Study.COMET),first));
        ImageIO.write(rewards.surface,"png",new File(args[0]+10+".png"));
        learned|=Skill.FLARE.bit()|Skill.GLACIER.bit()|Skill.CHAIN.bit();
        var fire=new Skill.Panel(Skill.FIRE,learned,4,76,18,0,true,false,Skill.Status.READY,Skill.FLARE,Discipline.FIRE,2,learned);
        var build=new VaultNet.Frame(10,1,51,3,mask,0,0,0,0,0,0,52,0,0,0,1,2,1,
                stats,fire,0x159,0,1,0x51,0x126);
        latest.set(null,build);
        VaultView.u=VaultView.v=-1;
        VaultView.u=.4;VaultView.v=-.5;ForgePanel.click(W,H,preview);
        VaultView.u=-.55;VaultView.v=-.1;ForgePanel.click(W,H,preview);
        var second=new BookPlate();
        ForgePanel.draw(second,W,H,preview);
        ImageIO.write(second.surface,"png",new File(args[0]+11+".png"));
        CollectionBook.open(-1,build);
        CollectionBook.page(1);
        save(args[0]+12,build);

        var primary=specRun(stats,Spec.preview(3,Spec.BRAND,Spec.PYRE,Spec.NONE),Spec.NONE,Spec.NONE);
        var secondary=specRun(stats,Spec.preview(12,Spec.BRAND,Spec.THORN,Spec.HAIL),Spec.BRAND,Spec.NONE);
        for(var hand:new VaultNet.Frame[]{primary,secondary}){
            var menu=new BookPlate();
            SpecPanel.choices(menu,W,H,hand);
            ImageIO.write(menu.surface,"png",new File(args[0]+(hand==primary?13:14)+".png"));
        }
        var dual=specRun(stats,0,Spec.BRAND,Spec.HAIL);
        latest.set(null,dual);
        CollectionBook.open(-1,dual);
        CollectionBook.page(1);
        point(165,-44);CollectionBook.click(W,H);VaultView.u=VaultView.v=-1;
        save(args[0]+15,dual);
        var exclusive=new BookPlate();
        ForgePanel.draw(exclusive,W,H,dual);
        ImageIO.write(exclusive.surface,"png",new File(args[0]+16+".png"));
    }
}
