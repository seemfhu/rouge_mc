package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;

/** Local expedition coordinates. The first two cells of each column are its foundation and deck. */
public final class Arena {
    private Arena(){}
    public static final int Y=96,GAP=32,TIERS=8,COUNT=TIERS*3,ISLE=16,WIDTH=30;
    public record Cell(int x,int y,int z,String block){}
    public record Column(int x,int z,List<Cell> blocks){
        public Cell top(){return blocks.get(1);}
        public int halfSteps(){
            int steps=2*(top().y()-Y);
            for(Cell b:blocks)if(b.y()==top().y()+1&&b.block().endsWith("_slab"))return steps+1;
            return steps;
        }
        public boolean walkable(){
            int y=top().y(),ceiling=y+2+(halfSteps()&1);
            for(Cell b:blocks)if(b.y()>y&&b.y()<=ceiling&&!b.block().endsWith("_slab"))return false;
            return true;
        }
    }
    record Palette(String title,String base,String stone,String tile,String tarnish,String trim,
                   String light,String gem,String glass,String crest,String roof){}
    private static final Palette[] THEMES={
        new Palette("樱庭遗迹","deepslate_bricks","sandstone","smooth_sandstone","cherry_planks","cut_sandstone",
            "sea_lantern","pink_terracotta","pink_stained_glass","waxed_oxidized_cut_copper","dark_prismarine"),
        new Palette("霜晶矿窟","deepslate_tiles","polished_deepslate","dark_prismarine","prismarine","chiseled_deepslate",
            "sea_lantern","light_blue_concrete","light_blue_stained_glass","prismarine_bricks","calcite"),
        new Palette("赤烬铸庭","polished_blackstone_bricks","nether_bricks","polished_blackstone","cracked_nether_bricks","chiseled_polished_blackstone",
            "shroomlight","red_nether_bricks","orange_stained_glass","waxed_cut_copper","polished_basalt"),
        new Palette("月白神殿","purpur_block","polished_diorite","smooth_quartz","calcite","purpur_pillar",
            "pearlescent_froglight","amethyst_block","magenta_stained_glass","purple_terracotta","quartz_pillar"),
        new Palette("深渊王座","obsidian","polished_blackstone_bricks","deepslate_tiles","cracked_polished_blackstone_bricks","chiseled_polished_blackstone",
            "ochre_froglight","crying_obsidian","purple_stained_glass","gilded_blackstone","black_concrete"),
        new Palette("翡翠潮宫","dark_prismarine","prismarine","prismarine_bricks","waxed_weathered_cut_copper","dark_prismarine",
            "verdant_froglight","cyan_concrete","cyan_stained_glass","cut_sandstone","waxed_oxidized_cut_copper"),
        new Palette("黄金沙海","red_sandstone","cut_sandstone","smooth_sandstone","yellow_terracotta","cut_red_sandstone",
            "ochre_froglight","lapis_block","yellow_stained_glass","chiseled_red_sandstone","blue_terracotta"),
        new Palette("星蚀终庭","obsidian","polished_blackstone","black_concrete","blue_concrete","purpur_pillar",
            "pearlescent_froglight","amethyst_block","light_blue_stained_glass","light_blue_concrete","crying_obsidian")
    };
    public static int center(int room){return -GAP*room;}
    static Palette palette(int tier){return THEMES[tier];}
    public static String theme(int tier){return THEMES[tier].title;}
    public static String title(int room){return "第 "+(room/3+1)+" 层  ·  "+theme(room/3)+"  ·  "+(room%3+1)+" / 3";}
    public static int height(int i){return Y+12*(i/3);}
    public static int atZ(int z){return max(0,min(COUNT-1,Math.round(-z/(float)GAP)));}
    static int arch(int side){return side==0?-9:-4;}
    static String hue(int side){return side<0?"emerald_block":side==0?"sea_lantern":"gold_block";}
    /** Relative to the centre of the selected room. Preserve old-world limits
     * and include the new balconies, excluding the lanes beyond the side gates. */
    public static boolean inCourt(int room,double x,double z){
        if(abs(z)>=9.5||abs(x)>=13.5)return false;
        return abs(x)<(room%3==1?11.5:9.5)
                ||Contours.contains(room/3,room%3,(int)floor(x+.5),(int)floor(z+.5));
    }
    public static boolean atExit(double x,double z){
        return (abs(x)<=2.9&&z<=-4.5&&z>=-10.5)||(abs(x)>=6.1&&abs(x)<=10.6&&abs(z+4)<=2.35);
    }
    private static final class Stack {
        final int x,z;final Palette p;
        final List<Cell> parts=new ArrayList<>();
        Stack(Palette p,int x,int z,String floor){
            this.x=x;this.z=z;this.p=p;
            put(-1,floor.equals(p.glass)?p.light:p.base);put(0,floor);
        }
        void put(int h,String block){parts.add(new Cell(x,Y+h,z,block));}
        void root(int depth){
            for(int i=2;i<=depth;i++)put(-i,i==depth&&depth>=4?p.crest:p.base);
        }
        void pendant(int depth){
            for(int i=1;i<=2;i++)put(-depth-i,"chain");
            put(-depth-3,p.light);
        }
        void beacon(int h,boolean gilded){
            put(1,p.trim);
            for(int j=2;j<h;j++)put(j,j==2?p.gem:p.stone);
            put(h,gilded?"gold_block":p.crest);put(h+1,p.light);put(h+2,p.glass);
        }
        Column build(){return new Column(x,z,List.copyOf(parts));}
    }

    // The central combat court and three-wide doorways are invariant. The outer
    // terraces vary by biome, with room for service stalls on the branch balconies.
    private static boolean footprint(int tier,int stage,int x,int z){
        return Contours.contains(tier,stage,x,z);
    }
    private static boolean edge(int t,int s,int x,int z){
        return !footprint(t,s,x+1,z)||!footprint(t,s,x-1,z)
            || !footprint(t,s,x,z+1)||!footprint(t,s,x,z-1);
    }
    private static String mosaic(Palette p,int i,int x,int z,int noise){
        int a=abs(x),b=abs(z),r=max(a,b),d=a+b,q=x*x+z*z;
        String stone=noise%13==0?p.tarnish:noise%5==0?p.stone:p.tile;
        if(r>=8)return p.trim;
        if(a==2&&b>=6)return p.crest;
        if(b==4&&a>5)return a==7?p.light:p.crest;
        int radius=switch(i%3){case 1->4;case 2->6;default->5;};
        if(q==0)return p.light;
        if(d==1)return p.gem;
        if(i%3==2&&abs(q-36)<=4)return a*b==0?p.light:"gold_block";
        if(r>radius)return stone;
        return switch(i/3){
            case 0 -> { // five petals inlaid in sandstone, surrounded by a jade border
                double lobe=3.4+1.1*cos(5*atan2(x,-z));
                if(q<=lobe*lobe)yield q<=4?"cherry_planks":p.gem;
                yield abs(q-25)<=2?p.crest:stone;
            }
            case 1 -> { // branching frost crystal
                if(a*b==0||a==b&&a<=3)yield r==3?p.light:p.gem;
                if(d==5&&min(a,b)==1||d==6&&r==4)yield p.roof;
                yield stone;
            }
            case 2 -> { // crucible, illuminated channels under glass
                if(d==3||r==4&&min(a,b)<3)yield p.crest;
                if(a*b==0||a==b&&r<=3)yield p.glass;
                yield d<=4?p.gem:stone;
            }
            case 3 -> { // crescent and surrounding stars
                if(q<=20&&(x-2)*(x-2)+(z+1)*(z+1)>12)yield p.gem;
                if(x==2&&z==-1||x==3&&z==-3||q==25)yield p.crest;
                yield stone;
            }
            case 4 -> { // golden iris, faceted obsidian lid
                if(a+2*b==6||a+2*b==7&&b<=2)yield p.crest;
                if(q<=5)yield a==0?p.light:p.gem;
                yield d==5?p.roof:stone;
            }
            case 5 -> { // radiating tide rings
                if(q>=12&&q<=17)yield p.trim;
                if(q<=5||q>=23&&q<=27)yield p.glass;
                if(a==b&&a==3)yield p.crest;
                yield stone;
            }
            case 6 -> { // gilded solar disc and eight lapis rays
                if(q<=5||q==16)yield "gold_block";
                if(a==b||a*b==0||d==4)yield p.gem;
                yield q<=16?p.crest:stone;
            }
            default -> { // crossed elliptical orbits
                int orbit=min((x+z)*(x+z)+4*(x-z)*(x-z),(x-z)*(x-z)+4*(x+z)*(x+z));
                if(orbit>=37&&orbit<=57)yield a==b?p.light:p.crest;
                yield d==3||a==b&&r==4?p.gem:stone;
            }
        };
    }
    /** Exact pre-inlay deck material. Used to recognize untouched 0.8/0.9 courtyard tiles. */
    static String originalCourt(int i,Branch role,int x,int z){
        Palette p=THEMES[i/3];
        int d=abs(x)+abs(z);
        if(i%3==1&&d<=2)return d==0?p.light:d==1?role.gem:p.crest;
        return mosaic(p,i,x,z,floorMod(73*x+z*59+31*i+x*z*7,151));
    }
    public static List<Column> room(int i){return room(i,0);}
    public static List<Column> room(int i,int origin){
        if(i%3!=1)return chamber(i,0,origin);
        var pair=new ArrayList<>(chamber(i,-1,origin));
        pair.addAll(chamber(i,1,origin));
        return List.copyOf(pair);
    }
    private static List<Column> chamber(int i,int direction,int origin){
        return chamber(i,direction,Branch.at(i,direction,origin),false);
    }
    /** Coordinates here are relative to the expedition origin, Y to the tier deck. */
    public static List<Column> chamber(Atlas.Node node){
        int dx=node.x(),dz=node.z()-center(node.room());
        var result=new ArrayList<Column>();
        for(Column c:chamber(node.room(),0,node.role(),true)){
            var cells=new ArrayList<Cell>(c.blocks().size());
            for(Cell b:c.blocks())cells.add(new Cell(b.x()+dx,b.y(),b.z()+dz,b.block()));
            result.add(new Column(c.x()+dx,c.z()+dz,List.copyOf(cells)));
        }
        return List.copyOf(result);
    }
    private static List<Column> chamber(int i,int direction,Branch role,boolean mapped){
        int tier=i/3,stage=i%3,offset=direction*ISLE;
        Palette p=THEMES[tier];
        List<Column> cols=new ArrayList<>();
        for(int x=-13;x<=13;x++)for(int z=-9;z<=9;z++){
            if(!footprint(tier,stage,x,z))continue;
            int a=abs(x),b=abs(z),d=a+b;
            int gateZ=stage==0?-4:4;
            boolean side=!mapped&&a==9&&stage!=1&&abs(z-gateZ)<=1;
            boolean opening=b==9&&a<=1&&(z<0||stage!=0);
            boolean post=b==9&&a==2&&(z<0||stage!=0)||a==9&&stage!=1&&abs(z-gateZ)==2;
            boolean wall=edge(tier,stage,x,z);
            boolean rear=x+z<0;
            int seed=floorMod(73*x+z*59+31*i+x*z*7,151);
            String surface=wall?p.trim:originalCourt(i,role,x,z);
            if(side)surface=z<0?hue(x):p.crest;
            if(opening)surface=a==1?"gold_block":p.light;
            if(stage==2&&z==-7&&a<=1)surface=a==0?"gold_block":p.light;
            if(!wall&&!side&&!opening&&!post)surface=Atelier.court(i,role,x,z,surface);
            if(opening&&a==0)surface=Atelier.lamp(tier);
            Stack col=new Stack(p,x+offset,center(i)+z,surface);
            int depth=max(2,8-d/2-seed%2);
            col.root(depth);
            if((wall||post)&&seed%5==0)col.pendant(depth);
            if(side||opening){
                boolean out=side?z<0:z==-9;
                int rel=side?b-4:a;
                if(out||mapped)for(int y=1;y<=3;y++)col.put(y,"purple_stained_glass");
                if(out||rear){
                    col.put(4,rel==0?(out?hue(side?x:0):role.gem):p.trim);
                    col.put(5,rel==0?"gold_block":p.gem);
                }
            }else if(post){
                col.put(1,p.base);col.put(2,Atelier.band(tier));col.put(3,p.stone);
                if(rear||z<0){col.put(4,Atelier.band(tier));col.put(5,Atelier.lamp(tier));col.put(6,p.roof);}
            }else if(wall){
                boolean rib=(b==9&&a==0)||(a==9&&b==0)||a==b;
                if(rib&&rear)col.beacon(2+seed%2,false);
                else if(rear){
                    col.put(1,p.base);col.put(2,p.trim);
                    if(seed%4==1)col.put(3,"lantern");
                }else{
                    col.put(1,seed%3==0?p.trim:"polished_blackstone_brick_wall");
                    if(seed%3==0)col.put(2,p.light);
                }
            }else if(x==-3&&z==5){
                col.put(1,"chest");
            }else if(a==6&&z==-6||x==-8&&z==0||stage==1&&a==5&&z==-2){
                // Anchors for landmarks and the two service counters.
                col.put(1,p.trim);
            }else{
                // Keep the centre line, chest approach and all guard spawn pads clear.
                boolean pillars=switch(stage){
                    case 0 -> a==5&&b==(tier%2==0?2:3);
                    case 1 -> a==8&&b==2;
                    default -> a==6&&b==3||a==4&&z==6;
                };
                if(pillars){
                    if(rear)col.beacon(2,false);
                    else{col.put(1,p.trim);col.put(2,tier==2?"lantern":"soul_lantern");}
                }
            }
            cols.add(col.build());
        }
        // Keep movement, targeting, rewards and attack warnings on one plane.
        // Scenery still carries its own vertical relief outside the walking surface.
        return Scenery.dress(cols,i,direction,role,p);
    }

    // Measure longitudinal distance away from the central hall on either side
    // of the fork. Three-wide lanes stay joined even at a diagonal step.
    private static int distance(int from,int step){return from%3==1?GAP-step:step;}
    private static int bend(int tier,int x){
        int a=abs(x);
        if(a<3||a>11)return 0;
        int n=min(3,min(a-2,12-a));
        return switch(tier){
            case 0 -> min(n,2);
            case 1 -> x<0?n:-n;
            case 2 -> 0;
            case 3 -> -n;
            case 4 -> min(2,n)*(x<0?-1:1);
            case 5 -> n==3&&a==7?2:n;
            case 6 -> min(2,n);
            default -> -n;
        };
    }
    private static int lane(int tier,int d){
        if(d<=5||d>=12)return 16;
        int n=min(2,min(d-5,12-d));
        return switch(tier){
            case 1,3,6 -> 16-n;
            case 2,4,7 -> 16+n;
            default -> 16;
        };
    }
    private static boolean island(int tier,int u,int b,boolean spring){
        if(spring)return switch(tier%3){
            case 0 -> u*u+b*b<=26;
            case 1 -> max(u,b)<=5&&u+b<=7;
            default -> max(u,b)<=5&&min(u,b)<=3;
        };
        return switch(tier%3){
            case 0 -> max(u,b)<=5&&u+b<=7;
            case 1 -> max(u,b)<=4||u+b<=6&&b<=5;
            default -> u*u+b*b<=26;
        };
    }
    private static boolean road(int from,int x,int step){
        int d=distance(from,step),tier=from/3;
        int a=abs(x),b=abs(d-16);
        if(d<2||d>22)return false;
        if(a<=1&&d>=10&&d<=16)return true;
        if(a>=10&&a<=17&&abs(d-4)<=1)return true;
        if(abs(a-lane(tier,d))<=1&&d>=4)return true;
        if(a<=16&&abs(d-16-bend(tier,x))<=1)return true;
        // A second span wraps the open light well on the forge and final tiers.
        if((tier==2||tier==7)&&a<=12&&abs(d-16-min(3,min(a,12-a)))<=1)return true;
        return island(tier,abs(a-ISLE),b,x<0);
    }
    private static boolean touches(int id,int x,int d){
        return road(id,x-1,d)||road(id,x+1,d)||road(id,x,d-1)||road(id,x,d+1);
    }
    public static List<Column> bridge(int from){
        if(from%3==2)return List.of();
        int tier=from/3;
        Palette p=THEMES[tier];
        ArrayList<Column> result=new ArrayList<>();
        for(int step=2;step<=30;step++)for(int x=-WIDTH;x<=WIDTH;x++){
            int d=distance(from,step),a=abs(x),b=abs(d-16),u=abs(a-ISLE);
            if(d<2||d>22||a<=9&&d<10)continue;
            boolean floor=road(from,x,step);
            if(!floor&&!touches(from,x,step))continue;
            boolean green=x<0,island=island(tier,u,b,green);
            String route=green?"waxed_oxidized_cut_copper":"waxed_cut_copper";
            String gem=green?"emerald_block":"gold_block";
            String lamp=green?"sea_lantern":"ochre_froglight";
            String top=p.tile;
            if(a<=1)top=a==0?(d%4==0?p.light:p.crest):p.stone;
            else if(island){
                top=green?(u*u+b*b>14?"moss_block":"prismarine_bricks"):(u+b>=5?p.trim:"smooth_sandstone");
                if(u+b==3||u==b&&u<=2)top=gem;
                if((u==0||b==0)&&u+b==4)top=lamp;
                if(u+b<2)top=green?"sea_lantern":"gilded_blackstone";
            }else if(d==4||a==lane(tier,d)||d==16+bend(tier,x))
                top=(a+d)%4==0?lamp:route;
            else if((a+d)%5==2)top=p.glass;
            if(!floor)top=p.base;
            else top=Atelier.span(tier,a,d,u,b,island,top);
            Stack col=new Stack(p,x,center(from)-step,top);
            if(island)col.root(max(2,5-(u+b)/2));
            if(!floor){
                boolean spire=abs(a-ISLE)<=6&&b<=5&&u+b>=7&&(b==3||b==4);
                if(spire){
                    if(green){
                        col.put(1,"mossy_stone_bricks");col.put(2,"moss_block");col.put(3,"flowering_azalea");
                    }else col.beacon(2,true);
                }else if(a==2&&d%5==1||a==lane(tier,d)+2&&b==9){
                    col.put(1,Atelier.band(tier));col.put(2,a==2?Atelier.lamp(tier):lamp);
                }else col.put(1,green&&a>2?"mossy_stone_brick_wall":"polished_blackstone_brick_wall");
                if((a+d)%5==1)col.pendant(1);
            }else if(u==0&&b==0){
                if(green){
                    col.put(1,"prismarine_bricks");col.put(2,"sea_lantern");
                    col.put(3,"emerald_block");col.put(4,"lime_stained_glass");
                }else col.put(1,"chest");
            }else if(island&&b==2&&u==3){
                if(green){
                    col.put(1,"moss_block");col.put(2,"azalea");
                }else{
                    col.put(1,p.trim);col.put(2,"gold_block");col.put(3,"lantern");
                }
            }
            result.add(col.build());
        }
        return Terraces.bridge(Spans.reshape(from,result,p),from);
    }
    public static List<Column> transition(int from){return transition(from,0);}
    public static List<Column> transition(int from,int origin){
        List<Column> all=new ArrayList<>(bridge(from));
        all.addAll(room(from+1,origin));return List.copyOf(all);
    }
}
