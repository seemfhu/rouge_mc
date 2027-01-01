package io.embercrypt.client;
import java.io.*;
import java.nio.*;

public final class AnimationExport {
    private static final ByteBuffer raw=ByteBuffer.allocate(24000*32).order(ByteOrder.LITTLE_ENDIAN);
    private static final DataOutputStream stream=new DataOutputStream(new BufferedOutputStream(System.out));
    static void put(EncoreMesh mesh)throws IOException{
        var v=mesh.vertices;
        stream.writeInt(v.position()*4);
        raw.asFloatBuffer().put(v.flip());
        stream.write(raw.array(),0,v.limit()*4);
        v.clear();
    }
    public static void main(String[] args)throws IOException {
        int frames=Integer.parseInt(args[0]);
        var mesh=new EncoreMesh(24000);
        for(int i=0;i<frames;i++){
            float t=4+i/24f,beat=Math.max(0,(t-4.4f)*1.35f);
            float a=(float)EncoreView.ease((i/24f-2)/1.1);
            float power=.12f+(float)EncoreView.ease((t-4.2f)*4)*(.73f+.15f*(float)Math.cos(beat*Math.PI*2));
            mesh.solid(beat,power,true);put(mesh);
            mesh.soft(t,0,-10.5f-40.1f*a,(104-77*a)*20/9,104-77*a,true);put(mesh);
            mesh.lights(beat,power,true,a<.93f);put(mesh);
        }
        stream.flush();
    }
}
