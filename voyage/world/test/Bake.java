package io.embercrypt;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class Bake {
    public static void main(String[] args)throws Exception{
        var file=Path.of(args[0]+Landing.PATH);
        Files.createDirectories(file.getParent());
        List<Arena.Cell> cells=new ArrayList<>();
        List<String> colors=new ArrayList<>();
        for(var c:Isle.build(0,0,0)){
            int x=c.x(),z=c.z();
            if(Math.abs(x)>62||Math.abs(z)>62||c.y()<-2)continue;
            // A shallow, fully sealed ocean over a varying seabed. Lay the
            // entire sill first and all water sources last, even across chunks.
            if(c.block().equals("water")){
                if(Math.max(Math.abs(x),Math.abs(z))==62)c=new Arena.Cell(x,c.y(),z,"dark_prismarine");
                else{
                    double depth=Math.hypot(x,z)+2*Math.sin(x*.4+z*.09)+Math.cos(z*.65);
                    String color=depth<43?"smooth_sandstone":depth<48?"prismarine":"dark_prismarine";
                    if(!colors.contains(color))colors.add(color);
                    cells.add(new Arena.Cell(x,-3,z,color));
                }
            }
            if(!colors.contains(c.block()))colors.add(c.block());
            cells.add(c);
        }
        var occupied=new HashSet<String>();
        for(var c:cells)occupied.add(c.x()+","+c.y()+","+c.z());
        for(var c:cells)if(c.block().equals("water")){
            for(int[] d:new int[][]{{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{0,-1,0}})
                if(!occupied.contains((c.x()+d[0])+","+(c.y()+d[1])+","+(c.z()+d[2])))throw new AssertionError("sea leak "+c);
        }
        cells.sort(Comparator.comparing((Arena.Cell c)->c.block().equals("water")).thenComparingInt(c->c.x()>>4).thenComparingInt(c->c.z()>>4));
        try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))){
            if(colors.size()>255)throw new AssertionError();
            out.writeInt(Landing.MAGIC);out.writeByte(colors.size());
            for(var b:colors)out.writeUTF(b);
            out.writeInt(cells.size());
            for(var c:cells){out.writeByte(c.x());out.writeByte(c.y());out.writeByte(c.z());out.writeByte(colors.indexOf(c.block()));}
        }
        var loaded=Landing.read(Files.newInputStream(file));
        for(int i=0;i<cells.size();i++){
            var c=cells.get(i);
            if(!loaded.get(i).equals(new Arena.Cell(c.x(),c.y()+96,c.z()+Landing.CENTER,c.block())))
                throw new AssertionError("island offset "+c);
        }
        System.out.println("PASS baked island round-trip: "+cells.size()+" blocks, "+colors.size()+" materials");
    }
}
