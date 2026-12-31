package io.embercrypt;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Visual events only. Server state is separate from the client main-thread inbox. */
public final class FireCasting {
    private FireCasting(){}
    public static final int RELEASE=5;
    private static SimpleChannel channel;
    private record Sent(int form,long tick){}
    private static final Map<ServerPlayer,Sent> active=new WeakHashMap<>();
    private static final ArrayDeque<Pose> inbox=new ArrayDeque<>();

    public record Pose(int id,UUID uuid,int form){
        void encode(FriendlyByteBuf buf){
            long hi=uuid.getMostSignificantBits(),lo=uuid.getLeastSignificantBits();
            buf.m_130130_(id).m_130130_((int)(hi>>>32)).m_130130_((int)hi)
                .m_130130_((int)(lo>>>32)).m_130130_((int)lo).m_130130_(form);
        }
        private static long half(FriendlyByteBuf buf){
            return ((long)buf.m_130242_()<<32)|Integer.toUnsignedLong(buf.m_130242_());
        }
        static Pose read(FriendlyByteBuf buf){
            int id=buf.m_130242_();
            UUID uuid=new UUID(half(buf),half(buf));
            int form=buf.m_130242_();
            if(form<0||form>RELEASE)throw new IllegalArgumentException("Unknown cast pose");
            return new Pose(id,uuid,form);
        }
    }
    static void register(SimpleChannel network){
        channel=network;
        channel.registerMessage(14,Pose.class,Pose::encode,Pose::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{
                if(inbox.size()>=256)inbox.removeFirst();
                inbox.addLast(msg);
            });
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static Pose poll(){return inbox.pollFirst();}
    public static boolean pending(){return !inbox.isEmpty();}
    static void reset(){inbox.clear();}

    static void update(ServerPlayer p,int form){
        if(channel==null)return;
        if(form==0){
            if(active.remove(p)!=null)send(p,0);
            return;
        }
        long tick=p.m_284548_().m_46467_();
        Sent prev=active.get(p);
        // Refresh once a second for observers who came into range mid-channel.
        if(prev!=null&&prev.form==form&&tick>=prev.tick&&tick-prev.tick<20)return;
        active.put(p,new Sent(form,tick));
        send(p,form);
    }
    static void release(ServerPlayer p,int form){
        Sent prev=active.get(p);
        if(form!=2||prev==null||prev.form!=form)return;
        active.remove(p);
        send(p,RELEASE);
    }
    private static void send(ServerPlayer p,int form){
        var packet=new Pose(p.m_19879_(),p.m_20148_(),form);
        for(ServerPlayer viewer:p.m_284548_().m_6907_()){
            if(viewer==p||viewer.m_20280_(p)<=96*96)
                channel.send(PacketDistributor.PLAYER.with(()->viewer),packet);
        }
    }
}
