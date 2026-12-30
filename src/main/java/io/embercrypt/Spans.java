package io.embercrypt;

import java.util.ArrayList;
import java.util.List;
import static io.embercrypt.Arena.*;
import static java.lang.Math.*;

/**
 * Broken transverse spans. The centre pier and both treasure islands keep their
 * original coordinates. Each half has an actual 3x3 void between the stumps,
 * flanked by one or two raised 2–3-wide bypasses with capped abutments.
 */
final class Spans {
    private Spans(){}
    // d runs outward from the central hall for either direction of travel.
    private static int distance(int from,int z){
        int step=center(from)-z;
        return from%3==0?step:GAP-step;
    }
    private static boolean work(int a,int d){return a>=2&&a<=10&&d>=10&&d<=22;}

    /** u is distance from the broken midpoint, v is signed distance off the old centreline. */
    private static boolean deck(int from,int x,int d){
        int tier=from/3,a=abs(x),u=abs(a-6),v=d-16,b=abs(v);
        // Three tiles wide at both landings. Keep the ragged stumps, not a hidden floor.
        if(a<2||a>10)return d>=10&&d<=16&&a<=1;
        if(b<=1)return u>=2;
        if(b>5||u==4||u<2&&b<3)return false;
        boolean outward=switch(tier){
            case 0,5,6 -> true;
            case 1,4 -> x<0;
            case 2 -> x>0;
            default -> false;
        };
        if(from%3==1)outward=!outward;
        boolean twin=tier==7||tier==5&&from%3==1;
        if(!twin&&(v>0)!=outward)return false;
        return switch(tier){
            case 0 -> b<=6-u;                              // petal
            case 1 -> b<=min(5,6-u+(a<6?1:0));            // oblique facet
            case 2 -> b<=4;                               // furnace gantry
            case 3 -> b<=6-u&&!(u==0&&b==3);              // crescent
            case 4 -> b<=5&&!(u==1&&b==5);                // crenellated shoulders
            case 5 -> b<=5&&(u!=3||b<=3);                 // twin tide
            case 6 -> b<=4+(a>=4&&a<=8?1:0);              // stepped parapet
            default -> b<=5&&(u<3||b<=3)&&!(u<2&&b==3);  // double orbit
        };
    }
    // Keep the gap visible through the guard rails at both ends.
    private static boolean rim(int from,int x,int d){
        if(abs(abs(x)-6)<2&&abs(d-16)<=1)return false;
        // Close the outside shoulder where an asymmetrical landing meets the old walkway.
        if(abs(x)==10&&abs(d-16)<=3)return true;
        return deck(from,x-1,d)||deck(from,x+1,d)||deck(from,x,d-1)||deck(from,x,d+1);
    }
    static int halfSteps(int from,int x,int z){
        int a=abs(x),d=distance(from,z);
        if(!work(a,d)||from%3==2)return 0;
        return min(2,min(a-1,11-a));
    }
    static List<Column> reshape(int from,List<Column> original,Palette p){
        int tier=from/3;
        var out=new ArrayList<Column>(original.size());
        for(var c:original)if(!work(abs(c.x()),distance(from,c.z())))out.add(c);
        for(int dir:new int[]{-1,1})for(int a=2;a<=10;a++)for(int d=10;d<=22;d++){
            int x=a*dir,z=center(from)-(from%3==0?d:GAP-d);
            boolean walk=deck(from,x,d);
            if(!walk&&!rim(from,x,d))continue;
            int b=abs(d-16),u=abs(a-6);
            boolean broken=u==2&&b<=1;
            String tile=dir<0?"waxed_oxidized_cut_copper":"waxed_cut_copper";
            if(broken)tile=b==0?Atelier.gem(tier):"chiseled_polished_blackstone";
            else if(!walk)tile=Atelier.band(tier);
            else if(a==6&&b==4)tile=Atelier.gem(tier);
            else if(b==1||b==3)tile=Atelier.pave(tier);
            var cells=new ArrayList<Cell>();
            cells.add(new Cell(x,Y-1,z,p.base()));
            cells.add(new Cell(x,Y,z,tile));
            if(broken){
                cells.add(new Cell(x,Y+1,z,"polished_blackstone_brick_wall"));
                int depth=2+floorMod(x*3+z*5,4);
                for(int j=2;j<=depth;j++)
                    cells.add(new Cell(x,Y-j,z,j==depth?p.tarnish():p.base()));
                if(b==0){
                    cells.add(new Cell(x,Y-depth-1,z,"chain"));
                    cells.add(new Cell(x,Y-depth-2,z,Atelier.lamp(tier)));
                }
            }else if(!walk){
                boolean pillar=(a==6&&b>=5)||(u==3&&b==2);
                cells.add(new Cell(x,Y+1,z,pillar?p.trim():dir<0?"mossy_stone_brick_wall":"polished_blackstone_brick_wall"));
                if(pillar)cells.add(new Cell(x,Y+2,z,Atelier.lamp(tier)));
            }
            out.add(new Column(x,z,List.copyOf(cells)));
        }
        return List.copyOf(out);
    }
}
