package io.embercrypt;

import java.util.*;
import net.minecraft.server.level.*;
import static io.embercrypt.Journey.Phase.*;
import static io.embercrypt.MarketPlan.Site;

/** Server-owned rolls, stock, proximity and chest grants. No vanilla inventory or containers. */
final class MarketEvents {
    private Atlas map;
    private int origin, discovered;
    private MarketProps props;
    private final GateLesson lesson=new GateLesson();
    private final CoastBattle coast=new CoastBattle();
    private static FireBuild book(ServerPlayer p){return (FireBuild)Raid.of(p).kit.blessings;}
    static int number(Site s){return (s.id().charAt(0)-'0')*100+s.id().charAt(1)-'a'+1;}
    static int service(Site s){
        return switch(s.id()){
            case "2i","2j","3h","3i" -> 40;
            case "4a" -> 41;
            case "4c" -> 42;
            case "4d" -> 43;
            case "5a" -> 44;
            case "2a","3a","4e" -> 45;
            case "2b","3b" -> 46;
            case "2c","3c" -> 47;
            case "4f" -> 48;
            case "4g" -> 49;
            case "2k" -> 50;
            case "3j" -> 51;
            default -> 0;
        };
    }
    static boolean safe(Journey j){
        return j!=null&&j.atlas()!=null&&j.phase()==OPEN&&!j.inEndless()&&!Voyage.onIsland(j)&&!Passage.revealing(j);
    }
    private static boolean accessible(Journey j,Site s){
        int n=s.node();
        if(j.atlas().tier()==4)return j.node()==0&&!Moon.cleared(j.visited(),6);
        if(j.atlas().tier()==3&&n==3)return Moon.gates(j.visited())>0;
        return n<0||Moon.cleared(j.visited(),n);
    }
    private static double dist(ServerPlayer p,int x,int z){
        double a=p.m_20185_()-.5-x,b=p.m_20189_()-.5-z;
        return a*a+b*b;
    }
    private static Site nearby(Journey j,ServerPlayer p){
        if(!safe(j)||Passage.travelling(p)||Math.abs(p.m_20186_()-MarketPlan.level(j.atlas()))>1.25)return null;
        Site best=null;double radius=6.26;
        for(var s:MarketPlan.sites(j.atlas())){
            if(s.chest()||!accessible(j,s))continue;
            double d=Math.min(dist(p,s.u(),j.origin+s.v()),dist(p,s.x(),j.origin+s.z())+.04);
            if(d<radius){radius=d;best=s;}
        }
        return best;
    }
    static int shop(ServerPlayer p,Journey j){
        if(!safe(j)||Passage.travelling(p))return 0;
        if(j.atlas().tier()==0||!Moon.expedition(j.seed()))return FireHooks.eligible(j)?40:0;
        var s=nearby(j,p);
        if(s==null)return 0;
        int service=service(s);
        return service>=40&&service<=44?service:0;
    }
    static int station(ServerPlayer p,Journey j,int service){
        if(service==0)return -1;
        // The last route node changes when a player walks back to a cleared shop.
        // Its one-use charge belongs to the shop itself.
        if(Moon.expedition(j.seed())&&j.atlas().tier()>0){
            var site=nearby(j,p);
            if(site==null||service(site)!=service)return -1;
            if(service==44)return 28;
            if(j.atlas().tier()==3)return 24;
            return j.atlas().tier()*7+site.node();
        }
        return j.atlas().tier()*7+j.node();
    }
    private static int reason(Journey j,FireBuild b,int kind){
        if(kind==47&&Moon.cleared(j.visited(),6))return 1;
        if(kind==46&&b.market.locked>=0)return 2;
        if((kind==45||kind==46&&MarketBook.targets(b)==0)&&!MarketBook.canReroll(b))return 3;
        if(kind==47&&b.market.shieldFloor==j.atlas().tier()+1||kind==48&&b.market.shieldFloor==5)return 2;
        return 0;
    }
    static void fill(ServerPlayer p,Journey j,int[] state){
        if(j.atlas()==null)return;
        int f=j.atlas().tier()+1;
        state[42]=f;
        if(f<2||!Moon.expedition(j.seed()))return;
        var b=book(p);var mb=b.market;
        if(b.mode!=0&&!b.shopping||b.fighting||b.weapon()!=Weapon.SPELL)return;
        var s=nearby(j,p);
        if(s==null)return;
        int kind=service(s);
        state[9]=state[35]=kind;
        state[16]=s.u();state[17]=MarketPlan.level(j.atlas());state[18]=s.v()+j.origin;
        state[19]=Math.floor(p.m_20185_())==s.u()&&Math.floor(p.m_20189_())==state[18]?1:0;
        state[36]=mb.used(f,s.bit())?1:0;
        state[37]=kind==46?MarketBook.targets(b):0;
        state[38]=s.id().equals("2i")?52:s.id().equals("3h")?53:0;
        state[39]=number(s);
        state[40]=mb.practice==null?0:(mb.practice.remaining()+19)/20;
        state[41]=state[38]==52&&Moon.cleared(j.visited(),6)?1:reason(j,b,kind);
    }
    static boolean action(ServerPlayer p,Journey j,int action,int[] old){
        var b=book(p);var m=b.market;
        if(!safe(j)||!available(b))return false;
        var s=nearby(j,p);
        if(s==null||number(s)!=old[39]||service(s)!=old[35])return false;
        int kind=service(s),f=j.atlas().tier()+1;
        if(kind==49&&action==49){
            m.practice=m.practice==null?new Practice(p,b,s,j.origin):null;
            return true;
        }
        if(m.used(f,s.bit())||reason(j,b,kind)!=0)return false;
        if(kind==50&&action==50||s.id().equals("2i")&&action==52&&!Moon.cleared(j.visited(),6)){
            for(var member:p.m_284548_().m_6907_()){
                if(!Raid.valid(member)||EmberCrypt.current(member.m_284548_())!=j)continue;
                var ally=book(member);
                ally.market.mark(f,s.bit());ally.commit();
                EmberCrypt.tip(member,kind==50?"白帆回应了信号，前往北侧直角弯领取回礼":"已布置挡浪板，北关首浪获得掩护");
            }
            return true;
        }
        if(!trade(b,f,s,kind,action))return false;
        if(kind==47||kind==48)b.market.shield=.2f*p.m_21233_();
        b.commit();
        EmberCrypt.tip(p,switch(kind){
            case 47,48 -> "护盾已备好，进入目标战斗后生效";
            case 46 -> action>=60?"下一手基础祝福将包含「"+FireCard.name(b.form,action-60)+"」":"已获得一次基础免费刷新";
            default -> "已获得一次基础免费刷新";
        });
        return true;
    }
    static boolean trade(FireBuild b,int f,Site s,int kind,int action){
        if(f!=s.id().charAt(0)-'0'||kind!=service(s)||b.market.used(f,s.bit()))return false;
        int price;
        if(kind==45&&action==45)price=5;
        else if(kind==46&&b.market.locked<0){
            int targets=MarketBook.targets(b);
            if(action==46&&targets==0)price=5;
            else if(action>=60&&action<=67&&(targets&(1<<(action-60)))!=0)price=8;
            else return false;
        }else if((kind==47||kind==48)&&action==kind)price=kind==47?10:15;
        else return false;
        if(b.coins<price||price==5&&!MarketBook.canReroll(b))return false;
        if(price==5)b.port.free++;
        else if(price==8)b.market.locked=action-60;
        else {b.market.shieldFloor=kind==48?5:f;b.market.shield=0;}
        b.market.mark(f,s.bit());b.coins-=price;b.ledger.spend(0,price);return true;
    }
    private static boolean available(FireBuild b){
        return b.weapon()==Weapon.SPELL&&!b.fighting&&!b.shopping&&b.mode==0;
    }
    static boolean grant(FireBuild b,int floor,Site s){
        if(!s.chest()||floor!=s.id().charAt(0)-'0'||b.market.used(floor,s.bit()))return false;
        b.market.mark(floor,s.bit());
        if(s.id().equals("2h"))b.port.free++;
        else b.coins+=floor==3?6:5;
        return true;
    }
    void clear(ServerLevel level){
        if(props!=null)props.clear(level);
        map=null;props=null;discovered=0;coast.reset();lesson.reset();
    }
    void tick(ServerLevel level,Journey j,VaultWorld w,List<ServerPlayer> team){
        var a=j.atlas();
        if(map!=null&&(a!=map||j.origin!=origin||j.phase()==COMPLETE||j.inEndless()))clear(level);
        if(a==null||a.tier()<1||!Moon.expedition(a.seed())||j.inEndless()||j.phase()==COMPLETE)return;
        if(map==null){map=a;origin=j.origin;props=new MarketProps(a,origin);}
        int f=a.tier()+1;boolean lit=false;
        boolean ready=safe(j);
        for(var p:team){
            FireBuild b=book(p);
            if(b.market.used(2,1<<10))lit=true;
            b.market.advance(f,Moon.cleared(j.visited(),6));
            if(b.market.practice!=null&&(!ready||!available(b)||!b.market.practice.tick(p,b,j)))b.market.practice=null;
        }
        int mask=0;
        for(var s:MarketPlan.sites(a)){
            if(!accessible(j,s)||s.id().equals("2h")&&!lit)continue;
            if(!s.chest()){mask|=s.bit();continue;}
            boolean unopened=false;
            for(var p:team){
                var b=book(p);
                if(!b.market.used(f,s.bit())&&ready&&available(b)&&Math.abs(p.m_20186_()-MarketPlan.level(a))<1.25
                    &&dist(p,s.x(),s.z()+origin)<=4)discovered|=s.bit();
            }
            for(var p:team){
                var b=book(p);
                if(ready&&(discovered&s.bit())!=0&&available(b)&&grant(b,f,s)){
                    if(s.id().equals("2h"))EmberCrypt.tip(p,"引航回礼 · 基础祝福免费刷新 +1");
                    else VaultNet.harvest(p,new VaultNet.HarvestCue(s.x()+.5,MarketPlan.level(a)+.25,origin+s.z()+.5,origin,j.seed(),a.tier(),f==3?6:5,0));
                    b.commit();
                }
                if(!b.market.used(f,s.bit()))unopened=true;
            }
            if(unopened)mask|=s.bit();
        }
        props.update(level,w,team,mask);
        coast.tick(j,team,w);
        lesson.tick(j,team,w);
    }
}
