"""Forge 47 & 1.20.1 item selection fixtures. Loaded by signatures.py."""
for name in ("SwordItem","AxeItem","BowItem"):
    if name not in classes:mc("world.item."+name,"","class"," extends Item")
extend("Inventory","public int f_35977_;")
extend("AbstractContainerMenu","public int fullUpdates;public void m_182423_(){fullUpdates++;}")
extend("CompoundTag",'''private final java.util.Map<String,String> text=new java.util.HashMap<>();
public String m_128461_(String key){return text.getOrDefault(key,"");}
public void m_128359_(String key,String value){text.put(key,value);}''')
mc("network.protocol.Packet","","interface","<T>")
mc("network.protocol.game.ClientboundSetCarriedItemPacket",
   "public final int slot; public ClientboundSetCarriedItemPacket(int index){slot=index;}","class"," implements Packet<Object>")
mc("server.network.ServerGamePacketListenerImpl","public Packet<?> last; public void m_9829_(Packet<?> p){last=p;}")
extend("ServerPlayer","public ServerGamePacketListenerImpl f_8906_;")
extend("ItemEntity","public ItemStack m_32055_(){return null;}")
forge("event.entity.item.ItemEvent","public ItemEntity getEntity(){return null;}","class"," extends EntityEvent")
forge("event.entity.item.ItemTossEvent","public Player getPlayer(){return null;}","class"," extends ItemEvent")
extend("Component","default String getString(){return \"\";}")
extend("ItemStack","public int m_41773_(){return wear;}public int m_41776_(){return 0;}public boolean m_41793_(){return false;}")
extend("GuiGraphics","public void m_280153_(Font f,ItemStack stack,int x,int y){}")

