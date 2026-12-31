package io.embercrypt;

import java.util.*;
import io.embercrypt.mixin.FireFood;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static io.embercrypt.RunCheck.*;

/** Exercises real integrated builds and Forge-shaped doubles, without simulating the renderer. */
public final class FlowCheck {
    static class Persistent extends CompoundTag{
        final CompoundTag data=new CompoundTag();
        public CompoundTag m_128469_(String key){return data;}
    }
    static class Owner extends Player{
        final Persistent root=new Persistent();
        ServerLevel here;
        public CompoundTag getPersistentData(){return root;}
        public ServerLevel m_284548_(){return here;}
    }
    static class Cancel extends CallbackInfo{
        boolean stopped;
        public void cancel(){stopped=true;}
    }
    static void preference(){
        Owner owner=new Owner();
        FireBuild b=create(new CompoundTag());
        b.preferences(owner,false);
        ok(b.autoDraft,"default popup");
        ok(b.act(17,b.ticket(),false,owner,random),"disable");
        b=create(new CompoundTag());
        b.preferences(owner,false);
        ok(!b.autoDraft,"preference survives a new run");
        FireBuild other=create(new CompoundTag());
        other.preferences(new Owner(),false);
        ok(other.autoDraft,"independent per user");
        ok(b.act(17,b.ticket(),false,owner,random)&&b.autoDraft,"enable");
    }
    static void defer(){
        var nbt=new CompoundTag();
        FireBuild b=create(nbt);
        b.xp=6;b.coins=120;b.draft(random);
        ok(b.token()>0&&b.waiting()==1&&b.level()==2&&!b.premium(),"normal upgrade");
        go(b,3);int[] first=b.cards.clone(); int price=b.refreshPrice();
        go(b,15);
        ok(b.token()==0&&price==10&&b.deferred,"pause");
        ok(!b.act(0,b.ticket(),true,p,random),"hidden pick rejected");
        ok(!b.act(3,b.ticket(),true,p,random),"hidden reroll rejected");
        for(int i=0;i<120;i++)b.draft(random);
        ok(Arrays.equals(first,b.cards)&&b.token()==0,"no reopening");
        b.clears=1;b.xp+=10;b.save();
        go(b,4);go(b,34);go(b,5);
        ok(b.lv(14)==1&&b.progress==0&&b.token()==0&&b.deferred,"shop alongside parked hand");
        b=create(nbt);
        ok(Arrays.equals(first,b.cards)&&b.deferred&&!b.premium()&&b.refreshPrice()==price,"reload without turning a normal hand into a premium one");
        ok(b.waiting()==4&&b.level()==5,"unclaimed levels");
        var mp=FireMana.get(p,b);
        FireView view=new FireView(22,0,b,mp,false);
        Buffer buf=new Buffer();view.encode(buf);FireView copy=FireView.read(buf);
        ok(copy.waiting==4&&copy.autoDraft&&copy.deferred&&!copy.queued&&copy.xp==1,"client pending state");
        go(b,16);ok(b.token()>0&&Arrays.equals(first,b.cards),"resume");
        go(b,0);ok(b.xp==11&&b.clears==1&&b.level()==5,"ordinary XP spent first");
        b.draft(random);ok(b.premium(),"next elite hand");
        go(b,17);ok(b.token()>0&&!b.autoDraft,"change setting without losing current hand");
        go(b,19);b.draft(random);
        ok(b.clears==1&&b.xp==11&&b.token()==0&&b.deferred,"manual mode");
        int key=b.ticket();
        ok(b.queue(key)&&!b.queue(key)&&b.queued&&b.token()==0,"combat queues once");
        ok(b.queue(b.ticket())&&!b.queued,"cancel");
        ok(b.queue(b.ticket()),"reserve again");
        b=create(nbt);b.draft(random);
        ok(!b.autoDraft&&!b.queued&&b.mode==1&&b.cards.length==3&&b.token()>0,"safe auto resume at next room");
        go(b,0);b.draft(random);
        ok(b.token()>0&&b.waiting()==2,"continue manual batch");
        go(b,0);ok(b.waiting()==1&&b.xp==1&&b.token()==0,"banked insight");
        ok(!b.chain&&b.queue(b.ticket()),"banked only queued");
        b.draft(random);ok(b.mode==2,"reopen held insight from combat");go(b,18);
        for(int i=0;i<2;i++){
            b.draft(random);if(b.mode==3){promote(b,2);b.draft(random);}
            go(b,0);
        }
        if(b.ascension()){b.draft(random);promote(b,2);}
        ok(b.waiting()==0,"split complete");
        b.xp+=5;b.draft(random);
        ok(b.deferred&&b.token()==0,"next manual batch");
    }
    static void replacement(){
        var nbt=new CompoundTag();
        var b=create(nbt);b.coins=220;go(b,4);go(b,34);go(b,36);go(b,38);
        b.timers[2]=33;
        ok(b.progress==2&&b.coins==160,"only fire counts");
        go(b,35);ok(b.pending==15&&b.coins==160&&b.progress==2,"no early charge");go(b,14);
        ok(b.pending==-1&&b.coins==160&&b.lv(16)==1,"cancel swap");
        go(b,35);go(b,12);ok(b.lv(15)==1&&b.lv(16)==0&&b.coins==140&&b.timers[2]==0&&b.progress==3,"replace once");
        go(b,35);go(b,35);go(b,5);b.draft(random);promote(b,4);
        b.clears=1;b.draft(random);go(b,3);int[] talent=b.cards.clone();int cost=b.refreshPrice();
        go(b,19);b.xp+=5;b.draft(random);ok(b.mode==1,"ordinary hand while holding elite");
        b=create(nbt);b.draft(random);go(b,0);b.draft(random);ok(b.mode==0,"no nagging");
        go(b,16);ok(b.mode==2&&b.refreshPrice()==cost&&Arrays.equals(b.cards,talent),"exact held elite and price");
        go(b,0);ok(b.waiting()==0,"spent once");
    }
    static void recovery()throws Exception{
        var field=EmberCrypt.class.getDeclaredField("VAULT");
        field.setAccessible(true);
        @SuppressWarnings("unchecked") ResourceKey<Level> key=(ResourceKey<Level>)field.get(null);
        Owner owner=new Owner();
        var tick=FireFood.class.getDeclaredMethod("embercrypt$rest",net.minecraft.world.entity.player.Player.class,CallbackInfo.class);
        tick.setAccessible(true);
        var food=new FireFood(){};
        var cb=new Cancel();
        owner.here=new ServerLevel();
        tick.invoke(food,owner,cb);ok(!cb.stopped,"overworld food not affected");
        owner.here=new ServerLevel(){public ResourceKey<Level> m_46472_(){return key;}};
        tick.invoke(food,owner,cb);ok(cb.stopped,"no saturation regen in vault");
        owner.m_5634_(4);ok(owner.hp==16,"direct heals allowed");
        owner.here=new ServerLevel();cb=new Cancel();
        tick.invoke(food,owner,cb);ok(!cb.stopped,"return restores food processing");
    }
    public static void main(String[] args)throws Exception{
        preference();defer();replacement();recovery();
        System.out.println("3.2.0 flow PASS | deferred hand, XP, elite order, shop, reconnect, combat queue, replacement, player preference and dimension-scoped food hook");
    }
}
