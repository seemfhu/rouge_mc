package io.embercrypt;

import java.util.ArrayList;
import java.util.List;
import static io.embercrypt.Arena.*;

/** Half-block grades are restricted to marked crossings. Old raised courtyards remain readable by Ground. */
final class Terraces {
    private Terraces(){}
    // This masonry only occurs UNDER a raised full deck. It lets the live probe distinguish
    // a safe terrace from a wall, a barrel, or a chest, also in mixed old/new saves.
    static final String RISER="chiseled_stone_bricks";
    static final String[] SLABS={"smooth_sandstone_slab","dark_prismarine_slab","polished_blackstone_slab",
        "smooth_quartz_slab","polished_blackstone_brick_slab","prismarine_brick_slab",
        "cut_red_sandstone_slab","purpur_slab"};

    static List<Column> bridge(List<Column> ground,int from){
        var result=new ArrayList<Column>(ground.size());
        for(Column c:ground)result.add(raise(c,Spans.halfSteps(from,c.x(),c.z()),from/3));
        return List.copyOf(result);
    }
    static Column raise(Column c,int h,int tier){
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
