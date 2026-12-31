package io.embercrypt;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Server-authoritative, owner-only HUD snapshot. No client class references on dedicated servers. */
public final class FireView {
    static final int ACTION=160;
    private static SimpleChannel network;
    private static volatile FireView last;
    public int origin,offer,form,charge,token,coins,price,level,xp,pending;
    public int waiting,streak;
    public boolean autoDraft,deferred,queued;
    public boolean awake,shopping,near,canOpen,nativeMana,recovering,premium;
    public float mana,max,power,regen,cdr,speed,crit,critDmg;
    public int[] levels,hand,timers;
    public int lv(int id){return id>=0&&id<levels.length?levels[id]:0;}
    public int[] resonances(){return FireBuild.resonanceIds(levels);}
    public static FireView current(){return last;}
    static void reset(){last=null;FireCasting.reset();FireTrails.clear();}
    public void act(int code){
        if(code>=0&&code<=17&&this==last&&VaultNet.online())VaultNet.act(ACTION+code,token);
    }
    static void register(SimpleChannel channel){
        network=channel;
        FireCasting.register(channel);
        FireTrails.register(channel);
        channel.registerMessage(13,FireView.class,FireView::encode,FireView::read,(msg,handle)->{
            var ctx=handle.get();
            ctx.enqueueWork(()->{last=msg;});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    void send(ServerPlayer p){
        if(network!=null)network.send(PacketDistributor.PLAYER.with(()->p),this);
    }
    private FireView(){}
    FireView(int origin,int offer,FireBuild b,FireMana mp,boolean eligible){
        this.origin=origin;this.offer=offer;token=b.ticket();form=b.form;charge=b.charge;
        awake=b.awake;shopping=b.shopping;pending=b.pending;
        coins=b.coins();price=b.refreshPrice();level=b.level();xp=b.xp()%Blessings.GOAL;premium=b.premium();
        streak=FireCombat.streak(b);waiting=b.waiting();autoDraft=b.autoDraft;deferred=b.deferred;queued=b.queued;
        near=eligible;canOpen=eligible&&offer==0&&!shopping;
        mana=mp.mana();max=mp.max();power=mp.power();regen=mp.regen();cdr=mp.cdr();speed=mp.speed();
        nativeMana=mp.nativeMana();recovering=b.recovering;crit=b.crit;critDmg=b.critDmg;
        levels=b.levels.clone();hand=b.cards.clone();timers=b.timers.clone();
    }
    void encode(FriendlyByteBuf buf){
        int flags=(awake?1:0)|(shopping?2:0)|(near?4:0)|(canOpen?8:0)|(nativeMana?16:0)|(recovering?32:0)|(premium?64:0);
        flags|=(autoDraft?128:0)|(deferred?256:0)|(queued?512:0);
        for(int i:new int[]{origin,offer,form,charge,token,coins,price,level,xp,pending+1,flags,waiting})buf.m_130130_(i);
        for(float f:new float[]{mana,max,power,regen,cdr,speed,crit,critDmg})buf.m_130130_(Float.floatToIntBits(f));
        for(int i:levels)buf.m_130130_(i);
        for(int i:timers)buf.m_130130_(i);
        buf.m_130130_(hand.length);
        for(int i:hand)buf.m_130130_(i);
        buf.m_130130_(streak);
    }
    static FireView read(FriendlyByteBuf buf){
        FireView v=new FireView();
        v.origin=buf.m_130242_();v.offer=buf.m_130242_();v.form=buf.m_130242_();v.charge=buf.m_130242_();
        v.token=buf.m_130242_();v.coins=buf.m_130242_();v.price=buf.m_130242_();v.level=buf.m_130242_();
        v.xp=buf.m_130242_();v.pending=buf.m_130242_()-1;
        int flags=buf.m_130242_();
        v.awake=(flags&1)!=0;v.shopping=(flags&2)!=0;v.near=(flags&4)!=0;v.canOpen=(flags&8)!=0;
        v.nativeMana=(flags&16)!=0;v.recovering=(flags&32)!=0;v.premium=(flags&64)!=0;
        v.autoDraft=(flags&128)!=0;v.deferred=(flags&256)!=0;v.queued=(flags&512)!=0;v.waiting=buf.m_130242_();
        v.mana=number(buf);v.max=number(buf);v.power=number(buf);v.regen=number(buf);
        v.cdr=number(buf);v.speed=number(buf);v.crit=number(buf);v.critDmg=number(buf);
        v.levels=ints(buf,FireCard.COUNT);v.timers=ints(buf,6);
        int n=buf.m_130242_();
        if(n<0||n>3||v.form<0||v.form>4)throw new IllegalArgumentException("Invalid fire hand");
        v.hand=ints(buf,n);v.streak=buf.m_130242_();
        for(int id:v.hand)if(id<0||id>=FireCard.COUNT)throw new IllegalArgumentException("Invalid card");
        return v;
    }
    private static float number(FriendlyByteBuf buf){return Float.intBitsToFloat(buf.m_130242_());}
    private static int[] ints(FriendlyByteBuf buf,int n){
        int[] a=new int[n];for(int i=0;i<n;i++)a[i]=buf.m_130242_();return a;
    }
}
