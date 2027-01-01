package io.embercrypt.client;
import io.embercrypt.EncoreStage;
import java.nio.*;
import java.nio.file.*;
import java.nio.channels.*;
import java.io.*;
public final class SceneExport {
    private static void write(Path root,String name,EncoreMesh m)throws IOException {
        var b=m.vertices;
        ByteBuffer data=ByteBuffer.allocateDirect(b.position()*4).order(ByteOrder.LITTLE_ENDIAN);
        data.asFloatBuffer().put(b.flip());
        try(var ch=FileChannel.open(root.resolve(name+".bin"),StandardOpenOption.WRITE,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING)){
            while(data.hasRemaining())ch.write(data);
        }
        b.clear();
    }
    public static void main(String[] args)throws Exception {
        Path out=Path.of(args[0]);
        float time=10.35f,beat=8.03f;
        EncoreMesh m=new EncoreMesh(360000);
        EncoreStage.layout((x,y,z,id)->{
            if(id.equals("barrier"))return;
            int rgb=switch(id){
                case "gray_concrete" -> 0x343b4b;
                case "deepslate_tiles" -> 0x262f3a;
                case "polished_deepslate" -> 0x364252;
                case "polished_blackstone" -> 0x1a2030;
                case "gilded_blackstone" -> 0x47362d;
                case "waxed_exposed_cut_copper" -> 0x985738;
                case "waxed_cut_copper","waxed_copper_block" -> 0xba673b;
                case "gold_block" -> 0xefab56;
                case "ochre_froglight" -> 0xffdf9a;
                default -> 0x0e1521;
            };
            m.box(x,y-79.5f,z,1,1,1,rgb);
        });
        m.box(0,.5f,-32,.55f,1,.52f,0x172637);
        m.box(0,1.1f,-32,.83f,.81f,.54f,0x076674);
        m.box(0,1.78f,-32,.78f,.74f,.8f,0x30a8a4);
        var full=new EncoreMesh(360000);
        full.vertices.put(m.vertices.duplicate().flip());
        write(out,"base",full);
        m.solid(beat,1,true);
        write(out,"opaque",m);
        m.soft(time,0,-10,232,104,true);
        write(out,"soft",m);
        m.lights(beat,1,true,true);
        write(out,"glow",m);
    }
}
