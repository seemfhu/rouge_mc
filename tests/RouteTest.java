package io.embercrypt;
import java.util.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Journey.Phase.*;

public final class RouteTest implements Journey.Port {
    record Pos(int x,int y,int z){}
    Map<Pos,String> terrain=new HashMap<>();
    int tiers,columns,encounters,gates,clears,side;
    boolean mobs;
    public void floor(int first){
        check(first==tiers*3&&height(first)==Y+12*tiers);
        check(height(first)==height(first+2)&&!theme(tiers).isBlank());
        tiers++;
        for(Column c:Arena.room(first))settle(c);
        for(Column c:Arena.transition(first))settle(c);
        for(Column c:Arena.transition(first+1))settle(c);
        // The stock commands must land on a chest in both wings and on both bridges.
        int y=height(first)+1;
        for(int id=first;id<first+3;id++){
            for(int offset:id%3==1?new int[]{-ISLE,ISLE}:new int[]{0})
                check("chest".equals(terrain.get(new Pos(offset-3,y,center(id)+5))));
            if(id%3!=2){
                check("chest".equals(terrain.get(new Pos(ISLE,y,center(id)-GAP/2))));
                check("emerald_block".equals(terrain.get(new Pos(-ISLE,y+2,center(id)-GAP/2))));
            }
        }
    }
    public void spawn(int id){encounters++;mobs=true;}
    public boolean alive(int room){return mobs;}
    public void select(int id,int side){this.side=side;}
    public void seal(int id,boolean open){
        check(open&&id%3!=2);
        int offset=id%3==1?side*ISLE:0,floor=height(id);
        for(int x=-1;x<=1;x++)for(int y=1;y<4;y++)
            check("purple_stained_glass".equals(terrain.remove(new Pos(offset+x,floor+y,center(id)+arch(0)))));
        for(int x=-1;x<=1;x++)for(int z=-10;z>=-12;z--)
            check(terrain.containsKey(new Pos(offset+x,floor,center(id)+z)));
        if(id%3==0)for(int dir:new int[]{-1,1})for(int k=-1;k<=1;k++){
            for(int y=1;y<=3;y++)check("purple_stained_glass".equals(terrain.remove(new Pos(dir*9,floor+y,center(id)+arch(dir)+k))));
            check(terrain.containsKey(new Pos(dir*10,floor,center(id)+arch(dir)+k)));
        }
        gates++;
    }
    public void settle(Column c){
        columns++;
        check(c.top().y()==Y+c.halfSteps()/2&&c.halfSteps()>=0&&c.halfSteps()<=4&&Math.abs(c.x())<=WIDTH);
        int base=height(atZ(c.z()));
        check(base==Y+(tiers-1)*12);
        for(Cell b:c.blocks()){
            check(b.y()>=Y-9&&b.y()<=Y+12&&b.block()!=null);
            if(terrain.put(new Pos(b.x(),base+b.y()-Y,b.z()),b.block())!=null)throw new AssertionError("overlap "+b);
        }
    }
    public void save(int room,Journey.Phase phase){if(phase==OPEN||phase==COMPLETE)clears++;}
    public void message(String text){}
    public void chime(int id){}
    static void check(boolean condition){if(!condition)throw new AssertionError();}
    private void test(int dir){
        Journey j=new Journey(0,READY);floor(0);
        int fights=2*TIERS;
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
            int before=columns;j.tick(this,true,true);check(n%3==2?columns>before:columns==before);
            check(j.phase()==READY);
        }
        check(tiers==TIERS&&gates==2*TIERS&&encounters==fights&&clears==COUNT&&columns>1000*TIERS);
        System.out.println("Pass: "+tiers+" tiers, branch "+dir+", "+fights+" fights, "+(tiers-1)+" ascents, "+columns+" static columns, no display entities, "+terrain.size()+" blocks.");
    }
    public static void main(String[] args){
        check(TIERS==8&&COUNT==3*TIERS);
        new RouteTest().test(-1);new RouteTest().test(1);
    }
}
