package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import io.embercrypt.Tactics.Sheet;
import io.embercrypt.Tactics.Stats;
import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Offline layout sample. Compile with BookPlate.java. The camera backdrop, avatar and
 * equipment are illustrations; in-game the same calls use the client's models. */
public final class TacticalPlate extends BookPlate {
    private static final int WIDTH=512,HEIGHT=288;
    private final List<Rectangle> labels=new ArrayList<>();
    private TacticalPlate()throws Exception{
        super(WIDTH,HEIGHT);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(ImageIO.read(new File("docs/water-glow.jpg")),0,0,WIDTH*S,HEIGHT*S,null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        Minecraft.m_91087_().f_91062_=new net.minecraft.client.gui.Font(){
            public int m_92895_(String s){return (g.getFontMetrics().stringWidth(s)+S-1)/S;}
        };
        InventoryScreen.draw=this::avatar;
    }
    public int m_280182_(){return WIDTH;}
    public int m_280206_(){return HEIGHT;}
    @Override public int m_280488_(net.minecraft.client.gui.Font font,String text,int x,int y,int color){
        var bounds=new Rectangle(x,y,font.m_92895_(text),9);
        if(text.contains("…")||!new Rectangle(0,0,WIDTH,HEIGHT).contains(bounds)||labels.stream().anyMatch(r->r.intersects(bounds)))
            throw new AssertionError("Label: "+text+" "+bounds);
        labels.add(bounds);return super.m_280488_(font,text,x,y,color);
    }
    private static Loadout.Choice weapon(int id,Weapon kind,String name){
        var item=new ItemStack(id,1,1){
            @Override public Component m_41786_(){return new Component(){public String getString(){return name;}};}
        };
        return new Loadout.Choice(id,kind,item);
    }
    private void pixels(int x,int y,int scale,String... rows){
        int[] palette={0,0x0a1733,0x2b5382,0x428ac1,0x6de3e6,0xcefffa,0xbd612b,0xffb351,0xffea92,0x11505f};
        for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++){
            char c=rows[j].charAt(i);if(c=='.')continue;
            int a=x+i*scale,b=y+j*scale;m_280509_(a,b,a+scale,b+scale,0xff000000|palette[c-'0']);
        }
    }
    private void avatar(int[] area){
        int s=area[2]/10;
        pixels(area[0]-9*s,area[1]-25*s,s,
            ".......78.........",
            "......7777........",
            ".....55555555.....",
            "....5444444443....",
            "....5344484432....",
            "....4233787322....",
            "....4766666672....",
            "....4111111113....",
            "....3145114512....",
            "....3214114122....",
            "....2321111232....",
            ".....64777746.....",
            "..55544488844555..",
            ".5443344454433343.",
            ".4432324444232332.",
            ".8877233883327786.",
            "..32662277226623..",
            "..32877788777823..",
            "..32366677666323..",
            ".5544422232234443.",
            ".4433462232264332.",
            ".3322888767888222.",
            ".....422314223....",
            "....55443154423...",
            "....33221133221...");
    }
    @Override public void m_280480_(ItemStack item,int x,int y){
        switch(item.type){
            case 1 -> pixels(x+1,y+1,1,
                "...55555555..","..5444444443.",".543344444332",".543334443332",".443338783332",
                ".433333733332",".477776667772",".431111111132",".431.......32",".431.......32",".331.......22",".321.......22");
            case 2 -> pixels(x+1,y+1,1,
                "..55......55.",".5445....5445","544445..54444","5444335533444","8433344443338","7783344433877",
                "...3338833...","...4337732...","...4322222...","...8788877...","...4433332...","...3322222...");
            case 3 -> pixels(x+2,y+1,1,"5888888887","8777666776","5433333332","5433333332","5433333332","5432..4332",
                "5432..5332","5432..5332","5432..4332","5432..4332","4432..4322","4432..4322","3322..3222");
            case 4 -> pixels(x+1,y+3,1,"..8887..8887..","..7776..7776..","..5432..5432..","..5432..5432..",
                "..5432..5432..",".55432..54335.","544432..543335","443332..543332","332222..322222");
            case 18 -> pixels(x+1,y+1,1,".....8875","....876.5","...87...5","..76....5",".76.....5",".6......5",
                "88555555555554",".6......5",".76.....5","..76....5","...87...5","....876.5",".....8875");
            case 19 -> pixels(x+1,y+1,1,"..88888888888",".865555555557",".877777777777",".823333333237",".823344443237",
                ".823445544237",".823455554237",".823345543237",".823334433237",".823333333237",".877777777777",".655555555557",".677777777777");
            default -> CollectionBook.icon(this,item.type,x,y,16);
        }
    }
    private static void save(File dir,int mode)throws Exception{
        var canvas=new TacticalPlate();
        var ranks=Arrays.stream(Card.values()).map(c->switch(c){
            case SPLIT,CHANCE,CRIT->2;case DRAW,RAIN,PIERCE,BLAST,SPARK->1;default->0;
        }).toList();
        var choices=List.of(weapon(42,Weapon.SWORD,"霜月长剑"),weapon(0,Weapon.AXE,"玄铁重斧"),
            weapon(18,Weapon.BOW,"风息长弓"),weapon(19,Weapon.SPELL,"星辰魔典"));
        var fn=VaultNet.class.getDeclaredField("water");fn.setAccessible(true);
        fn.set(null,new VaultNet.Water(1024,0,3,9,false,List.of(),List.of(),ranks));
        var stats=new Stats(3200,1800,1250,160,2400,21500,12300);
        var gear=List.of(new ItemStack(1,1,1),new ItemStack(2,1,1),new ItemStack(3,1,1),new ItemStack(4,1,1),new ItemStack(6,1,1));
        var charms=List.of(new ItemStack(7,1,1),new ItemStack(4+27,1,1),new ItemStack(14,1,1));
        var sheet=new Sheet(7,mode==0?Tactics.PREP:Tactics.BOOK,1024,mode==0?choices:choices.subList(2,3),
            Collections.nCopies(mode==0?choices.size():1,stats),gear,charms,0);
        var frame=new VaultNet.Frame(23,Journey.Phase.COMPLETE.ordinal(),0,0,0,0,0,0,0,0,0,87,1024,0,0);
        var screen=mode==2?new TacticalScreen(null,frame):new TacticalScreen(sheet,null);
        if(mode==1){screen.m_7933_(51,0,0);screen.m_7933_(264,0,0);}
        screen.m_88315_(canvas,-1,-1,.5f);
        canvas.g.dispose();
        var writer=ImageIO.getImageWritersByFormatName("jpg").next();
        String name=switch(mode){case 0->"tactical-ready";case 1->"tactical-build";default->"tactical-victory";};
        try(var out=ImageIO.createImageOutputStream(new File(dir,name+".jpg"))){
            writer.setOutput(out);var options=writer.getDefaultWriteParam();
            options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);options.setCompressionQuality(.95f);
            writer.write(null,new IIOImage(canvas.surface,null,null),options);
        }finally{writer.dispose();}
    }
    public static void main(String[] args)throws Exception{
        var dir=new File(args.length==0?"docs":args[0]);dir.mkdirs();
        Minecraft.m_91087_().f_91074_=new LocalPlayer();
        for(int i=0;i<3;i++)save(dir,i);
    }
}
