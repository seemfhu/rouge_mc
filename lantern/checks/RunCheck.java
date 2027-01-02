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
    static void promote(FireBuild b,int form){
        ok(b.mode==3&&b.progress==5,"ascension ready");
        ok(!b.act(8,b.ticket(),true,p,random),"breath cannot be initial");
        go(b,5+form);ok(b.mode==5&&b.ritual==30&&b.form==form,"ceremony starts");
        for(int i=0;i<29;i++){b.advanceRitual();b.draft(random);ok(b.token()>0,"hold");}
        b.advanceRitual();ok(b.token()==0&&b.ritual==0,"release");
    }
    static void transfer(){
        var nbt=new CompoundTag();FireBuild b=create(nbt);
        ok(b.coins()==30,"initial budget");
        ok(!b.act(4,b.ticket(),false,p,random),"remote terminal");
        go(b,4);ok(b.shopping&&b.token()>0,"market pauses");
        ok(!b.act(6,b.ticket(),true,p,random),"no paid shortcut");go(b,5);
        for(int i=1;i<=5;i++){
            b.xp+=5;b.draft(random);
            ok(b.mode==1&&Arrays.stream(b.cards).anyMatch(FireCard::spell),"eligible card");
            b.cards=new int[]{4};go(b,0);
            b=create(nbt);ok(b.progress==i&&b.lv(4)==i,"repeat and reload");
        }
        b.draft(random);go(b,15);b=create(nbt);b.draft(random);
        ok(b.mode==0&&b.waiting()==1,"deferred ascension");
        go(b,16);promote(b,1);ok(b.coins==30,"free");
        b.coins=200;b.clears=1;b.draft(random);
        ok(b.premium()&&Arrays.stream(b.cards).allMatch(FireCard::talent),"elite pool");
        b.cards=new int[]{10};go(b,0);int level=b.level();
        b.stationId(1);go(b,4);
        ok(!b.act(44,b.ticket(),true,p,random),"recipe locked");
        b.levels[0]=2;b.levels[1]=2;b.levels[2]=2;b.levels[3]=1;
        go(b,44);go(b,40);
        ok(b.coins==180&&b.critChance()==46&&b.critDamage()==80,"shattered pupil and rage");
        ok(!b.act(48,b.ticket(),true,p,random),"one mark per station");
        go(b,8);ok(b.form==3&&b.critChance()==26&&b.lv(10)==0&&b.clears==1&&b.level()==level,"refund, dormant rage");
        go(b,6);ok(b.form==1&&b.critChance()==46&&b.clears==1&&b.coins==155,"restore, no duplicate");
        b.reserve=23.456f;b.recovering=true;b.timers[7]=73;b.save();
        b=create(nbt);b.stationId(1);ok(b.etched()&&b.prayed()&&b.reserve==23.456f&&b.coins==155,"durable state");
        b.draft(random);
        b.focus(FireHooks.book(p,new Weapon.BookView(6,Skill.FIRE,10)),Skill.FIRE);
        var mp=FireMana.get(p,b);ok(Math.abs(mp.power()-1.1f)<1e-5,"book");
        FireView v=new FireView(1024,b.token(),b,mp,true);v.streak=41;
        Buffer buf=new Buffer();v.encode(buf);var copy=FireView.read(buf);
        ok(Arrays.equals(copy.hand,v.hand)&&Arrays.equals(copy.levels,v.levels)&&copy.mana==v.mana&&copy.token==v.offer&&copy.streak==41&&copy.premium&&buf.ints.isEmpty(),"codec");
        ok(copy.etched&&copy.prayed&&copy.timers[7]==73&&copy.progress==5&&copy.mode==2&&copy.insights==1,"wire additions");
        b=create(nbt);b.draft(random);ok(Arrays.equals(b.cards,v.hand)&&b.premium(),"resume hand");
        int id=b.cards[0];go(b,0);ok(b.lv(id)==1&&b.clears==0&&b.level()==level,"reclaim");
        b.stationId(6);go(b,4);go(b,48);p.hp=12;
        for(int i=0;i<9;i++)b.killBonus(p);
        ok(p.hp==12,"no early siphon");b.killBonus(p);ok(p.hp>13&&p.hp<14,"siphon");
        b.coins=29;ok(!b.act(7,b.ticket(),true,p,random)&&b.form==1&&b.lv(id)==1,"no funds");
        b.coins++;go(b,7);go(b,5);ok(b.form==2&&b.coins==0,"paid reforge");
    }
    static void migration(){
        var t=new CompoundTag(); t.m_128405_("HEART",2);t.m_128405_("CHAIN",3);t.m_128405_("coins",17);
        FireBuild b=create(t);
        ok(b.lv(2)==2&&b.refund==3&&b.coins==47,"migration");
        b=create(t);ok(b.refund==3&&b.coins==47,"one time");
        t=new CompoundTag();b=create(t);b.form=1;b.clears=2;b.xp=6;b.save();
        for(String pair:"schema:1 lv4:2 lv5:3 lv7:3 lv8:2 lv9:3 lv14:2 lv18:1 awake:1".split(" ")){
            var a=pair.split(":");t.m_128405_("fire3_"+a[0],Integer.parseInt(a[1]));
        }
        for(int i=0;i<2;i++){
            b=create(t);
            ok(b.lv(4)==3&&b.lv(5)==0&&b.lv(7)==3&&b.lv(8)==0&&b.lv(9)==1&&b.lv(21)==1,"paired ranks and old awakening");
            ok(b.lv(14)==2&&b.lv(18)==0&&b.coins==50&&b.clears==2&&b.xp==6&&b.waiting()==9,"one-time refunds");
        }
    }
    static void draftRules(){
        var t=new CompoundTag();var b=create(t);
        b.clears=1;b.draft(random);ok(b.mode==2&&b.cards.length==0,"unpromoted insight");
        go(b,18);ok(b.waiting()==2&&b.clears==0,"split two");
        for(int id:new int[]{2,7}){
            b.draft(random);b.cards=new int[]{id};go(b,0);
        }
        ok(b.progress==1&&b.waiting()==0,"tags counted once per pick");
        b.wounded=true;b.levels[3]=3;b.xp=5;b.draft(random);b.cards=new int[]{3};go(b,0);
        ok(b.lv(3)==3&&p.hp==20&&b.rank(Blessings.Card.MEND)==3,"repeat heal");
        for(int f=1;f<=4;f++){
            b=create(new CompoundTag());b.form=f;b.coins=500;b.stationId(6);go(b,4);
            int legend=FireCard.GIFTS[f-1];
            ok(!b.act(20+legend,b.ticket(),true,p,random),"legend locked");
            for(int i:FireCard.BASE)b.levels[i]=2;
            int echo=new int[]{0,14,16,17,18}[f];go(b,20+echo);
            go(b,20+new int[]{0,24,26,25,27}[f]);
            if(f==1||f==2)b.levels[f==1?10:9]=1;
            go(b,20+legend);ok(b.lv(legend)==1&&b.prayed(),"legend recipe");
        }
    }
    static void runs(){
        for(int run=0;run<400;run++){
            var n=new CompoundTag();var b=create(n);b.coins=200;
            for(int i=0;i<23;i++){
                for(int j=0;j<5;j++)b.kill();
                b.draft(random);
                if(b.mode==3){promote(b,new int[]{1,2,4}[run%3]);b.draft(random);}
                ok(b.mode==1&&b.cards.length>0&&Arrays.stream(b.cards).allMatch(FireCard::base),"basic pool");
                ok(Arrays.stream(b.cards).distinct().count()==b.cards.length,"duplicates");
                if(i%4==0&&b.refreshPrice()>0&&b.coins()>=b.refreshPrice()){
                    int gold=b.coins(),cost=b.refreshPrice(),before=b.progress;
                    var old=b.cards;go(b,3);
                    ok(b.progress==before&&b.coins()==gold-cost&&Arrays.stream(b.cards).anyMatch(id->Arrays.stream(old).noneMatch(x->x==id)),"refresh");
                }
                go(b,random.nextInt(b.cards.length));ok(b.xp()==0&&b.coins()>=0,"payment");
                if(i%9==0)b=create(n);
                for(int j=0;j<FireCard.COUNT;j++)ok(b.lv(j)<=FireCard.cap(j),"cap");
            }
        }
    }
    public static void main(String[] args)throws Exception{
        for(String c:List.of("Dive","Raid","FireHooks","FireCombat","FireMana","FireView","VaultNet","client.WaterHud","client.FireHud","client.TacticalScreen","client.FirePickups","client.VoyageScreen","VoyageHold","client.FireGloss","client.DepthCue","client.FloorTide","client.Harvest","client.ShadeField","mixin.FireFood")){
            Class.forName("io.embercrypt."+c,false,RunCheck.class.getClassLoader()).getDeclaredMethods();
        }
        VaultNet.register();
        market();transfer();migration();draftRules();runs();
        System.out.println("Gameplay integration PASS | 400 runs, 9200 upgrades, markets, legendary recipes, promotion, reforge, migration, replay and wire");
    }
}

