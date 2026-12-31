package io.embercrypt;

import java.util.UUID;
import static io.embercrypt.CoastBattle.forecast;

/** Exercise the packaged Journey, ship graph and actual patrol definitions. Run with -ea. */
public final class CoastCheck {
    private static final Journey.Port port=new Journey.Port(){
        public void floor(int room){}
        public void spawn(int room){}
        public boolean alive(int room){return false;}
        public void seal(int room,boolean closed){}
        public void save(int room,Journey.Phase phase){}
        public void message(String text){}
        public void chime(int room){}
    };

    private static void tide(){
        for(int node=0;node<=6;node++)for(boolean tower:new boolean[]{false,true}){
            int waves=0,volleys=0,warnings=0;
            for(int tick=0;tick<1080;tick++){
                var f=forecast(node,tick,false,tower);
                if(f==null)continue;
                assert f.age()>=0&&f.age()<=30;
                if(f.age()==0)warnings++;
                if(f.age()!=30)continue;
                for(int dt=0;dt<=30;dt++){
                    var previous=forecast(node,tick-dt,false,tower);
                    assert previous!=null&&previous.age()==30-dt&&previous.volley()==f.volley();
                    assert previous.low()==f.low()&&previous.high()==f.high();
                }
                assert !f.inside(0,7.6)&&!f.inside(7.6,0)&&f.inside(.25,.25);
                if(f.volley()){
                    volleys++;assert !f.inside(3,0)&&f.inside(0,3);
                }else{
                    waves++;assert f.inside(0,5)!=f.inside(0,-5);
                }
            }
            assert waves==(node==4?20:node==1||node==6?10:0);
            assert volleys==(node==6&&!tower?10:0);
            assert warnings==waves+volleys;
        }
        assert !forecast(6,40,true,false).inside(0,0);
        assert forecast(6,40,true,false).inside(0,-2);
        assert forecast(6,148,true,false).inside(0,0);
        assert forecast(6,256,true,false).inside(0,0);
        assert forecast(4,40,true,true).inside(0,0);
    }

    private static void fleet(int seed,int from){
        int cleared=0;
        for(int i=0;i<6;i++)cleared=Moon.mark(cleared,i);
        var j=Journey.mapped(265000,Moon.EXPEDITION|seed,2,from==3?2:3,cleared,Journey.Phase.OPEN);
        var c=new CoastBattle();
        assert c.arrive(2,j.node(),j.visited())==0;
        // Walk through a previously cleared ship. Its identity, not a visited
        // bit priority, should control the final support.
        var boat=j.atlas().node(from);
        assert j.arrive(port,boat.x(),boat.z());
        assert j.node()==from&&j.phase()==Journey.Phase.OPEN;
        assert c.arrive(2,j.node(),j.visited())==0;
        var boss=j.atlas().node(6);
        assert j.arrive(port,boss.x(),boss.z());
        assert j.node()==6&&j.phase()==Journey.Phase.READY;
        assert c.arrive(2,j.node(),j.visited())==from;
        assert c.arrive(2,j.node(),j.visited())==from;
        int all=0,ranged=0;
        for(var k:Bestiary.patrol(j.atlas(),6)){
            assert CoastBattle.affected(2,k);
            assert !CoastBattle.affected(3,k);
            if(CoastBattle.affected(4,k))ranged++;
            all++;
        }
        assert ranged>0&&ranged<all;
        var a=new UUID(0,1);
        assert !c.firstAid(a,0,100)&&!c.firstAid(a,35.01f,100);
        assert c.firstAid(a,35,100)==(from==3);
        assert !c.firstAid(a,15,100);
        assert c.firstAid(new UUID(0,2),7,20)==(from==3);
        c.reset();
        assert c.arrive(2,6,cleared)==0;
        assert !c.firstAid(a,15,100);
        c.arrive(2,3,cleared);
        assert c.arrive(2,6,cleared)==3;
        assert c.firstAid(a,15,100);
    }

    public static void main(String[] args){
        if(!CoastCheck.class.desiredAssertionStatus())throw new IllegalStateException("Use -ea");
        tide();
        for(int i=0;i<64;i++)for(int from=2;from<=4;from++)fleet(i,from);
        System.out.println("Coast: 30-tick telegraphs, watchtower, breakwater, 192 arrivals and first aid OK");
    }
}
