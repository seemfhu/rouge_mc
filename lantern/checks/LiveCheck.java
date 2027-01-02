package io.embercrypt;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;
import net.minecraft.client.gui.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.*;
import static io.embercrypt.FireLedger.*;
import static io.embercrypt.RunCheck.*;

/** Real mod hit accounting, Book codec, client handler and UI. Minecraft GUI,
 * monster health and transport are minimal test doubles, with no live Forge. */
public final class LiveCheck extends GuiGraphics {
    final ArrayList<String> words=new ArrayList<>();
    int gauge;
    static Method live,watch;
    static final int ORIGIN=-512;

    static final class Channel extends SimpleChannel {
        Consumer<Object> client;
        @Override public <M> IndexedMessageCodec.MessageHandler<M> registerMessage(int id,Class<M> type,
                BiConsumer<M,FriendlyByteBuf> encode,Function<FriendlyByteBuf,M> decode,
                BiConsumer<M,Supplier<NetworkEvent.Context>> handle,Optional<NetworkDirection> dir){
            ok(id==16&&Book.class.equals(type)&&dir.orElseThrow()==NetworkDirection.PLAY_TO_CLIENT,"report registration");
            client=msg->{
                Buffer buf=new Buffer();
                encode.accept(type.cast(msg),buf);
                M copy=decode.apply(buf);
                ok(buf.ints.isEmpty(),"trailing bytes");
                boolean[] done=new boolean[1];
                handle.accept(copy,()->new NetworkEvent.Context(){
                    @Override public CompletableFuture<Void> enqueueWork(Runnable r){
                        r.run();
                        return CompletableFuture.completedFuture(null);
                    }
                    @Override public void setPacketHandled(boolean v){done[0]=v;}
                });
                ok(done[0]&&current()==copy,"not applied on client");
            };
            return null;
        }
        @Override public <M> void send(PacketDistributor.PacketTarget ignored,M msg){client.accept(msg);}
    }
    @Override public int m_280488_(Font f,String s,int x,int y,int color){
        words.add(s);
        return 0;
    }
    @Override public void m_280509_(int x,int y,int x2,int y2,int color){
        if(x==300&&x2<=309&&y>=46&&y2<=55&&color==0xffffbb69)gauge+=(x2-x)*(y2-y);
    }
    static VaultNet.Frame frame(int origin,int offer){
        return new VaultNet.Frame(7,Journey.Phase.COMBAT.ordinal(),40,0,0,offer,0,0,0,0,0,10,origin,0,0)
                .route(-2098266112|13,1,0);
    }
    void render(VaultNet.Frame frame,int y) throws Exception {
        words.clear();
        gauge=0;
        live.invoke(null,this,320,180,frame,310,y);
    }
    boolean click(VaultNet.Frame f,int y) throws Exception {return (Boolean)live.invoke(null,null,320,180,f,310,y);}
    void contains(String... value){for(String wanted:value)ok(words.contains(wanted),"missing "+wanted+" in "+words);}
    public static void main(String[] args) throws Exception {
        var type=Class.forName("io.embercrypt.client.FireReport");
        live=type.getDeclaredMethod("live",GuiGraphics.class,int.class,int.class,VaultNet.Frame.class,int.class,int.class);
        live.setAccessible(true);
        var row=Class.forName(type.getName()+"$Row");
        watch=Class.forName(type.getName()+"$Trace").getDeclaredMethod("watch",VaultNet.Frame.class,Book.class,row,long.class);
        watch.setAccessible(true);
        var out=System.out;
        var capture=new ByteArrayOutputStream();
        try{
            System.setOut(new PrintStream(capture));
            new LiveCheck().run();
        }finally{System.setOut(out);}
        String messages=capture.toString();
        out.print(messages);
        ok(messages.lines().filter(s->s.contains("[EC-REPORT]")).count()==4&&messages.contains("event=mismatch")
           &&messages.contains("event=start ")&&messages.contains("event=hit ")&&messages.contains("event=freeze "),
           "expected four transitions: "+messages);
        out.println("PASS live hit/DoT → packet #16 → HUD; mismatch, delayed state, grouped amounts, clock, square gauge, input and logging");
    }
    void run() throws Exception {
        register(new Channel());
        reset();
        var b=create(new CompoundTag());
        var ledger=b.ledger;
        ledger.place(2,1,0);
        var frame=frame(ORIGIN,0);
        render(frame,0);contains("同步中");
        ledger.send(p,ORIGIN+1);
        render(frame,0);contains("同步中");
        for(int i=0;i<10;i++)watch.invoke(null,frame,current(),null,System.nanoTime()+3_000_000_000L);
        ledger.send(p,ORIGIN);
        render(frame,0);contains("待战");
        ok(!words.contains("同步中"),"valid snapshot marked missing");
        ledger.add(FIGHT,20);
        ledger.send(p,ORIGIN);
        render(frame,0);contains("本战","等待伤害","00:01");
        var mob=new ReportCheck.Dummy();
        mob.hp=200;
        for(int k=0;k<4;k++){
            ok(hit(p,b,mob,null,4-k,-1-k),"damage "+k);
        }
        ok(hit(p,b,mob,null,10,-6),"DoT");
        ledger.send(p,ORIGIN);
        for(int i=0;i<200;i++)render(frame,0);
        contains("本战","20","灼烧","50%","20%","15%","其他","00:01");
        render(frame,48);contains("10","50%","20");
        render(frame,87);contains("3","15%","20");
        ok(!click(frame,48),"body captured movement");
        ok(click(frame,37),"collapse");
        render(frame,48);contains("本战","00:01");
        ok(words.size()==2&&gauge==41,"compact labels/gauge "+gauge+" "+words);
        ok(click(frame,37),"expand");
        ledger.add(OTHER,50);
        ledger.send(p,ORIGIN);
        render(frame,0);contains("70","其他");
        ok(Collections.frequency(words,"其他")==1,"other grouped twice");
        render(frame,87);contains("53");
        ledger.freeze();
        ledger.send(p,ORIGIN);
        render(frame,0);contains("上战","70","00:01");
        ledger.place(3,2,0);
        ledger.send(p,ORIGIN);
        render(frame,0);contains("上战","70","00:01");
        render(frame(ORIGIN,99),0);ok(words.isEmpty(),"report over draft");
        render(frame(ORIGIN-1,0),0);contains("同步中");
        ok(!words.contains("70"),"stale origin");
    }
}
