package io.embercrypt;

import java.util.ArrayList;
import java.util.List;
import static io.embercrypt.Arena.*;
import static java.lang.Math.*;

/** All heights are in half blocks. One solid deck per X/Z column, with no ambiguous overpasses. */
final class Terraces {
    private Terraces(){}
    // This masonry only occurs UNDER a raised full deck. It lets the live probe distinguish
    // a safe terrace from a wall, a barrel, or a chest, also in mixed old/new saves.
    static final String RISER="chiseled_stone_bricks";
    static final String[] SLABS={"smooth_sandstone_slab","dark_prismarine_slab","polished_blackstone_slab",
        "smooth_quartz_slab","polished_blackstone_brick_slab","prismarine_brick_slab",
        "cut_red_sandstone_slab","purpur_slab"};
    private static int ring(int x,int z){return max(abs(x),abs(z));}
    private static int slope(int x,int z,int cx,int cz,int high,int radius){
        return max(0,high-max(0,ring(x-cx,z-cz)-radius));
    }

    /** Alternating focal points keep the central inlay either flush or on a single plinth.
     * Capping by the distance to the flat pads gives a continuous staircase to every exit. */
    static int grade(int i,int x,int z){
        int t=i/3,s=i%3,a=abs(x),b=abs(z),r=max(a,b);
        // Fixed door thresholds, chest, arrival and rescue pad. Keep a 3x3 service inlay.
        int flat=min(ring(x,z-5),ring(x+3,z-5));
        flat=min(flat,9-b);
        if(s!=1)flat=min(flat,ring(a-9,max(0,abs(z-(s==0?-4:4))-2)));
        int raised;
        if(s==1){
            // A low shop floor with elevated side balconies; alternating wings have a dais.
            raised=max(0,a-2);
            if(t%2==0)raised=max(raised,max(0,min(2,4-r)));
        }else{
            // Two tiers of stone at the sides or above the rear dais. No steps on artwork.
            int dais=max(0,min(2,4-r));
            int east=max(0,x-2),west=max(0,-x-2),north=max(0,-z-2);
            raised=switch(t){
                case 0 -> max(dais,max(slope(x,z,6,-4,4,0),slope(x,z,-6,-4,4,0)));
                case 1 -> max(0,a-2);                               // rift between high shoulders
                case 2 -> max(north,max(0,a-3));                   // recessed crucible
                case 3 -> max(dais,max(west,north));                // moon stair
                case 4 -> max(dais,clampRise(1-z));                 // throne
                case 5 -> max(0,min(a-1,abs(z-1)+1)-1);           // canal and lateral quays
                case 6 -> max(dais,max(0,a-3));                     // stepped terraces
                default -> max(east,max(west,north));              // split high rim
            };
            if(s==2)raised=max(raised,max(0,-z-2));
        }
        int sacred=s==1?1:2;
        // Bound by the distance from the perimeter of the central art.
        int centre=(s==1?t%2==0:t==0||t==3||t==4||t==6)?2:0;
        int delta=max(0,r-sacred);
        raised=max(centre-delta,min(centre+delta,raised));
        return max(0,min(4,min(flat,raised)));
    }
    private static int clampRise(int n){return max(0,min(4,n));}

    static List<Column> room(List<Column> ground,int id,int dir){
        var result=new ArrayList<Column>(ground.size());
        for(Column c:ground)result.add(raise(c,grade(id,c.x()-dir*ISLE,c.z()-center(id)),id/3));
        return List.copyOf(result);
    }
    static List<Column> bridge(List<Column> ground,int from){
        var result=new ArrayList<Column>(ground.size());
        for(Column c:ground)result.add(raise(c,Spans.halfSteps(from,c.x(),c.z()),from/3));
        return List.copyOf(result);
    }
    private static Column raise(Column c,int h,int tier){
        if(h<0||h>4)throw new IllegalArgumentException("Height outside vault grade "+h);
        if(h==0)return c;
        // Move blocked columns as a whole. Never turn a parapet into a low, climbable step.
        if(!c.walkable())h=(h+1)&~1;
        int full=h/2;
        var blocks=new ArrayList<Cell>(c.blocks().size()+full+1);
        blocks.add(c.blocks().get(0));
        blocks.add(new Cell(c.x(),Y+full,c.z(),c.top().block()));
        for(int dy=0;dy<full;dy++)blocks.add(new Cell(c.x(),Y+dy,c.z(),RISER));
        if((h&1)!=0)blocks.add(new Cell(c.x(),Y+full+1,c.z(),SLABS[tier]));
        for(int j=2;j<c.blocks().size();j++){
            Cell b=c.blocks().get(j);
            blocks.add(b.y()<=Y?b:new Cell(c.x(),b.y()+(h+1)/2,c.z(),b.block()));
        }
        return new Column(c.x(),c.z(),List.copyOf(blocks));
    }
}
