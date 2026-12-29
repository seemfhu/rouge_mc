package io.embercrypt;
import java.util.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Journey.Phase.*;

public final class RouteTest implements Journey.Port {
    record Pos(int x,int y,int z){}
    Map<Pos,String> terrain=new HashMap<>();
    Map<Integer,Set<Column>> live=new HashMap<>();
    int columns,encounters,gates,peak,clears,side;
    boolean mobs,started;
    public void room(int id){for(Column c:Arena.room(id))settle(c);}
    public void spawn(int id){encounters++;mobs=true;}
    public boolean alive(int room){return mobs;}
    public void select(int id,int side){this.side=side;}
    public void seal(int id,boolean open){
        check(open&&id%3!=2);
        int offset=id%3==1?side*ISLE:0;
        for(int x=-1;x<=1;x++)for(int y=1;y<4;y++)
            check("purple_stained_glass".equals(terrain.remove(new Pos(offset+x,Y+y,center(id)-9))));
        for(int x=-1;x<=1;x++)for(int z=-10;z>=-12;z--)
            check(terrain.containsKey(new Pos(offset+x,Y,center(id)+z)));
        if(id%3==0)for(int dir:new int[]{-1,1})for(int k=-1;k<=1;k++){
            for(int y=1;y<=3;y++)check("purple_stained_glass".equals(terrain.remove(new Pos(dir*9,Y+y,center(id)-4+k))));
            check(terrain.containsKey(new Pos(dir*10,Y,center(id)-4+k)));
        }
        gates++;
    }
    public void show(Column c){
        check(live.computeIfAbsent(c.launch(),i->new HashSet<>()).add(c));
        columns++;peak=Math.max(peak,live.values().stream().mapToInt(Set::size).sum());
    }
    public void fly(int group){check(live.containsKey(group));}
    public void settle(Column c){
        if(started)check(live.get(c.launch()).contains(c));
        check(c.top().y()==Y);
        for(Cell b:c.blocks()){
            check(b.y()>=Y-9&&b.y()<=Y+10&&b.block()!=null);
            if(terrain.put(new Pos(b.x(),b.y(),b.z()),b.block())!=null)throw new AssertionError("overlap "+b);
        }
    }
    public void remove(int group){live.remove(group);}
    public void finish(int id){check(live.isEmpty());}
    public void save(int room,Journey.Phase phase){if(phase==OPEN||phase==COMPLETE)clears++;}
    public void message(String text){}
    public void chime(int id){}
    static void check(boolean condition){if(!condition)throw new AssertionError();}
    private void test(int dir){
        Journey j=new Journey(0,READY);room(0);started=true;
        int fights=10;
        for(int n=0;n<COUNT;n++){
            check(j.id()==n&&j.phase()==READY);
            for(int i=0;i<25;i++)j.tick(this,false,false);
            if(n%3==1){
                j.tick(this,true,true);check(j.phase()==READY&&j.pending());
                check(j.select(this,dir)&&!j.select(this,-dir));
                check(j.role()!=Branch.at(n,-dir,0));
                if(j.role().fight())fights++;
            }
            j.tick(this,true,false);
            if(j.role().fight()){
                for(int i=0;i<60;i++)j.tick(this,true,true);
                check(j.phase()==COMBAT);mobs=false;
                for(int i=0;i<13;i++)j.tick(this,true,false);
            }
            if(n==COUNT-1){check(j.phase()==COMPLETE);break;}
            check(j.phase()==OPEN);
            j.tick(this,true,true);check(j.phase()==RISE);
            for(int age=0;age<155&&j.phase()==RISE;age++)j.tick(this,false,false);
            check(j.phase()==READY);
        }
        check(gates==10&&encounters==fights&&clears==15&&columns>10000);
        System.out.println("Pass: five tiers, branch "+dir+", "+fights+" fights, four ascents, "+columns+" rising columns, peak "+peak+" models; "+terrain.size()+" blocks.");
    }
    public static void main(String[] args){new RouteTest().test(-1);new RouteTest().test(1);}
}
