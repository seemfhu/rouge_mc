package io.embercrypt;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static io.embercrypt.Arena.*;

/** Orthographic route diagram rendered from the actual first room, fork and second hall.
 * Uses its own schematic colors and procedural materials, no game textures. */
public final class RoutePlate {
    static final int W=2780,H=1960;
    static final BufferedImage page=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    static Graphics2D g=page.createGraphics();
    static Random rng=new Random(309);
    static final int WHITE=0xf4f2e9,LIME=0x70f5cb,AMBER=0xffbf62;
    static Color color(int rgb){return new Color(rgb);}
    static int x(double x,double z){return (int)round(W/2+(x-z-32)*25.0);}
    static int y(double x,double z,double h){return (int)round(1014+(x+z+32)*15.4-h*27.9);}
    static int clamp(int i){return min(255,max(0,i));}
    static int light(int rgb,double f){
        return clamp((int)((rgb>>16&255)*f))*65536+clamp((int)((rgb>>8&255)*f))*256+clamp((int)((rgb&255)*f));
    }
    static int material(String b){
        return switch(b){
            case "smooth_sandstone"->0xe2cda3;
            case "cut_sandstone"->0xceac84;
            case "sandstone"->0xdbc599;
            case "cherry_log","stripped_dark_oak_log","dark_oak_planks"->0x603a40;
            case "spruce_planks"->0x97633e;
            case "waxed_cut_copper"->0xb86a3e;
            case "cherry_leaves"->0xff99b1;
            case "azalea_leaves"->0x61a753;
            case "cyan_stained_glass"->0x54b8b3;
            case "pink_stained_glass"->0xf480a7;
            case "red_stained_glass"->0xe04437;
            case "stone_bricks"->0x9c9b9e;
            case "deepslate_bricks"->0x464559;
            case "mossy_stone_bricks","mossy_cobblestone"->0x748675;
            case "polished_andesite"->0xc1bdba;
            case "chiseled_stone_bricks"->0x828594;
            case "polished_blackstone_bricks","chiseled_polished_blackstone","polished_blackstone_brick_wall"->0x424155;
            case "dark_prismarine"->0x30635f;
            case "prismarine_bricks"->0x65bbb0;
            case "oxidized_copper","oxidized_cut_copper"->0x4f9b8d;
            case "gold_block","gilded_blackstone"->0xf7b641;
            case "cut_copper"->0xb86c38;
            case "mossy_stone_brick_wall"->0x688471;
            case "moss_block"->0x76a550;
            case "emerald_block"->0x20d68c;
            case "lime_stained_glass"->0xa3ee8a;
            case "purple_stained_glass"->0xa575e6;
            case "sea_lantern","soul_lantern"->0x9dfbf1;
            case "ochre_froglight","lantern"->0xffdc89;
            case "packed_ice"->0x8ec5eb;
            case "blue_ice"->0x5289c8;
            case "deepslate_tiles","polished_deepslate"->0x494759;
            case "chiseled_deepslate"->0x5f6372;
            case "light_blue_stained_glass"->0x9ce1fa;
            case "exposed_cut_copper"->0xb98472;
            case "amethyst_cluster","amethyst_block"->0xa989df;
            case "nether_bricks","cracked_nether_bricks"->0x62383f;
            case "red_nether_bricks","nether_wart_block","crimson_stem"->0x9c3235;
            case "polished_basalt","polished_blackstone"->0x443844;
            case "shroomlight","orange_stained_glass"->0xff863c;
            case "purpur_block","purpur_pillar"->0xc286b5;
            case "birch_log","polished_diorite","smooth_quartz","chiseled_quartz_block"->0xe3d9dd;
            case "pearlescent_froglight"->0xffdae9;
            case "flowering_azalea_leaves"->0x59936b;
            case "magenta_stained_glass"->0xb141c7;
            case "obsidian"->0x2f2850;
            case "crying_obsidian"->0x6d41ad;
            case "cracked_polished_blackstone_bricks"->0x4a4354;
            default->0x858691;
        };
    }
    static void polygon(int c,int... xy){
        Polygon p=new Polygon();
        for(int i=0;i<xy.length;i+=2)p.addPoint(xy[i],xy[i+1]);
        g.setColor(color(c));g.fillPolygon(p);
        g.setColor(new Color(10,16,34,53));g.drawPolygon(p);
    }
    static void brick(double a,double b,double h,double r,double height,int c){
        int x0=x(a,b),x1=x(a-r,b+r),x2=x(a+r,b-r),top=y(a-r,b-r,h+height),mid=y(a,b,h+height),bottom=y(a+r,b+r,h+height);
        int low=y(a,b,h),fore=y(a+r,b+r,h);
        polygon(light(c,.50),x1,mid,x0,bottom,x0,fore,x1,low);
        polygon(light(c,.74),x2,mid,x0,bottom,x0,fore,x2,low);
        polygon(c,x1,mid,x0,top,x2,mid,x0,bottom);
        g.setColor(new Color(255,255,255,56));g.drawLine(x0,bottom-1,x2-1,mid);
    }
    static void glow(int a,int b,int r,int c,int alpha){
        Color glow=new Color((c>>16)&255,(c>>8)&255,c&255,alpha);
        g.setPaint(new RadialGradientPaint(a,b,r,new float[]{0,.42f,1},new Color[]{glow,new Color(c>>16&255,c>>8&255,c&255,alpha/3),new Color(c>>16&255,c>>8&255,c&255,0)}));
        g.fillOval(a-r,b-r,2*r,2*r);
    }
    static void paint(Cell m){
        double a=m.x(),b=m.z(),h=m.y()-Y-1;
        String s=m.block();
        int c=light(material(s),.958+.085*rng.nextDouble());
        if(s.endsWith("_leaves")){
            brick(a,b,h,.51,1,light(c,.84+rng.nextDouble()*.24));
            for(int i=0;i<16;i++){
                double dx=rng.nextDouble()-.5,dz=rng.nextDouble()-.5;
                g.setColor(new Color(i%2==0?0x60ffe8d6:0x41af3755,true));
                g.fillRect(x(a+dx,b+dz)-2,y(a+dx,b+dz,h+1)-2,5,5);
            }
            return;
        }
        if(s.equals("chain")){brick(a,b,h,.08,1,0x5e596d);return;}
        if(s.equals("pendant")){h+=.30;s="lantern";c=0xffbf69;}
        if(s.startsWith("potted")){brick(a,b,h,.25,.45,0xaa5543);brick(a,b,h+.44,.34,.56,0xe98da3);return;}
        if(s.endsWith("wall")){
            brick(a,b,h,.48,.22,c);brick(a,b,h+.22,.35,.54,c);brick(a,b,h+.76,.41,.18,light(c,1.22));return;
        }
        if(s.equals("chest")){
            brick(a,b,h,.46,.56,0xa15a23);brick(a,b,h+.56,.47,.072,0x392333);
            brick(a,b,h+.632,.47,.22,0xe99740);brick(a+.15,b+.43,h+.37,.09,.33,0xffe89e);
            glow(x(a,b),y(a,b,h+1.2),52,AMBER,105);return;
        }
        if(s.endsWith("azalea")){
            brick(a,b,h,.1,.44,0x765037);brick(a,b,h+.32,.48,.40,0x559543);brick(a,b,h+.72,.4,.22,0x8abc47);
            for(int i=0;i<6;i++)brick(a+rng.nextDouble()*.65-.325,b+rng.nextDouble()*.65-.325,h+.94,.065,.08,i%2==0?0xb5d764:0xe285bc);
            return;
        }
        boolean lamp=s.contains("lantern")||s.contains("froglight");
        if(s.equals("lantern")||s.equals("soul_lantern")){
            brick(a,b,h,.21,.12,0x3d3440);brick(a,b,h+.12,.19,.36,c);
            brick(a,b,h+.48,.21,.10,0x3d3440);brick(a,b,h+.58,.085,.12,0x615258);
        }else{
            brick(a,b,h,.502,1,c);
            if(s.startsWith("chiseled")||s.endsWith("_block")&&!s.equals("moss_block")){
                brick(a,b,h+1,.34,.009,light(c,.85));brick(a,b,h+1.01,.263,.009,light(c,1.07));
            }else if(s.endsWith("_bricks")||s.equals("moss_block")){
                for(int i=0;i<8;i++){
                    double xx=a+rng.nextDouble()*.84-.42,zz=b+rng.nextDouble()*.84-.42;
                    g.setColor(new Color(i%2==0?0x210b1020:0x1cffffcc,true));
                    g.fillRect(x(xx,zz)-2,y(xx,zz,h+1)-1,4,2);
                }
            }
        }
        if(lamp)glow(x(a,b),y(a,b,h+.7),s.equals("lantern")?31:43,c,115);
    }
    static void type(int x,int y,String s,int size,int c,boolean bold){
        g.setColor(color(c));
        g.setFont(new Font(s.chars().anyMatch(ch->ch>127)?"Noto Sans CJK SC":"DejaVu Sans",bold?Font.BOLD:Font.PLAIN,size));
        g.drawString(s,x,y);
    }
    static void mark(int x,int y,int rgb){
        for(int r:new int[]{10,6,3}){
            polygon(r==6?0x0d1527:rgb,x-r,y,x,y-r,x+r,y,x,y+r);
        }
    }
    static void caption(int x,int y,int px,int py,int color,String title,String text,boolean reverse){
        g.setStroke(new BasicStroke(2));
        int line=reverse?x+154:x;
        g.setColor(color(color));
        g.drawLine(line,y+19,reverse?x-12:x+168,y+19);
        g.drawLine(reverse?x-12:x+168,y+19,px,py);mark(px,py,color);
        type(x,y,title,36,color,true);type(x,y+57,text,22,WHITE,false);
    }
    public static void main(String[]args)throws Exception{
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(color(0x090d1e));g.fillRect(0,0,W,H);
        glow(1375,960,1390,0x334572,155);glow(980,674,674,0x185059,135);
        glow(1820,1263,698,0x583451,128);
        for(int j=0;j<2700;j++){
            int a=rng.nextInt(W),b=rng.nextInt(H),s=rng.nextInt(3)+1;
            g.setColor(new Color(165,209,242,15+rng.nextInt(90)));g.fillRect(a,b,s,s);
        }
        if(args.length>1){
            type(98,102,"烬石地牢    /    五层遗迹",54,WHITE,true);
            type(2115,97,"E M B E R C R Y P T     /     0 4",29,AMBER,true);
            String[] names={"樱庭遗迹","霜晶矿窟","赤烬铸庭","月白神殿","深渊王座"};
            int[] colors={0xffabbc,0x87daff,0xff9f58,0xf0cbff,0xc299fa};
            for(int floor=0;floor<5;floor++){
                int id=floor*3+2;
                int xx=floor<3?494+floor*896:930+(floor-3)*920,yy=floor<3?570:1450;
                glow(xx,yy,505,colors[floor],56);
                var prev=g.getTransform();
                g.translate(xx,yy);g.scale(.79,.79);g.translate(-W/2,-1014);
                var area=new ArrayList<>(room(id));
                area.sort(Comparator.comparingInt(col->col.x()+col.z()));
                for(var col:area){
                    var cells=new ArrayList<>(col.blocks());cells.sort(Comparator.comparingInt(Cell::y));
                    for(Cell m:cells)paint(new Cell(m.x(),m.y(),m.z()-center(id)-32,m.block()));
                }
                g.setTransform(prev);
                type(xx-128,yy+383,"0"+(floor+1)+"    "+names[floor],40,colors[floor],true);
                type(xx-123,yy+430,"第二间    "+Branch.at(id-1,-1,0).title+"  /  "+Branch.at(id-1,1,0).title,26,WHITE,false);
            }
            type(2130,1896,"首领厅布局图   /   由方块坐标绘制",27,0x99b6d7,false);
            g.dispose(); ImageIO.write(page,"png",new File(args[0]));return;
        }
        List<Column> all=new ArrayList<>(room(0));all.addAll(transition(0));all.addAll(transition(1));
        all.sort(Comparator.comparingInt(col->col.x()+col.z()));
        for(var col:all){
            var cells=new ArrayList<>(col.blocks());
            cells.sort(Comparator.comparingInt(Cell::y));
            for(Cell cell:cells){
                if(cell.z()>=-41&&cell.block().equals("purple_stained_glass"))continue;
                paint(cell);
            }
        }
        type(84,92,"E M B E R C R Y P T     /     0 4",29,AMBER,true);
        type(77,222,"樱庭遗迹",108,WHITE,true);
        type(86,296,"第一层    /    两条路线，择一前进",35,0xb0c7dc,false);
        caption(180,596,656,748,0xffffa8c3,"花祠","回满生命  ·  药水 +2",false);
        caption(2360,1288,2106,1250,0xffff935b,"猎场","精英挑战  ·  额外秘宝",true);
        type(86,1875,"01    前厅",43,WHITE,true);
        type(2436,126,"03    首领厅",40,WHITE,true);
        type(2130,1882,"第一层正交布局图   /   由关卡方块坐标绘制",27,0x99b6d7,false);
        g.dispose();
        ImageIO.write(page,"png",new File(args[0]));
    }
}
