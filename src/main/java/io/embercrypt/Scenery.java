package io.embercrypt;

import static io.embercrypt.Arena.*;
import static java.lang.Math.*;
import java.util.*;

/** Organically clustered landmarks stay on the far rim so the near rim never hides combat. */
final class Scenery {
    private record Key(int x,int z){}
    private final Map<Key,TreeMap<Integer,String>> blocks=new LinkedHashMap<>();
    private final int ox,oz;
    private final Random rng;
    private Scenery(List<Column> cols,int room,int side){
        ox=side*ISLE;oz=center(room);rng=new Random(1019*room+33*side+532);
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
    private void clear(int x,int z){
        var c=blocks.get(new Key(x,z));
        if(c!=null)c.tailMap(1).clear();
    }
    private void tree(int x,int z,String log,String leaves,int height){
        clear(x,z);
        for(int j=1;j<=height;j++)put(x,j,z,log);
        for(int k:new int[]{-1,1}){
            put(x+k,height-1,z,log);put(x+k,height,z,log);
            put(x+k,height,z+1,log);
        }
        for(int u=-3;u<=3;u++)for(int v=-3;v<=3;v++){
            double r=u*u*.86+v*v+rng.nextDouble()*3;
            if(r>11)continue;
            int top=height+(r<4?2:r<8?1:0);
            for(int h=height-(r>5&&rng.nextBoolean()?1:0);h<=top;h++)put(x+u,h,z+v,leaves);
        }
        for(int i=0;i<6;i++){
            int a=x+rng.nextInt(5)-2,b=z+rng.nextInt(5)-2;
            if(a!=x&&b!=z)put(a,height-1,b,leaves);
        }
    }
    private void crystal(int x,int z,int h,String shaft,String glass,String glow){
        clear(x,z);
        for(int j=1;j<=h;j++)put(x,j,z,j==h-1?glow:j==h?glass:shaft);
        for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++)if(abs(a)+abs(b)==1){
            int peak=h-1-rng.nextInt(3);
            for(int y=1;y<=peak;y++)put(x+a,y,z+b,y==peak?glass:shaft);
        }
    }
    private void shrine(Branch role){
        if(role==Branch.HALL||role==Branch.BOSS)return;
        for(int x=-3;x<=3;x++){
            if(abs(x)==3){
                clear(x,-7);
                for(int y=1;y<=5;y++)put(x,y,-7,y==1?"chiseled_stone_bricks":"stripped_dark_oak_log");
            }
            put(x,5,-7,abs(x)==3?"gold_block":"dark_oak_planks");
            put(x,6,-7,role.gem);
            if(abs(x)<3)put(x,7,-7,"polished_blackstone_bricks");
            if(abs(x)==2){put(x,4,-7,"chain");put(x,3,-7,"pendant");}
        }
        for(int x=-1;x<=1;x++){
            put(x,1,-7,"polished_blackstone_bricks");
            put(x,2,-7,x==0?"ochre_froglight":role.gem);
        }
    }
    static List<Column> dress(List<Column> cols,int room,int side,Branch role){
        var s=new Scenery(cols,room,side);
        switch(room/3){
            case 0 -> {
                s.tree(-7,-6,"cherry_log","cherry_leaves",6);
                s.tree(6,-7,"cherry_log",role==Branch.HUNT?"azalea_leaves":"cherry_leaves",5);
            }
            case 1 -> {
                s.crystal(-7,-6,8,"packed_ice","light_blue_stained_glass","sea_lantern");
                s.crystal(6,-7,5,"blue_ice","cyan_stained_glass","sea_lantern");
            }
            case 2 -> {
                s.crystal(-7,-6,7,"polished_basalt","orange_stained_glass","shroomlight");
                s.tree(6,-7,"crimson_stem","nether_wart_block",5);
            }
            case 3 -> {
                s.tree(-7,-6,"birch_log","flowering_azalea_leaves",6);
                s.crystal(6,-7,6,"amethyst_block","pink_stained_glass","pearlescent_froglight");
            }
            default -> {
                s.crystal(-7,-6,9,"obsidian","purple_stained_glass","crying_obsidian");
                s.crystal(6,-7,6,"polished_blackstone","red_stained_glass","shroomlight");
            }
        }
        if(room%3==2){
            s.put(7,1,-8,"chiseled_stone_bricks");s.put(-8,1,-7,"chiseled_stone_bricks");
        }
        s.shrine(role);
        // Swept copper eaves and suspended lights above the main portal.
        for(int x=-3;x<=3;x++){
            String roof=room/3<2?"oxidized_cut_copper":"polished_blackstone_bricks";
            s.put(x,6,-9,roof);s.put(x,6,-8,roof);
            if(abs(x)==3||x==0)s.put(x,7,-9,x==0?"gold_block":roof);
            if(abs(x)==2){s.put(x,5,-8,"chain");s.put(x,4,-8,"pendant");}
        }
        ArrayList<Column> result=new ArrayList<>();
        for(var c:cols){
            var stack=s.blocks.get(new Key(c.x()-s.ox,c.z()-s.oz));
            List<Cell> parts=new ArrayList<>();
            for(int k:new int[]{-1,0})parts.add(new Cell(c.x(),Y+k,c.z(),stack.remove(k)));
            stack.forEach((h,b)->parts.add(new Cell(c.x(),Y+h,c.z(),b)));
            result.add(new Column(c.launch(),c.x(),c.z(),List.copyOf(parts)));
        }
        return List.copyOf(result);
    }
}
