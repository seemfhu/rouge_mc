package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;

/** Version 1 expedition map. Node indices belong to one floor. A room id remains the
 * combat/reward template (hall, service, boss); it is never used as a spatial key. */
public record Atlas(int seed,int tier,int rows,List<Node> nodes) {
    public record Node(int index,int row,int x,int z,int room,Branch role,List<Integer> exits) {}
    public Node node(int index){return nodes.get(index);}
    public static final int STRIDE=224, EXPEDITION=2048;
    private static final Branch[] SERVICES={Branch.CAMP,Branch.FORGE,Branch.SHOP,Branch.WELL,
            Branch.ARCHIVE,Branch.BARGAIN,Branch.STORM,Branch.HUNT};
    // Both integrated server and client use this bounded cache. No world reference.
    private static final Map<Long,Atlas> CACHE=new LinkedHashMap<>();
    public static synchronized Atlas generate(int seed,int tier){
        if(tier<0||tier>=Arena.TIERS)throw new IllegalArgumentException("tier "+tier);
        long k=((long)seed<<4)|tier;
        var old=CACHE.get(k);
        if(old!=null)return old;
        Atlas plan=Moon.series(seed)?Moon.build(seed,tier):tier==Moon.TIER&&seed<0?Moon.build(seed):build(seed,tier);
        if(CACHE.size()>=24)CACHE.remove(CACHE.keySet().iterator().next());
        CACHE.put(k,plan);
        return plan;
    }
    private static Atlas build(int seed,int tier){
        Random rng=new Random(((long)seed*0x632be59bd9b4e019L)^(0x9e3779b97f4a7c15L*(tier+1)));
        int rows=4+rng.nextInt(2);
        int[] count=new int[rows],start=new int[rows+1],z=new int[rows];
        count[0]=count[rows-1]=1;
        count[1]=2+rng.nextInt(2);
        count[rows-2]=2+rng.nextInt(2);
        if(rows==5)count[2]=1+rng.nextInt(3);
        z[0]=-STRIDE*tier;
        for(int r=0;r<rows;r++){
            start[r+1]=start[r]+count[r];
            if(r>0)z[r]=z[r-1]-42-rng.nextInt(5);
        }
        int size=start[rows];
        int[] xs=new int[size];
        var out=new ArrayList<List<Integer>>();
        for(int i=0;i<size;i++)out.add(new ArrayList<>());
        for(int r=0;r<rows;r++){
            int c=count[r],i=start[r];
            int drift=rng.nextInt(7)-3;
            if(c==1)xs[i]=r==0&&tier==0?0:drift;
            if(c==2){xs[i]=drift-16-rng.nextInt(4);xs[i+1]=drift+16+rng.nextInt(4);}
            if(c==3){xs[i]=drift-32-rng.nextInt(5);xs[i+1]=drift;xs[i+2]=drift+32+rng.nextInt(5);}
        }
        // Sweep the two ordered rows together. Horizontal/vertical steps split or
        // merge, diagonal steps keep lanes separate. No disconnected or crossing edges.
        for(int r=0;r<rows-1;r++){
            int i=start[r],j=start[r+1],last=start[r+1]-1,end=start[r+2]-1;
            while(true){
                out.get(i).add(j);
                if(i==last&&j==end)break;
                if(i==last){j++;continue;}
                if(j==end){i++;continue;}
                boolean right=abs(xs[i]-xs[j+1])<=42,left=abs(xs[i+1]-xs[j])<=42;
                boolean diagonal=abs(xs[i+1]-xs[j+1])<=42;
                if(diagonal&&(!left&&!right||rng.nextInt(4)==0 && (count[r]!=2||count[r+1]!=2))){i++;j++;}
                else if(right&&(!left||rng.nextBoolean()))j++;
                else i++;
            }
        }
        // Each row has distinct roles. No duplicate hunt in the same floor.
        var pool=new ArrayList<>(Arrays.asList(SERVICES));
        Collections.shuffle(pool,rng);
        if(size-2<SERVICES.length&&!pool.subList(0,size-2).contains(Branch.HUNT))
            Collections.swap(pool,pool.indexOf(Branch.HUNT),rng.nextInt(size-2));
        var list=new ArrayList<Node>(size);
        for(int r=0;r<rows;r++)for(int i=start[r];i<start[r+1];i++){
            Branch role;
            if(r==0)role=Branch.HALL;
            else if(r==rows-1)role=Branch.BOSS;
            else if(i<=pool.size())role=pool.get(i-1);
            else do{role=pool.get(rng.nextInt(5));}while(role==Branch.HUNT);
            int template=tier*3+(r==0?0:r==rows-1?2:1);
            list.add(new Node(i,r,xs[i],z[r],template,role,List.copyOf(out.get(i))));
        }
        return new Atlas(seed,tier,rows,List.copyOf(list));
    }
}
