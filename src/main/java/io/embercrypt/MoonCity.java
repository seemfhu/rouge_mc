package io.embercrypt;

import java.util.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Moon.*;
import static java.lang.Math.*;

/** The flooded ward. Coordinates in the sculptor are relative to the royal
 * court. The world and the offline atlas plate consume precisely the same cells. */
public final class MoonCity {
    /** Southward offset from the first court's centre. The last dry row is +16. */
    public static final int ENTRY_Z=14;
    private static final String JADE="dark_prismarine",TILE="prismarine_bricks",PATINA="waxed_oxidized_cut_copper",
        MINT="waxed_weathered_cut_copper",BRONZE="waxed_cut_copper",PALE="smooth_sandstone",
        RIB="cut_sandstone",GLINT="sea_lantern",INK="deepslate_tiles",BEAM="stripped_dark_oak_log",
        EAVE="warped_planks",GOLD="gold_block",LIGHT="ochre_froglight",WOOD="spruce_planks",MILK="calcite",
        SKY="light_blue_stained_glass",PINK="cherry_leaves",LEAF="flowering_azalea_leaves";
    private final Atlas map;
    private final int cz;
    private final Map<Integer,Cell> blocks=new LinkedHashMap<>();
    private static final int X=55,Z=53;
    private final double[][] road=new double[2*X+1][2*Z+1];
    private final boolean[][] land=new boolean[2*X+1][2*Z+1];
    private final Random r;
    private MoonCity(Atlas a){
        if(!city(a))throw new IllegalArgumentException("Expected water district");
        map=a;cz=a.node(BOSS).z();r=new Random(a.seed()*0x5deece66dL+(series(a.seed())?a.tier()*947L:0));
    }
    private static int key(int x,int h,int z){
        return ((h+16)<<16)|((x+128)<<8)|(z+128);
    }
    // Roofs, sails and glass change with the district. Leave the road palette,
    // floor heights and all navigation-sensitive blocks alone.
    private record Trim(String roof,String glass,String awning,String lights){}
    private static final Trim[] TRIM={
        new Trim("cherry_planks","pink_stained_glass","pink_wool","pearlescent_froglight"),
        new Trim("birch_planks","white_stained_glass","light_blue_wool","pearlescent_froglight"),
        new Trim(EAVE,SKY,"red_wool",LIGHT),
        new Trim("crimson_planks","purple_stained_glass","magenta_wool","pearlescent_froglight"),
        new Trim("polished_blackstone_bricks","orange_stained_glass","orange_wool",LIGHT),
        new Trim("prismarine_bricks","cyan_stained_glass","lime_wool","verdant_froglight"),
        new Trim("mangrove_planks","yellow_stained_glass","yellow_wool",LIGHT),
        new Trim("deepslate_tiles","magenta_stained_glass","purple_wool","pearlescent_froglight")
    };
    private void put(int x,int h,int z,String name){
        if(series(map.seed())&&h>0){
            Trim trim=TRIM[map.tier()];
            name=switch(name){
                case EAVE->trim.roof;
                case SKY->trim.glass;
                case "red_wool"->trim.awning;
                case LIGHT->trim.lights;
                default->name;
            };
        }
        blocks.put(key(x,h,z),new Cell(x,Y+h,cz+z,name));
    }
    private void pole(int x,int z,int base,int end,String material){
        for(int h=base;h<=end;h++)put(x,h,z,material);
    }
    private int dist(int x,int z,Atlas.Node n){return max(abs(x-n.x()),abs(z+cz-n.z()));}
    private int square(int x,int z){
        for(var n:map.nodes())if(dist(x,z,n)<=10)return n.index();
        return -1;
    }
    private static boolean basin(int x,int z){
        return abs(x)<=X&&abs(z)<=Z&&abs(x)+abs(z)<=85;
    }
    // Distances to the actual road polylines, with a little erosion at the waterline.
    private void streets(){
        for(double[] row:road)Arrays.fill(row,100);
        for(int n=0;n<6;n++){
            var points=way(map,n,(n+1)%6);
            for(int i=1;i<points.size();i++){
                var p=points.get(i-1);var q=points.get(i);
                double dx=q.x()-p.x(),dz=q.z()-p.z();
                for(int x=-X;x<=X;x++)for(int z=-Z;z<=Z;z++){
                    double u=x+.5-p.x(),v=z+cz+.5-p.z();
                    double t=max(0,min(1,(u*dx+v*dz)/(dx*dx+dz*dz)));
                    road[X+x][Z+z]=min(road[X+x][Z+z],hypot(u-t*dx,v-t*dz));
                }
            }
        }
        for(int x=-X;x<=X;x++)for(int z=-Z;z<=Z;z++){
            double span=6.4+1.2*sin(.46*x+.3*z)+.7*cos(.6*z);
            boolean site=square(x,z)>=0;
            boolean shore=road[X+x][Z+z]<span;
            land[X+x][Z+z]=site||shore||max(abs(x),abs(z))<=11&&abs(x)+abs(z)<=19;
        }
    }
    private boolean dry(int x,int z){
        return abs(x)<=X&&abs(z)<=Z&&land[X+x][Z+z];
    }
    private boolean rim(int x,int z){
        return !dry(x-1,z)||!dry(x+1,z)||!dry(x,z-1)||!dry(x,z+1);
    }
    private void water(){
        for(int x=-X;x<=X;x++)for(int z=-Z;z<=Z;z++){
            if(!basin(x,z))continue;
            boolean outer=!basin(x-1,z)||!basin(x+1,z)||!basin(x,z-1)||!basin(x,z+1);
            if(outer){
                put(x,-2,z,INK);put(x,-1,z,JADE);
                if((x+z)%7==0)put(x,0,z,GLINT);
                continue;
            }
            if(dry(x,z)){
                int n=square(x,z);
                double d=road[x+X][z+Z];
                String s=n>=0?plaza(n,x,z):rim(x,z)?JADE:
                    d<1.7?((x+z)%6==0?RIB:PALE):d<2.65?BRONZE:
                    d<3.6?PATINA:r.nextInt(6)==0?"mossy_stone_bricks":"stone_bricks";
                put(x,-1,z,INK);put(x,0,z,s);
                if(n<0&&d>4&&rim(x,z)&&abs(z)>4&&(x*7+z*3)%7==0)lamp(x,z,2);
                continue;
            }
            boolean channel=abs(z)<=4&&abs(x)>10;
            double glow=abs(hypot(x,z)-15);
            String bed=glow<.45&&(x+z)%4==0?GLINT:
                channel&&abs(z)==2?PATINA:
                r.nextInt(13)==0?TILE:r.nextBoolean()?"prismarine":JADE;
            put(x,-2,z,bed);
            put(x,-1,z,"water");
            if(!channel&&abs(z)>5&&glow>1&&r.nextInt(43)==0)
                put(x,0,z,"lily_pad");
        }
    }
    private String plaza(int id,int wx,int wz){
        var n=map.node(id);
        int x=wx-n.x(),z=wz+cz-n.z(),ax=abs(x),az=abs(z),d=max(ax,az),u=ax+az;
        boolean axial=min(ax,az)<2;
        if(id==WALK_W||id==WALK_E){
            if(d>=9)return JADE;
            if(d==7||u==6)return u%3==0?BRONZE:TILE;
            if(axial)return (x+z)%4==0?RIB:PALE;
            return u%4==0?"mossy_stone_bricks":u%3==0?"andesite":"stone_bricks";
        }
        if(id==MARKET){
            if(d==9)return JADE;
            if(d==6||ax==3)return BEAM;
            if(az<=2)return ((x+z)%3==0)?RIB:PALE;
            return (z%3==0)?"dark_oak_planks":WOOD;
        }
        if(d==10)return (axial?PATINA:INK);
        if(d==9)return axial?GLINT:JADE;
        if(d==8)return (u%4==0)?LIGHT:BRONZE;
        if(id==BOSS){
            int q=x*x+z*z;
            if(q>=42&&q<=52)return axial?GOLD:PATINA;
            if(q>=27&&q<=38)return q%3==0?GLINT:JADE;
            // The pale crescent and the reflected four-point star.
            if(q<=25&&(x-2)*(x-2)+(z+2)*(z+2)>18)return q>16?MILK:GLINT;
            if(abs(x-2)+abs(z+1)<=1)return LIGHT;
            return q<26?"blue_terracotta":(u%2==0?TILE:JADE);
        }
        if(gate(id)){
            if(u==5||u==6)return u==6?JADE:(axial?GOLD:GLINT);
            if(d<=2)return u==0?LIGHT:id==WEST?"light_blue_glazed_terracotta":"purple_glazed_terracotta";
            if(d==7)return MINT;
            return u%3==0?"smooth_stone":MILK;
        }
        if(u==4||u==5)return u==4?MINT:JADE;
        return axial?(u%4==0?GLINT:PALE):d%4==0?RIB:"smooth_stone";
    }
    private void lamp(int x,int z,int h){
        pole(x,z,1,h,BEAM);put(x,h+1,z,LIGHT);put(x,h+2,z,JADE);
    }
    /** Flared copper roof. The eave is kept low on the near bank to avoid
     * hiding the court behind it in orthographic projection. */
    private void kiosk(int x,int z,int w,int depth,int high,int levels,boolean plum){
        for(int i=-w;i<=w;i++)for(int j=-depth;j<=depth;j++){
            put(x+i,-1,z+j,INK);put(x+i,0,z+j,abs(i)==w||abs(j)==depth?JADE:WOOD);
            if(abs(i)==w-1&&abs(j)==depth-1)pole(x+i,z+j,1,high,BEAM);
            else if(j==1&&abs(i)<w-1){
                put(x+i,1,z+j,BEAM);put(x+i,2,z+j,i==0?LIGHT:plum?"red_terracotta":RIB);
                put(x+i,3,z+j,BEAM);
            }
        }
        for(int t=0;t<levels;t++){
            int y=high+t*4,sx=w-t,sz=depth-t;
            for(int i=-sx;i<=sx;i++)for(int j=-sz;j<=sz;j++){
                int edge=min(sx-abs(i),sz-abs(j));
                int corner=abs(i)==sx&&abs(j)==sz?1:0;
                int h=y+min(2,edge)+corner;
                put(x+i,h,z+j,corner==1?BRONZE:edge==0?INK:edge==1?EAVE:JADE);
                if(edge==0&&corner==0&&abs(i)==sx-1&&abs(j)==sz)put(x+i,h-1,z+j,plum?"shroomlight":LIGHT);
                if(t+1<levels&&abs(i)<=sx-2&&abs(j)<=sz-2){
                    put(x+i,y+2,z+j,BEAM);
                    put(x+i,y+3,z+j,abs(i)+abs(j)==1?LIGHT:MILK);
                }
            }
            for(int i=1-sx;i<sx;i++)put(x+i,y+3,z,abs(i)==sx-1?GOLD:PATINA);
        }
        int peak=high+4*levels;
        put(x,peak,z,BRONZE);put(x,peak+1,z,LIGHT);
    }
    private void tree(int x,int z,int h,boolean bloom){
        put(x,0,z,"moss_block");put(x,-1,z,INK);
        pole(x,z,1,h,bloom?"cherry_log":BEAM);
        String leaves=bloom?PINK:LEAF;
        for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
            int q=i*i+j*j;
            if(q>10+r.nextInt(3))continue;
            int y=h+(q<6?1:0);
            put(x+i,y,z+j,leaves);
            if(q<4||r.nextBoolean())put(x+i,y+1,z+j,leaves);
            if(q>=5&&r.nextInt(4)==0)put(x+i,y-1,z+j,bloom?PINK:"azalea_leaves");
        }
        put(x+2,h-1,z,BEAM);put(x+2,h-2,z,LIGHT);
    }
    private void awning(int x,int z,boolean red){
        for(int i=-3;i<=3;i++)for(int j=-2;j<=2;j++){
            put(x+i,4-abs(j)/2,z+j,i%2==0?MILK:(red?"red_wool":"cyan_wool"));
            if(j==0&&abs(i)==2)pole(x+i,z+j,1,3,BEAM);
            else if(j==0)put(x+i,1,z+j,i==0?LIGHT:WOOD);
        }
    }
    private void ferry(int x,int z,int sign){
        for(int i=-4;i<=4;i++)for(int j=-1;j<=1;j++){
            if(abs(i)==4&&j!=0)continue;
            put(x+i,0,z+j,WOOD);
            if(j!=0||abs(i)>=3)put(x+i,1,z+j,"dark_oak_planks");
        }
        pole(x, z,1,5,BEAM);
        for(int i=1;i<=3;i++)for(int j=2;j<=4;j++)if(i<3||j<4)put(x+i*sign,j,z,j==2?BRONZE:MILK);
        put(x,6,z,"red_wool");put(x-sign,6,z,"red_wool");
    }

    private static boolean mouth(int n,int i,int j){
        if(n==SOUTH||n==BOSS)return abs(j)<=2;
        return abs(i)<=2||abs(j)<=2&&i*(n==WEST?1:-1)>0;
    }
    private void court(Atlas.Node n){
        int id=n.index(),cx=n.x(),z=n.z()-cz;
        for(int i=-10;i<=10;i++)for(int j=-10;j<=10;j++){
            if(max(abs(i),abs(j))!=10)continue;
            int x=cx+i,y=z+j;
            if(mouth(id,i,j)){
                if(gate(id)&&j==0)put(x,0,y,GLINT);
                continue;
            }
            int side=min(abs(i),abs(j));
            put(x,1,y,side==3?BRONZE:JADE);
            put(x,2,y,side%3==0?GLINT:"cyan_stained_glass");
            if(side==10||side==3){
                put(x,2,y,BEAM);put(x,3,y,LIGHT);
                put(x,4,y,side==3?PATINA:GOLD);
            }
            if(side==10)put(x,5,y,INK);
        }
        if(id==SOUTH||id==BOSS)put(cx-3,1,z+5,series(map.seed())?"sea_lantern":"chest");
        if(id==BOSS){
            // Northern stair plate and its suspended moon.
            for(int i=-2;i<=2;i++)for(int j=-8;j<=-5;j++)
                put(cx+i,0,z+j,abs(i)==2?GOLD:j==-6?GLINT:PATINA);
            for(int i=-6;i<=6;i++)for(int j=-6;j<=6;j++){
                int d=i*i+j*j;
                if(d>=23&&d<=34){
                    put(cx+i,8+j,z-11,d>=30?BRONZE:GLINT);
                    put(cx+i,8+j,z-12,JADE);
                }
                if(d<23&&d>=14&&i+j<=-1)put(cx+i,8+j,z-11,MILK);
            }
            pole(cx,z-11,7,8,"chain");put(cx,6,z-11,LIGHT);
            for(int sign:new int[]{-1,1}){
                lamp(cx+sign*6,z-9,5);
                for(int i=0;i<3;i++)put(cx+sign*6,4+i,z-9,i==2?LIGHT:SKY);
            }
        }
        if(gate(id)){
            int sign=id==WEST?-1:1;
            String color=id==WEST?"light_blue_stained_glass":"magenta_stained_glass";
            int dx=cx+sign*11;
            for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++){
                int d=i*i+j*j;
                if(d>=11&&d<=18||abs(i)+abs(j)==0)put(dx,5+j,z+i,d%2==0?GOLD:BRONZE);
                else if(d<11&&(i*j==0||abs(i)==abs(j)))put(dx,5+j,z+i,WOOD);
                else if(d<11)put(dx,5+j,z+i,color);
                if(d<=18)put(dx+sign,5+j,z+i,JADE);
            }
            for(int k:new int[]{-1,1}){
                pole(dx,z+k*5,0,8,BEAM);put(dx,9,z+k*5,GLINT);
                for(int i=0;i<4;i++)put(dx-sign,4+i,z+k*5,i==3?LIGHT:color);
            }
            for(int i=-7;i<=7;i++)for(int j=-1;j<=1;j++)
                put(dx+j,9+(abs(i)==7?1:0)+(j==0?1:0),z+i,j==0?PATINA:INK);
            // Stone cheeks and lamps face the rising causeway.
            for(int i=-3;i<=3;i++)put(cx-sign*10,5,z+i,abs(i)==3?BRONZE:JADE);
        }
    }
    private void populate(){
        for(var n:map.nodes())if(n.role().fight())court(n);
        // Waterside apothecaries and festival stalls leave the road itself open.
        var market=map.node(MARKET);int mx=market.x(),mz=market.z()-cz;
        for(int s:new int[]{-1,1}){
            awning(mx+s*5,mz-6,s<0);
            awning(mx+s*6,mz+6,s>0);
            kiosk(mx+s*13,mz-8,4,3,4,1,s>0);
            tree(mx+s*19,mz-6,5,true);
            int side=s>0?WALK_E:WALK_W;
            var n=map.node(side);
            int x=n.x(),z=n.z()-cz;
            kiosk(x+s*6,z,4,3,4,s>0?1:2,s<0);
            tree(x+s*5,z-6,4,s>0);
            tree(x-s*5,z+6,4,s<0);
            tree(x-s*6,z-6,5,true);
            for(int i=-6;i<=6;i++){
                put(x+i,0,z+4,i%2==0?MILK:TILE);
                if(abs(i)==4)lamp(x+i,z+5,2);
            }
            // A skyline beyond both banks, staggered across neighbouring seeds.
            kiosk(s*40,-23,4,4,5,2,s>0);
            kiosk(s*30,-33,4,4,5,1,s<0);
            tree(s*31,-27,5,true);
            tree(s*44,-17,4,s<0);
            kiosk(s*17,43,4,3,4,1,s>0);
            tree(s*16,29,4,s>0);
            tree(s*24,37,4,true);
            // Submerged pillars and abandoned sails inside the ring.
            ferry(s*13,-19,s);
            for(int i=0;i<3;i++){
                int px=s*(16+i*3),pz=14+i*2,h=1+r.nextInt(3);
                pole(px,pz,0,h,TILE);put(px,h+1,pz,i==1?GLINT:JADE);
            }
        }
        kiosk(mx,mz-14,5,4,5,3,false);
        for(int x=-8;x<=8;x++){
            put(mx+x,6,mz-1,BEAM);
            if(x%4==0){put(mx+x,5,mz-1,"chain");put(mx+x,4,mz-1,x%8==0?LIGHT:"shroomlight");}
        }
        for(int side:new int[]{-1,1})pole(mx+8*side,mz-1,1,5,BEAM);
        // Split lantern piers, never across the entry camera's central ray.
        for(int side:new int[]{-1,1}){
            for(int i=0;i<=6;i++)for(int j=-1;j<=1;j++){
                int x=side*6+j,z=46+i;
                put(x,-1,z,BEAM);put(x,0,z,WOOD);
                if(j!=0&&i%3==0)lamp(x,z,2);
            }
        }
    }
    public static boolean hasEntry(Atlas a){
        return a!=null&&a.tier()==0&&series(a.seed());
    }
    // The five walkable lanes run between the old twin jetties. Keep the
    // centre open to the sky: the camera looks directly over the landing.
    private void arrival(){
        var n=map.node(SOUTH);
        int x=n.x(),z=n.z()-cz;
        for(int i=-3;i<=3;i++)for(int j=8;j<=ENTRY_Z+2;j++){
            int d=abs(i),star=d+abs(j-ENTRY_Z);
            String tile;
            if(d==3)tile=JADE;
            else if(j<=12){
                // Point towards the royal court even when viewed diagonally.
                tile=(d==0||j<=10&&d<=j-8)?GLINT:INK;
            }else tile=star==0?GLINT:star==1?MILK:star==2?BRONZE:TILE;
            if(j>10)put(x+i,-1,z+j,INK);
            put(x+i,0,z+j,tile);
            if(j>10&&(d==3||j==ENTRY_Z+2))put(x+i,1,z+j,"prismarine_wall");
        }
        for(var cell:entrySeal(map,false))put(cell.x(),cell.y()-Y,cell.z()-cz,"air");
        for(int s:new int[]{-1,1}){
            int side=x+3*s;
            // Two flared gate wings frame the approach without spanning it.
            put(side,2,z+10,GLINT);
            pole(side,z+10,3,4,"air");
            pole(side+s,z+10,1,4,BEAM);
            for(int i=0;i<=4;i++)for(int j=-1;j<=1;j++){
                int h=4+(j==0?1:0)+(i==0||i==4?1:0);
                put(side+s*(i+1),h,z+10+j,j==0?EAVE:i==0||i==4?BRONZE:INK);
                if(j==0)put(side+s*(i+1),h-1,z+10,JADE);
            }
            put(side+s*2,3,z+11,LIGHT);
            put(side+s*2,3,z+9,LIGHT);
            put(side,1,z+ENTRY_Z,JADE);
            put(side,2,z+ENTRY_Z,LIGHT);
            put(side,1,z+ENTRY_Z+2,BEAM);
            put(side,2,z+ENTRY_Z+2,PATINA);
            // Low, persistent cherry boughs replace the innermost old pier lamps.
            int tree=x+s*6;
            pole(tree,z+ENTRY_Z,1,2,"cherry_log");
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                put(tree+i,4,z+ENTRY_Z+j,abs(i)+abs(j)==2?"air":PINK);
                put(tree+i,3,z+ENTRY_Z+j,i==-s&&j==1?LEAF:PINK);
            }
            put(tree,5,z+ENTRY_Z,PINK);
            put(tree-s,2,z+ENTRY_Z-1,LEAF);
        }
    }
    /** Patch only the landing on an older unstarted city, never the whole basin. */
    public static List<Cell> entry(Atlas a){
        if(!hasEntry(a))return List.of();
        var city=new MoonCity(a);
        city.arrival();
        return List.copyOf(city.blocks.values());
    }
    /** Independent of the side gates. The rear gate closes only after the
     * party has entered the court. Explicit air also opens the former wall. */
    public static List<Cell> entrySeal(Atlas a,boolean closed){
        if(!hasEntry(a))return List.of();
        var n=a.node(SOUTH);
        var cells=new ArrayList<Cell>(15);
        for(int i=-2;i<=2;i++)for(int h=1;h<=3;h++)
            cells.add(new Cell(n.x()+i,Y+h,n.z()+10,closed?"light_blue_stained_glass":"air"));
        return cells;
    }
    private boolean deck(int x,int z){
        Cell c=blocks.get(key(x,0,z));
        return c!=null&&!c.block().equals("lily_pad")&&!c.block().equals("water");
    }
    private static int landing(Atlas a,int gate){
        return a.node(gate).x()+(gate==WEST?11:-11);
    }
    /** Follow the actual quay, including projecting piers and markets. Keep
     * each bridge fenced at both ends until its final segment is in place. */
    private void railings(){
        for(int gate:new int[]{WEST,EAST})for(int j=-2;j<=2;j++){
            int x=landing(map,gate);
            put(x,0,j,JADE);put(x,1,j,"prismarine_wall");
        }
        for(int x=-X;x<=X;x++)for(int z=-Z;z<=Z;z++){
            if(!deck(x,z)||blocks.containsKey(key(x,1,z)))continue;
            int neighbours=(deck(x-1,z)?1:0)+(deck(x+1,z)?1:0)+(deck(x,z-1)?1:0)+(deck(x,z+1)?1:0);
            if(neighbours>0&&neighbours<4)put(x,1,z,"prismarine_wall");
        }
    }
    public static List<Cell> build(Atlas map){
        var w=new MoonCity(map);
        w.streets();w.water();w.populate();w.railings();
        // This patch has its own railings. Applying it last keeps a new city
        // identical to a saved city with only the landing retrofitted.
        if(hasEntry(map))w.arrival();
        // Place the seabed and quay before source water and surface fittings.
        var result=new ArrayList<>(w.blocks.values());
        result.sort(Comparator.comparingInt(Cell::y));
        return result;
    }
    /** Reconstruct only the threshold cells at a phase boundary. Never rewrite
     * a chest, a player inventory, a cleared neighbourhood, or the entire basin. */
    public static List<Cell> seal(Atlas a,int id,boolean closed){
        var door=a.node(id);
        if(!door.role().fight())return List.of();
        var edit=new ArrayList<Cell>();
        for(int i=-10;i<=10;i++)for(int j=-10;j<=10;j++)
            if(max(abs(i),abs(j))==10&&mouth(id,i,j))for(int h=1;h<=3;h++)
                edit.add(new Cell(door.x()+i,Y+h,door.z()+j,closed?"light_blue_stained_glass":"air"));
        return edit;
    }
    /** The rear exits into the market open together on the first win. */
    public static List<Cell> shutters(Atlas map,boolean closed){
        List<Cell> result=new ArrayList<>(30);
        for(int site:new int[]{WEST,EAST}){
            var n=map.node(site);
            for(int i=-2;i<=2;i++)for(int h=1;h<=3;h++)
                result.add(new Cell(n.x()+i,Y+h,n.z()-10,closed?(h==2?SKY:JADE):"air"));
        }
        return result;
    }
    public static int span(Atlas map,int gate){
        return abs(map.node(gate).x())-21;
    }
    /** Index zero begins just beyond the opened gate. The capped arch rises
     * in half-block increments; the middle three lanes have full clearance. */
    public static List<Cell> segment(Atlas a,int gate,int index){
        if(!gate(gate)||index<0||index>=span(a,gate))throw new IllegalArgumentException("bridge");
        var n=a.node(gate);
        int x=landing(a,gate)+(gate==WEST?1:-1)*index,z=n.z();
        int last=span(a,gate)-1,d=min(index,last-index),h=min(2,d);
        var edit=new ArrayList<Cell>(14);
        for(int lane=-2;lane<=2;lane++){
            int v=z+lane;
            boolean rail=abs(lane)==2;
            String stone=rail?JADE:lane==0?(index%4==0?GLINT:PALE):MINT;
            edit.add(new Cell(x,Y-1,v,JADE));
            if(h>=2)edit.add(new Cell(x,Y,v,Terraces.RISER));
            edit.add(new Cell(x,Y+h/2,v,stone));
            if(h==1)edit.add(new Cell(x,Y+1,v,Terraces.SLABS[a.tier()]));
            if(rail){
                edit.add(new Cell(x,Y+1+(h+1)/2,v,index%4==1?LIGHT:"prismarine_wall"));
                if(index%4==1)edit.add(new Cell(x,Y+2+(h+1)/2,v,JADE));
            }else if(index==last){
                edit.add(new Cell(x,Y+1,v,"air"));
                edit.add(new Cell(landing(a,gate),Y+1,v,"air"));
            }
        }
        return edit;
    }
}
