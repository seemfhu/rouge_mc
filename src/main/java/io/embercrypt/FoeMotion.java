package io.embercrypt;

import io.embercrypt.Navigation.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import java.util.*;
import static io.embercrypt.Navigation.Surface.*;
import static java.lang.Math.*;

/** One NoAI combatant. Retain only waypoints and coordinates, never a world or a target. */
final class FoeMotion {
    private final Deque<Point> path = new ArrayDeque<>();
    private Point lastSafe;
    private Tile goal;
    private int replan;

    // The ravager covers neighbouring tiles. Place its feet on the highest support,
    // not on the centre column alone. Older flat rooms use the same physical probe.
    static double spawnY(ServerLevel level,int room,int x,int z,boolean wide) {
        int deck=Arena.height(room),radius=wide?1:0;
        double rise=0;
        for(int i=x-radius;i<=x+radius;i++)for(int j=z-radius;j<=z+radius;j++)
            rise=max(rise,Ground.read(level,i,deck,j).rise());
        return deck+1+rise;
    }

    void tick(ServerLevel level, Journey run, Mob mob, ServerPlayer target,
              double speed, double stop, boolean wide) {
        tick(level,run,mob,target,speed,stop,wide,0);
    }

    void tick(ServerLevel level, Journey run, Mob mob, ServerPlayer target,
              double speed, double stop, boolean wide, int strafe) {
        if (!mob.m_6084_() || run.pending() || run.phase()!=Journey.Phase.COMBAT) return;
        mob.m_20334_(0,0,0);
        Court court = new Court(level,run,wide);
        Point at = new Point(mob.m_20185_(),mob.m_20189_());
        Surface base=court.support(at,at);
        double feet=court.y+base.rise();
        if (!base.walkable() || abs(mob.m_20186_()-feet)>.45) {
            // A knockback or a foreign teleport must not strand a required kill in the void.
            Point pad = lastSafe;
            if (pad==null || !court.inside(pad) || !court.clear(pad,pad)) pad=court.landing();
            if (pad!=null) mob.m_6034_(pad.x(),court.y+court.support(pad,pad).rise(),pad.z());
            reset();
            return;
        }
        lastSafe=at;
        if (mob.m_20186_()!=feet) mob.m_6034_(at.x(),feet,at.z());
        if (target==null || target.m_284548_()!=level || !target.m_6084_() || target.m_5833_()
                || !Encounter.inCourt(run,target) || !Double.isFinite(speed) || speed<=0) {
            reset();
            return;
        }
        Point player = new Point(target.m_20185_(),target.m_20189_());
        if (strafe!=0 && court.inside(player) && at.distance(player)<=stop && mob.m_142582_(target)) {
            reset();
            double d=at.distance(player);
            if(d<.001)return;
            double dx=(at.x()-player.x())/d,dz=(at.z()-player.z())/d;
            // Step away diagonally. Try the other shoulder once before conceding a corner.
            for(int sign:new int[]{strafe,-strafe}){
                Point to=new Point(at.x()+speed*(.6*dx-.8*sign*dz),at.z()+speed*(.6*dz+.8*sign*dx));
                Surface end=court.support(to,to);
                if(base.joins(end)&&court.clear(at,to)){
                    mob.m_6034_(to.x(),court.y+end.rise(),to.z());
                    lastSafe=to;
                    break;
                }
            }
            return;
        }
        if (at.distance(player)<=stop && mob.m_142582_(target)) {
            reset();
            return;
        }
        // Refresh a moving target at most once per six ticks. An unchanged route stays
        // valid indefinitely unless its next swept footprint becomes obstructed.
        if (replan>0) replan--;
        if (replan==0 && (path.isEmpty() || !player.tile().equals(goal))) {
            goal=player.tile();
            replan=6;
            path.clear();
            path.addAll(court.route(at,player));
        }
        if (path.isEmpty()) return;
        Point next=path.peekFirst();
        double d=at.distance(next), stride=min(.4,speed);
        Point to=d<=stride ? next : new Point(at.x()+(next.x()-at.x())*stride/d,
                                              at.z()+(next.z()-at.z())*stride/d);
        Surface end=court.support(to,to);
        if (d>2 || !base.joins(end) || !court.clear(at,to)) {
            // A displaced start may no longer line up with the next tile centre.
            reset();
            Point middle=wide?new Point(rint(at.x()*2)/2,rint(at.z()*2)/2):at.tile().center();
            if (!middle.equals(at) && court.clear(at,middle)) {
                path.add(middle);
                goal=player.tile();
                replan=6;
            }
            return;
        }
        if (d<=stride) path.removeFirst();
        mob.m_6034_(to.x(),court.y+end.rise(),to.z());
        lastSafe=to;
    }

    private void reset() {
        path.clear();
        replan=0;
        goal=null;
    }

    /** Short-lived cache for one tick. A changed wall or landing is visible on the next step. */
    private static final class Court implements Grid {
        private static final int RX=13,RZ=9,SIZE=2*RZ+1;
        private final ServerLevel level;
        private final int x,y,z,room;
        private final boolean city;
        private final double radius;
        // Zero is unread, -1 is blocked. Otherwise cache the lowest and highest
        // safe foot elevation in half-blocks for each column of a broad body.
        private final byte[] cells=new byte[(2*RX+1)*SIZE];

        Court(ServerLevel level, Journey run, boolean wide) {
            this.level=level;room=run.id();city=Moon.city(run.atlas());
            x=run.x(); y=Arena.height(run.id())+1; z=run.origin+run.z();
            radius=wide?.99:.37; // Ravager width 1.95, wither skeleton width 0.7.
        }

        boolean inside(Point p) {
            return Encounter.onDeck(room,city,p.x()-x-.5,p.z()-z-.5);
        }

        Point landing() {
            for (int dz : new int[]{-2,0,-4,2}) {
                Point pad=new Point(x+.5,z+dz+.5);
                if (clear(pad,pad)) return pad;
            }
            return null;
        }

        boolean clear(Point from,Point to) {
            return support(from,to).walkable();
        }

        // Test every column swept by the bounding box. Even a wide foe may stand on a
        // step only if the highest support leaves sufficient clearance on both sides.
        Surface support(Point from,Point to) {
            if (!inside(from)||!inside(to)) return VOID;
            int x0=(int)floor(min(from.x(),to.x())-radius), x1=(int)floor(max(from.x(),to.x())+radius);
            int z0=(int)floor(min(from.z(),to.z())-radius), z1=(int)floor(max(from.z(),to.z())+radius);
            int low=0,high=4;
            for (int i=x0;i<=x1;i++) for (int j=z0;j<=z1;j++) {
                int cell=column(i,j);
                if(cell<0)return BLOCKED;
                low=max(low,(cell&7)-1);
                high=min(high,cell>>3);
                if(low>high)return BLOCKED;
            }
            return Surface.level(low);
        }

        private int column(int i,int j) {
            if (abs(i-x)>RX || abs(j-z)>RZ || !Arena.inCourt(room,i-x,j-z)) return -1;
            int index=(i-x+RX)*SIZE+j-z+RZ;
            if(cells[index]!=0)return cells[index];
            Surface floor=Ground.read(level,i,y-1,j);
            if(!floor.walkable())return cells[index]=-1;
            // Ground already checks two blocks above the floor. Tallest foe is a
            // wither skeleton (2.4 blocks), so also check up to the maximum step.
            int limit=4;
            for(int h=2+(floor.steps+1)/2;h<=4;h++) {
                if(!level.m_8055_(new BlockPos(i,y+h,j)).m_60795_()) {
                    limit=2*h-5;
                    break;
                }
            }
            return cells[index]=(byte)(limit<floor.steps?-1:(limit<<3)|(floor.steps+1));
        }

        @Override public Surface at(Tile tile) {
            Point p=tile.center();
            return support(p,p);
        }

        List<Point> route(Point start,Point target) {
            if (at(target.tile()).walkable()) {
                var direct=Navigation.route(start,target.tile().center(),this);
                if (!direct.isEmpty()) return direct;
            }
            if(radius>.5)return wideRoute(start,target);
            // Some corners admit a player but lack headroom for a tall foe. Find the closest tile
            // reachable from this side of the wall, then use the usual diagonal A*.
            Tile best=start.tile();
            double cost=Double.POSITIVE_INFINITY;
            Set<Tile> seen=new HashSet<>();
            Deque<Tile> queue=new ArrayDeque<>();
            queue.add(best);
            seen.add(best);
            while (!queue.isEmpty()) {
                Tile t=queue.removeFirst();
                Point p=t.center();
                double d=p.distance(target);
                if (d<cost && clear(p,p)) {
                    if (!openLine(p,target)) d+=SIZE*2;
                    if (d<cost) {
                        best=t;
                        cost=d;
                    }
                }
                for (int n=-1;n<=1;n+=2) {
                    Tile a=t.step(n,0), b=t.step(0,n);
                    if (!seen.contains(a) && Navigation.permitted(t,a,this)) {seen.add(a);queue.add(a);}
                    if (!seen.contains(b) && Navigation.permitted(t,b,this)) {seen.add(b);queue.add(b);}
                }
            }
            // A guard can close the final fraction of a tile without
            // occupying the inaccessible neighbouring cell.
            Point centre=best.center();
            Point edge=new Point(centre.x()+max(-.46,min(.46,target.x()-centre.x())),
                                 centre.z()+max(-.46,min(.46,target.z()-centre.z())));
            if (!clear(centre,edge) || !openLine(edge,target)) edge=centre;
            if (best.equals(start.tile())) return start.distance(edge)<.01 ? List.of() : List.of(edge);
            List<Point> approach=Navigation.route(start,centre,this);
            if (edge.equals(centre) || approach.isEmpty()) return approach;
            var result=new ArrayList<>(approach);
            result.add(edge);
            return result;
        }

        // A ravager fits in a two-block opening only when centred between
        // columns. Search half-block waypoints if tile-centre A* cannot follow.
        // The final approach favours a firing lane over stopping behind cover.
        List<Point> wideRoute(Point start,Point target) {
            Point origin=new Point(rint(start.x()*2)/2,rint(start.z()*2)/2);
            if(!clear(start,origin))return List.of();
            Map<Point,Point> prev=new HashMap<>();
            ArrayDeque<Point> queue=new ArrayDeque<>();
            prev.put(origin,null);
            queue.add(origin);
            Point best=origin;
            double cost=Double.POSITIVE_INFINITY;
            while(!queue.isEmpty()){
                Point p=queue.removeFirst();
                Surface base=support(p,p);
                double d=p.distance(target);
                if(d<cost) {
                    if(!openLine(p,target))d+=SIZE*2;
                    if(d<cost){best=p;cost=d;}
                    if(cost<=1)break;
                }
                for(int i=0;i<4;i++){
                    double step=(i&1)==0?.5:-.5;
                    Point next=i<2?new Point(p.x()+step,p.z()):new Point(p.x(),p.z()+step);
                    if(prev.containsKey(next)||!base.joins(support(next,next))||!clear(p,next))continue;
                    prev.put(next,p);queue.add(next);
                }
            }
            LinkedList<Point> route=new LinkedList<>();
            for(Point p=best;p!=null;p=prev.get(p))if(!p.equals(start))route.addFirst(p);
            return route;
        }

        // Prefer an unobstructed firing lane when choosing an approach, but only
        // the game's actual line of sight can stop pursuit or authorize an attack.
        private boolean openLine(Point p,Point target) {
            int n=(int)ceil(p.distance(target)*8);
            double a=support(p,p).rise();
            double b=Ground.read(level,target.tile().x(),y-1,target.tile().z()).rise();
            for (int i=1;i<n;i++) {
                int tx=(int)floor(p.x()+(target.x()-p.x())*i/n);
                int tz=(int)floor(p.z()+(target.z()-p.z())*i/n);
                int ty=(int)floor(y+1.6+a+(b-a)*i/n);
                if (!level.m_8055_(new BlockPos(tx,ty,tz)).m_60795_()) return false;
            }
            return true;
        }
    }
}
