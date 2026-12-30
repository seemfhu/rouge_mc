package io.embercrypt;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Offline axonometric survey of the real MoonCity block output. No game assets.
 * Compile against build/classes, then run io.embercrypt.MoonPlate docs/moon-city.jpg */
public final class MoonPlate {
    private final int W,H;
    private static final double A=.43,U=16.3,C=cos(A),S=sin(A),P=.716,Q=sqrt(1-P*P);
    private int x(double x,double z){return (int)round(W*.5+U*(C*x-S*z));}
    private int y(double x,double z,double h){return (int)round(H*.51+U*((S*x+C*z)*P-h*Q));}
    private final String[][][] terrain=new String[124][124][28];
    private final Random random=new Random(19);
    private final BufferedImage image;
    private final Graphics2D g;
    public MoonPlate(){this(2150,1610);}
    private MoonPlate(int width,int height){
        W=width;H=height;
        image=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        g=image.createGraphics();
    }
    private final ArrayList<Point> lights=new ArrayList<>();
    private static int color(String b){
        return switch(b){
            case "dark_prismarine" -> 0x195b65;
            case "prismarine_bricks" -> 0x589f99;
            case "prismarine","prismarine_wall" -> 0x3d8e85;
            case "waxed_oxidized_cut_copper" -> 0x31afa4;
            case "waxed_weathered_cut_copper" -> 0x59ad96;
            case "waxed_cut_copper" -> 0xcb7951;
            case "cut_sandstone" -> 0xd7b58a;
            case "smooth_sandstone" -> 0xf1d8ab;
            case "andesite","stone_bricks" -> 0x83929c;
            case "mossy_stone_bricks" -> 0x668a83;
            case "sea_lantern" -> 0xb8fff9;
            case "deepslate_tiles","chain" -> 0x283649;
            case "dark_oak_planks","stripped_dark_oak_log","cherry_log" -> 0x69444a;
            case "red_wool","red_terracotta" -> 0xe45243;
            case "spruce_planks" -> 0xad7144;
            case "warped_planks","cyan_wool" -> 0x098c91;
            case "chest","gold_block" -> 0xf1b146;
            case "ochre_froglight","shroomlight" -> 0xffdf77;
            case "calcite","smooth_stone" -> 0xd4e6ee;
            case "cherry_leaves" -> 0xff91ae;
            case "moss_block","flowering_azalea_leaves","azalea_leaves" -> 0x60ab65;
            case "lily_pad" -> 0x5ba97f;
            case "purple_glazed_terracotta","magenta_stained_glass" -> 0xa77fe5;
            case "blue_terracotta","polished_blackstone_slab","chiseled_stone_bricks" -> 0x464767;
            case "smooth_sandstone_slab","cut_red_sandstone_slab" -> 0xd7b58a;
            case "dark_prismarine_slab","prismarine_brick_slab" -> 0x3d8e85;
            case "smooth_quartz_slab" -> 0xf2eae3;
            case "polished_blackstone_brick_slab" -> 0x39394c;
            case "purpur_slab" -> 0xa871b9;
            case "light_blue_glazed_terracotta","light_blue_stained_glass","cyan_stained_glass" -> 0x60d6e4;
            case "water" -> 0x186786;
            default -> throw new IllegalArgumentException(b);
        };
    }
    private void load(java.util.List<Arena.Cell> cells,int z0){
        for(var b:cells)terrain[62+b.x()][62+b.z()-z0][b.y()-Arena.Y+5]=b.block().equals("air")?null:b.block();
    }
    private boolean occupied(int x,int z,int h){
        return h>=-5&&h<23&&abs(x)<62&&abs(z)<62&&terrain[62+x][62+z][5+h]!=null;
    }
    private Color shade(int b,double f){
        return new Color(min(255,(int)((b>>16)*f)),min(255,(int)((b>>8&255)*f)),min(255,(int)((b&255)*(.12+.88*f))));
    }
    private void quad(Color c,int x0,int y0,int x1,int y1,int x2,int y2,int x3,int y3){
        Path2D path=new Path2D.Float();path.moveTo(x0,y0);path.lineTo(x1,y1);path.lineTo(x2,y2);path.lineTo(x3,y3);path.closePath();
        g.setColor(c);g.fill(path);
    }
    private void voxel(int i,int j,int k,String b){
        boolean pad=b.equals("lily_pad"),water=b.equals("water"),slab=b.endsWith("slab");
        boolean light=b.equals("sea_lantern")||b.endsWith("froglight")||b.equals("shroomlight");
        boolean top=!occupied(i,j,k+1);
        int rgb=color(b);
        int ambient=0;
        for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)if(occupied(i+u,j+v,k+1))ambient++;
        double f=1.04-ambient*.043+random.nextDouble()*.105;
        if(!light)for(int a=1;a<=6;a++)if(occupied(i-a,j+a/2,k+a)){
            f*=.72;break;
        }
        if(light)f=1.18;
        if(water){
            double wave=sin(i*.52+j*.89)+.6*sin(j*1.7-i*.67);
            f*=.935+.085*wave;
            if(random.nextInt(29)==0)f*=1.45;
            if("sea_lantern".equals(terrain[62+i][62+j][k+4]))rgb=0x61e3d2;
        }
        double h=k+(pad?.08:slab?.5:b.equals("chest")?.9:1);
        int a=x(i,j),aa=y(i,j,h),d=x(i+1,j+1),dd=y(i+1,j+1,h);
        int p=x(i+1,j),pp=y(i+1,j,h),q=x(i,j+1),qq=y(i,j+1,h);
        int bottom=y(i+1,j+1,k);
        if(!occupied(i+1,j,k)||slab||b.contains("leaves"))
            quad(shade(rgb,(light?.98:.61)*f),p,pp,d,dd,d,bottom,p,y(i+1,j,k));
        if(!occupied(i,j+1,k)||slab||b.contains("leaves"))
            quad(shade(rgb,(light?1:.80)*f),d,dd,q,qq,q,y(i,j+1,k),d,bottom);
        if(top){
            quad(shade(rgb,f),a,aa,p,pp,d,dd,q,qq);
            if(!water){
                g.setColor(new Color(253,250,211,43));g.drawLine(q,qq,d,dd);
                g.setColor(new Color(8,22,44,56));g.drawLine(p,pp,d,dd);
            }else if(random.nextDouble()<.32){
                g.setColor(new Color(104,217,233,90));g.drawLine(a-4,(aa+dd)/2,a+4,(aa+dd)/2);
            }
        }
        if(light&&(top||!occupied(i,j+1,k)))lights.add(new Point((a+d)/2,(aa+dd)/2));
    }
    public static BufferedImage survey(){
        return survey(Atlas.generate(Moon.seed(291),2),2150,1610);
    }
    public static BufferedImage survey(Atlas map,int width,int height){
        var plate=new MoonPlate(width,height);
        plate.render(map,false);return plate.image;
    }
    private void render(Atlas map,boolean legend){
        int z0=map.node(Moon.BOSS).z();
        load(MoonCity.build(map),z0);
        for(int n:new int[]{2,4})for(int k=0;k<MoonCity.span(map,n);k++)load(MoonCity.segment(map,n,k),z0);
        g.setPaint(new RadialGradientPaint(W/2f,H/2f,W*.62f,new float[]{0,1},new Color[]{new Color(0x20425e),new Color(0x07111e)}));
        g.fillRect(0,0,W,H);
        for(int i=0;i<1700;i++){
            g.setColor(new Color(144,211,240,random.nextInt(116)));
            int d=random.nextInt(2)+1;g.fillRect(random.nextInt(W),random.nextInt(H),d,d);
        }
        var order=new ArrayList<Point>();
        for(int i=-60;i<=60;i++)for(int j=-60;j<=60;j++)order.add(new Point(i,j));
        order.sort(Comparator.comparingDouble(t->S*t.x+C*t.y));
        for(var p:order)for(int k=-4;k<=20;k++)if(occupied(p.x,p.y,k))voxel(p.x,p.y,k,terrain[62+p.x][62+p.y][5+k]);
        for(Point p:lights){
            if(p.x<0||p.y<0||p.x>=W||p.y>=H)continue;
            Color t=image.getRGB(p.x,p.y)==-1?new Color(255,222,131,56):new Color(250,217,134,57);
            g.setPaint(new RadialGradientPaint(p.x,p.y,46,new float[]{0,1},new Color[]{t,new Color(255,221,176,0)}));
            g.fillRect(p.x-46,p.y-46,92,92);
        }
        if(!legend){g.dispose();return;}
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x88e6d5));g.setFont(new Font("DejaVu Sans Mono",Font.BOLD,24));
        g.drawString("EMBERCRYPT   /   0.21.0",66,74);
        g.setColor(new Color(0xf7ebd1));g.setFont(new Font("Noto Serif CJK SC",Font.BOLD,74));g.drawString("沉月水城",63,167);
        g.setFont(new Font("Noto Sans CJK SC",Font.PLAIN,26));g.setColor(new Color(0xafc7da));
        g.drawString("第三层    ·    两闸开启后",69,222);
        g.setFont(new Font("Noto Sans CJK SC",Font.PLAIN,24));g.drawString("方块生成器离线预览",W-277,H-49);
        g.dispose();
    }
    public static void main(String[] args)throws Exception{
        var plate=new MoonPlate();plate.render(Atlas.generate(Moon.seed(291),2),true);ImageIO.write(plate.image,"jpg",new File(args[0]));
    }
}
