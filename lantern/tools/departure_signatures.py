"""Small SRG / Forge signatures used by the travel key and read-only gear previews."""
mc("world.InteractionResultHolder","public static <T> InteractionResultHolder<T> m_19090_(T v){return new InteractionResultHolder<>();}","class","<T>")
mc("world.item.TooltipFlag","","interface")
extend("Component","static MutableComponent m_237115_(String key){return new MutableComponent();}")
extend("Item",'''
public static class Properties{public Properties m_41487_(int n){return this;}}
public Item(){} public Item(Properties properties){}
public InteractionResultHolder<ItemStack> m_7203_(Level l,Player p,InteractionHand hand){return null;}
public void m_7373_(ItemStack stack,Level level,java.util.List<Component> lines,TooltipFlag tooltip){}
''')
extend("ForgeRegistries","public static IForgeRegistry<Item> ITEMS=key->null;")
extend("LivingEntity","public ItemStack m_21120_(InteractionHand hand){return m_21205_();}")
extend("AbstractContainerMenu","public ItemStack m_142621_(){return ItemStack.f_41583_;}")
mc("world.entity.EquipmentSlot","MAINHAND,OFFHAND,FEET,LEGS,CHEST,HEAD","enum")
mc('client.gui.screens.inventory.CreativeModeInventoryScreen','','class',' extends Screen')
extend("Attributes","public static Attribute f_22284_=new Attribute();")
extend("Attribute","public double m_6740_(double raw){return raw;}")
path,body,decl,base=classes["AttributeModifier"]
classes["AttributeModifier"]=(path,"private Operation op;"+body.replace('ADDITION,MULTIPLY_TOTAL','ADDITION,MULTIPLY_BASE,MULTIPLY_TOTAL').replace('amount=v;', 'amount=v;this.op=op;')+'public Operation m_22217_(){return op;}',decl,base)
extend("AttributeInstance","public double m_22115_(){return 1;} public java.util.Set<AttributeModifier> m_22122_(){return java.util.Set.of();}")
api('com.google.common.collect.Multimap','java.util.Collection<V> get(K key); default java.util.Collection<V> values(){return java.util.List.of();}default java.util.Collection<java.util.Map.Entry<K,V>> entries(){return java.util.List.of();}','interface','<K,V>')
extend('ItemStack','public Multimap<Attribute,AttributeModifier> m_41638_(EquipmentSlot slot){return a->java.util.List.of();}')
extend("TickEvent","public static class PlayerTickEvent extends TickEvent{public Player player;}")
extend("Item","public ItemStack m_7968_(){Item owner=this;return new ItemStack(117,1,64){public Item m_41720_(){return owner;}};}")
extend("Inventory",'''public boolean m_36054_(ItemStack s){
 for(int i=0;i<36;i++)if(items[i].m_41619_()){items[i]=s.m_41777_();s.m_41774_(s.m_41613_());return true;}return false;
}''')

