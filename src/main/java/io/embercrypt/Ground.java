package io.embercrypt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import io.embercrypt.Navigation.Surface;
import static io.embercrypt.Navigation.Surface.*;

/** Read the actual saved blocks, not a predicted seed. Never treat a chest, wall or gate
 * as a second floor. Only purpose-built risers and the vault's lower slabs permit ascent. */
public final class Ground {
    private Ground(){}
    private static ResourceLocation block(String name){return new ResourceLocation("minecraft",name);}
    private static final ResourceLocation PAD=block("lily_pad"),WATER=block("water");
    private static final ResourceLocation RISER=block(Terraces.RISER), CARPET=block("moss_carpet");
    private static final ResourceLocation[] STEPS=java.util.Arrays.stream(Terraces.SLABS)
            .map(Ground::block).toArray(ResourceLocation[]::new);
    private static boolean is(BlockState s,ResourceLocation key){
        return s.m_60713_(BuiltInRegistries.f_256975_.m_7745_(key));
    }
    public static boolean slab(BlockState state,int deck){
        int tier=(deck-Arena.Y)/12;
        return tier>=0&&tier<STEPS.length&&is(state,STEPS[tier]);
    }
    public static Surface read(Level level,int x,int deck,int z){
        int y=deck;
        BlockState floor=level.m_8055_(new BlockPos(x,y,z));
        if(floor.m_60795_()||is(floor,PAD)||is(floor,WATER))return VOID;
        while(is(floor,RISER)){
            if(y-deck>=2)return BLOCKED;
            floor=level.m_8055_(new BlockPos(x,++y,z));
            if(floor.m_60795_())return VOID;
        }
        int steps=(y-deck)*2;
        var feet=level.m_8055_(new BlockPos(x,y+1,z));
        if(!feet.m_60795_()){
            if(slab(feet,deck)&&steps<4){
                steps++;y++;
                if(!level.m_8055_(new BlockPos(x,y+1,z)).m_60795_())return BLOCKED;
            }else if(!is(feet,CARPET))return BLOCKED;
        }
        return level.m_8055_(new BlockPos(x,y+2,z)).m_60795_()?Surface.level(steps):BLOCKED;
    }
}
