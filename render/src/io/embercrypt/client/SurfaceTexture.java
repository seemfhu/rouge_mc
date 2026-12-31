package io.embercrypt.client;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Optional block-sprite detail from the active client. No textures are written
 * to disk or packaged. Plain Java offline fixtures use the authored palette.
 * Only CPU-side resource streams are opened, never atlas/GL objects. */
final class SurfaceTexture {
    private static WeakReference<Object> previous=new WeakReference<>(null);
    private static final HashMap<String,byte[]> CACHE=new HashMap<>();
    private static final byte[] NONE=new byte[0];
    private static long timestamp;
    private final Object resources;
    private final Method open;
    private final java.lang.reflect.Constructor<?> location;

    private SurfaceTexture() throws ReflectiveOperationException {
        Class<?> mc=Class.forName("net.minecraft.client.Minecraft");
        Class<?> manager=Class.forName("net.minecraft.server.packs.resources.ResourceManager");
        Class<?> provider=Class.forName("net.minecraft.server.packs.resources.ResourceProvider");
        Class<?> id=Class.forName("net.minecraft.resources.ResourceLocation");
        // Use exact Java signatures so both development and Forge SRG names work.
        Object client=method(mc,mc,true).invoke(null);
        resources=method(mc,manager,false).invoke(client);
        open=method(provider,InputStream.class,false,id);
        location=id.getConstructor(String.class,String.class);
    }
    private static Method method(Class<?> owner,Class<?> result,boolean stat,Class<?>... args) throws NoSuchMethodException {
        for(Method m:owner.getMethods())
            if(m.getReturnType()==result && Modifier.isStatic(m.getModifiers())==stat &&
                    java.util.Arrays.equals(m.getParameterTypes(),args))return m;
        throw new NoSuchMethodException(owner.getName());
    }
    static SurfaceTexture active(){
        if(Boolean.getBoolean("embercrypt.paletteOnly"))return null;
        try{return new SurfaceTexture();}
        catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return null;}
    }
    byte[] get(String name){
        if(name.endsWith("_wall"))name=name.substring(0,name.length()-5);
        if(name.endsWith("_slab"))name=name.substring(0,name.length()-5);
        synchronized(CACHE){
            long now=System.nanoTime();
            if(previous.get()!=resources||CACHE.size()>96||now-timestamp>60_000_000_000L){
                CACHE.clear();previous=new WeakReference<>(resources);timestamp=now;
            }
            return CACHE.computeIfAbsent(name,this::read);
        }
    }
    private byte[] read(String name){
        try{
            Object id=location.newInstance("minecraft","textures/block/"+name+".png");
            try(InputStream stream=(InputStream)open.invoke(resources,id);
                MemoryCacheImageInputStream in=new MemoryCacheImageInputStream(stream)){
                var readers=ImageIO.getImageReaders(in);
                if(!readers.hasNext())return NONE;
                var reader=readers.next();
                try{
                    reader.setInput(in,true,true);
                    if(reader.getWidth(0)>512||reader.getHeight(0)>2048)return NONE;
                    return detail(reader.read(0));
                }finally{reader.dispose();}
            }
        }catch(Exception|LinkageError ignored){return NONE;}
    }
    // Store a small luminance residual. Colour remains art-directed even on
    // very bright resource packs, alpha holes are traced through on foliage.
    static byte[] detail(BufferedImage input){
        int n=Math.min(input.getWidth(),input.getHeight()),sum=0,count=0;
        int[] v=new int[256];
        for(int i=0;i<256;i++){
            int c=input.getRGB(((i%16)*2+1)*n/32,((i/16)*2+1)*n/32);
            if((c>>>24)<90){v[i]=-1;continue;}
            v[i]=((c>>16&255)+2*(c>>8&255)+(c&255))/4;
            sum+=v[i];count++;
        }
        if(count==0)return NONE;
        int mean=sum/count;
        byte[] tone=new byte[256];
        for(int i=0;i<256;i++)
            tone[i]=(byte)(v[i]<0?-128:Math.max(-58,Math.min(58,(v[i]-mean)*92/(mean+16))));
        return tone;
    }
}
