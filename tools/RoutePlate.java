package io.embercrypt;

import java.awt.*;
import java.awt.image.*;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static io.embercrypt.Arena.*;

/** The first route or the entire boss-room atlas, both from generated arena blocks.
 * Uses its own schematic colors and procedural materials. */
public final class RoutePlate {
    static final int W=2780,H=1960,ATLAS_W=1600,ATLAS_H=950;
    static BufferedImage page;
    static Graphics2D g;
    static Random rng=new Random(309);
    static final int WHITE=0xf4f2e9,AMBER=0xffbf62;
    static Color color(int rgb){return new Color(rgb);}
    static int x(double x,double z){return (int)round(W/2+(x-z-32)*25.0);}
    static int y(double x,double z,double h){return (int)round(1014+(x+z+32)*15.4-h*27.9);}
    static int clamp(int i){return min(255,max(0,i));}
    static int light(int rgb,double f){
        return clamp((int)((rgb>>16&255)*f))*65536+clamp((int)((rgb>>8&255)*f))*256+clamp((int)((rgb&255)*f));
    }
    static int material(String b){
        return switch(b){
            case "barrel","bookshelf"->0xa87042;
            case "furnace"->0x6f7281;
            case "iron_block"->0xd7d9de;
            case "redstone_block"->0xe43d43;
            case "lightning_rod"->0xcb8456;
            case "cherry_planks"->0xf3c3b8;
            case "pink_terracotta"->0xd46d7e;
            case "waxed_oxidized_cut_copper"->0x49b6a0;
            case "light_blue_concrete"->0x58cfff;
            case "calcite"->0xe3ebed;
            case "orange_terracotta"->0xce5b2d;
            case "yellow_stained_glass"->0xffda51;
            case "basalt"->0x54434d;
            case "quartz_pillar","white_stained_glass"->0xfaf5e5;
            case "purple_terracotta"->0x995f95;
            case "black_concrete"->0x1d1b2c;
            case "purple_concrete"->0x6827a8;
            case "warped_stem"->0x156472;
            case "warped_wart_block"->0x11a39b;
            case "weathered_cut_copper","waxed_weathered_cut_copper"->0x56a895;
            case "cyan_concrete"->0x0d899d;
            case "prismarine"->0x6aac9c;
            case "verdant_froglight"->0xc7ffe0;
            case "red_sandstone"->0xc1602a;
            case "cut_red_sandstone"->0xd8863e;
            case "chiseled_red_sandstone"->0xef9946;
            case "yellow_terracotta"->0xe5aa48;
            case "lapis_block"->0x2957a4;
            case "blue_terracotta"->0x414c89;
            case "blue_concrete","blue_stained_glass"->0x384dba;
            case "tinted_glass"->0x655080;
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
        boolean lamp=s.contains("lantern")||s.contains("froglight")||s.equals("shroomlight");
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
    static void centered(int cx,int y,String s,int size,int c,boolean bold){
        var font=new Font("Noto Sans CJK SC",bold?Font.BOLD:Font.PLAIN,size);
        g.setFont(font);g.setColor(color(c));
        g.drawString(s,cx-g.getFontMetrics().stringWidth(s)/2,y);
    }
    // Fit each generated island by projecting the corners of the actual block volume.
    static void court(int id,int cx,int cy,int tint){
        var area=new ArrayList<>(room(id));area.sort(Comparator.comparingInt(col->col.x()+col.z()));
        var cells=new ArrayList<Cell>();
        int left=W,right=0,top=H,bottom=0;
        for(var col:area){
            var stack=new ArrayList<>(col.blocks());stack.sort(Comparator.comparingInt(Cell::y));
            for(var cell:stack){
                var m=new Cell(cell.x(),cell.y(),cell.z()-center(id)-32,cell.block());
                int u=x(m.x(),m.z()),v=y(m.x(),m.z(),m.y()-Y);
                left=min(left,u-26);right=max(right,u+26);top=min(top,v-16);bottom=max(bottom,v+44);
                cells.add(m);
            }
        }
        glow(cx,cy,222,tint,45);
        g.setColor(new Color(3,6,18,110));g.fillOval(cx-99,cy+114,198,17);
        var prev=g.getTransform();
        double scale=min(350d/(right-left),284d/(bottom-top));
        g.translate(cx,cy);g.scale(scale,scale);g.translate(-(left+right)/2d,-(top+bottom)/2d);
        for(var m:cells)paint(m);
        g.setTransform(prev);
    }
    static void atlas(){
        int[] accents={0xffb0bf,0x94ddff,0xff9a57,0xf0c8ff,0xc399ff,0x73e8cb,0xffcc71,0x9cafff};
        g.setColor(color(0x0c1220));g.fillRect(0,0,ATLAS_W,ATLAS_H);
        var stars=new Random(94);
        for(int i=0;i<930;i++){
            int x=stars.nextInt(ATLAS_W),y=stars.nextInt(ATLAS_H);
            int r=stars.nextInt(4)==0?2:1;
            g.setColor(new Color(168,196,231,20+stars.nextInt(66)));g.fillRect(x,y,r,r);
        }
        int line=0x304058;
        g.setColor(color(line));g.drawLine(49,95,1551,95);g.drawLine(49,489,1551,489);g.drawLine(49,889,1551,889);
        for(int i=1;i<4;i++){
            int x=40+380*i;
            g.setColor(color(line));g.drawLine(x,142,x,442);g.drawLine(x,536,x,840);
        }
        polygon(AMBER,49,53,63,34,77,53,63,72);
        polygon(0x9b532a,63,42,71,53,63,64,55,53);
        polygon(0xffebbe,63,42,71,53,63,51,55,53);
        type(96,68,"烬石地牢",42,WHITE,true);
        type(309,66,"八层遗迹图鉴",30,AMBER,true);
        type(1240,63,"首领厅布局   /   初局分路",25,0xb9c9df,false);
        for(int tier=0;tier<TIERS;tier++){
            int cx=230+(tier%4)*380,cy=258+(tier/4)*396,id=tier*3+2,c=accents[tier];
            court(id,cx,cy,c);
            centered(cx,cy+175,"0"+(tier+1)+"   "+theme(tier),29,c,true);
            Branch left=Branch.at(id-1,-1,0),right=Branch.at(id-1,1,0);
            centered(cx,cy+209,left.title+"    /    "+right.title,21,0xd9e2f3,false);
        }
        type(49,928,"每层经前厅，选一条分路后抵达首领厅。重开时分路会轮换。",21,0xb5c4dc,false);
        type(1202,928,"依据关卡方块坐标绘制  ·  配色示意",20,0x93a8c4,false);
    }
    // Adaptive palette keeps the README image compact while preserving biome accents.
    static BufferedImage indexed(){
        int[] pixels=((DataBufferInt)page.getRaster().getDataBuffer()).getData();
        int[][] hist=new int[4][1<<18];
        var active=new ArrayList<Integer>();
        for(int i=0;i<pixels.length;i++){
            int rgb=pixels[i],key=((rgb>>6)&0x3f000)|((rgb>>4)&0xfc0)|((rgb>>2)&63);
            if(hist[3][key]++==0)active.add(key);
            for(int ch=0;ch<3;ch++)hist[ch][key]+=(rgb>>(16-ch*8))&255;
            pixels[i]=key;
        }
        class Bucket {
            List<Integer> keys;int axis,total;double weight;
            Bucket(List<Integer> keys){
                this.keys=keys;
                for(int k:keys)total+=hist[3][k];
                for(int shift=0;shift<=12;shift+=6){
                    int lo=64,hi=0;
                    for(int k:keys){int v=(k>>shift)&63;lo=min(lo,v);hi=max(hi,v);}
                    double w=(hi-lo)*(hi-lo)*sqrt(total);
                    if(w>weight){axis=shift;weight=w;}
                }
            }
        }
        var q=new PriorityQueue<Bucket>(Comparator.comparingDouble(b->-b.weight));
        q.add(new Bucket(active));
        while(q.size()<256&&q.peek().weight>0){
            var b=q.remove();var keys=b.keys;
            keys.sort(Comparator.comparingInt(n->(n>>b.axis)&63));
            int split=0,weight=0;
            while(split<keys.size()-1&&weight*2<b.total)weight+=hist[3][keys.get(split++)];
            q.add(new Bucket(new ArrayList<>(keys.subList(0,split))));
            q.add(new Bucket(new ArrayList<>(keys.subList(split,keys.size()))));
        }
        byte[] table=new byte[768],lut=new byte[1<<18];
        int slot=0;
        for(var b:q){
            for(int k:b.keys)lut[k]=(byte)slot;
            for(int ch=0;ch<3;ch++){
                int sum=0;
                for(int k:b.keys)sum+=hist[ch][k];
                table[slot*3+ch]=(byte)(sum/b.total);
            }
            slot++;
        }
        var palette=new IndexColorModel(8,slot,table,0,false);
        var out=new BufferedImage(page.getWidth(),page.getHeight(),BufferedImage.TYPE_BYTE_INDEXED,palette);
        byte[] dest=((DataBufferByte)out.getRaster().getDataBuffer()).getData();
        for(int i=0;i<dest.length;i++)dest[i]=lut[pixels[i]];
        return out;
    }
    public static void main(String[]args)throws Exception{
        boolean floors=args.length>1;
        page=new BufferedImage(floors?ATLAS_W:W,floors?ATLAS_H:H,BufferedImage.TYPE_INT_RGB);
        g=page.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if(floors){
            atlas();g.dispose();ImageIO.write(indexed(),"png",new File(args[0]));return;
        }
        g.setColor(color(0x090d1e));g.fillRect(0,0,W,H);
        glow(1375,960,1390,0x334572,155);glow(980,674,674,0x185059,135);
        glow(1820,1263,698,0x583451,128);
        for(int j=0;j<2700;j++){
            int a=rng.nextInt(W),b=rng.nextInt(H),s=rng.nextInt(3)+1;
            g.setColor(new Color(165,209,242,15+rng.nextInt(90)));g.fillRect(a,b,s,s);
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
        type(84,92,"E M B E R C R Y P T     /     0 1",29,AMBER,true);
        type(77,222,theme(0),108,WHITE,true);
        type(86,296,"第一层    /    两条路线，择一前进",35,0xb0c7dc,false);
        Branch left=Branch.at(1,-1,0),right=Branch.at(1,1,0);
        caption(180,596,656,748,left.color,left.title,left.info,false);
        caption(2360,1288,2106,1250,right.color,right.title,right.info,true);
        type(86,1875,"01    前厅",43,WHITE,true);
        type(2436,126,"03    首领厅",40,WHITE,true);
        type(2130,1882,"第一层正交布局图   /   由关卡方块坐标绘制",27,0x99b6d7,false);
        g.dispose();
        ImageIO.write(page,"png",new File(args[0]));
    }
}
