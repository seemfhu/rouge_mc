package io.embercrypt;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

public class RunCheck {
    static class Player extends ServerPlayer{
        float hp=12;
        @Override public float m_21223_(){return hp;}
        @Override public void m_5634_(float n){hp=Math.min(20,hp+n);}
    }
    static class Buffer extends FriendlyByteBuf {
        ArrayDeque<Integer> ints=new ArrayDeque<>();
        @Override public FriendlyByteBuf m_130130_(int n){ints.add(n);return this;}
        @Override public int m_130242_(){return ints.remove();}
    }
    static final Player p=new Player();
    static final Random random=new Random(3119);
    static void ok(boolean x,String test){if(!x)throw new AssertionError(test);}
    static FireBuild create(CompoundTag t){
        var k=new Kit(null);var b=(FireBuild)k.blessings;
        b.bind(t);b.equip(Weapon.SPELL,1);return b;
    }
    static void go(FireBuild b,int command){
        int token=b.ticket();
        ok(b.act(command,token,true,p,random),"command "+command+" rejected");
        ok(!b.act(command,token,true,p,random),"ticket replay");
    }
    static void market(){
        for(int f=0;f<4;f++){
            int station=Math.min(f+1,3);
            var r=Journey.mapped(2048,Moon.EXPEDITION+529,f,station,Moon.mark(0,station),Journey.Phase.OPEN);
            ok(FireHooks.eligible(r),"market "+f);
            if(f<3){
                ok(Expedition.site(r.atlas(),station).equals(new String[]{"鱼市","巡堤站","补给船"}[f]),"station name");
                var end=Journey.mapped(2048,Moon.EXPEDITION+529,f,6,Moon.mark(0,6),Journey.Phase.OPEN);
                ok(FireHooks.eligible(end),"end "+f);
            }
            ok(!FireHooks.eligible(Journey.mapped(2048,Moon.EXPEDITION+529,f,station,0,Journey.Phase.COMBAT)),"combat");
            ok(!FireHooks.eligible(Journey.mapped(2048,Moon.EXPEDITION+529,f,station,0,Journey.Phase.OPEN)),"uncleared");
        }
        ok(!FireHooks.market(4,3),"storm court");
    }
    static void transfer(){
        var nbt=new CompoundTag();FireBuild b=create(nbt);
        ok(b.coins()==30,"forge reserve");
        ok(!b.act(4,b.ticket(),false,p,random),"remote terminal");
        go(b,4);ok(b.shopping&&b.token()>0,"market pauses");go(b,6);
        ok(b.coins()==0&&b.form==1,"initial");
        ok(!b.act(7,b.ticket(),true,p,random),"insufficient gold");
        b.coins=200;go(b,10);ok(b.awake&&b.coins==140,"awaken");
        ok(!b.act(10,b.ticket(),true,p,random),"awake twice");
        b.levels[9]=2;b.levels[10]=3;b.levels[15]=2;
        go(b,7);go(b,8);ok(b.range()==15,"breath reach");go(b,9);go(b,5);
        ok(b.form==4&&b.awake&&b.lv(9)==2&&b.lv(15)==2&&b.coins==80,"reforge");
        b.reserve=23.456f;b.recovering=true;b.timers[1]=73;b.save();
        b=create(nbt);
        ok(b.form==4&&b.awake&&b.lv(9)==2&&b.lv(15)==2&&b.coins==80&&b.timers[1]==73&&b.reserve==23.456f&&b.range()==16,"reload");
        b.levels[0]=5;b.xp=5;b.draft(random);
        ok(b.cards[0]==20,"rage unlock");
        go(b,0);ok(b.lv(20)==1&&b.critChance()==60,"rage rewards");
        b.levels[3]=3;b.wounded=true;b.xp=5;b.cards=new int[]{3};go(b,0);
        ok(b.levels[3]==3&&p.hp==20&&b.rank(Blessings.Card.MEND)==3,"heal at cap");
        b.levels[16]=1;b.levels[17]=3;
        b.cards=new int[]{18,11,4};b.xp=5;go(b,0);
        ok(b.pending==18&&b.xp()==5&&b.lv(18)==0,"pending");
        go(b,14);ok(b.pending==-1&&b.lv(15)>0&&b.xp()==5,"cancel");
        go(b,0);go(b,11);
        ok(b.lv(15)==0&&b.lv(18)==1&&b.xp()==0&&b.timers[1]==0,"swap");
        var mp=FireMana.get(p,b);
        b.focus(FireHooks.book(p,new Weapon.BookView(6,Skill.FIRE,10)),Skill.FIRE);
        ok(Math.abs(mp.power()-1.1f)<1e-5,"book");
        b.clears=1;b.draft(random);
        FireView v=new FireView(1024,b.token(),b,mp,true);v.streak=41;
        Buffer buf=new Buffer();v.encode(buf);var copy=FireView.read(buf);
        ok(Arrays.equals(copy.hand,v.hand)&&Arrays.equals(copy.levels,v.levels)&&copy.mana==v.mana&&copy.token==v.offer&&copy.streak==41&&copy.premium&&copy.awake&&buf.ints.isEmpty(),"codec");
        b=create(nbt);ok(Arrays.equals(b.cards,v.hand)&&b.premium(),"resume hand");
        int id=b.cards[0],n=b.lv(id);go(b,0);
        ok(b.lv(id)==Math.min(FireCard.cap(id),n+2)&&b.clears==0,"double");
    }
    static void migration(){
        var t=new CompoundTag(); t.m_128405_("HEART",2);t.m_128405_("CHAIN",3);t.m_128405_("coins",17);
        FireBuild b=create(t);
        ok(b.lv(2)==2&&b.refund==3&&b.coins==47,"migration");
        b=create(t);ok(b.refund==3&&b.coins==47,"one time");
    }
    static void draftRules(){
        var t=new CompoundTag();
        FireBuild b=create(t);
        ok(!b.allowed(7)&&!b.allowed(8),"no idle echo/haste picks");
        b.levels[14]=1;
        ok(b.allowed(7)&&!b.allowed(8),"first resonance opens cooldown");
        b.form=1;
        ok(b.allowed(7)&&b.allowed(8),"channel opens efficiency");
        b.form=0;b.levels[14]=0;
        b.levels[7]=2;b.levels[8]=3;
        b.cards=new int[]{7,8,5};b.xp=5;b.save();
        b=create(t);
        ok(b.lv(7)==2&&b.lv(8)==3,"old ranks preserved");
        ok(Arrays.equals(b.cards,new int[]{5}),"stale unplayable drafts removed");
    }
    static void runs(){
        for(int run=0;run<400;run++){
            var n=new CompoundTag();var b=create(n);
            for(int i=0;i<45;i++){
                if(i==2||i==20){
                    b.coins+=90;go(b,4);go(b,6+((run+(i==20?1:0))%4));if(!b.awake)go(b,10);go(b,5);
                }
                for(int j=0;j<5;j++)b.kill();
                b.draft(random);
                if(b.cards.length==0)break;
                ok(Arrays.stream(b.cards).distinct().count()==b.cards.length,"duplicates");
                if(i%4==0&&b.refreshPrice()>0&&b.coins()>=b.refreshPrice()){
                    int gold=b.coins(),cost=b.refreshPrice();
                    var old=b.cards;go(b,3);
                    ok(b.coins()==gold-cost&&Arrays.stream(b.cards).anyMatch(id->Arrays.stream(old).noneMatch(x->x==id)),"refresh");
                }
                go(b,random.nextInt(b.cards.length));
                if(b.pending>=0)go(b,11+random.nextInt(3));
                ok(b.xp()==0&&b.coins()>=0,"payment");
                if(i%9==0)b=create(n);
                ok(Arrays.stream(b.levels,14,20).filter(x->x>0).count()<=3,"limit");
                for(int j=0;j<21;j++)ok(b.lv(j)<=FireCard.cap(j),"cap");
            }
        }
    }
    public static void main(String[] args)throws Exception{
        for(String c:List.of("Dive","Raid","FireHooks","FireCombat","FireMana","FireView","VaultNet","client.WaterHud","client.FireHud","client.TacticalScreen","client.FirePickups","client.VoyageScreen","VoyageHold","client.FireGloss","client.DepthCue","client.FloorTide","client.Harvest","client.ShadeField","mixin.FireFood")){
            Class.forName("io.embercrypt."+c,false,RunCheck.class.getClassLoader()).getDeclaredMethods();
        }
        VaultNet.register();
        market();transfer();migration();draftRules();runs();
        System.out.println("3.0 integration PASS | 400 randomized builds, all markets, reforge, awakening, ranks, save and packet round-trip");
    }
}
