package io.embercrypt;

import java.util.*;
import io.embercrypt.Navigation.Point;
import static java.lang.Math.*;

/** Physical sites and current travel graph. A signed seed distinguishes a newly
 * generated city from a pre-0.20 third floor with the same expedition seed.
 * Legacy expedition seeds are strictly positive; all other tiers keep them. */
public final class Moon {
    private Moon(){}
    public static final int TIER=2, SOUTH=0,WALK_W=1,WEST=2,MARKET=3,EAST=4,WALK_E=5,BOSS=6;
    private static final String[] NAMES={"南码头","西廊","西水闸","北市","东水闸","东廊","湖心王庭"};
    private static final int FIRST_EAST=1<<16;
    public static int seed(int raw){return -max(1,abs(raw));}
    // Dedicated seed range for the eight-floor water campaign. The old city
    // only existed at tier two and used the original negative expedition seed.
    public static boolean series(int seed){return (seed>>>16)==0x82ed;}
    public static boolean city(Atlas a){return a!=null&&(series(a.seed())||a.tier()==TIER&&a.seed()<0);}
    public static String name(int node){return node>=0&&node<=BOSS?NAMES[node]:"沉月水城";}
    public static boolean gate(int n){return n==WEST||n==EAST;}
    public static boolean cleared(int visited,int n){return n>=0&&n<=BOSS&&(visited&(1<<(8+n)))!=0;}
    public static int gates(int visited){return (cleared(visited,WEST)?1:0)+(cleared(visited,EAST)?1:0);}
    public static int first(int visited){
        if(!cleared(visited,WEST))return cleared(visited,EAST)?EAST:-1;
        return cleared(visited,EAST)&&(visited&FIRST_EAST)!=0?EAST:WEST;
    }
    /** Low 7 bits are discoveries, bits 8..14 are completed encounters. */
    public static int mark(int visited,int n){
        if(n<0||n>BOSS)throw new IllegalArgumentException("site");
        if(gate(n)&&gates(visited)==0)
            visited=n==EAST?visited|FIRST_EAST:visited&~FIRST_EAST;
        return visited|(1<<n)|(1<<(n+8));
    }
    static Atlas build(int seed){return build(seed,TIER);}
    static Atlas build(int seed,int tier){
        Random r=new Random(0x4d4f4f4eL*seed+(series(seed)?tier*99371L:0));
        int z=-Atlas.STRIDE*tier-36,west=35+r.nextInt(4),east=35+r.nextInt(4);
        int[] xx={0,-west,-west,r.nextInt(7)-3,east,east,0};
        int[] zz={z+36,z+26+r.nextInt(3),z,z-33-r.nextInt(3),z,z+26+r.nextInt(3),z};
        Branch[] roles={Branch.HALL,Branch.WELL,Branch.HUNT,Branch.SHOP,Branch.HUNT,Branch.WELL,Branch.BOSS};
        List<List<Integer>> adj=List.of(List.of(WALK_W,WALK_E),List.of(WEST,SOUTH),List.of(MARKET,BOSS,WALK_W),
            List.of(WEST,EAST),List.of(WALK_E,BOSS,MARKET),List.of(EAST,SOUTH),List.of(WEST,EAST));
        List<Atlas.Node> sites=new ArrayList<>();
        for(int n=0;n<=BOSS;n++)sites.add(new Atlas.Node(n,n,xx[n],zz[n],tier*3+(n==SOUTH?0:n==BOSS?2:1),roles[n],adj.get(n)));
        return new Atlas(seed,tier,7,List.copyOf(sites));
    }
    private static boolean open(int a,int b,int seen){
        if(a==BOSS||b==BOSS)return cleared(seen,a==BOSS?b:a);
        if(a==MARKET||b==MARKET)return gates(seen)>0;
        return true;
    }
    public static List<Integer> exits(Atlas map,int from,int seen){
        if(!city(map)||from<0||from>=BOSS)return List.of();
        List<Integer> list=new ArrayList<>(3);
        for(int to:map.node(from).exits())if(open(from,to,seen))list.add(to);
        return List.copyOf(list);
    }
    public static boolean within(Atlas.Node n,double px,double pz){
        return abs(px-n.x())<=6.8&&abs(pz-n.z())<=6.8;
    }
    /** Sampled in atlas coordinates, including both endpoints. Used both by
     * construction and steering. Reverse travel visits *the same* waypoints. */
    public static List<Point> way(Atlas map,int from,int to){
        if(!city(map)||from<0||from>BOSS||!map.node(from).exits().contains(to))return List.of();
        if(from>to){
            var points=new ArrayList<>(way(map,to,from));
            Collections.reverse(points);return List.copyOf(points);
        }
        var a=map.node(from);var b=map.node(to);
        var points=new ArrayList<Point>();
        points.add(at(a.x(),a.z()));
        if(from==SOUTH){
            int sign=to==WALK_W?-1:1;
            points.add(at(13*sign,a.z()));
            points.add(at(25*sign,b.z()));
        }else if(to==MARKET||from==MARKET){
            var gate=from==MARKET?b:a;
            var market=map.node(MARKET);
            int sign=gate.x()<0?-1:1;
            var inner=List.of(at(gate.x(),gate.z()-14),at(24*sign,market.z()+5),at(14*sign,market.z()));
            if(from==MARKET)for(int i=inner.size()-1;i>=0;i--)points.add(inner.get(i));
            else points.addAll(inner);
        }else if(to==BOSS){
            points.add(at(a.x()/2,a.z()));
        }
        points.add(at(b.x(),b.z()));
        return List.copyOf(points);
    }
    private static Point at(int x,int z){return new Point(x+.5,z+.5);}
    /** Dijkstra over the dry roads. Unresolved guard posts can be the
     * destination, never a shortcut to a different node. */
    public static List<Integer> route(Atlas a,int from,int target,int seen){
        if(!city(a)||from<0||from>BOSS||target<0||target>BOSS)return List.of();
        if(from==target)return List.of(from);
        if(from==BOSS)return List.of();
        if(a.node(from).exits().contains(target)&&open(from,target,seen))return List.of(from,target);
        int[] prev=new int[7];Arrays.fill(prev,-1);
        double[] cost=new double[7];Arrays.fill(cost,Double.POSITIVE_INFINITY);
        boolean[] done=new boolean[7];cost[from]=0;
        for(int i=0;i<7;i++){
            int cur=-1;
            for(int n=0;n<7;n++)if(!done[n]&&Double.isFinite(cost[n])&&(cur<0||cost[n]<cost[cur]))cur=n;
            if(cur<0||cur==target)break;
            done[cur]=true;
            if(cur!=from&&(cur==BOSS||gate(cur)&&!cleared(seen,cur)))continue;
            for(int v:exits(a,cur,seen)){
                if(done[v])continue;
                double d=cost[cur];
                var path=way(a,cur,v);
                for(int j=1;j<path.size();j++)d+=path.get(j-1).distance(path.get(j));
                if(d<cost[v]){cost[v]=d;prev[v]=cur;}
            }
        }
        if(prev[target]<0)return List.of();
        List<Integer> path=new ArrayList<>();
        for(int n=target;n>=0;n=prev[n])path.add(n);
        Collections.reverse(path);return List.copyOf(path);
    }
}
