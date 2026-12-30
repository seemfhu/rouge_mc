package io.embercrypt;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.player.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.CommandStorage;
import net.minecraftforge.client.event.*;
import com.mojang.brigadier.context.CommandContext;
import io.embercrypt.client.VaultView;

/** Test doubles exercise mod logic and linking only, not Mojang or Forge behavior. */
public class RuntimeTest {
    static void check(boolean p){if(!p)throw new AssertionError();}
    static class Tag extends CompoundTag{
        Map<String,Double> v=new HashMap<>();
        final Map<String,CompoundTag> children=new HashMap<>();
        public CompoundTag m_128469_(String s){return children.getOrDefault(s,new CompoundTag());}
        public net.minecraft.nbt.Tag m_128365_(String s,net.minecraft.nbt.Tag t){return children.put(s,(CompoundTag)t);}
        public void m_128347_(String s,double f){v.put(s,f);}
        public double m_128459_(String s){return v.get(s);}
        public boolean m_128441_(String s){return v.containsKey(s)||children.containsKey(s);}
        public void m_128473_(String s){v.remove(s);}
    }
    static class World extends ServerLevel{
        ResourceKey<Level> id;
        public ResourceKey<Level> m_46472_(){return id;}
        public MinecraftServer m_7654_(){return server;}
        public BlockState m_8055_(net.minecraft.core.BlockPos pos){return new BlockState();}
    }
    static World over=new World(),vault=new World();
    static class Player extends ServerPlayer{
        World place=over;
        Tag data=new Tag();
        double x=641.75,y=71.3,z=-130.42;float yaw=20,pitch=-7;
        public CompoundTag getPersistentData(){return data;}
        public ServerLevel m_284548_(){return place;}
        public double m_20185_(){return x;}
        public double m_20186_(){return y;}
        public double m_20189_(){return z;}
        public float m_146908_(){return yaw;}
        public float m_146909_(){return pitch;}
        public void m_8999_(ServerLevel w,double px,double py,double pz,float a,float b){
            place=(World)w;x=px;y=py;z=pz;yaw=a;pitch=b;
        }
    }
    static Player player=new Player();
    static CommandSourceStack src=new CommandSourceStack(){
        public CommandSourceStack m_81327_(ServerLevel l){return this;}
        public CommandSourceStack m_81324_(){return this;}
        public MinecraftServer m_81377_(){return server;}
        public ServerPlayer m_81375_(){return player;}
    };
    static class Server extends MinecraftServer{
        public ServerLevel m_129783_(){return over;}
        public ServerLevel m_129880_(ResourceKey<Level> k){vault.id=k;return vault;}
        public CommandSourceStack m_129893_(){return src;}
        public Commands m_129892_(){return new Commands();}
        public CommandStorage m_129897_(){
            return new CommandStorage(){public CompoundTag m_78044_(ResourceLocation key){return new CompoundTag();}};
        }
    }
    static Server server=new Server();
    static int invoke(String method)throws Exception{
        CommandContext<CommandSourceStack> ctx=new CommandContext<>(){
            public CommandSourceStack getSource(){return src;}
        };
        var fn=EmberCrypt.class.getDeclaredMethod(method,CommandContext.class);fn.setAccessible(true);
        return (int)fn.invoke(null,ctx);
    }
    static class Local extends LocalPlayer{
        float yaw,pitch;
        public float m_146908_(){return yaw;}
        public void m_146922_(float f){yaw=f;}
        public void m_146926_(float f){pitch=f;}
    }
    public static void main(String[]args)throws Exception{
        BuiltInRegistries.f_256975_=id->new Block(){public BlockState m_49966_(){return new BlockState();}};
        over.id=ResourceKey.m_135785_(null,new ResourceLocation("minecraft","overworld"));
        check(invoke("enter")==1&&player.place==vault&&player.y>96);
        check(invoke("enter")==0&&player.data.v.size()==5);
        player.y=80;
        check(invoke("rescue")==1&&player.y>96);
        check(invoke("leave")==1&&player.place==over&&player.data.v.isEmpty());
        check(player.x==641.75&&player.y==71.3&&player.z==-130.42&&player.yaw==20&&player.pitch==-7);
        var mc=Minecraft.m_91087_();
        check(!VaultView.active());
        mc.f_91073_=new ClientLevel(){public ResourceKey<Level> m_46472_(){return vault.id;}};
        check(VaultView.active());
        Local who=new Local();mc.f_91074_=who;
        for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++){
            if(a==0&&b==0)continue;
            Input in=new Input();in.f_108567_=a;in.f_108566_=b;
            VaultView.movement(new MovementInputUpdateEvent(){public Input getInput(){return in;}});
            double rel=Math.toRadians(who.yaw-135),norm=Math.hypot(a,b);
            check(Math.abs(Math.cos(rel)-a/norm)<1e-6&&Math.abs(-Math.sin(rel)-b/norm)<1e-6);
            check(in.f_108566_==0&&in.f_108567_==1);
        }
        InputEvent.Key v=new InputEvent.Key(){public int getAction(){return 1;}public int getKey(){return Boolean.getBoolean("test.iron")?295:86;}};
        VaultView.key(v);check(!VaultView.active());VaultView.key(v);check(VaultView.active());
        mc.f_91073_=new ClientLevel(){public ResourceKey<Level> m_46472_(){return over.id;}};
        check(!VaultView.active());
        for(String name:new String[]{"VaultCamera","VaultProjection","VaultFrustum"})Class.forName("io.embercrypt.mixin."+name);
        System.out.println("Pass (test doubles): travel, origin protection, rescue, 8 movement directions, dimension check and view toggle.");
    }
}
