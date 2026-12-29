package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;

/** Coordinates are local to an expedition. The three exits reconnect at the next hall.
 * The first two cells of every column are the foundation and walk-plane respectively. */
public final class Arena {
    private Arena(){}
    public static final int Y=96,GAP=32,COUNT=15,ISLE=16,WIDTH=30;
    public record Cell(int x,int y,int z,String block){}
    public record Column(int launch,int x,int z,List<Cell> blocks){
        public Cell top(){return blocks.get(1);}
    }
    private record Palette(String title,String base,String stone,String tile,String tarnish,String trim,
                           String light,String gem,String glass,String crest,String peak){}
    private static final Palette[] THEMES={
        new Palette("樱庭遗迹","deepslate_bricks","smooth_sandstone","smooth_sandstone","sandstone","cut_sandstone",
            "sea_lantern","dark_prismarine","cyan_stained_glass","oxidized_cut_copper","flowering_azalea"),
        new Palette("霜晶矿窟","deepslate_tiles","prismarine_bricks","polished_deepslate","dark_prismarine","chiseled_deepslate",
            "sea_lantern","blue_ice","light_blue_stained_glass","exposed_cut_copper","amethyst_cluster"),
        new Palette("赤烬铸庭","polished_blackstone_bricks","nether_bricks","polished_blackstone","cracked_nether_bricks","chiseled_polished_blackstone",
            "shroomlight","red_nether_bricks","orange_stained_glass","gilded_blackstone","lantern"),
        new Palette("月白神殿","deepslate_tiles","purpur_block","smooth_quartz","polished_diorite","purpur_pillar",
            "pearlescent_froglight","amethyst_block","magenta_stained_glass","chiseled_quartz_block","amethyst_cluster"),
        new Palette("深渊王座","obsidian","polished_blackstone_bricks","deepslate_tiles","cracked_polished_blackstone_bricks","chiseled_polished_blackstone",
            "ochre_froglight","crying_obsidian","purple_stained_glass","gilded_blackstone","soul_lantern")
    };
    public static int center(int room){return -GAP*room;}
    public static String title(int room){return "第 "+(room/3+1)+" 层  ·  "+THEMES[room/3].title+"  ·  "+(room%3+1)+" / 3";}
    public static int height(int i){return Y+12*(i/3);}
    public static int atZ(int z){return max(0,min(COUNT-1,Math.round(-z/(float)GAP)));}
    static int arch(int side){return side==0?-9:-4;}
    static String hue(int side){return side<0?"emerald_block":side==0?"sea_lantern":"gold_block";}
    public static boolean atExit(double x,double z){
        return (abs(x)<=2.9&&z<=-4.5&&z>=-10.5)||(abs(x)>=6.1&&abs(x)<=10.6&&abs(z+4)<=2.35);
    }
    private static final class Stack {
        final int x,z;final Palette p;
        final List<Cell> parts=new ArrayList<>();
        Stack(Palette p,int x,int z,String floor){
            this.x=x;this.z=z;this.p=p;put(-1,p.base);put(0,floor);
        }
        void put(int h,String block){parts.add(new Cell(x,Y+h,z,block));}
        void root(int depth){
            for(int i=2;i<=depth;i++)put(-i,i==depth&&depth>=4?p.crest:p.base);
        }
        void beacon(int h,boolean gilded){
            put(1,p.trim);
            for(int j=2;j<h;j++)put(j,j==2?p.gem:p.stone);
            put(h,gilded?"gold_block":p.crest);put(h+1,p.light);put(h+2,p.glass);
        }
        void grove(int height){
            if(p==THEMES[0]){
                for(int j=1;j<height;j++)put(j,j==1?"mossy_cobblestone":"mossy_stone_bricks");
                put(height,"moss_block");put(height+1,p.peak);
            }else{
                for(int j=1;j<=height;j++)put(j,j==height?p.light:j==1?p.crest:p.gem);
                put(height+1,p.peak);
            }
        }
        Column build(int delay){return new Column(delay,x,z,List.copyOf(parts));}
    }
    private static String mosaic(Palette p,int i,int x,int z,int noise){
        int a=abs(x),b=abs(z),r=max(a,b),d=a+b,q=x*x+z*z;
        String stone=noise%11==0?p.tarnish:noise%4==0?p.stone:p.tile;
        if(r>=8)return p.trim;
        if(a==2&&b>=6)return p.crest;
        if(b==4&&a>5)return a==7?p.light:p.crest;
        if(i%3==0){
            if(q>=17&&q<=25)return a*b==0?p.light:p.gem;
            if(a==b&&a==3)return "waxed_cut_copper";
            if(d==2&&a*b==0)return p.crest;
        }else if(i%3==1){
            if(d==4)return p.gem;
            if(d==5&&a*b>0)return p.crest;
            if(a==b&&a==3)return p.light;
        }else{
            if(q>=25&&q<=33)return p.crest;
            if(a==b&&a<=4||d==3)return p.gem;
            if(q==16)return p.light;
        }
        if(d==1)return p.gem;
        if(d==0)return p.light;
        return stone;
    }
    public static List<Column> room(int i){return room(i,0);}
    public static List<Column> room(int i,int origin){
        if(i%3!=1)return chamber(i,0,origin);
        var pair=new ArrayList<>(chamber(i,-1,origin));
        pair.addAll(chamber(i,1,origin));
        return List.copyOf(pair);
    }
    private static List<Column> chamber(int i,int direction,int origin){
        Branch role=Branch.at(i,direction,origin);
        Palette p=THEMES[i/3];
        List<Column> cols=new ArrayList<>();
        int cut=switch(i%3){case 0->15;case 1->13;default->16;};
        int offset=direction*ISLE;
        for(int x=-9;x<=9;x++)for(int z=-9;z<=9;z++){
            int a=abs(x),b=abs(z),r=max(a,b),d=a+b;
            if(d>cut&&r!=9)continue;
            boolean side=a==9&&(i%3==0&&abs(z+4)<=1||i%3==2&&abs(z-4)<=1);
            boolean opening=b==9&&a<=1&&(z<0||i%3!=0);
            boolean post=b==9&&a==2||a==9&&i%3!=1&&(b==2||b==6);
            if(d>cut&&!post&&!side)continue;
            boolean wall=r==9||d==cut&&min(a,b)>=5;
            boolean rear=x==-9||z==-9||(x+z<=0&&r!=9);
            int seed=floorMod(73*x+z*59+31*i+x*z*7,151);
            String surface=mosaic(p,i,x,z,seed);
            if(wall)surface=p.trim;
            if(side)surface=z<0?hue(x):p.crest;
            if(opening)surface=a==1?"gold_block":p.light;
            if(i%3==1&&d<=2)surface=d==0?p.light:d==1?role.gem:p.crest;
            if(i%3==2&&z==-7&&a<=1)surface=a==0?"gold_block":p.light;
            Stack col=new Stack(p,x+offset,center(i)+z,surface);
            col.root(max(2,7-r+seed%2));
            if((wall||post)&&seed%4==0){
                for(int t=3;t<5+seed%4;t++)col.put(-t,"chain");
                col.put(-5-seed%4,p.light);
            }
            if(side||opening){
                boolean out=side?z<0:z==-9;
                int rel=side?b-4:a;
                int tint=side?x:0;
                if(out)for(int y=1;y<=3;y++)col.put(y,"purple_stained_glass");
                if(out||rear){
                    col.put(4,rel==0?(out?hue(tint):role.gem):p.trim);
                    col.put(5,rel==0?"gold_block":p.gem);
                    if(rel==0)col.put(6,p.crest);
                }
            }else if(post){
                col.put(1,p.base);col.put(2,p.trim);col.put(3,p.stone);
                col.put(4,p.crest);col.put(5,p.gem);col.put(6,p.crest);
            }else if(wall){
                boolean ribs=(a==9&&b==0)||(b==9&&a==5)||a==b;
                if(ribs&&rear)col.grove(2+seed%2);
                else if(!rear){
                    col.put(1,seed%3==0?p.trim:"polished_blackstone_brick_wall");
                    if(seed%3==0)col.put(2,"lantern");
                }
                else{
                    col.put(1,p.base);col.put(2,p.trim);
                    if(seed%3==1)col.put(3,"lantern");
                }
            }else if(i%3==1&&z==-3&&a==2&&!role.fight()){
                col.put(1,p.trim);
                col.put(2,switch(role){
                    case CAMP -> "potted_flowering_azalea_bush";
                    case FORGE -> "anvil";
                    case SHOP -> "barrel";
                    default -> "amethyst_cluster";
                });
            }else if(x==-3&&z==5){
                col.put(1,"chest");
            }else{
                boolean pillars=switch(i%3){
                    case 0 -> a==5&&b==2;
                    case 1 -> a==4&&b==4;
                    default -> i==14?a==7&&b==5:(a==6&&b==3)||(a==4&&b==6);
                };
                if((x==-7&&z==-6||x==6&&z==-7)&&i%3!=1){
                    col.put(1,p.trim);
                }else if(pillars){
                    int h=x+z<0?3:1;
                    if(i%3==1)col.grove(h+1);
                    else if(x+z<0){col.put(1,p.base);col.put(2,p.trim);col.put(3,p.light);col.put(4,"lantern");}
                    else{col.put(1,p.trim);col.put(2,i/3==2?"lantern":"soul_lantern");}
                }else if(a==7&&b==1&&i%3==1){
                    col.grove(1);
                }else if(a==3&&z==-7&&i%3==2){
                    col.put(1,p.crest);col.put(2,"lantern");
                }
            }
            int delay=(i%3==0?0:32)+(int)round(hypot(x,9-z)*2.65)+(seed%5)+(direction>0?17:0);
            cols.add(col.build(delay));
        }
        return Scenery.dress(cols,i,direction,role);
    }

    /** Two independent galleries cross the void to the next hall. The middle
     * span is always the shortest. Some floors also have lateral crosswalks. */
    private static boolean road(int from,int x,int step){
        int d=from%3==1?32-step:step;
        int a=abs(x),b=abs(d-16);
        if(d<2||d>22)return false;
        if(a<=1&&d>=10&&d<=16)return true;
        if(a>=10&&a<=17&&abs(d-4)<=1)return true;
        if(abs(a-16)<=1&&d>=4)return true;
        if(a<=16&&b<=1)return true;
        int edge=abs(a-ISLE);
        if(x<0)return edge*edge+b*b<=26;
        return max(edge,b)<=5&&edge+b<=7;
    }
    private static boolean allowed(int from,int x,int step){
        int d=from%3==1?32-step:step;
        return d>=2&&d<=22&&(abs(x)>9||d>=10);
    }
    private static boolean touches(int id,int x,int d){
        // Preserve only the side of the railing that actually borders a walkable path.
        return road(id,x-1,d)||road(id,x+1,d)||road(id,x,d-1)||road(id,x,d+1);
    }
    private static int wave(int i,int x,int d){
        int a=abs(x),dist=abs(a-10)+abs(d-4);
        if(a<=2&&d>=10)return (d-10)*2+(a==2?1:0);
        if(i%3!=1&&abs(d-16)<=2)dist=min(dist,6+a+abs(d-16));
        return max(0,dist*2+floorMod(x*3+d*7,4)-1);
    }
    public static List<Column> bridge(int from){
        if(from%3==2)return List.of();
        Palette p=THEMES[from/3];
        ArrayList<Column> result=new ArrayList<>();
        for(int d=2;d<=30;d++)for(int x=-WIDTH;x<=WIDTH;x++){
            if(!allowed(from,x,d))continue;
            int a=abs(x),b=abs(d-16),u=abs(a-ISLE);
            boolean floor=road(from,x,d);
            if(!floor&&!touches(from,x,d))continue;
            boolean island=max(b,u)<=5,green=x<0;
            String route=green?"oxidized_copper":"cut_copper";
            String gem=green?"emerald_block":"gold_block";
            String lamp=green?"sea_lantern":"ochre_froglight";
            String top=p.tile;
            if(a<=1)top=a==0?(d%4==0?p.light:p.crest):"spruce_planks";
            else if(island){
                top=green?(u*u+b*b>14?"moss_block":"prismarine_bricks"):(u+b>=5?"polished_blackstone_bricks":"smooth_sandstone");
                if(u+b==3||u==b&&u<=2)top=gem;
                if((u==0||b==0)&&u+b==4)top=lamp;
                if(u+b<2)top=green?"sea_lantern":"gilded_blackstone";
            }else if(b==12||u==0||b==0)top=(a+d)%4==0?lamp:route;
            if(!floor)top=p.base;
            Stack col=new Stack(p,x,center(from)-d,top);
            if(island)col.root(max(2,5-(u+b)/2));
            if(!floor){
                boolean spire=island&&((u==4&&b==4)||(b==0&&u>=5)||(b==5&&u==3));
                if(spire){
                    if(green){col.put(1,"mossy_stone_bricks");col.put(2,"moss_block");col.put(3,"flowering_azalea");}
                    else col.beacon(2,true);
                }else if((a==2&&d%5==1)||a==18&&b==9){
                    col.put(1,p.trim);col.put(2,a==2?"lantern":green?"soul_lantern":"lantern");
                }else col.put(1,green&&a>2?"mossy_stone_brick_wall":"polished_blackstone_brick_wall");
            }else if(u==0&&b==0){
                if(green){
                    col.put(1,"prismarine_bricks");col.put(2,"sea_lantern");
                    col.put(3,"emerald_block");col.put(4,"lime_stained_glass");
                }else col.put(1,"chest");
            }else if(island&&b==3&&u==3){
                if(green){
                    col.put(1,"moss_block");col.put(2,"azalea");
                }else{
                    col.put(1,"chiseled_polished_blackstone");col.put(2,"gold_block");col.put(3,"lantern");
                }
            }
            if(!island&&!floor&&(a+d)%4==1){col.put(-2,"chain");col.put(-3,p.light);}
            result.add(col.build(from%3==1?min(61,(d-10)*2+abs(a-16)/2):wave(from,x,d)));
        }
        return List.copyOf(result);
    }
    public static List<Column> transition(int from){return transition(from,0);}
    public static List<Column> transition(int from,int origin){
        List<Column> all=new ArrayList<>(bridge(from));
        all.addAll(room(from+1,origin));return List.copyOf(all);
    }
}
