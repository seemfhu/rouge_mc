package io.embercrypt;

import java.util.List;
import io.embercrypt.Battle.Cast;
import io.embercrypt.Battle.Move;

/** Runs against the packaged Daybreak classes plus TidePatch and TideChoice. */
public final class TideChoiceCheck {
    private static void check(boolean ok,String detail) {
        if(!ok)throw new AssertionError(detail);
    }
    private static List<Cast> plan(Move m,int room,int node,int seen,int phase) {
        return TideChoice.lock(90,m,-32,5,0,5,phase,8,room,node,seen,7,-2);
    }
    public static void main(String[] args) throws Exception {
        for(String name:List.of("Encounter","Journey","Scout","client.ThreatHud","client.MoonHud")){
            Class<?> lookup=Class.forName("io.embercrypt."+name,false,TideChoiceCheck.class.getClassLoader());
            lookup.getDeclaredMethods(); // Verify transformed instructions without entering Forge.
            try(var stream=lookup.getResourceAsStream("/"+lookup.getName().replace('.','/')+".class")){
                String data=new String(stream.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                if(name.equals("Encounter")||name.equals("client.ThreatHud"))
                    check(data.contains("io/embercrypt/TideChoice"),name+" missing patch");
                else check(!data.contains("12 金")&&!data.contains("+12金"),name+" stale reward");
            }
        }
        int west=Moon.mark(0,Moon.WEST), east=Moon.mark(0,Moon.EAST);
        int both=Moon.mark(west,Moon.EAST),reverse=Moon.mark(east,Moon.WEST);
        check(TideChoice.westOnly(west)&&!TideChoice.westOnly(east),"west vs east");
        check(!TideChoice.westOnly(both)&&!TideChoice.westOnly(reverse)&&!TideChoice.westOnly(0),"no residual vortex");
        for(int room=9;room<=11;room++)for(int phase=1;phase<=3;phase++) {
            var swirl=plan(Move.SURGE,room,6,west,phase);
            check(swirl.size()==1,"one vortex");
            Cast ring=swirl.get(0);
            check(ring.move()==Move.WHIRL&&ring.left()==30&&ring.total()==30,"purple circle and time");
            check(ring.entity()==90&&ring.x()==7&&ring.z()==-2&&ring.contains(7,-2)&&!ring.contains(10,-2),"hit box");
            Cast late=ring.countdown(1);
            check(late.x()==7&&late.z()==-2&&TideChoice.title(late).equals("追身涡")&&TideChoice.hint(late).equals("离开紫圈"),"stable target");
            var wave=plan(Move.SURGE,room,6,east,phase);
            check(wave.size()==2&&wave.stream().allMatch(c->c.move()==Move.SURGE&&c.dx()>0&&!c.contains(0,5)),"two east-gate lanes");
            check(wave.get(0).contains(0,1)&&wave.get(1).contains(0,9),"bands around safe lane");
            for(Move move:Move.values())if(move!=Move.SURGE) {
                var expected=Patterns.lock(90,move,-32,5,0,5,phase,8);
                check(expected.equals(plan(move,room,6,west,phase)),"untouched normal cast "+move);
                for(Cast c:expected)check(TideChoice.title(c).equals(c.move().title)&&TideChoice.hint(c).equals(c.move().hint),"existing labels");
            }
        }
        check(plan(Move.SURGE,12,6,west,1).size()==2&&plan(Move.SURGE,9,4,west,1).size()==2,"floor and node guard");
        System.out.println("Tide choices passed: purple lock, countdown, safe lane, both gate orders and unmodified ordinary casts.");
    }
}
