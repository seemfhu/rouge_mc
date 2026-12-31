package io.embercrypt;

import java.util.*;

/** Check actual city floor positions, preview polarity, locked location and effect budget. */
public final class GateLessonCheck {
    static final int ORIGIN=-12_500_000;

    static GateLesson.Viewer viewer(Atlas a,int node,double dx,double dz,List<String> tips){
        var n=a.node(node);
        return new GateLesson.Viewer(n.x()+.5+dx,n.z()+ORIGIN+.5+dz,tips::add);
    }

    static void check(Atlas a,int seen){
        var lesson=new GateLesson();
        var tips=new ArrayList<String>();
        var commands=new ArrayList<String>();
        var dock=viewer(a,Moon.SOUTH,0,0,tips);
        var west=viewer(a,Moon.WALK_W,0,0,tips);
        var east=viewer(a,Moon.WALK_E,0,0,tips);
        var moved=viewer(a,Moon.WALK_E,-4,0,tips);
        boolean blue=!Moon.cleared(seen,Moon.WEST),violet=!Moon.cleared(seen,Moon.EAST);
        int dockLines=0,dockRing=0,sweeps=0,rings=0,pulses=0;
        for(int tick=0;tick<120;tick++){
            commands.clear();
            var team=List.of(dock,west,west,tick<=4?east:moved);
            lesson.draw(a,ORIGIN,seen,tick%12,team,commands::add);
            assert commands.size()<=8;
            int particles=0;
            for(var cmd:commands){
                String[] s=cmd.split(" ");
                assert s.length==15&&cmd.startsWith("particle minecraft:dust ")&&cmd.endsWith(" normal");
                assert !s[6].contains("E")&&!s[8].contains("E");
                double x=Double.parseDouble(s[6]),y=Double.parseDouble(s[7]),z=Double.parseDouble(s[8]);
                particles+=Integer.parseInt(s[13]);
                assert y>133&&y<134;
                if(tick%12==0){
                    assert blue&&x==dock.x()-8&&Math.abs(Math.abs(z-dock.z())-.85)<.001;
                    dockLines++;
                }else if(tick%12==3){
                    assert violet&&Math.abs(Math.hypot(x-dock.x()-8,z-dock.z())-1.2)<.001;
                    dockRing++;
                }else if(tick%6==1){
                    assert blue&&Math.abs(z-west.z())==2;
                    assert Math.abs(x-(west.x()-2+tick/6*1.2))<.001;
                    sweeps++;
                }else if(tick==34){
                    assert violet&&x==east.x()&&z==east.z();
                    pulses++;
                }else{
                    assert violet&&tick%6==4&&tick<34;
                    assert Math.abs(Math.hypot(x-east.x(),z-east.z())-Battle.Move.WHIRL.reach)<.001;
                    rings++;
                }
            }
            assert particles<=24;
        }
        assert dockLines==(blue?20:0)&&dockRing==(violet?80:0);
        assert sweeps==(blue?12:0)&&rings==(violet?40:0)&&pulses==(violet?1:0);
        assert tips.size()==(blue?1:0)+(violet?1:0);
        // Leave both corridors, then approach again. No commands while out of range.
        commands.clear();
        for(int t=0;t<12;t++)lesson.draw(a,ORIGIN,seen,t,List.of(viewer(a,Moon.MARKET,0,0,tips)),commands::add);
        assert commands.isEmpty();
        lesson.draw(a,ORIGIN,seen,1,List.of(west),commands::add);
        lesson.draw(a,ORIGIN,seen,4,List.of(east),commands::add);
        assert commands.size()==(blue?2:0)+(violet?8:0);
        commands.clear();
        int both=Moon.mark(Moon.mark(seen,Moon.WEST),Moon.EAST);
        for(int t=0;t<12;t++)lesson.draw(a,ORIGIN,both,t,List.of(dock,west,east),commands::add);
        assert commands.isEmpty();
    }

    public static void main(String[] args){
        if(!GateLessonCheck.class.desiredAssertionStatus())throw new IllegalStateException("Use -ea");
        for(int i=0;i<64;i++){
            var a=Atlas.generate(Moon.EXPEDITION|i,3);
            int west=Moon.mark(0,Moon.WEST),east=Moon.mark(0,Moon.EAST);
            for(int gates:new int[]{0,west,east,Moon.mark(west,Moon.EAST),Moon.mark(east,Moon.WEST)})
                check(a,gates);
        }
        System.out.println("Gate lessons: 320 city and gate states, fixed 30-tick vortex, cooldown, particle budget OK");
    }
}
