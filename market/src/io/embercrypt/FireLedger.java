package io.embercrypt;

import java.util.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** One ledger per player's campaign. Rows are fixed, so endless runs cannot
 * grow the save or the packet indefinitely. Amounts are final health points. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class FireLedger {
    // Keep every 3.2 save index stable. RUN and DEEP are disjoint aggregates.
    // LIVE is a scratch row: the latest real combat, independent of current room.
    public static final int RUN=0,FLOOR=1,AREA=6,DEEP=41,WAVE=42,PIRATES=43,ISLAND=44,LIVE=45,ROWS=46;
    public static final int TIME=0,FIGHT=1,TAKEN=2,HURTS=3,HEALED=4,KILLS=5,
        MERCHANT=6,FORGE=7,REROLL=8,MAX=9,DMG=10,OTHER=DMG+63,
        INCENSE=OTHER+1,ACTIVE=OTHER+2,N=ACTIVE+1;
    private static final String KEY="ember_report_";
    private static SimpleChannel network;
    private static volatile Book latest;
    private static final UUID RATE=UUID.fromString("72f7e899-c451-441c-a91f-d3a524b4271e"),
            MULT=UUID.fromString("b7f812c8-6306-454d-90b7-fde265a16fde");
    public static Book current(){return latest;}
    static void reset(){latest=null;}
    public record Book(int origin,int floor,int area,int wave,double[][] rows){
        public boolean endless(){return area==WAVE;}
        public double[] at(int i){return i>=0&&i<rows.length?rows[i]:null;}
        public boolean fighting(){return at(LIVE)!=null&&at(LIVE)[ACTIVE]==1;}
        public double[] combined(){
            // Never total the floor, area, WAVE or LIVE rows a second time.
            double[] sum=new double[N];
            for(int row:new int[]{RUN,DEEP}){
                var part=at(row);
                if(part==null)continue;
                for(int k=0;k<Math.min(ACTIVE,part.length);k++)
                    sum[k]=k==MAX?Math.max(sum[k],part[k]):sum[k]+part[k];
            }
            return sum;
        }
        void write(FriendlyByteBuf buf){
            buf.m_130130_(origin).m_130130_(floor).m_130130_(area).m_130130_(wave);
            for(int i=0;i<ROWS;i++)if(at(i)!=null){
                buf.m_130130_(i+1);
                for(int j=0;j<Math.min(N,rows[i].length);j++)if(rows[i][j]>0)
                    buf.m_130130_(j+1).m_130130_(Float.floatToIntBits((float)Math.min(Float.MAX_VALUE,rows[i][j])));
                buf.m_130130_(0);
            }
            buf.m_130130_(0);
        }
        static Book read(FriendlyByteBuf buf){
            int origin=buf.m_130242_(),floor=buf.m_130242_(),area=buf.m_130242_(),wave=buf.m_130242_();
            if(floor<FLOOR||floor>5||area<AREA||area==DEEP||area>=LIVE||wave<0)
                throw new IllegalArgumentException("report area");
            double[][] tab=new double[ROWS][];
            int prev=-1;
            for(int i;(i=buf.m_130242_()-1)!=-1;){
                if(i<=prev||i>=ROWS)throw new IllegalArgumentException("report row");
                prev=i;int last=-1;double[] row=tab[i]=new double[N];
                for(int j;(j=buf.m_130242_()-1)!=-1;){
                    if(j<=last||j>=N)throw new IllegalArgumentException("report field");
                    last=j;float v=Float.intBitsToFloat(buf.m_130242_());
                    if(Float.isFinite(v)&&v>0)row[j]=v;
                }
            }
            return new Book(origin,floor,area,wave,tab);
        }
    }
    static void register(SimpleChannel c){
        network=c;
        c.registerMessage(16,Book.class,Book::write,Book::read,(msg,handle)->{
            var ctx=handle.get();ctx.enqueueWork(()->latest=msg);ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private final double[][] rows=new double[ROWS][];
    private final BitSet dirty=new BitSet(ROWS);
    int floor=1,area=AREA,wave;
    private long last=Long.MIN_VALUE,sent=Long.MIN_VALUE;
    private boolean complete,notify;
    void load(CompoundTag t){
        last=sent=Long.MIN_VALUE;complete=false;notify=true;dirty.clear();
        floor=Math.max(1,Math.min(5,t.m_128451_(KEY+"floor")));
        area=Math.max(AREA,Math.min(ISLAND,t.m_128451_(KEY+"area")));
        if(area==DEEP)area=AREA;
        wave=Math.max(0,t.m_128451_(KEY+"wave"));
        Arrays.fill(rows,null);
        for(int i=0;i<ROWS;i++){
            String s=t.m_128461_(KEY+i);
            if(s.isEmpty()||s.length()>4096)continue;
            for(String item:s.split(",")){
                int at=item.indexOf('=');
                if(at<=0)continue;
                try{
                    int k=Integer.parseInt(item.substring(0,at));
                    double v=Double.parseDouble(item.substring(at+1));
                    if(k>=0&&k<N&&Double.isFinite(v)&&v>0)ensure(i)[k]=v;
                }catch(NumberFormatException ignored){}
            }
        }
        // A pre-3.3 save knows the latest area but has no separate snapshot.
        if(rows[LIVE]==null&&rows[area]!=null&&rows[area][FIGHT]>0){
            rows[LIVE]=rows[area].clone();
            dirty.set(LIVE);
        }
    }
    void save(CompoundTag t){
        if(t==null||dirty.isEmpty())return;
        t.m_128405_(KEY+"floor",floor);t.m_128405_(KEY+"area",area);t.m_128405_(KEY+"wave",wave);
        for(int i=dirty.nextSetBit(0);i>=0;i=dirty.nextSetBit(i+1)){
            StringJoiner data=new StringJoiner(",");
            if(rows[i]!=null)for(int j=0;j<N;j++)if(rows[i][j]>0)data.add(j+"="+rows[i][j]);
            t.m_128359_(KEY+i,data.toString());
        }
        dirty.clear();
    }
    private double[] ensure(int row){if(rows[row]==null)rows[row]=new double[N];return rows[row];}
    void place(int tier,int node,int endless){
        place(tier,node,endless,0);
    }
    void place(int tier,int node,int endless,int side){
        int f=1+Math.max(0,Math.min(4,tier));
        int a=endless>0?WAVE:side==1?PIRATES:side==2?ISLAND:
            AREA+7*(f-1)+Math.max(0,Math.min(6,node));
        if(a!=area||f!=floor||endless!=wave){
            freeze();
            if(endless>0&&wave!=endless)rows[WAVE]=null;
            floor=f;area=a;wave=endless;dirty.set(a);notify=true;
        }
    }
    private boolean fighting(){return rows[LIVE]!=null&&rows[LIVE][ACTIVE]==1;}
    void freeze(){
        if(!fighting())return;
        rows[LIVE][ACTIVE]=0;
        dirty.set(LIVE);
        notify=true;
    }
    private void begin(){
        if(fighting())return;
        rows[LIVE]=new double[N];
        rows[LIVE][ACTIVE]=1;
        dirty.set(LIVE);
        notify=true;
    }
    private void put(int i,int key,double value){
        var v=ensure(i);
        v[key]=key==MAX?Math.max(v[key],value):v[key]+value;
        dirty.set(i);
    }
    void add(int key,double value){
        if(!(value>0)||!Double.isFinite(value)||key<0||key>=ACTIVE)return;
        // A hit may occur before the first timed tick. Never reset on menu
        // pauses, load screens, revisits or a mere change of selected route.
        if(key==FIGHT||key>=DMG&&key<=OTHER)begin();
        if(fighting())put(LIVE,key,value);
        if(area==WAVE)put(DEEP,key,value);
        else{put(RUN,key,value);put(floor,key,value);}
        put(area,key,value);
    }
    void spend(int kind,int amount){
        if(kind>=0&&kind<=3)add(kind==3?INCENSE:MERCHANT+kind,amount);
    }
    void kill(){add(KILLS,1);}
    Book snapshot(int origin){
        double[][] copy=rows.clone();
        for(int i=0;i<ROWS;i++)if(rows[i]!=null)copy[i]=rows[i].clone();
        return new Book(origin,floor,area,wave,copy);
    }
    void send(ServerPlayer p,int origin){
        if(network!=null)network.send(PacketDistributor.PLAYER.with(()->p),snapshot(origin));
    }
    static void finalReport(ServerPlayer p,int origin){
        var b=owner(p);
        if(b!=null){b.ledger.freeze();b.ledger.save(b.data);b.ledger.send(p,origin);}
    }
    void tick(ServerPlayer p,FireBuild b,Journey r){
        long now=p.m_284548_().m_46467_();
        if(last==now)return;
        last=now;
        boolean done=r.phase()==Journey.Phase.COMPLETE;
        boolean combat=r.phase()==Journey.Phase.COMBAT;
        int side=combat?Voyage.side(r):0;
        if(!done&&r.atlas()!=null)place(r.atlas().tier(),r.node(),Math.max(0,r.endless()),side);
        if(!combat)freeze();
        if(!done&&b.weapon()==Weapon.SPELL&&b.mode==0&&!Passage.travelling(p)&&!Passage.revealing(r)){
            add(TIME,1);
            if(combat&&(side!=0||Encounter.inCourt(r,p)))add(FIGHT,1);
        }
        if(notify||done!=complete||!done&&(sent==Long.MIN_VALUE||now-sent>=10)){
            send(p,r.origin);sent=now;notify=false;
        }
        if(done||!combat&&dirty.get(LIVE)||now%20==0)save(b.data);
        complete=done;
    }
    private static FireBuild owner(ServerPlayer p){
        var r=Raid.PLAYERS.get(p);
        return r!=null&&r.dive!=null&&r.kit.blessings instanceof FireBuild b?b:null;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void injured(LivingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getAmount()>0&&EmberCrypt.vault(p.m_284548_())){
            var b=owner(p);
            if(b!=null&&!b.ledger.complete){
                Journey j=EmberCrypt.current(p.m_284548_());
                if(j!=null&&j.atlas()!=null&&!j.inEndless()){
                    float remaining=b.market.absorb(j.atlas().tier()+1,j.node(),j.phase()==Journey.Phase.COMBAT,e.getAmount());
                    if(remaining<e.getAmount()){
                        e.setAmount(remaining);
                        if(b.data!=null)b.market.save(b.data);
                        if(remaining==0)return;
                    }
                }
                b.ledger.add(TAKEN,Math.min(p.m_21223_(),e.getAmount()));b.ledger.add(HURTS,1);
            }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void restored(LivingHealEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getAmount()>0&&EmberCrypt.vault(p.m_284548_())){
            var b=owner(p);
            if(b!=null&&!b.ledger.complete)b.ledger.add(HEALED,Math.min(p.m_21233_()-p.m_21223_(),e.getAmount()));
        }
    }
    static int bucket(int f,int id){
        if(id<0)return id>=-6?DMG-id-1:OTHER;
        if(FireCard.talent(id)&&f>0&&f<=4)return DMG+6+6*(f-1)+(id==21?5:id-9);
        return id<FireCard.COUNT?DMG+30+id:OTHER;
    }
    public static String label(int bucket){
        int n=bucket-DMG;
        if(n<5)return FireCard.form(n,false);
        if(n==5)return "灼烧";
        if(n<30)return FireCard.name(1+(n-6)/6,(n-6)%6==5?21:9+(n-6)%6);
        return bucket==OTHER?"其他":FireCard.name(0,n-30);
    }
    // Scope native multipliers to one synchronous hit. Never pre-roll or
    // multiply the damage a second time. The normal Apothic handler owns crits.
    private static void adjust(AttributeInstance a,UUID key,double base,double target){
        if(a==null||a.m_22111_(key)!=null||Math.abs(target-base)<1e-8)return;
        boolean zero=base<=0;
        a.m_22118_(new AttributeModifier(key,"EmberCrypt charged orb",zero?target-base:target/base-1,
                zero?AttributeModifier.Operation.ADDITION:AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    static boolean hit(ServerPlayer p,FireBuild b,Mob target,DamageSource source,float amount,int id){
        float before=target.m_21223_();
        int boost=id==-3&&FireRates.fused(b.form,b.levels)?10*FireRates.layers(b.levels):0;
        int previous=b.orbCrit;
        AttributeInstance chance=null,mult=null;
        boolean result;
        try{
            if(boost>0&&Criticals.present(p)){
                double base=p.m_21133_(Criticals.CHANCE),raw=base+boost*.01,damage=p.m_21133_(Criticals.DAMAGE);
                chance=p.m_21051_(Criticals.CHANCE);mult=p.m_21051_(Criticals.DAMAGE);
                adjust(chance,RATE,base,Math.min(1,raw));
                adjust(mult,MULT,damage,damage+Math.max(0,raw-1)*1.5);
            }else b.orbCrit=boost;
            result=target.m_6469_(source,amount);
        }finally{
            b.orbCrit=previous;
            if(chance!=null&&chance.m_22111_(RATE)!=null)chance.m_22120_(RATE);
            if(mult!=null&&mult.m_22111_(MULT)!=null)mult.m_22120_(MULT);
        }
        if(result&&before>0){
            double actual=before-Math.max(0,target.m_21223_());
            b.ledger.add(bucket(b.form,id),actual);
            b.ledger.add(MAX,actual);
        }
        return result;
    }
}

