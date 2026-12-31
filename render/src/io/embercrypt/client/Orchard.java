package io.embercrypt.client;

import io.embercrypt.Atlas;
import io.embercrypt.Moon;
import java.nio.ByteBuffer;
import java.lang.ref.WeakReference;
import java.util.*;
import static io.embercrypt.client.StillLife.*;

/** Built on the mirror worker after shutters and raised bridges are applied.
 * Only the small, immutable flight paths cross to the render thread. */
final class Orchard {
    static final int PETAL=0,FOLIAGE=1,MOTE=2,SPRAY=3,DROP=4,GULL=5,VAPOUR=6;
    static final float SEA=-1f/9;
    record Flight(float x,float y,float z,float u,float h,float v,int kind,float seed,int cycles){}
    final int tier,gates,seed;
    final Flight[] paths;
    final float[] sluice=new float[4];
    final BitSet wet=new BitSet(P);
    private final WeakReference<ByteBuffer> ticket;
    private static final ArrayDeque<Orchard> ready=new ArrayDeque<>();

    // The completion queue may deliver two equal seeds out of order. Match
    // by identity, never by ByteBuffer.equals or an unbounded world cache.
    static void publish(ByteBuffer ticket,Atlas map,int gates,int center,int[] cells,byte[] heights,ByteBuffer layout){
        if(map.tier()>=4)return;
        Orchard next=new Orchard(ticket,map,gates,center,cells,heights,layout);
        synchronized(ready){
            ready.removeIf(p->p.ticket.get()==null);
            if(ready.size()>=8)ready.removeFirst();
            ready.add(next);
        }
    }
    static Orchard acquire(ByteBuffer ticket){
        synchronized(ready){
            for(var it=ready.iterator();it.hasNext();){
                Orchard p=it.next();
                if(p.ticket.get()==ticket){it.remove();return p;}
            }
        }
        return null;
    }
    boolean water(float x,float z){
        int i=(int)Math.floor(x)+64,j=(int)Math.floor(z)+64;
        return (i|j)>=0&&i<N&&j<N&&wet.get(i+N*j);
    }
    private Orchard(ByteBuffer target,Atlas map,int mask,int center,int[] vox,byte[] height,ByteBuffer layout){
        ticket=new WeakReference<>(target);tier=map.tier();seed=map.seed();gates=mask;
        Random rng=new Random(0x429bd62adL^seed^(tier*197L));
        List<Integer> trees=new ArrayList<>(),banks=new ArrayList<>();
        for(int i=0;i<P;i++){
            if(layout.get(((i%N)*4+(i/N)*4*512)*4+3)!=0)wet.set(i);
            int h=height[i];
            if(h>=3 && (vox[i+P*(h-1)]>>>24)==StillLife.LEAF)trees.add(i);
        }
        for(int i=0;i<P;i++){
            if(!wet.get(i)||i<N||i>=P-N||i%N==0||i%N==N-1||height[i]>0)continue;
            if(height[i+1]>0||height[i-1]>0||height[i+N]>0||height[i-N]>0)banks.add(i);
        }
        if(tier==3)for(int s=0;s<2;s++){
            int id=s==0?Moon.WEST:Moon.EAST;
            if(map.hasNode(id)){
                var n=map.node(id);
                sluice[2*s]=n.x()+.5f;sluice[2*s+1]=n.z()-center+.5f;
            }
        }
        var result=new ArrayList<Flight>();
        Collections.shuffle(trees,rng);
        for(int j=0;j<Math.min(225,trees.size());j++){
            int i=trees.get(j),h=height[i],x=i%N,z=i/N;
            float sx=x-63.5f, sz=z-63.5f;
            // Only drop into an uncovered water cell or onto a real low ledge.
            boolean preferWater=rng.nextInt(4)!=0;
            int chosen=-1;
            for(int a=0;a<42;a++){
                int radius=a<16?5:10;
                int u=x+rng.nextInt(radius*2+1)-radius,v=z+rng.nextInt(radius*2+1)-radius;
                if((u|v)<0||u>=N||v>=N)continue;
                int k=u+N*v;
                if(wet.get(k)&&height[k]==0){chosen=k;break;}
                if(chosen<0&&!wet.get(k)&&height[k]==1&&vox[k]!=0){
                    chosen=k;
                    if(!preferWater)break;
                }
            }
            if(chosen<0)continue;
            float ex=chosen%N-63.69f+.38f*rng.nextFloat(),ez=chosen/N-63.69f+.38f*rng.nextFloat();
            int kind=(vox[i+P*(h-1)]&0xffffff)==0xff9cbe?PETAL:FOLIAGE;
            result.add(new Flight(sx,h-.25f,sz,ex,wet.get(chosen)?SEA:1f,ez,kind,rng.nextFloat(),12+rng.nextInt(7)));
            if(j%3==0)result.add(new Flight(sx,h-.5f,sz,ex,1.45f,ez,MOTE,rng.nextFloat(),8+rng.nextInt(7)));
        }
        Collections.shuffle(banks,rng);
        int count=tier==3?112:tier==0?28:255;
        for(int j=0;j<Math.min(banks.size(),count);j++){
            int cell=banks.get(j);
            float x=cell%N-63.5f,z=cell/N-63.5f;
            int kind=tier==3?DROP:tier==0?MOTE:SPRAY;
            result.add(new Flight(x,5.5f,z,x,SEA,z,kind,rng.nextFloat(),kind==SPRAY?43+rng.nextInt(27):12+rng.nextInt(16)));
        }
        if(tier==1)for(int j=0;j<5;j++){
            float v=-49+j*22;
            for(int b=0;b<3;b++)result.add(new Flight(-65,7.5f+b*.47f,v+b,65,7.5f+b*.47f,v+12+b,GULL,j*.156f+b*.012f,6));
        }
        Collections.shuffle(result,rng);
        paths=result.toArray(Flight[]::new);
    }
}
