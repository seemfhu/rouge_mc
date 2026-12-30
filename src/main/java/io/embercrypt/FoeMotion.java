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

    void tick(ServerLevel level, Journey run, Mob mob, ServerPlayer target,
              double speed, double stop, boolean wide) {
        if (!mob.m_6084_() || run.pending() || run.phase()!=Journey.Phase.COMBAT) return;
        mob.m_20334_(0,0,0);
        Court court = new Court(level,run,wide);
        Point at = new Point(mob.m_20185_(),mob.m_20189_());
        if (!court.inside(at) || !court.clear(at,at) || abs(mob.m_20186_()-court.y)>.45) {
            // A knockback or a foreign teleport must not strand a required kill in the void.
            Point pad = lastSafe;
            if (pad==null || !court.inside(pad) || !court.clear(pad,pad)) pad=court.landing();
            if (pad!=null) mob.m_6034_(pad.x(),court.y,pad.z());
            reset();
            return;
        }
        lastSafe=at;
        if (mob.m_20186_()!=court.y) mob.m_6034_(at.x(),court.y,at.z());
        if (target==null || target.m_284548_()!=level || !target.m_6084_() || target.m_5833_()
                || abs(target.m_20186_()-court.y)>3 || !Double.isFinite(speed) || speed<=0) {
            reset();
            return;
        }
        Point player = new Point(target.m_20185_(),target.m_20189_());
        if (!court.inside(player) || at.distance(player)<=stop && mob.m_142582_(target)) {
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
        if (d>2 || !court.clear(at,to)) {
            // A displaced start may no longer line up with the next tile centre.
            reset();
            Point middle=at.tile().center();
            if (!middle.equals(at) && court.clear(at,middle)) {
                path.add(middle);
                goal=player.tile();
                replan=6;
            }
            return;
        }
        if (d<=stride) path.removeFirst();
        mob.m_6034_(to.x(),court.y,to.z());
        lastSafe=to;
    }

    private void reset() {
        path.clear();
        replan=0;
        goal=null;
    }

    /** Short-lived view used for one tick. Only path searches allocate a cell cache. */
    private static final class Court implements Grid {
        private static final int EDGE=9, SIZE=2*EDGE+1;
        private final ServerLevel level;
        private final int x,y,z;
        private final double radius;
        private byte[] cells;

        Court(ServerLevel level, Journey run, boolean wide) {
            this.level=level;
            x=run.x(); y=Arena.height(run.id())+1; z=run.origin+Arena.center(run.id());
            radius=wide?.99:.37; // Ravager width 1.95, wither skeleton width 0.7.
        }

        boolean inside(Point p) {
            return abs(p.x()-x-.5)<EDGE+.5 && abs(p.z()-z-.5)<EDGE+.5;
        }

        Point landing() {
            for (int dz : new int[]{-2,0,-4,2}) {
                Point pad=new Point(x+.5,z+dz+.5);
                if (clear(pad,pad)) return pad;
            }
            return null;
        }

        boolean clear(Point from,Point to) {
            int x0=(int)floor(min(from.x(),to.x())-radius), x1=(int)floor(max(from.x(),to.x())+radius);
            int z0=(int)floor(min(from.z(),to.z())-radius), z1=(int)floor(max(from.z(),to.z())+radius);
            for (int i=x0;i<=x1;i++) for (int j=z0;j<=z1;j++) if (!open(i,j)) return false;
            return true;
        }

        private boolean open(int i,int j) {
            if (abs(i-x)>EDGE || abs(j-z)>EDGE) return false;
            int index=(i-x+EDGE)*SIZE+j-z+EDGE;
            if (cells!=null && cells[index]!=0) return cells[index]>0;
            boolean valid=!level.m_8055_(new BlockPos(i,y-1,j)).m_60795_();
            for (int h=0;h<3 && valid;h++) valid=level.m_8055_(new BlockPos(i,y+h,j)).m_60795_();
            if (cells!=null) cells[index]=(byte)(valid ? 1 : -1);
            return valid;
        }

        @Override public Surface at(Tile tile) {
            Point p=tile.center();
            return !inside(p) ? VOID : clear(p,p) ? FLOOR : BLOCKED;
        }

        List<Point> route(Point start,Point target) {
            cells=new byte[SIZE*SIZE];
            if (at(target.tile())==FLOOR) {
                var direct=Navigation.route(start,target.tile().center(),this);
                if (!direct.isEmpty()) return direct;
            }
            // Some corners fit a player but not a ravager. Select the closest tile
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
                    if (seen.add(a) && at(a)==FLOOR) queue.add(a);
                    if (seen.add(b) && at(b)==FLOOR) queue.add(b);
                }
            }
            // A wide body can close the final fraction of a tile without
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

        // Prefer an unobstructed firing lane when choosing an approach, but only
        // the game's actual line of sight can stop pursuit or authorize an attack.
        private boolean openLine(Point p,Point target) {
            int n=(int)ceil(p.distance(target)*3);
            for (int i=1;i<n;i++) {
                int tx=(int)floor(p.x()+(target.x()-p.x())*i/n);
                int tz=(int)floor(p.z()+(target.z()-p.z())*i/n);
                if (!open(tx,tz)) return false;
            }
            return true;
        }
    }
}
