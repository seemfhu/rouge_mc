import java.net.*;
import java.nio.file.*;
import java.lang.reflect.Method;
import java.lang.management.ManagementFactory;
import java.util.Locale;

/** Alternate the two jars in the same VM without sharing their static state.
 * Run from the repository root with java fixture/BakePair.java. */
public class BakePair {
    static class Trial {
        final URLClassLoader loader;
        final Method shade,water,generate;
        final java.lang.reflect.Constructor<?> key;
        final int seed;
        Class<?> type(String n)throws Exception{
            return Class.forName("io.embercrypt."+n,true,loader);
        }
        Trial(int release)throws Exception{
            var path=Path.of("dist/EmberCrypt-3.1.0-render."+release+"-Forge-1.20.1.jar");
            loader=new URLClassLoader(new URL[]{path.toUri().toURL()},ClassLoader.getPlatformClassLoader());
            Class<?> atlas=type("Atlas"), k=type("client.ShadeField$Key");
            seed=type("Moon").getField("EXPEDITION").getInt(null)|8743;
            generate=atlas.getMethod("generate",int.class,int.class);
            key=k.getDeclaredConstructor(int.class,int.class,int.class,int.class);
            shade=type("client.ShadeField").getDeclaredMethod("bake",k,boolean.class);
            water=type("client.LagoonMap").getDeclaredMethod("bake",atlas,int.class);
            key.setAccessible(true);shade.setAccessible(true);water.setAccessible(true);
        }
        void run(int pass,int floor,int revision)throws Exception{
            var clock=ManagementFactory.getThreadMXBean();
            var map=generate.invoke(null,seed,floor);
            var plan=key.newInstance(seed,floor,0,-1);
            long wall=System.nanoTime(), t=clock.getCurrentThreadCpuTime();
            Object result=shade.invoke(null,plan,true);
            long u=clock.getCurrentThreadCpuTime();
            Object lagoon=water.invoke(null,map,0);
            long v=clock.getCurrentThreadCpuTime();
            double elapsed=(System.nanoTime()-wall)/1e6;
            if(result==null || lagoon==null) throw new AssertionError();
            System.out.printf(Locale.ROOT,"%d,%d,%d,%.3f,%.3f,%.3f%n",
                    pass,floor+1,revision,(u-t)/1e6,(v-u)/1e6,elapsed);
        }
    }
    public static void main(String[] args)throws Exception{
        if(!ManagementFactory.getThreadMXBean().isThreadCpuTimeEnabled())throw new IllegalStateException("enable thread CPU timed sampling");
        Trial[] pair={new Trial(3),new Trial(4)};
        System.out.println("round,floor,revision,shade_cpu_ms,water_cpu_ms,total_wall_ms");
        for(int pass=1;pass<=7;pass++)for(int i=0;i<5;i++)for(int j=0;j<2;j++){
            int index=(pass+i+j)&1;
            pair[index].run(pass,i,index+3);
        }
        for(Trial trial:pair)trial.loader.close();
    }
}
