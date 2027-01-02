"""1.20.1 Forge 47 gameplay signatures. Evaluated by signatures.py only."""
def extend(name,body='',inheritance=None):
    path,base,decl,old=classes[name]
    classes[name]=(path,base+' '+body,decl,old if inheritance is None else inheritance)

extend('TickEvent','public static class ClientTickEvent extends TickEvent{}')
forge('eventbus.api.Event','''public enum Result {DEFAULT,DENY,ALLOW}
private boolean canceled; public boolean isCanceled(){return canceled;}
public void setCanceled(boolean value){canceled=value;} public void setResult(Result v){}''')
extend('InputEvent','''public static class MouseButton extends InputEvent{
  public int getButton(){return 0;} public int getAction(){return 0;}
  public static class Pre extends MouseButton{}}''',' extends Event')
forge('client.gui.overlay.NamedGuiOverlay','public ResourceLocation id(){return null;}')
forge('client.gui.overlay.VanillaGuiOverlay','CROSSHAIR; public ResourceLocation id(){return null;}','enum')
forge('client.event.RenderGuiEvent','public GuiGraphics getGuiGraphics(){return null;} public static class Post extends RenderGuiEvent{}','class',' extends Event')
forge('client.event.RenderGuiOverlayEvent','public NamedGuiOverlay getOverlay(){return null;} public static class Pre extends RenderGuiOverlayEvent{}','class',' extends Event')
forge('event.level.BlockEvent','public LevelAccessor getLevel(){return null;}public static class BreakEvent extends BlockEvent{} public static class EntityPlaceEvent extends BlockEvent{}','class',' extends Event')
forge('event.level.ExplosionEvent','public Level getLevel(){return null;} public static class Detonate extends ExplosionEvent{public java.util.List<BlockPos> getAffectedBlocks(){return null;}}','class',' extends Event')
forge('event.entity.EntityEvent','public Entity getEntity(){return null;}','class',' extends Event')
forge('event.entity.EntityMobGriefingEvent','','class',' extends EntityEvent')
forge('event.entity.living.LivingEvent','public LivingEntity getEntity(){return null;}','class',' extends EntityEvent')
forge('event.entity.living.LivingDropsEvent','','class',' extends LivingEvent')
forge('event.entity.living.LivingExperienceDropEvent','','class',' extends LivingEvent')
forge('event.entity.living.LivingHealEvent','','class',' extends LivingEvent')
forge('event.entity.living.LivingDestroyBlockEvent','','class',' extends LivingEvent')
forge('event.entity.living.LivingDeathEvent','public DamageSource getSource(){return null;}','class',' extends LivingEvent')
forge('event.entity.player.PlayerEvent','public Player getEntity(){return null;}public static class PlayerChangedDimensionEvent extends PlayerEvent{}','class',' extends LivingEvent')
forge('event.entity.player.PlayerInteractEvent','''public Level getLevel(){return null;} public ItemStack getItemStack(){return null;}
 public static class LeftClickBlock extends PlayerInteractEvent{} public static class RightClickBlock extends PlayerInteractEvent{}
 public static class EntityInteract extends PlayerInteractEvent{public Entity getTarget(){return null;}}
 public static class EntityInteractSpecific extends PlayerInteractEvent{public Entity getTarget(){return null;}}
 public static class RightClickItem extends PlayerInteractEvent{}''','class',' extends PlayerEvent')
mc('client.MouseHandler','public boolean m_91600_(){return true;}')
mc('client.gui.Font')
mc('client.gui.GuiGraphics','''public int m_280182_(){return 400;} public int m_280206_(){return 240;}
public void m_280509_(int x,int y,int x2,int y2,int color){} public int m_280488_(Font f,String s,int x,int y,int c){return 0;}''')
extend('Minecraft','public Font f_91062_=new Font(); public MouseHandler f_91067_=new MouseHandler();')
mc('nbt.Tag','','interface')
extend('CompoundTag','private final java.util.Map<String,Integer> nums=new java.util.HashMap<>();public CompoundTag m_128469_(String key){return new CompoundTag();}public Tag m_128365_(String key,Tag t){return null;}',' implements Tag')
mc('world.level.LevelAccessor','','interface',' extends BlockGetter')
extend('Level','''public <T extends Entity> java.util.List<T> m_45976_(Class<T> type,AABB box){return java.util.List.of();}
public Entity m_6815_(int id){return null;}''',' implements LevelAccessor')
mc('world.phys.AABB','public AABB(double x,double y,double z,double a,double b,double c){}')
extend('Vec3','public double f_82479_,f_82480_,f_82481_;')
mc('world.level.block.Blocks','public static Block f_50087_;')
mc('world.MenuProvider','','interface')
mc('world.inventory.AbstractContainerMenu')
mc('world.inventory.InventoryMenu','','class',' extends AbstractContainerMenu')
extend('BlockState','public MenuProvider m_60750_(Level level,BlockPos pos){return null;} public boolean m_60713_(Block b){return false;}')
mc('world.item.Item')
for name in ['BucketItem','BlockItem']:mc('world.item.'+name,'','class',' extends Item')
mc('world.item.ItemStack','public Item m_41720_(){return null;}')
mc('world.InteractionHand','MAIN_HAND,OFF_HAND','enum')
mc('world.damagesource.DamageSource','private Entity owner;public Entity m_7639_(){return owner;}')
annotation('org.spongepowered.asm.mixin.Unique','')
mc('tags.TagKey','''public String id;
public static <T> TagKey<T> m_203882_(ResourceKey<? extends Registry<T>> key,ResourceLocation id){
    TagKey<T> tag=new TagKey<>();tag.id=id.toString();return tag;
}
public boolean equals(Object o){return o instanceof TagKey<?> t&&id.equals(t.id);}
public int hashCode(){return id.hashCode();}''','class','<T>')
mc('world.damagesource.DamageSources','public DamageSource m_269075_(Player p){return new DamageSource();}')
mc('world.entity.ai.attributes.Attribute')
mc('world.entity.ai.attributes.Attributes','public static Attribute f_22281_,f_22276_,f_22279_;')
mc('world.entity.ai.attributes.AttributeModifier','public enum Operation {ADDITION,MULTIPLY_TOTAL} public AttributeModifier(java.util.UUID id,String s,double v,Operation op){}')
mc('world.entity.ai.attributes.AttributeInstance','''public AttributeModifier m_22111_(java.util.UUID id){return null;}
public void m_22118_(AttributeModifier mod){}public void m_22120_(java.util.UUID id){}''')
extend('Entity','''public boolean f_19864_;public boolean m_5833_(){return false;}public double m_20188_(){return 0;}
public int m_19879_(){return 0;} public java.util.Set<String> m_19880_(){return java.util.Set.of();}
public Level m_9236_(){return null;} public boolean m_20096_(){return true;}
public double m_20280_(Entity e){double x=m_20185_()-e.m_20185_(),y=m_20186_()-e.m_20186_(),z=m_20189_()-e.m_20189_();return x*x+y*y+z*z;}
public DamageSources m_269291_(){return new DamageSources();}
public boolean m_6469_(DamageSource d,float f){return false;}''')
mc('world.entity.LivingEntity','''public float m_21223_(){return 20;}public float m_21233_(){return 20;} public void m_21153_(float h){}
public void m_5634_(float n){}public void m_5616_(float yaw){}public void m_21011_(InteractionHand hand,boolean all){}
public boolean m_142582_(Entity e){return true;}public boolean m_6117_(){return false;}
public double m_21133_(Attribute a){return 1;}public AttributeInstance m_21051_(Attribute a){return null;}''','class',' extends Entity')
mc('world.entity.Mob','','class',' extends LivingEntity')
mc('world.entity.player.Player','''public InventoryMenu f_36095_;public AbstractContainerMenu f_36096_;
public java.util.OptionalInt m_5893_(MenuProvider menu){return java.util.OptionalInt.empty();}''','class',' extends LivingEntity')
for n in ['LocalPlayer','ServerPlayer']:extend(n,'',' extends Player')
mc('core.particles.ParticleOptions','','interface')
mc('core.particles.DustParticleOptionsBase','','class',' implements ParticleOptions')
mc('core.particles.SimpleParticleType','','class',' implements ParticleOptions')
mc('core.particles.ParticleTypes','public static SimpleParticleType f_123745_,f_123766_,f_175830_=new SimpleParticleType(),f_123804_,f_123769_,f_123810_=new SimpleParticleType();')
extend('ServerLevel','public <T extends ParticleOptions> int m_8767_(T type,double x,double y,double z,int n,double a,double b,double c,double d){return 0;}')
mc('network.FriendlyByteBuf','public int m_130242_(){return 0;}public FriendlyByteBuf m_130130_(int n){return this;}')
forge('network.NetworkDirection','PLAY_TO_CLIENT,PLAY_TO_SERVER','enum')
forge('network.NetworkEvent','''public static class Context{
public ServerPlayer getSender(){return null;} public void setPacketHandled(boolean v){}
public java.util.concurrent.CompletableFuture<Void> enqueueWork(Runnable r){return null;}}''')
forge('network.PacketDistributor','''public static PacketDistributor<ServerPlayer> PLAYER=new PacketDistributor<>();
public static class PacketTarget{} public PacketTarget with(java.util.function.Supplier<T> target){return null;}''','class','<T>')
forge('network.simple.IndexedMessageCodec','public static class MessageHandler<M>{}')
forge('network.simple.SimpleChannel','''public <M> IndexedMessageCodec.MessageHandler<M> registerMessage(int index,Class<M> clazz,
java.util.function.BiConsumer<M,FriendlyByteBuf> encode,java.util.function.Function<FriendlyByteBuf,M> decode,
java.util.function.BiConsumer<M,java.util.function.Supplier<NetworkEvent.Context>> handle,java.util.Optional<NetworkDirection> dir){return null;}
public <M> void send(PacketDistributor.PacketTarget target,M msg){}public static Object last; public <M> void sendToServer(M msg){last=msg;}''')
forge('network.NetworkRegistry','''public static SimpleChannel newSimpleChannel(ResourceLocation n,java.util.function.Supplier<String> version,
java.util.function.Predicate<String> a,java.util.function.Predicate<String> b){return new SimpleChannel();}''')
extend('Minecraft','public boolean m_91302_(){return true;}')
extend('Entity','public void m_146870_(){} public void m_20242_(boolean b){}public void m_20234_(int id){}public void m_6034_(double x,double y,double z){}')
extend('ClientLevel','public void m_104627_(int id,Entity e){}')
mc('world.entity.item.ItemEntity','public ItemEntity(Level w,double x,double y,double z,ItemStack s,double a,double b,double c){} public void m_32062_(){}','class',' extends Entity')
extend('FriendlyByteBuf','public FriendlyByteBuf m_130055_(ItemStack s){return this;} public ItemStack m_130267_(){return null;}')
mc('world.Container','''int m_6643_(); ItemStack m_8020_(int slot); void m_6836_(int index,ItemStack stack);
boolean m_7983_();void m_6596_();''','interface')
mc('world.entity.player.Inventory','''public ItemStack[] items=new ItemStack[41];public int changed;
public Inventory(){java.util.Arrays.setAll(items,i->new ItemStack());}
public int m_6643_(){return items.length;}public ItemStack m_8020_(int i){return items[i];}
public void m_6836_(int i,ItemStack s){items[i]=s;} public void m_6596_(){changed++;}
public boolean m_7983_(){for(ItemStack s:items)if(!s.m_41619_())return false;return true;}''','class',' implements Container')
extend('ItemStack','''public int count,type,max=64;public ItemStack(){}
public ItemStack(int t,int n,int m){type=t;count=n;max=m;}
public static boolean m_150942_(ItemStack a,ItemStack b){return a.type==b.type;}
public boolean m_41619_(){return count<=0;}public int m_41613_(){return count;}
public boolean m_41753_(){return max>1;}public int m_41741_(){return max;}
public void m_41769_(int n){count+=n;}public void m_41774_(int n){count-=n;}
public ItemStack m_41777_(){return new ItemStack(type,count,max);}
public ItemStack m_41620_(int n){int part=Math.min(n,count);count-=part;return new ItemStack(type,part,max);}''')
mc('world.level.block.entity.BlockEntity')
extend('Level','public BlockEntity m_7702_(BlockPos p){return null;} public void m_7696_(BlockPos p,Block b,int type,int amount){}')
extend('Player','public Inventory bag=new Inventory(); public Inventory m_150109_(){return bag;}')
extend('AbstractContainerMenu','public void m_38946_(){}')
extend('BlockPos','public boolean equals(Object o){return o instanceof BlockPos p&&p.x==x&&p.y==y&&p.z==z;}public int hashCode(){return java.util.Objects.hash(x,y,z);}')
mc('world.level.block.state.properties.Property','','class','<T extends Comparable<T>>')
mc('world.level.block.state.properties.BooleanProperty','','class',' extends Property<Boolean>')
mc('world.level.block.state.properties.BlockStateProperties','public static BooleanProperty f_61435_,f_61447_;')
mc('world.level.block.state.StateHolder','public <T extends Comparable<T>,V extends T> S m_61124_(Property<T> p,V v){return (S)this;}','class','<O,S>')
extend('BlockState','',' extends StateHolder<Block,BlockState>')

# Combat fixtures (only compiled into build/api). Deliberately simple Forge event simulation.
forge('eventbus.api.EventPriority','HIGHEST,HIGH,NORMAL,LOW,LOWEST','enum')
extend('SubscribeEvent','EventPriority priority() default EventPriority.NORMAL;')
extend('Registry','default ResourceLocation m_7981_(T value){return null;}')
extend('BuiltInRegistries','public static DefaultedRegistry<Item> f_257033_;')
extend('Attributes','public static Attribute f_22283_=new Attribute();')
extend('ItemStack','public int wear; public <T extends LivingEntity> void m_41622_(int amount,T actor,java.util.function.Consumer<T> cb){wear+=amount;}')
extend('DamageSource','public Entity m_7640_(){return m_7639_();}')
extend('LivingEntity','public ItemStack m_21205_(){return new ItemStack();} public void m_21190_(InteractionHand hand){}')
extend('Player','public boolean m_7500_(){return false;} public float m_36403_(float progress){return 1;} public void m_5706_(Entity e){}')
extend('ServerLevel','public boolean m_7967_(Entity e){return false;}')
mc('world.entity.projectile.AbstractArrow','public enum Pickup{ALLOWED,DISALLOWED} public Pickup f_36705_; public double damage;public void m_36781_(double d){damage=d;}','class',' extends Entity')
mc('world.entity.projectile.Arrow','''public double dx,dy,dz;public float speed;public LivingEntity owner;
public Arrow(Level l,LivingEntity p){owner=p;}
private final CompoundTag nbt=new CompoundTag(); public CompoundTag getPersistentData(){return nbt;}
public void m_6686_(double x,double y,double z,float s,float scatter){dx=x;dy=y;dz=z;speed=s;}''','class',' extends AbstractArrow')
for evt in ['LivingAttackEvent','LivingHurtEvent','LivingDamageEvent']:
    forge('event.entity.living.'+evt, '''private float amount; private LivingEntity mob; private DamageSource source;
    public '''+evt+'''(LivingEntity m,DamageSource s,float n){mob=m;source=s;amount=n;}
    public LivingEntity getEntity(){return mob;} public DamageSource getSource(){return source;}
    public float getAmount(){return amount;} public void setAmount(float n){amount=n;}''','class',' extends LivingEvent')
path,body,decl,base=classes['VanillaGuiOverlay']
classes['VanillaGuiOverlay']=(path,body.replace('CROSSHAIR;', 'CROSSHAIR,PLAYER_LIST;'),decl,base)

mc('sounds.SoundEvent')
mc('sounds.SoundEvents','public static SoundEvent f_11687_;')
mc('sounds.SoundSource','PLAYERS','enum')
extend('Level','public void m_6263_(Player p,double x,double y,double z,SoundEvent s,SoundSource category,float volume,float pitch){}')
extend('ParticleTypes','public static SimpleParticleType f_123797_;')

# 0.6 optional school boundary. No external spell classes in the core signature set.
forge('fml.ModList','public static ModList get(){return new ModList();} public boolean isLoaded(String id){return Boolean.getBoolean("test.iron")&&"irons_spellbooks".equals(id)||Boolean.getBoolean("test.skywake")&&"skywake".equals(id);}')
forge('eventbus.api.IEventBus','void register(Object listener);','interface')
forge('common.MinecraftForge','public static IEventBus EVENT_BUS=listener->{};')
extend('ItemStack','public static final ItemStack f_41583_=new ItemStack();')
mc('world.entity.projectile.Projectile','public Entity m_19749_(){return null;}','class',' extends Entity')
extend('Vec3','public Vec3(){} public Vec3(double x,double y,double z){f_82479_=x;f_82480_=y;f_82481_=z;}')
forge('entity.IEntityAdditionalSpawnData','','interface')
forge('event.entity.EntityJoinLevelEvent','private Entity entity;public EntityJoinLevelEvent(Entity e){entity=e;}public Entity getEntity(){return entity;}','class',' extends EntityEvent')
mc('world.entity.EntityType','')
forge('registries.IForgeRegistry','V getValue(ResourceLocation key);','interface','<V>')
forge('registries.ForgeRegistries','public static IForgeRegistry<Attribute> ATTRIBUTES=key->null;')
extend('AttributeModifier','public java.util.UUID m_22209_(){return id;} public double m_22218_(){return amount;}')
path,body,decl,inheritance=classes['AttributeModifier']
classes['AttributeModifier']=(path,'private java.util.UUID id; private double amount; '+body.replace('Operation op){}','Operation op){this.id=id;amount=v;}'),decl,inheritance)
forge('registries.RegistryObject','private final java.util.function.Supplier<T> source; public RegistryObject(java.util.function.Supplier<T> s){source=s;} public boolean isPresent(){return source.get()!=null;} public T get(){return source.get();}','class','<T>')
extend('Player','public void m_5661_(Component c,boolean bar){}')
mc('world.damagesource.DamageType','')
mc('core.Holder','class Reference<T> implements Holder<T>{public final ResourceKey<T> key; public Reference(ResourceKey<T> k){key=k;}}','interface','<T>')
extend('Registry','default Holder.Reference<T> m_246971_(ResourceKey<T> key){return new Holder.Reference<>(key);}')
extend('Registries','public static ResourceKey<Registry<DamageType>> f_268580_;')
mc('core.RegistryAccess','default <E> Registry<E> m_175515_(ResourceKey<? extends Registry<? extends E>> k){return key->null;}','interface')
extend('Level','public RegistryAccess m_9598_(){return new RegistryAccess(){};}')
extend('DamageSource','public DamageSource(){} public Holder<DamageType> type;public DamageSource(Holder<DamageType> t,Entity attacker){type=t;owner=attacker;}')
api('com.mojang.blaze3d.vertex.PoseStack','public void m_85836_(){} public void m_85849_(){} public void m_85837_(double x,double y,double z){}')
extend('GuiGraphics','''public PoseStack m_280168_(){return new PoseStack();}public void m_280262_(){}
public void m_280411_(ResourceLocation key,int x,int y,int width,int height,float u,float v,int rw,int rh,int tw,int th){}''')

# Forge masonry registration and production SRG block/state descriptors.
forge('fml.javafmlmod.FMLJavaModLoadingContext','''public static FMLJavaModLoadingContext get(){return new FMLJavaModLoadingContext();}
public IEventBus getModEventBus(){return listener->{};}''')
extend('ForgeRegistries','public static IForgeRegistry<Block> BLOCKS=key->null;')
forge('registries.DeferredRegister','''
 private final java.util.Set<String> keys=new java.util.HashSet<>();
 public static <B> DeferredRegister<B> create(IForgeRegistry<B> registry,String namespace){return new DeferredRegister<>();}
 public <I extends T> RegistryObject<I> register(String name, java.util.function.Supplier<? extends I> maker){
   if(!keys.add(name))throw new AssertionError("duplicate "+name);
   I item=maker.get();
   return new RegistryObject<>(()->item);
 }
 public void register(IEventBus bus){bus.register(this);}
''','class','<T>')
mc('world.level.block.state.BlockBehaviour','''public static class Properties {
 public java.util.function.ToIntFunction<BlockState> light;
 public static Properties m_284310_(){return new Properties();}
 public Properties m_60913_(float h,float r){return this;}
 public Properties m_222994_(){return this;}
 public Properties m_60953_(java.util.function.ToIntFunction<BlockState> level){light=level;return this;}
}''')
mc('world.level.block.state.properties.IntegerProperty','''
 public int low,high;
 public static IntegerProperty m_61631_(String k,int min,int max){
   IntegerProperty p=new IntegerProperty();p.low=min;p.high=max;return p;
 }''','class',' extends Property<Integer>')
mc('world.level.block.state.StateDefinition','''public static class Builder<O,S>{
 public Builder<O,S> m_61104_(Property<?>... props){return this;}
}''','class','<O,S>')
mc('world.level.block.Block','''
 private BlockState state=new BlockState();
 public Block(){}
 public Block(BlockBehaviour.Properties properties){
   m_7926_(new StateDefinition.Builder<>());state.light=properties.light.applyAsInt(state);
 }
 public BlockState m_49966_(){return state;}
 protected final void m_49959_(BlockState s){state=s;}
 protected void m_7926_(StateDefinition.Builder<Block,BlockState> def){}
''','class',' extends BlockBehaviour')
extend('BlockState','public int panel=-1,light;')
mc('world.level.block.state.StateHolder','''
 @SuppressWarnings("unchecked") public <T extends Comparable<T>,V extends T> S m_61124_(Property<T> p,V v){
   if(p instanceof IntegerProperty k){
     int i=(Integer)v;if(i<k.low||i>k.high)throw new IllegalArgumentException();
     var b=new BlockState();b.panel=i;b.light=((BlockState)this).light;return (S)b;
   }
   return (S)this;
 }
''','class','<O,S>')
extend('ParticleTypes','public static final SimpleParticleType '+','.join(s+'=new SimpleParticleType()' for s in 'f_276452_ f_175821_ f_175834_ f_123789_ f_175827_ f_123783_'.split())+';')
extend('ClientLevel','public void m_7106_(ParticleOptions options,double x,double y,double z,double u,double v,double w){}')
forge('client.event.ViewportEvent','''public static class ComputeFogColor extends ViewportEvent{
 private float r,g,b;
 public float getRed(){return r;}public float getGreen(){return g;}public float getBlue(){return b;}
 public void setRed(float f){r=f;}public void setGreen(float f){g=f;}public void setBlue(float f){b=f;}
}''','class',' extends Event')

extend('GuiGraphics','public void m_286007_(Runnable draw){draw.run();}')
extend('ParticleTypes','public static SimpleParticleType f_123744_;')
mc('client.gui.screens.PauseScreen','','class',' extends Screen')
forge('client.event.ScreenEvent','public static class Opening extends ScreenEvent{public Screen getNewScreen(){return null;}}','class',' extends Event')

# Partial-frame interpolation and local-only feedback for the owner's pickups.
extend('RenderGuiEvent','public float getPartialTick(){return 0;}')
extend('GuiGraphics','public void m_280480_(ItemStack stack,int x,int y){}')
extend('SoundEvents','public static SoundEvent f_12019_;')
extend('LocalPlayer','public void m_5496_(SoundEvent sound,float volume,float pitch){}')
extend('Font','public int m_92895_(String text){return text.codePoints().map(c->c>255?9:c==32?4:6).sum();}')
# Type marker inherited by Iron's ice projectile. No GeckoLib calls are made or packaged.
api('software.bernie.geckolib.animatable.GeoEntity','','interface')
extend('PoseStack','public void m_85841_(float x,float y,float z){}')
extend('LivingHealEvent','public float getAmount(){return 0;}')

