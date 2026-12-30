package io.embercrypt;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** World-only masonry. No items, block entities, per-tick updates or dynamic relighting. */
final class VaultBlocks {
    private static final DeferredRegister<Block> REGISTRY=DeferredRegister.create(ForgeRegistries.BLOCKS,"embercrypt");
    private static final Map<String,RegistryObject<Block>> FAMILIES=new LinkedHashMap<>();
    static final IntegerProperty PANEL=IntegerProperty.m_61631_("panel",0,33);
    static {
        for(int t=0;t<Arena.TIERS;t++){
            bind("seal_"+t,9);
            bind("lamp_"+t,15);
            bind("band_"+t,0);
            bind("gem_"+t,12);
            bind("pave_"+t,0);
        }
    }
    private static void bind(String name,int light){
        FAMILIES.put(Atelier.NS+name,REGISTRY.register(name,()->{
            var material=BlockBehaviour.Properties.m_284310_().m_60913_(-1f,3600000f)
                .m_222994_().m_60953_(s->light);
            return name.startsWith("seal_")?new Mosaic(material):new Block(material);
        }));
    }
    static void register(){REGISTRY.register(FMLJavaModLoadingContext.get().getModEventBus());}

    // '#' is an internal layout separator. It never enters a registry or a save file.
    static BlockState state(String key){
        int at=key.indexOf('#');
        var supplier=FAMILIES.get(at==-1?key:key.substring(0,at));
        if(supplier==null)throw new IllegalArgumentException("Unknown vault block "+key);
        var block=supplier.get();
        if(block instanceof Mosaic){
            if(at<0)throw new IllegalArgumentException("Missing panel for "+key);
            return block.m_49966_().m_61124_(PANEL,Integer.parseInt(key.substring(at+1)));
        }
        if(at>=0)throw new IllegalArgumentException("Unexpected panel for "+key);
        return block.m_49966_();
    }
    private static final class Mosaic extends Block {
        Mosaic(BlockBehaviour.Properties material){
            super(material);
            m_49959_(m_49966_().m_61124_(PANEL,0));
        }
        @Override protected void m_7926_(StateDefinition.Builder<Block,BlockState> builder){
            builder.m_61104_(PANEL);
        }
    }
}
