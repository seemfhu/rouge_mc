"""1.20.1 runtime descriptors used only by the offline test suite."""
path,body,decl,base=classes['VanillaGuiOverlay']
classes['VanillaGuiOverlay']=(path,body.replace('PLAYER_LIST;', 'PLAYER_LIST,HOTBAR,PLAYER_HEALTH,ARMOR_LEVEL,FOOD_LEVEL,EXPERIENCE_BAR,ITEM_NAME;'),decl,base)
forge('event.server.ServerStartedEvent','public MinecraftServer getServer(){return null;}')
extend("Entity","public void m_6858_(boolean b){}")
extend("ItemStack","public Component m_41786_(){return null;}")
mc("world.food.FoodData","public void m_38707_(int n,float ratio){}")
extend("Player","private final FoodData food=new FoodData();public FoodData m_36324_(){return food;}")
mc("world.item.enchantment.Enchantment")
mc("world.item.enchantment.Enchantments",'''public static final Enchantment
    f_44988_=new Enchantment(),f_44989_=new Enchantment(),f_44990_=new Enchantment();''')
extend("ItemStack","public final java.util.Map<Enchantment,Integer> enchantments=new java.util.HashMap<>();")
mc("world.item.enchantment.EnchantmentHelper",'''public static int m_44843_(Enchantment key,ItemStack stack){
    return stack.enchantments.getOrDefault(key,0);
}''')
extend("AbstractArrow","public int punch;public void m_36735_(int n){punch=n;}")
extend("Entity","public int fireSeconds;public void m_20254_(int n){fireSeconds=n;}")
