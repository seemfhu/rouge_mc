package io.embercrypt;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** One clientbound display list per active caster/tick. Endpoints come from
 * the same flight step that performed collision, including splits and turns.
 * Packed coordinates are relative to a nearby block, never world floats. */
public final class FireTrails {
    public static final int ARROW=0, SMALL=1, LARGE=2, ASH=3, BLAST=4;
    private static final int LIMIT=96, SCALE=256;
    private static SimpleChannel channel;
    private static final ArrayDeque<Batch> queue=new ArrayDeque<>();
    private static int serial;
    static int nextId(){return serial=serial%0x07ffffff+1;}
    public record Trace(int id,int kind,double x0,double y0,double z0,double x,double y,double z){}
    public record Batch(int origin,int room,int node,int a,int b,int c,List<Trace> traces){
        private static int pair(double u,double v,int offset){
            return ((int)Math.round((u-offset)*SCALE)<<16)|((int)Math.round((v-offset)*SCALE)&65535);
        }
        private static double high(int n,int base){return base+(n>>16)/(double)SCALE;}
        private static double low(int n,int base){return base+(short)n/(double)SCALE;}
        void write(FriendlyByteBuf buf){
            buf.m_130130_(origin).m_130130_(room).m_130130_(node).m_130130_(a).m_130130_(b).m_130130_(c).m_130130_(traces.size());
            for(Trace s:traces){
                buf.m_130130_((s.id<<3)|s.kind);
                buf.m_130130_(pair(s.x0,s.x,a)).m_130130_(pair(s.y0,s.y,b)).m_130130_(pair(s.z0,s.z,c));
            }
        }
        static Batch read(FriendlyByteBuf buf){
            int origin=buf.m_130242_(),room=buf.m_130242_(),node=buf.m_130242_();
            int a=buf.m_130242_(),b=buf.m_130242_(),c=buf.m_130242_(),n=buf.m_130242_();
            if(n<1||n>LIMIT)throw new IllegalArgumentException("Bad visual sample count");
            var traces=new ArrayList<Trace>(n);
            for(int i=0;i<n;i++){
                int header=buf.m_130242_(),id=header>>>3,k=header&7;
                if(k>BLAST||id<1||k==ASH&&id>2047||k==BLAST&&id>7)
                    throw new IllegalArgumentException("Bad visual sample");
                int x=buf.m_130242_(),y=buf.m_130242_(),z=buf.m_130242_();
                traces.add(new Trace(id,k,high(x,a),high(y,b),high(z,c),low(x,a),low(y,b),low(z,c)));
            }
            return new Batch(origin,room,node,a,b,c,traces);
        }
    }
    static void register(SimpleChannel link){
        channel=link;
        link.registerMessage(15,Batch.class,Batch::write,Batch::read,(batch,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{
                if(queue.size()>=32)queue.removeFirst();
                queue.addLast(batch);
            });
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static Batch poll(){return queue.pollFirst();}
    public static void clear(){queue.clear();}
    private final int a,b,c;
    private final ArrayList<Trace> samples=new ArrayList<>();
    FireTrails(double x,double y,double z){a=(int)Math.floor(x);b=(int)Math.floor(y);c=(int)Math.floor(z);}
    private boolean nearby(double x,double y,double z){
        return Math.abs(x-a)<127&&Math.abs(y-b)<127&&Math.abs(z-c)<127;
    }
    void add(int id,int kind,double x0,double y0,double z0,double x,double y,double z){
        if(samples.size()<LIMIT&&nearby(x0,y0,z0)&&nearby(x,y,z))
            samples.add(new Trace(id,kind,x0,y0,z0,x,y,z));
    }
    boolean embers(double x,double y,double z,int count,double spread){
        if(channel==null)return false;
        int info=(Math.min(15,count)<<7)|Math.min(127,(int)Math.round(spread*128));
        add(info,ASH,x,y,z,x,y,z);
        return true;
    }
    void send(ServerPlayer p,Journey r){
        if(channel==null||samples.isEmpty())return;
        Batch packet=new Batch(r.origin,r.id(),r.node(),a,b,c,samples);
        for(ServerPlayer viewer:p.m_284548_().m_6907_()){
            if(viewer==p||viewer.m_20280_(p)<=64*64)
                channel.send(PacketDistributor.PLAYER.with(()->viewer),packet);
        }
    }
}
