package io.embercrypt;
import java.io.*;
import java.util.*;

/** Chunk-ordered, baked terrain. VaultWorld.cells already applies the run's Z offset. */
final class Landing {
    static final int CENTER=224;
    static final String PATH="/data/embercrypt/pirate.cove";
    static final int MAGIC=0x434f5601;
    private static class Holder {
        static final List<Arena.Cell> CELLS=read(Landing.class.getResourceAsStream(PATH));
    }
    static List<Arena.Cell> read(InputStream input){
        try(var stream=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(input)))){
            if(stream.readInt()!=MAGIC)throw new IOException("Cove format");
            var colors=new String[stream.readUnsignedByte()];
            for(int i=0;i<colors.length;i++)colors[i]=stream.readUTF();
            int count=stream.readInt();
            if(count<=0||count>100000)throw new IOException("Cove size");
            List<Arena.Cell> result=new ArrayList<>(count);
            for(int i=0;i<count;i++)result.add(new Arena.Cell(stream.readByte(),96+stream.readByte(),
                CENTER+stream.readByte(),colors[stream.readUnsignedByte()]));
            if(stream.read()!=-1)throw new IOException("Trailing cells");
            return List.copyOf(result);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    int next;
    boolean build(VaultWorld w){
        var cells=Holder.CELLS;
        // Bound block updates and first touches of new chunks per server tick.
        int end=next,n=0,chunk=Integer.MIN_VALUE;
        while(end<cells.size()&&end-next<1200){
            var c=cells.get(end);
            int k=(c.x()>>4)*1024+(c.z()>>4);
            if(k!=chunk&&++n>3)break;
            chunk=k;end++;
        }
        if(next<end)w.cells(cells.subList(next,end));
        next=end;
        return next==cells.size();
    }
}
