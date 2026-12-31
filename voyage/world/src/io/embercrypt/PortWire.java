package io.embercrypt;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Immutable snapshots, never a client-supplied position, reward or vote count. */
public final class PortWire {
    static final int SIZE=64;
    private static volatile int[] last=new int[SIZE];
    private static SimpleChannel net;
    private record Request(int command,int seq) {}
    private record Snapshot(int[] state) {
        void encode(FriendlyByteBuf b){for(int i:state)b.m_130130_(i);}
        static Snapshot read(FriendlyByteBuf b){
            int[] a=new int[SIZE];
            for(int i=0;i<a.length;i++)a[i]=b.m_130242_();
            return new Snapshot(a);
        }
    }
    public static int[] current(){return last;}
    static void reset(){last=new int[SIZE];}
    static void post(ServerPlayer player,int[] data){
        if(net!=null)net.send(PacketDistributor.PLAYER.with(()->player),new Snapshot(data));
    }
    public static void send(int action,int seq){
        if(net!=null&&last[0]!=0&&seq==last[1]&&VaultNet.online())net.sendToServer(new Request(action,seq));
    }
    static void register(SimpleChannel channel){
        net=channel;
        channel.registerMessage(17,Snapshot.class,Snapshot::encode,Snapshot::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->last=msg.state);
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(18,Request.class,(v,b)->{b.m_130130_(v.command);b.m_130130_(v.seq);},
            b->new Request(b.m_130242_(),b.m_130242_()),(msg,handle)->{
                var ctx=handle.get();var player=ctx.getSender();
                if(player!=null)ctx.enqueueWork(()->Voyage.action(player,msg.command,msg.seq));
                ctx.setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
