package io.embercrypt;

import static io.embercrypt.Arena.*;
import static java.lang.Math.*;
import java.util.*;

/** Tall landmarks occupy the far rim. Canopies and porticoes leave the combat floor clear. */
final class Scenery {
    private record Key(int x,int z){}
    private final Map<Key,TreeMap<Integer,String>> blocks=new LinkedHashMap<>();
    private final int ox,oz,tier;
    private final boolean boss;
    private final Palette p;
    private final Random rng;
    private Scenery(List<Column> cols,int room,int side,Palette palette){
        ox=side*ISLE;oz=center(room);tier=room/3;boss=room%3==2;p=palette;
        rng=new Random(1019*room+33*side+532);
        for(var c:cols){
            var stack=new TreeMap<Integer,String>();
            for(var b:c.blocks())stack.put(b.y()-Y,b.block());
            blocks.put(new Key(c.x()-ox,c.z()-oz),stack);
        }
    }
    private void put(int x,int h,int z,String block){
        var col=blocks.get(new Key(x,z));
        if(col!=null)col.putIfAbsent(h,block);
    }
    // Scenery uses only designated plinths. Never clear the gate, spawn pads or chests.
    private void plinth(int x,int z,String... pieces){
        var col=blocks.get(new Key(x,z));
        if(col==null)return;
        col.tailMap(1).clear();
        for(int i=0;i<pieces.length;i++)col.put(i+1,pieces[i]);
    }
    private void tree(int x,int z,String log,String leaves,int height){
        plinth(x,z,log);
        for(int j=2;j<=height;j++)put(x,j,z,log);
        for(int k:new int[]{-1,1}){
            put(x+k,height-1,z,log);put(x+k,height,z,log);
            put(x+k,height,z+1,log);
        }
        for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
            double r=u*u*.86+v*v+rng.nextDouble()*3;
            if(r>10)continue;
            int top=height+(r<4?2:r<8?1:0);
            for(int h=height-(r>5&&rng.nextBoolean()?1:0);h<=top;h++)put(x+u,h,z+v,leaves);
        }
        for(int i=0;i<5;i++){
            int a=x+rng.nextInt(5)-2,b=z+rng.nextInt(5)-2;
            if(a!=x&&b!=z)put(a,height-1,b,leaves);
        }
    }
    private void crystal(int x,int z,int h,String shaft,String glass,String glow){
        plinth(x,z,shaft);
        for(int j=2;j<=h;j++)put(x,j,z,j==h-1?glow:j==h?glass:shaft);
        for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++)if(abs(a)+abs(b)==1){
            int peak=h-1-rng.nextInt(3);
            for(int y=4;y<=peak;y++)put(x+a,y,z+b,y==peak?glass:shaft);
        }
    }
    private void flue(int x,int h){
        plinth(x,-6,"polished_basalt",p.crest(),p.glass());
        for(int y=4;y<=h;y++)put(x,y,-6,y==h?p.light():y==h-1?p.crest():p.roof());
        for(int dir:new int[]{-1,1}){
            put(x+dir,h-1,-6,p.base());
            put(x,h-1,-6+dir,p.base());
        }
        put(x,h+1,-6,"orange_stained_glass");
    }
    private void pillar(int x,int z,int h,String shaft){
        plinth(x,z,p.trim(),p.crest());
        for(int y=3;y<h;y++)put(x,y,z,shaft);
        for(int d=-1;d<=1;d++)put(x+d,h,z,d==0?p.light():p.trim());
        put(x,h+1,z,"gold_block");
    }
    private void coral(int x,int z){
        plinth(x,z,p.base(),"warped_stem","warped_stem",p.roof(),p.roof(),p.light(),p.glass());
        for(int side:new int[]{-1,1}){
            int end=side>0?6:8;
            put(x+side,4,z,p.roof());put(x+side,5,z,p.roof());
            for(int j=5;j<end;j++)put(x+side*2,j,z,"warped_wart_block");
            put(x+side*2,end,z,"sea_lantern");
            put(x+side,5,z+1,"warped_wart_block");put(x+side,6,z+1,p.glass());
        }
    }
    private void landmarks(){
        switch(tier){
            case 0 -> {
                tree(-6,-6,"cherry_log","cherry_leaves",boss?7:6);
                tree(6,-6,"cherry_log","cherry_leaves",5);
                plinth(-8,0,"mossy_stone_bricks","moss_block","flowering_azalea");
            }
            case 1 -> {
                crystal(-6,-6,9,"packed_ice",p.glass(),p.light());
                crystal(6,-6,6,"blue_ice","cyan_stained_glass",p.light());
                crystal(-8,0,5,"packed_ice",p.glass(),p.light());
            }
            case 2 -> {
                flue(-6,boss?9:7);flue(6,6);
                plinth(-8,0,p.trim(),p.gem(),p.light(),p.glass());
            }
            case 3 -> {
                pillar(-6,-6,7,"quartz_pillar");
                tree(6,-6,"birch_log","flowering_azalea_leaves",5);
                crystal(-8,0,5,p.gem(),"pink_stained_glass",p.light());
            }
            case 4 -> {
                crystal(-6,-6,9,"obsidian",p.glass(),p.gem());
                crystal(6,-6,6,"polished_blackstone","red_stained_glass","shroomlight");
                // Leave two lanes through the west bastion for the stone king.
                if(boss)plinth(-8,0);
                else plinth(-8,0,p.base(),p.crest(),p.trim(),"soul_lantern");
            }
            case 5 -> {
                coral(-6,-6);coral(6,-6);
                plinth(-8,0,p.trim(),p.roof(),"sea_lantern",p.glass());
            }
            case 6 -> {
                pillar(-6,-6,boss?9:7,"cut_red_sandstone");
                pillar(6,-6,6,"cut_red_sandstone");
                plinth(-8,0,p.trim(),p.crest(),p.gem(),p.light(),"gold_block");
            }
            case 7 -> {
                crystal(-6,-6,8,"obsidian",p.glass(),p.light());
                crystal(6,-6,6,p.gem(),"magenta_stained_glass",p.light());
                plinth(-8,0,p.base(),p.gem(),p.light());
                // Disconnected crystal satellites stay static, with no display entities.
                for(int x=-7;x<=-3;x+=2){
                    put(x,8+(x+7)/2,-4,p.glass());put(x,7+(x+7)/2,-4,p.light());
                }
            }
        }
    }

    private void service(Branch role){
        if(role==Branch.HALL||role==Branch.BOSS)return;
        for(int side:new int[]{-1,1}){
            int x=side*5,z=-2;
            switch(role){
                case CAMP -> plinth(x,z,"mossy_stone_bricks","moss_block","flowering_azalea");
                case SHOP -> {
                    plinth(x,z,"barrel","dark_oak_planks","stripped_dark_oak_log");
                    for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
                        put(x+dx,4,z+dz,dx==0?"smooth_quartz":"yellow_terracotta");
                    put(x,5,z,"gold_block");
                }
                case ARCHIVE -> {
                    plinth(x,z,"dark_oak_planks","bookshelf","bookshelf","bookshelf","dark_oak_planks","lantern");
                    for(int dz:new int[]{-1,1})put(x,4,z+dz,"bookshelf");
                }
                case FORGE -> plinth(x,z,"polished_basalt","furnace","shroomlight","iron_block");
                case BARGAIN -> {
                    plinth(x,z,"obsidian","crying_obsidian","red_stained_glass");
                    put(x,5,z,"redstone_block");put(x,6,z,"red_stained_glass");
                }
                case WELL -> {
                    plinth(x,z,"dark_prismarine","sea_lantern",role.gem,role.gem,"pearlescent_froglight");
                    for(int dx:new int[]{-1,1})put(x+dx,4,z,"cyan_stained_glass");
                }
                case STORM -> plinth(x,z,"waxed_cut_copper","lapis_block","sea_lantern","lightning_rod");
                case HUNT -> plinth(x,z,"polished_blackstone","red_nether_bricks","gilded_blackstone","lantern");
                default -> plinth(x,z,p.trim(),role.gem,p.light());
            }
        }
        for(int x=-1;x<=1;x++)put(x,5,-8,x==0?role.gem:p.crest());
    }

    // Nine columns stepped along the far bevel. In the game's 135° view x-z
    // increases by exactly one between columns, so a roundel reads as a circle.
    // The base is the existing western plinth. No new ornament below Y+4.
    private void crest(Branch role){
        if(role!=Branch.HALL&&role!=Branch.BOSS){
            // Small service standard: the glass matches this wing's offer.
            for(int n=-2;n<=2;n++){
                int x=-8+floorDiv(n+1,2),z=x+8-n;
                put(x,7,z,n==0?Atelier.lamp(tier):Atelier.band(tier));
                if(n==0){
                    put(x,6,z,role.gem);
                    put(x,8,z,role.gem);
                    put(x,9,z,Atelier.gem(tier));
                }else if(abs(n)==2){
                    put(x,6,z,"chain");put(x,5,z,role.gem);
                    put(x,4,z,Atelier.lamp(tier));
                }
            }
            return;
        }
        String[] rows=switch(tier){
            // Swept eaves with red timber and side lanterns.
            case 0 -> new String[]{
                "....*....",
                "^..^^^..^",
                ".^^=+=^^.",
                ".|.r.r.|.",
                ".+.r.r.+.",
                "..=====.."};
            // Unequal ice blades rise from a shoulder of packed ice.
            case 1 -> new String[]{
                "...*.....",
                "...g..g..",
                ".g.ig.*..",
                ".i.iigi.g",
                "g*i=ii*gi",
                ".ii=+iii."};
            // A brass furnace wheel with an ember in the hub.
            case 2 -> new String[]{
                "...=^=...",
                ".==...==.",
                ".^..*..^.",
                "=^..+..^=",
                ".==...==.",
                "...=^=..."};
            // Crescent and a solitary star suspended inside its open side.
            case 3 -> new String[]{
                "...qq=...",
                "..q*.....",
                ".qq...*..",
                ".q=......",
                "..qq...q.",
                "...qq*q.."};
            // Gilded fangs framing the eye of the keep.
            case 4 -> new String[]{
                ".^..*..^.",
                ".^=.^.=^.",
                ".==^^^==.",
                "^=..+..=^",
                ".=..*..=.",
                "..==^==.."};
            // Trident with a pair of glass barbs and a central light well.
            case 5 -> new String[]{
                "....*....",
                ".g..=..g.",
                ".*..^..*.",
                ".^..+..^.",
                "..==^==..",
                "....=...."};
            // Winged solar disc.
            case 6 -> new String[]{
                "....=....",
                "^..=*=..^",
                ".^=*+*=^.",
                "..^=*=^..",
                "..|.=.|..",
                "..+.=.+.."};
            // Fractured orbit. Small lit satellites occupy the missing arcs.
            default -> new String[]{
                "...^=*...",
                "..=....*.",
                ".*..+..^.",
                "....g..=.",
                ".^....^..",
                "..*=.^..."};
        };
        for(int j=0;j<rows.length;j++)for(int n=-4;n<=4;n++){
            int x=max(-9,-8+floorDiv(n+1,2)),z=x+8-n;
            char c=rows[j].charAt(n+4);
            if(c=='.')continue;
            String block=switch(c){
                case '^' -> p.roof();
                case '=' -> Atelier.band(tier);
                case '*' -> Atelier.gem(tier);
                case '+' -> Atelier.lamp(tier);
                case '|' -> "chain";
                case 'g' -> p.glass();
                case 'q' -> "smooth_quartz";
                case 'i' -> "packed_ice";
                case 'r' -> "red_nether_bricks";
                default -> throw new AssertionError(c);
            };
            put(x,10-j,z,block);
        }
        put(-8,4,0,Atelier.band(tier));
        if(boss){
            // Two hanging luminaires at the outer shoulders.
            for(int dir:new int[]{-1,1}){
                int x=dir<0?-9:-6,z=dir<0?3:-2;
                put(x,7,z,Atelier.band(tier));
                for(int h=6;h>4;h--)put(x,h,z,"chain");
                put(x,4,z,Atelier.lamp(tier));
            }
        }
    }

    /** A distinct skyline above the gate. All ornament starts above its three-block seal. */
    private void portal(Branch role){
        for(int x=-3;x<=3;x++){
            int a=abs(x);
            put(x,6,-9,p.roof());
            put(x,6,-8,a==0?(boss?Atelier.gem(tier):role.gem):Atelier.band(tier));
            if(a==2){put(x,5,-8,"chain");put(x,4,-8,"pendant");}
        }
        for(int x=-4;x<=4;x++){
            int a=abs(x);
            switch(tier){
                case 0 -> {
                    int h=a>=3?8:7;
                    put(x,h,-8,p.roof());put(x,h,-9,p.roof());
                    if(a>=3)put(x,h-1,-8,p.crest());
                    if(a==0)put(x,8,-8,Atelier.gem(tier));
                    if(a<=2)put(x,7,-7,p.roof());
                    if(a==2){put(x,8,-7,p.roof());put(x,9,-7,Atelier.band(tier));}
                }
                case 1 -> {
                    int h=7+(a%2==0?2:0);
                    for(int y=7;y<=h;y++)put(x,y,-9,y==h?p.glass():"packed_ice");
                    if(a==0||a==2)put(x,7,-8,Atelier.gem(tier));
                    if(a==2)put(x,10,-9,Atelier.gem(tier));
                }
                case 2 -> {
                    if(a<=3)put(x,7,-9,a==3?p.crest():p.base());
                    if(a==2||a==0)put(x,7,-8,p.glass());
                    if(a==2)put(x,8,-9,Atelier.lamp(tier));
                    if(a==1){put(x,7,-8,"chain");put(x,8,-8,Atelier.band(tier));}
                    if(a<=1)put(x,9,-8,a==1?p.base():Atelier.gem(tier));
                }
                case 3 -> {
                    if(a<=3)put(x,7,-9,p.gem());
                    if(a<=2)put(x,8,-9,a==2?Atelier.gem(tier):p.trim());
                    if(a<=1)put(x,9,-9,p.roof());
                    if(a==0)put(x,10,-9,Atelier.lamp(tier));
                }
                case 4 -> {
                    if(a<=3)put(x,7,-9,a%2==0?p.gem():p.base());
                    if(a==0||a==3)put(x,8,-9,a==0?Atelier.gem(tier):p.base());
                    if(a==2){put(x,7,-8,p.base());put(x,8,-8,p.roof());put(x,9,-8,Atelier.band(tier));}
                    if(a==4)put(x,9,-9,p.crest());
                }
                case 5 -> {
                    if(a<=2)put(x,7,-9,a==1?p.glass():Atelier.lamp(tier));
                    if(a==0||a==3){put(x,8,-9,p.gem());put(x,9,-9,p.glass());}
                    if(a==2)put(x,8,-9,Atelier.band(tier));
                    if(a==1)put(x,9,-9,Atelier.gem(tier));
                }
                case 6 -> {
                    if(a==0){put(x,7,-8,Atelier.lamp(tier));put(x,8,-8,"gold_block");}
                    else if(a<=3){put(x,7,-8,p.roof());put(x,8,-8,a==1?"gold_block":p.crest());}
                    if(a==3||a==4)put(x,9,-8,Atelier.band(tier));
                    if(a==0)put(x,9,-8,Atelier.gem(tier));
                }
                default -> {
                    int h=10-a;
                    if(a<=2){put(x,h,-8,Atelier.gem(tier));put(x,6+a,-8,p.gem());}
                    if(a==0)put(x,8,-8,"crying_obsidian");
                }
            }
            if(boss&&a>=3){
                put(x,6,-8,p.crest());put(x,7,-8,p.roof());
                if(a==3){put(x,8,-8,Atelier.lamp(tier));put(x,9,-8,p.glass());}
            }
        }
    }
    static List<Column> dress(List<Column> cols,int room,int side,Branch role,Palette p){
        var s=new Scenery(cols,room,side,p);
        s.portal(role);
        s.landmarks();
        s.service(role);
        s.crest(role);
        ArrayList<Column> result=new ArrayList<>(cols.size());
        for(var c:cols){
            var stack=s.blocks.get(new Key(c.x()-s.ox,c.z()-s.oz));
            List<Cell> parts=new ArrayList<>(stack.size());
            for(int k:new int[]{-1,0})parts.add(new Cell(c.x(),Y+k,c.z(),stack.remove(k)));
            stack.forEach((h,b)->parts.add(new Cell(c.x(),Y+h,c.z(),b)));
            result.add(new Column(c.x(),c.z(),List.copyOf(parts)));
        }
        return List.copyOf(result);
    }
}
