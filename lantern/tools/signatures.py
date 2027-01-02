"""Minimal compile-time signatures for 1.20.1 Forge in the SRG namespace.
Generated files live under build/. Never ship these fixtures inside the mod."""
from pathlib import Path
import re
ROOT=Path(__file__).resolve().parents[1]/'build'/'signatures'
classes={}
def api(path,body='',decl='class',extends=''):
    name=path.split('.')[-1]
    classes[name]=(path,body,decl,extends)
def mc(path,*args):
    api('net.minecraft.'+path,*args)
def forge(path,*args):
    api('net.minecraftforge.'+path,*args)
def mix(path,*args):
    api('org.spongepowered.asm.mixin.'+path,*args)
n='return null;'
def annotation(path,body):
    api(path,body,'@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME) public @interface')
forge('api.distmarker.Dist','CLIENT,DEDICATED_SERVER','enum')
annotation('net.minecraftforge.fml.common.Mod','String value(); @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME) public @interface EventBusSubscriber{ String modid(); Dist[] value() default {}; }')
annotation('net.minecraftforge.eventbus.api.SubscribeEvent','')
forge('event.TickEvent','public enum Phase {END,START} public Phase phase; public static class ServerTickEvent extends TickEvent{} public static class LevelTickEvent extends TickEvent {public Level level;}')
forge('event.RegisterCommandsEvent','public CommandDispatcher<CommandSourceStack> getDispatcher(){return null;}')
forge('client.event.InputEvent','public static class Key extends InputEvent {public int getKey(){return 0;} public int getAction(){return 0;} public int getModifiers(){return 0;}}')
forge('fml.loading.FMLPaths','CONFIGDIR; public java.nio.file.Path get(){return java.nio.file.Path.of("build","test-config");}','enum')
forge('client.event.MovementInputUpdateEvent','public Input getInput(){return null;}')
api('com.mojang.brigadier.CommandDispatcher','public LiteralCommandNode<S> register(LiteralArgumentBuilder<S> cmd){return null;}','class','<S>')
api('com.mojang.brigadier.Command','int run(CommandContext<S> context) throws CommandSyntaxException;','interface','<S>')
api('com.mojang.brigadier.builder.ArgumentBuilder','public T then(ArgumentBuilder<S,?> a){return null;} public T executes(Command<S> command){return null;}','class','<S,T extends ArgumentBuilder<S,T>>')
api('com.mojang.brigadier.builder.LiteralArgumentBuilder','','class','<S> extends ArgumentBuilder<S,LiteralArgumentBuilder<S>>')
api('com.mojang.brigadier.context.CommandContext','public S getSource(){return null;}','class','<S>')
api('com.mojang.brigadier.tree.LiteralCommandNode','','class','<S>')
api('com.mojang.brigadier.exceptions.CommandSyntaxException','','class',' extends Exception')
api('com.mojang.blaze3d.platform.Window','public int m_85441_(){return 1600;} public int m_85442_(){return 900;}')
api('org.joml.Matrix4f','public Matrix4f setOrtho(float a,float b,float c,float d,float e,float f){return this;}')
api('org.spongepowered.asm.mixin.Mixin','Class<?>[] value() default {};String[] targets() default {};boolean remap() default true;','@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.CLASS) public @interface')
api('org.spongepowered.asm.mixin.Pseudo','','@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.CLASS) public @interface')
annotation('org.spongepowered.asm.mixin.Shadow','')
annotation('org.spongepowered.asm.mixin.injection.ModifyVariable','String[] method();At at();boolean argsOnly() default false;int ordinal() default -1;int require() default -1;')
annotation('org.spongepowered.asm.mixin.injection.ModifyArg','String[] method();At at();int index() default -1;int require() default -1;')
annotation('org.spongepowered.asm.mixin.injection.At','String value();')
annotation('org.spongepowered.asm.mixin.injection.Inject','String[] method(); At[] at(); boolean cancellable() default false;int require() default -1;')
mix('injection.callback.CallbackInfo','public void cancel(){}')
mix('injection.callback.CallbackInfoReturnable','public T result;public void setReturnValue(T v){result=v;}','class','<T> extends CallbackInfo')
mc('client.Camera')
mc('client.renderer.GameRenderer')
mc('client.renderer.culling.Frustum')
mc('client.multiplayer.ClientLevel','','class',' extends Level')
mc('client.player.LocalPlayer','','class',' extends Entity')
mc('client.player.Input','public float f_108567_,f_108566_;')
mc('client.gui.screens.Screen')
mc('client.Minecraft','public static final Minecraft INSTANCE=new Minecraft(); public static Minecraft m_91087_(){return INSTANCE;} public ClientLevel f_91073_;public LocalPlayer f_91074_;public Screen f_91080_;public Window m_91268_(){return new Window();}')
mc('network.chat.Component','static MutableComponent m_237113_(String text){return null;}','interface')
mc('network.chat.MutableComponent','','class',' implements Component')
mc('commands.CommandSourceStack','public ServerPlayer m_81375_() throws CommandSyntaxException{return null;} public MinecraftServer m_81377_(){return null;}public CommandSourceStack m_81327_(ServerLevel l){return null;} public CommandSourceStack m_81324_(){return null;}')
mc('commands.Commands','public static LiteralArgumentBuilder<CommandSourceStack> m_82127_(String command){return null;} public int m_230957_(CommandSourceStack s,String cmd){return 0;}')
mc('nbt.CompoundTag','public boolean m_128441_(String k){return nums.containsKey(k);} public double m_128459_(String k){return 0;}public void m_128347_(String k,double d){}public void m_128473_(String k){}public void m_128405_(String k,int n){nums.put(k,n);}public int m_128451_(String k){return nums.getOrDefault(k,0);}')
mc('resources.ResourceLocation','private final String value; public ResourceLocation(String a,String b){value=a+":"+b;} public String toString(){return value;}')
mc('resources.ResourceKey','private ResourceLocation loc; public static <T> ResourceKey<T> m_135785_(ResourceKey<? extends Registry<T>> r,ResourceLocation n){ResourceKey<T> k=new ResourceKey<>(); k.loc=n;return k;}public ResourceLocation m_135782_(){return loc;}','class','<T>')
mc('core.Registry','T m_7745_(ResourceLocation n);','interface','<T>')
mc('core.DefaultedRegistry','','interface','<T> extends Registry<T>')
mc('core.registries.BuiltInRegistries','public static DefaultedRegistry<Block> f_256975_;')
mc('core.registries.Registries','public static ResourceKey<Registry<Level>> f_256858_;')
mc('core.BlockPos','private int x,y,z;public BlockPos(int x,int y,int z){this.x=x;this.y=y;this.z=z;} public int m_123341_(){return x;}public int m_123342_(){return y;} public int m_123343_(){return z;}')
mc('world.phys.Vec3','public Vec3 m_82520_(double a,double b,double c){return null;}')
mc('world.level.block.Block','public BlockState m_49966_(){return null;}')
mc('world.level.block.state.BlockState','public boolean m_60795_(){return false;}')
mc('world.level.BlockGetter','','interface')
mc('world.level.Level','public ResourceKey<Level> m_46472_(){return null;} public boolean m_7731_(BlockPos p,BlockState s,int f){return false;}public BlockState m_8055_(BlockPos p){return null;}public long m_46467_(){return 0;}public BlockPos m_220360_(){return null;}','class',' implements BlockGetter')
mc('server.level.ServerLevel','public MinecraftServer m_7654_(){return null;} public java.util.List<ServerPlayer> m_6907_(){return null;}','class',' extends Level')
mc('server.MinecraftServer','public ServerLevel m_129783_(){return null;}public ServerLevel m_129880_(ResourceKey<Level> k){return null;} public CommandSourceStack m_129893_(){return null;}public Commands m_129892_(){return null;}public CommandStorage m_129897_(){return null;}')
mc('world.level.storage.CommandStorage','public CompoundTag m_78044_(ResourceLocation k){return null;} public void m_78046_(ResourceLocation k,CompoundTag t){}')
mc('world.entity.Entity','''public float f_19789_; public void m_20334_(double a,double b,double c){}
public boolean m_6084_(){return true;}public boolean m_20159_(){return false;}public CompoundTag getPersistentData(){return null;}
public double m_20185_(){return 0;}public double m_20186_(){return 0;}public double m_20189_(){return 0;}
public float m_146908_(){return 0;}public float m_146909_(){return 0;}public void m_146922_(float f){}public void m_146926_(float f){}
public Vec3 m_20299_(float a){return null;}public void m_213846_(Component c){}''')
mc('server.level.ServerPlayer','public ServerLevel m_284548_(){return null;} public void m_8999_(ServerLevel l,double a,double b,double c,float d,float e){}','class',' extends Entity')
exec(Path(__file__).with_name("gameplay_signatures.py").read_text(encoding="utf8"))
exec(Path(__file__).with_name("passage_signatures.py").read_text(encoding="utf8"))
exec(Path(__file__).with_name("home_signatures.py").read_text(encoding="utf8"))
exec(Path(__file__).with_name("loadout_signatures.py").read_text(encoding="utf8"))
exec(Path(__file__).with_name("water_signatures.py").read_text(encoding="utf8"))
for module in ("departure","sight","wardrobe","tactical","outline"):
    extra=Path(__file__).with_name(module+"_signatures.py")
    exec(extra.read_text(encoding="utf8"))
for name,(path,body,decl,extends) in classes.items():
    p=ROOT/('/'.join(path.split('.'))+'.java')
    p.parent.mkdir(parents=True,exist_ok=True)
    imports=''.join('import '+classes[k][0]+';\n' for k in sorted(set(re.findall(r'\b[A-Z]\w*\b',body+extends))) if k in classes and name!=k)
    p.write_text('package '+path.rsplit('.',1)[0]+';\n'+imports+('' if decl.startswith('@') else 'public ')+decl+' '+name+extends+' { '+body+' }\n',encoding='utf8')

