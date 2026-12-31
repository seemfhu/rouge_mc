package io.embercrypt.client;
import io.embercrypt.*;
import java.util.*;
import java.nio.*;
import java.nio.file.*;
import static io.embercrypt.client.Orchard.*;

/** Client-free checks of the actual worker-to-GL handoff and pause-aware particle sampler. */
public final class DriftCheck {
    static Object field(String name)throws Exception{
        var f=Drift.class.getDeclaredField(name); f.setAccessible(true);
        return f.get(null);
    }
    static void check(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
    }
    public static void main(String[] args)throws Exception{
        var root=Files.createDirectories(Path.of(args[0]));
        int seed=Moon.EXPEDITION|8743;
        for(int tier=0;tier<5;tier++){
            var map=Atlas.generate(seed,tier);
            var b=LagoonMap.bake(map,0);
            check(Orchard.acquire(b.duplicate())==null,"wrong identity");
            Drift.install(b);
            Orchard plan=(Orchard)field("plan");
            if(tier==4){check(plan==null,"old district at boss");continue;}
            var canopy=new HashSet<String>();
            int center=Expedition.center(map);
            for(var c:MoonCity.build(map))if(c.block().endsWith("_leaves"))
                canopy.add(c.x()+","+(c.y()-96)+","+(c.z()-center));
            int[] kinds=new int[7];
            int wet=0, dry=0;
            for(Flight f:plan.paths){
                kinds[f.kind()]++;
                if(f.kind()>1)continue;
                check(canopy.contains((int)Math.floor(f.x())+","+(int)Math.floor(f.y())+","+(int)Math.floor(f.z())),
                    "non-leaf emitter");
                if(f.h()==SEA){
                    wet++;
                    int x=(int)Math.floor(f.u())+64,z=(int)Math.floor(f.v())+64;
                    int side=StillLife.side();
                    check(b.get((z*side/128*side+x*side/128)*4+3)!=0,"dry impact");
                }else dry++;
            }
            System.out.printf("Floor %d %s trees: %d wet %d dry%n",tier+1,Arrays.toString(kinds),wet,dry);
            if(tier==0||tier==3)check(wet>0&&dry>0,"both kinds of landings");
            else check(wet+dry==0&&kinds[SPRAY]>0,"exposed banks");
            float[] view=new float[16];
            // Orthographic test volume. Collect a real frame containing a ring.
            view[0]=view[9]=.065f;
            int captured=0;
            for(int f=0;f<=512;f++){
                float t=f*.25f;
                if(f%64==0){
                    var e=plan.paths[f/64%plan.paths.length];
                    view[12]=-e.u()*.065f;view[13]=-e.v()*.065f;
                }
                Drift.sample(plan,view,0,0,0,t,0,1,false);
                int n=(int)field("sprites"),m=(int)field("hitCount");
                check(m<=8&&n<=44,"budget");
                float[] hits=(float[])field("hits"),items=(float[])field("items");
                for(int j=0;j<m*4;j+=4){
                    check(plan.water(hits[j],hits[j+1]),"misplaced ring");
                    check(hits[j+2]>=0&&hits[j+2]<=1,"age");
                }
                for(int j=0;j<n*8;j++)check(Float.isFinite(items[j]),"bad geometry");
                if(m>captured){
                    captured=m;
                    try(var out=Files.newBufferedWriter(root.resolve("particles"+tier+".txt"))){
                        out.write(t+" "+n+" "+m+"\n");
                        for(int j=0;j<m*4;j++)out.write(hits[j]+" ");
                        out.newLine();
                        for(int j=0;j<n*8;j++)out.write(items[j]+" ");
                        out.newLine();
                    }
                }
            }
            if(tier==0||tier==3)check(captured>0,"no impacts");
            if(tier==3){
                var west=LagoonMap.bake(map,4);
                var east=LagoonMap.bake(map,16);
                Drift.install(west);
                check((int)field("pending")==4,"west change");
                Drift.install(east);
                check((int)field("pending")==16,"east change");
                System.out.println("Pulse origins "+Arrays.toString(plan.sluice));
            }
        }
        System.out.println("PASS  mirror identity, weather transitions, real water hits and batch limits");
    }
}
