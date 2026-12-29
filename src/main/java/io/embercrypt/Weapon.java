package io.embercrypt;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Protocol 5. A namespace signals an optional integration, never permission to fire. */
public enum Weapon {
    FIST("徒手",14,325), SWORD("剑",14,325), AXE("重斧",24,300), BOW("弓",20,1400),
    OTHER("非武器",0,0), TACZ("TaCZ",0,0), BLADE("拔刀剑",0,0), SPELL("铁魔法",0,0);
    public final String title;
    final int ticks,reach;
    Weapon(String title,int ticks,int reach){this.title=title;this.ticks=ticks;this.reach=reach;}
    public boolean enabled(){return ticks>0;}
    public static Weapon byId(int n){return n>=0&&n<values().length?values()[n]:OTHER;}
    static String key(ItemStack stack){
        if(stack==null||stack.m_41619_())return "minecraft:air";
        var item=stack.m_41720_();
        if(item==null)return "";
        var id=BuiltInRegistries.f_257033_.m_7981_(item);
        return id==null?"":id.toString();
    }
    static Weapon resolve(String id){
        if(id.startsWith("tacz:"))return TACZ;
        if(id.startsWith("slashblade:"))return BLADE;
        if(id.startsWith("irons_spellbooks:"))return SPELL;
        return switch(id){
            case "minecraft:air" -> FIST;
            case "minecraft:wooden_sword","minecraft:stone_sword","minecraft:iron_sword",
                "minecraft:golden_sword","minecraft:diamond_sword","minecraft:netherite_sword" -> SWORD;
            case "minecraft:wooden_axe","minecraft:stone_axe","minecraft:iron_axe",
                "minecraft:golden_axe","minecraft:diamond_axe","minecraft:netherite_axe" -> AXE;
            case "minecraft:bow" -> BOW;
            default -> OTHER;
        };
    }
}
