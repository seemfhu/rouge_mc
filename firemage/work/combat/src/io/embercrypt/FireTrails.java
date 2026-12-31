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
    public static final int ARROW=0, SMALL=1, LARGE=2, ASH=3, BLAST=4, MAGMA=5,
        CLOUD=6, WARN=7, STRIKE=8, FIELD=9, SLASH=10, VORTEX=11, SURGE=12, PROMOTION=13, ORB=14, GATHER=15;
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
                buf.m_130130_((s.id<<4)|s.kind);
                buf.m_130130_(pair(s.x0,s.x,a)).m_130130_(pair(s.y0,s.y,b)).m_130130_(pair(s.z0,s.z,c));
            }
        }
        static Batch read(FriendlyByteBuf buf){
            int origin=buf.m_130242_(),room=buf.m_130242_(),node=buf.m_130242_();
            int a=buf.m_130242_(),b=buf.m_130242_(),c=buf.m_130242_(),n=buf.m_130242_();
            if(n<1||n>LIMIT)throw new IllegalArgumentException("Bad visual sample count");
            var traces=new ArrayList<Trace>(n);
            for(int i=0;i<n;i++){
                int header=buf.m_130242_(),id=header>>>4,k=header&15;
                if(id<1||k==ASH&&id>2047||k==BLAST&&id>9||
                        k==ORB&&((id&255)==0||(id&255)>192)||
                        k>=CLOUD&&k!=ORB&&((id&255)<1||(id&255)>200||(id>>>8&255)==0)||
                        k==PROMOTION&&(id>>>16<1||id>>>16>4))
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
    // Stationary effects carry one start position. Size is encoded in sixteenths;
    // the client clocks its own particles. No per-particle server packets.
    private void pulse(int kind,double x,double y,double z,double radius,int ticks,int detail){
        int shape=(detail<<16)|(Math.max(1,Math.min(255,(int)Math.round(radius*16)))<<8)
                |Math.max(1,Math.min(200,ticks));
        add(shape,kind,x,y,z,x,y,z);
    }
    // Only one orb sample per paid cast per tick. Its visual identity survives
    // launch. Reserve eight bits for the current diameter in 1/64 block units.
    void orb(int serial,double size,double ax,double ay,double az,double x,double y,double z){
        int packed=((serial&0x7ffff)<<8)|Math.max(1,Math.min(192,(int)Math.round(size*64)));
        add(packed,ORB,ax,ay,az,x,y,z);
    }
    void gather(double x,double y,double z,double r,int age){
        pulse(GATHER,x,y,z,r,1,age&1023);
    }
    void cloud(double x,double y,double z,int ticks){pulse(CLOUD,x,y,z,1,ticks,0);}
    void warn(double x,double y,double z,double radius,int ticks){pulse(WARN,x,y,z,radius,ticks,0);}
    void strike(double x,double y,double z){pulse(STRIKE,x,y,z,1,1,0);}
    void field(double x,double y,double z,double radius,int ticks){pulse(FIELD,x,y,z,radius,ticks,0);}
    void slash(double x,double y,double z,double angle,double radius,int degrees){
        pulse(SLASH,x,y,z,radius,8,(degrees>120?512:0)+Math.floorMod((int)Math.round(Math.toDegrees(angle)),360));
    }
    void vortex(double x,double y,double z,double radius,int ticks){pulse(VORTEX,x,y,z,radius,ticks,0);}
    void surge(double x,double y,double z,double radius){pulse(SURGE,x,y,z,radius,8,0);}
    public static void promote(ServerPlayer p,int form){
        if(channel==null||p==null||form<1||form>4)return;
        var r=EmberCrypt.current(p.m_284548_());
        if(r==null)return;
        double x=p.m_20185_(),y=p.m_20186_(),z=p.m_20189_();
        FireTrails display=new FireTrails(x,y,z);
        display.pulse(PROMOTION,x,y,z,2,30,form);
        display.send(p,r);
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
