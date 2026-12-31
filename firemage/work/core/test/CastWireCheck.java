package io.embercrypt;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.*;
import io.embercrypt.FireCasting.Pose;

/** Exercises the registered message codec and receiver, not a second protocol implementation. */
public final class CastWireCheck {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}

    private static final class Wire extends FriendlyByteBuf {
        final ArrayDeque<Integer> values=new ArrayDeque<>();
        public FriendlyByteBuf m_130130_(int n){values.add(n);return this;}
        public int m_130242_(){return values.remove();}
    }
    private static final class Context extends NetworkEvent.Context {
        boolean handled;
        final ArrayDeque<Runnable> queued=new ArrayDeque<>();
        public void setPacketHandled(boolean value){handled=value;}
        public CompletableFuture<Void> enqueueWork(Runnable task){
            queued.add(task);return CompletableFuture.completedFuture(null);
        }
    }
    private static final class Recipient extends PacketDistributor.PacketTarget {
        final ServerPlayer player;
        Recipient(ServerPlayer p){player=p;}
    }
    private static final class Targeting extends PacketDistributor<ServerPlayer> {
        public PacketTarget with(Supplier<ServerPlayer> p){return new Recipient(p.get());}
    }
    private static final class Link extends SimpleChannel {
        int registrations,count;
        Consumer<Pose> receive;
        final Map<ServerPlayer,List<Pose>> sent=new IdentityHashMap<>();
        @Override public <M> IndexedMessageCodec.MessageHandler<M> registerMessage(
                int id,Class<M> type,BiConsumer<M,FriendlyByteBuf> encode,
                Function<FriendlyByteBuf,M> decode,BiConsumer<M,Supplier<NetworkEvent.Context>> handler,
                Optional<NetworkDirection> direction){
            check(++registrations==1&&id==14&&type==Pose.class,"wrong packet id or class");
            check(direction.equals(Optional.of(NetworkDirection.PLAY_TO_CLIENT)),"pose must be clientbound");
            receive=pose->{
                Wire buf=new Wire();
                encode.accept(type.cast(pose),buf);
                M decoded=decode.apply(buf);
                check(pose.equals(decoded)&&buf.values.isEmpty(),"pose round trip "+pose);
                Context ctx=new Context();
                handler.accept(decoded,()->ctx);
                check(ctx.handled&&ctx.queued.size()==1,"pose not enqueued once on the client thread");
                ctx.queued.forEach(Runnable::run);
            };
            return null;
        }
        @Override public <M> void send(PacketDistributor.PacketTarget target,M packet){
            check(target instanceof Recipient&&packet instanceof Pose,"unexpected send");
            sent.computeIfAbsent(((Recipient)target).player,k->new ArrayList<>()).add((Pose)packet);
            count++;
        }
        void expect(Actor source,int form,Actor... viewers){
            expectCone(source,form,0,viewers);
        }
        void expectCone(Actor source,int form,int cone,Actor... viewers){
            Pose expected=new Pose(source.id,source.m_20148_(),form,cone);
            check(sent.size()==viewers.length,"expected "+viewers.length+" recipients for "+expected+", got "+sent);
            for(Actor viewer:viewers)
                check(List.of(expected).equals(sent.get(viewer)),"missing/duplicated update for "+viewer.id+" in "+sent);
            sent.clear();
        }
        void silent(){check(sent.isEmpty(),"unexpected duplicate pose "+sent);}
    }

    private static final class World extends ServerLevel {
        long time=300;
        final List<ServerPlayer> players=new ArrayList<>();
        public long m_46467_(){return time;}
        public List<ServerPlayer> m_6907_(){return players;}
    }
    private static final class Actor extends ServerPlayer {
        final World world;final int id;final double x,z;
        Actor(World world,int id,double x,double z){
            this.world=world;this.id=id;this.x=x;this.z=z;world.players.add(this);
        }
        public int m_19879_(){return id;}
        public ServerLevel m_284548_(){return world;}
        public Level m_9236_(){return world;}
        public double m_20185_(){return x;}
        public double m_20189_(){return z;}
    }
    private static void packets(Link link){
        check(link.registrations==1&&link.receive!=null,"missing cast registration");
        UUID id=UUID.fromString("f019bb34-8000-42fe-9a37-ffff900d70d2");
        FireCasting.reset();
        check(FireCasting.poll()==null,"empty queue expected");
        for(int i=0;i<=5;i++){
            Pose event=new Pose(123456789,id,i);
            link.receive.accept(event);
            check(event.equals(FireCasting.poll())&&FireCasting.poll()==null,"pose queue "+i);
        }
        Pose breath=new Pose(13,id,3,FireCasting.cone(-91.6f,75,15));
        link.receive.accept(breath);
        check(breath.equals(FireCasting.poll())&&breath.yaw()==268&&breath.half()==75&&breath.range()==15,
            "upgraded breath cone codec");
        for(int cone:new int[]{-1,1,FireCasting.cone(90,76,9),FireCasting.cone(270,30,16)}){
            try{link.receive.accept(new Pose(13,id,3,cone));throw new AssertionError("bad cone accepted");}
            catch(IllegalArgumentException expected){}
        }
        link.receive.accept(new Pose(13,id,4));
        FireCasting.reset();
        check(FireCasting.poll()==null,"stale pose after reset");
        for(int bad:new int[]{-1,6}){
            try{
                link.receive.accept(new Pose(13,id,bad));
                throw new AssertionError("invalid pose accepted");
            }catch(IllegalArgumentException expected){}
        }
        for(int i=0;i<260;i++)link.receive.accept(new Pose(i+1,id,1));
        for(int i=4;i<260;i++)check(new Pose(i+1,id,1).equals(FireCasting.poll()),"bounded FIFO");
        check(FireCasting.poll()==null,"inbox overflow");
    }
    private static void sends(Link link){
        World room=new World();
        Actor self=new Actor(room,18,0,0),near=new Actor(room,19,0,95.99);
        new Actor(room,20,96.01,0);
        new Actor(room,21,70,70); // outside the radius even though within its square
        new Actor(new World(),22,0,0);
        FireCasting.update(self,0);link.silent();
        FireCasting.update(self,1);link.expect(self,1,self,near);
        for(int i=1;i<=40;i++){
            room.time++;
            FireCasting.update(self,1);
            if(i%20==0)link.expect(self,1,self,near);else link.silent();
            FireCasting.update(self,1);link.silent(); // same game tick
        }
        check(link.count==6,"1 start and 2 heartbeats for two players");
        room.time++;
        int cone=FireCasting.cone(8,30,9);
        FireCasting.update(self,3,cone);link.expectCone(self,3,cone,self,near);
        room.time++;
        FireCasting.update(self,3,cone);link.silent();
        cone=FireCasting.cone(-120,75,15);
        FireCasting.update(self,3,cone);link.expectCone(self,3,cone,self,near);
        room.time++;
        FireCasting.update(self,4);link.expect(self,4,self,near);
        FireCasting.update(self,0);link.expect(self,0,self,near);
        FireCasting.update(self,0);link.silent();
        room.time+=21;FireCasting.update(self,0);link.silent();
        FireCasting.update(self,2);link.expect(self,2,self,near);
        room.time++;
        FireCasting.release(self,2);link.expect(self,5,self,near);
        FireCasting.release(self,2);FireCasting.update(self,0);link.silent();
        room.time+=21;FireCasting.release(self,2);FireCasting.update(self,0);link.silent();
        check(link.count==18,"exact delivery count, got "+link.count);
        room.players.remove(near);
        FireCasting.update(self,2);link.expect(self,2,self);
        FireCasting.update(self,0);link.expect(self,0,self);
        FireCasting.release(self,2);link.silent();
        check(link.count==20,"audience must follow current room list");
    }
    public static void main(String[] args)throws Exception {
        var field=VaultNet.class.getDeclaredField("channel");field.setAccessible(true);
        var casting=FireCasting.class.getDeclaredField("channel");casting.setAccessible(true);
        Object original=field.get(null),oldCast=casting.get(null);var distributor=PacketDistributor.PLAYER;
        try{
            Link link=new Link();PacketDistributor.PLAYER=new Targeting();field.set(null,link);
            FireCasting.register(link);
            packets(link);sends(link);
        }finally{
            FireCasting.reset();field.set(null,original);casting.set(null,oldCast);PacketDistributor.PLAYER=distributor;
        }
        System.out.println("PASS cast wire: 6 poses, upgraded breath cone and turning, 20-tick heartbeat, 96-block audience, 20 deliveries");
    }
}
