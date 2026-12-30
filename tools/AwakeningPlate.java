package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import java.awt.*;
import java.io.*;
import java.util.*;
import java.util.List;
import javax.imageio.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/** Offline preview. Real WaterHud layout, city glow plate and sample inventory.
 * Item symbols are original mock artwork, not Minecraft or Iron textures.
 * Compile with tools/BookPlate.java against build/classes and build/api, then
 * run io.embercrypt.client.AwakeningPlate [output-directory] from the root. */
public final class AwakeningPlate extends BookPlate {
    private static final int WIDTH=480,HEIGHT=270;
    private final List<Rectangle> labels=new ArrayList<>();
    private AwakeningPlate()throws Exception{
        super(WIDTH,HEIGHT);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(ImageIO.read(new File("docs/water-glow.jpg")),0,0,WIDTH*S,HEIGHT*S,null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        Minecraft.m_91087_().f_91062_=new net.minecraft.client.gui.Font(){
            public int m_92895_(String s){return (g.getFontMetrics().stringWidth(s)+S-1)/S;}
        };
    }
    public int m_280182_(){return WIDTH;}
    public int m_280206_(){return HEIGHT;}
    @Override public int m_280488_(net.minecraft.client.gui.Font font,String text,int x,int y,int color){
        var bounds=new Rectangle(x,y,font.m_92895_(text),9);
        if(text.contains("…")||!new Rectangle(0,0,WIDTH,HEIGHT).contains(bounds)||labels.stream().anyMatch(r->r.intersects(bounds)))
            throw new AssertionError("Clipped or overlapping label: "+text);
        labels.add(bounds);
        return super.m_280488_(font,text,x,y,color);
    }
    private static Loadout.Choice example(int id,Weapon kind,String name){
        var item=new ItemStack(id,1,1){
            @Override public Component m_41786_(){return new Component(){public String getString(){return name;}};}
        };
        if(kind==Weapon.BOW)item.enchantments.put(Enchantments.f_44988_,4);
        return new Loadout.Choice(id,kind,item);
    }
    @Override public void m_280480_(ItemStack item,int x,int y){
        String[] rows=switch(item.type){
            case 1->new String[]{
                "............33","..........3343",".........33423","........33422",".......33422","......33422",
                ".7...33422","156.33422",".1563422","..15622","..25156.",".261.156","761...156","47.....7"};
            case 3->new String[]{
                ".....33.4","....32234","..3341..4","..31....4","..31....4",".55.....4","74466666666554",
                "34466666666554",".55.....4","..31....4","..31....4","..3341..4","....32234",".....33.4"};
            default->new String[]{
                "..6666666666",".744477744471",".522222222271",".513333333371",".513331133371",
                ".513315513371",".513154451371",".513315513371",".513331133371",".513333333371",
                ".572222222271",".544444444471",".766666666661"};
        };
        int[] palette={0,0x1b275b,0x436dc4,0x9decff,0xf8fff3,0x9d4f2c,0xec9a44,0xffe68e};
        if(item.type==3){palette[2]=0x3eab83;palette[3]=0x87ffaf;}
        if(item.type==4){palette[2]=0x473686;palette[3]=0x9565e3;palette[5]=0xe9a6f9;}
        for(int pass=0;pass<2;pass++)for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++){
            char c=rows[j].charAt(i);if(c=='.')continue;
            if(pass==0)m_280509_(x+i,y+j,x+i+3,y+j+3,0xff0b1728);
            else m_280509_(x+i+1,y+j+1,x+i+2,y+j+2,0xff000000|palette[c-'0']);
        }
    }
    private static void save(File file,boolean equipment,boolean mage)throws Exception{
        var canvas=new AwakeningPlate();
        int offer=equipment?-1:29;
        var frame=new VaultNet.Frame(mage?4:0,equipment?0:2,equipment?0:22,0,0,offer,0,0,0,0,0,0,0,0,0)
            .route(0x82ed0418,mage?Moon.EAST:Moon.SOUTH,mage?Moon.mark(Moon.mark(Moon.mark(0,Moon.SOUTH),Moon.WEST),Moon.EAST):Moon.mark(0,Moon.SOUTH));
        var ranks=Arrays.stream(Card.values()).map(c->mage?(c==Card.STAR||c==Card.POWER?2:c==Card.BOUNCE||c==Card.CRIT?1:0):
                !equipment&&(c==Card.DRAW||c==Card.SPLIT)?1:0).toList();
        var choices=List.of(example(1,Weapon.SWORD,"霜月长剑"),example(2,Weapon.AXE,"玄铁重斧"),
            example(3,Weapon.BOW,"风息长弓"),example(4,Weapon.SPELL,"星辰魔典"));
        var hand=new VaultNet.Water(0,offer,equipment?0:mage?4:3,equipment?1:mage?6:4,!equipment,
            equipment?choices:List.of(),equipment?List.of():mage?List.of(Card.DOUBLE,Card.CHANCE,Card.NOVA):
                List.of(Card.RAIN,Card.CHANCE,Card.SIGHT),ranks,equipment?0:6);
        var field=VaultNet.class.getDeclaredField("water");field.setAccessible(true);field.set(null,hand);
        VaultView.u=mage?-.5:-.9;VaultView.v=mage?.35:.8;
        VaultHud.render(canvas,frame);
        if(canvas.labels.size()<15)throw new AssertionError("No cards drawn");
        canvas.g.dispose();
        var writer=ImageIO.getImageWritersByFormatName("jpg").next();
        try(var out=ImageIO.createImageOutputStream(file)){
            writer.setOutput(out);
            var options=writer.getDefaultWriteParam();
            options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            options.setCompressionQuality(.96f);
            writer.write(null,new IIOImage(canvas.surface,null,null),options);
        }finally{writer.dispose();}
    }
    public static void main(String[] args)throws Exception{
        var dir=new File(args.length==0?"docs":args[0]);dir.mkdirs();
        Minecraft.m_91087_().f_91074_=new LocalPlayer();
        save(new File(dir,"awakening.jpg"),true,false);
        save(new File(dir,"awakening-blessings.jpg"),false,false);
        save(new File(dir,"starfall.jpg"),false,true);
    }
}
