package io.embercrypt;

import java.util.*;

/** Per-floor points in the same coordinates as Atlas.Node. Only the final Z
 * coordinate needs the expedition's origin. Geometry and rolls never depend
 * on frame time, party size, whether the UI is open, or the visiting player. */
public final class MarketPlan {
    private MarketPlan() {}

    public record Site(String id, int x, int z, int u, int v, int node) {
        public int bit() { return 1 << (id.charAt(1) - 'a'); }
        public boolean chest() {
            return switch (id) {
                case "2d","2e","2f","2g","2h","3d","3e","3f","3g","4h","4i" -> true;
                default -> false;
            };
        }
    }

    private static final Map<Atlas,List<Site>> CACHE = new WeakHashMap<>();

    public static int level(Atlas a) { return Arena.height(a.tier()*3) + 1; }
    public static synchronized List<Site> sites(Atlas a) {
        if (a == null || !Moon.expedition(a.seed()) || a.tier()<1 || a.tier()>4) return List.of();
        return CACHE.computeIfAbsent(a, MarketPlan::build);
    }

    // A venue has an anchor node and a potentially different access condition.
    // Roadside items can be reached without entering the nearest combat area.
    private record Pin(String id, int anchor, int dx, int dz, int du, int dv, int gate) {}
    private static final List<Pin> DYKE = List.of(
        new Pin("2a",5,-5,-13, 1,0,5), new Pin("2b",2,-3,42,0,-1,2),
        new Pin("2c",3,-2,-21,1,0,-1),
        new Pin("2d",5,-2,15,1,0,-1), new Pin("2e",4,-6,-19,1,0,4),
        new Pin("2f",3,2,-40,-1,0,-1), new Pin("2g",3,6,3,-1,0,3),
        new Pin("2h",5,-2,-40,1,0,-1), new Pin("2i",2,2,41,0,1,2),
        new Pin("2j",6,3,-39,1,0,6), new Pin("2k",5,5,-13,1,0,5));
    private static final List<Pin> FLEET = List.of(
        new Pin("3a",2,-6,-5,1,0,2), new Pin("3b",3,-6,3,1,0,3),
        new Pin("3c",5,6,4,-1,0,5),
        new Pin("3d",0,-6,-6,1,0,0), new Pin("3e",1,-6,-4,1,0,1),
        new Pin("3f",4,6,-6,-1,0,4), new Pin("3g",6,6,-6,-1,0,6),
        new Pin("3h",3,6,-5,-1,0,3), new Pin("3i",6,-5,-1,1,0,6),
        new Pin("3j",4,-7,-3,1,0,4));
    private static final List<Pin> CITY = List.of(
        new Pin("4a",3,-7,8,1,0,3), // One inscription table for the entire pool.
        new Pin("4c",3,-4,-2,0,1,3), new Pin("4d",3,5,-2,0,1,3),
        new Pin("4e",3,-13,-3,0,1,3), new Pin("4f",3,13,-2,0,1,3),
        new Pin("4g",3,0,7,0,-1,3),
        new Pin("4h",1,-3,-1,1,0,-1), new Pin("4i",5,-3,1,1,0,-1));
    private static final List<Pin> STORM = List.of(new Pin("5a",0,-5,-3,1,0,-1));

    /** One draw per role, never a separate per-player roll. */
    static int roll(int seed, int tier) {
        var r=new SplittableRandom((seed & 0xffffffffL) ^ 0x4d41524b45540000L ^ (long)tier<<36);
        if (tier==1 || tier==2) {
            int visitor=r.nextInt(4); // A / B / C / no visitor, equally likely.
            int fixed=tier==1 ? 0b11110000000 : 0b1110000000;
            return fixed | (visitor==3 ? 0 : 1<<visitor) | 1<<(3+r.nextInt(2)) | 1<<(5+r.nextInt(2));
        }
        if (tier==3) {
            int fixed=0b1001101; // a, c, d, g
            return fixed | (r.nextInt(4)<<4) | 1<<(7+r.nextInt(2));
        }
        return tier==4 && r.nextInt(100)<35 ? 1 : 0;
    }

    private static List<Site> build(Atlas a) {
        int mask=roll(a.seed(),a.tier());
        if (mask==0) return List.of();
        return place(a, MoonCity.build(a), mask);
    }

    // The test harness can check every candidate against the same geometry
    // even when no shrine or trader was rolled.
    static List<Site> place(Atlas a, List<Arena.Cell> cells, int mask) {
        List<Pin> anchors=switch (a.tier()) {
            case 1 -> DYKE;
            case 2 -> FLEET;
            case 3 -> CITY;
            case 4 -> STORM;
            default -> List.of();
        };
        int base=a.tier()<3 ? Expedition.center(a) : a.node(Moon.BOSS).z();
        int sign=a.tier()==1 ? Integer.signum(a.node(3).x()) : 1;
        Surface ground=new Surface(cells,base);
        ground.connect(a.node(0).x(),a.node(0).z()-base);
        // The raised barrier can split the northern market from the south.
        // Access is still enforced by the visit mask on the server.
        if (a.tier()==3) ground.connect(a.node(3).x(),a.node(3).z()-base);
        var result=new ArrayList<Site>();
        for (Pin p:anchors) {
            if ((mask & (1 << (p.id.charAt(1)-'a')))==0) continue;
            var n=a.node(p.anchor);
            // The straight dyke's corners stay at their fixed Z offsets.
            int z=p.dz+(a.tier()==1 && !p.id.equals("2g") ? 0 : n.z()-base);
            Site spot=ground.pick(p,n.x()+sign*p.dx,z,sign,base);
            if (spot!=null) result.add(spot);
        }
        return List.copyOf(result);
    }

    /** Discard this temporary mesh after selecting the small list of sites. */
    private static final class Surface {
        static final int M=64, W=M*2+1;
        static final int[] DX={1,0,-1,0}, DZ={0,1,0,-1};
        static final double SLOPE=Math.sqrt(2)*Math.tan(Math.toRadians(38));
        final int[] voxels=new int[W*W];
        final boolean[] walk=new boolean[W*W];
        static int at(int x,int z) { return x+M+(z+M)*W; }
        static boolean inside(int x,int z) { return Math.abs(x)<M && Math.abs(z)<M; }

        Surface(List<Arena.Cell> cells,int base) {
            for (var c:cells) {
                int x=c.x(), z=c.z()-base, h=c.y()-96;
                if (h<0 || h>30 || !inside(x,z)) continue;
                if (c.block().equals("air") || c.block().equals("water") || c.block().equals("lily_pad")) continue;
                voxels[at(x,z)] |= 1 << h;
            }
        }
        void connect(int x,int z) {
            int seed=at(x,z);
            if (walk[seed] || (voxels[seed]&7)!=1) return;
            int[] queue=new int[walk.length];
            queue[0]=seed;
            walk[seed]=true;
            int count=1;
            for (int i=0;i<count;i++) for(int d=0;d<4;d++) {
                int q=queue[i]+DX[d]+DZ[d]*W;
                if (!walk[q] && (voxels[q]&7)==1) {
                    walk[q]=true;
                    queue[count++]=q;
                }
            }
        }
        // Sample the visible top and the adjacent interaction tile using the
        // same diagonal as the 135°/38° camera, including near-edge occluders.
        boolean visible(int x,int z,double h) {
            for (int i=0;i<=27 && inside(x+i,z+i);i++) {
                int box=voxels[at(x+i,z+i)];
                int lo=(int)(h+Math.max(0,i-.5)*SLOPE);
                int hi=(int)(h+(i+.5)*SLOPE);
                for (int k=lo;k<=hi && k<=30;k++) if ((box & (1<<k))!=0) return false;
            }
            return true;
        }
        Site pick(Pin p,int x0,int z0,int sign,int base) {
            Site best=null;
            int cost=Integer.MAX_VALUE;
            boolean tall=!p.id.equals("4a") && !p.id.equals("4g") && !p.id.equals("2k");
            for (int a=-5;a<=5;a++) for (int b=-5;b<=5;b++) {
                int x=x0+a,z=z0+b;
                int score=10*(a*a+b*b);
                if (score>=cost || !inside(x,z) || !walk[at(x,z)] || !visible(x,z,1.08)) continue;
                for (int d=0;d<4;d++) {
                    int u=x+DX[d],v=z+DZ[d];
                    if (!walk[at(u,v)] || !visible(u,v,1.08)) continue;
                    int s=score+(DX[d]==p.du*sign && DZ[d]==p.dv ? 0 : 3);
                    if (s>=cost) continue;
                    var candidate=new Site(p.id,x,z+base,u,v+base,p.gate);
                    if (tall && !candidate.chest() && !visible(x,z,2.68)) continue;
                    best=candidate;
                    cost=s;
                }
            }
            if (best!=null) {
                walk[at(best.x,best.z-base)]=false;
                walk[at(best.u,best.v-base)]=false;
            }
            return best;
        }
    }
}
