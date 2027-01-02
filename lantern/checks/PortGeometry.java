package io.embercrypt;

import java.util.*;

/** Reconstructions start at the actual arrival point with the first-floor
 * shutters still closed. Verify both the actor and the player's tile. */
public class PortGeometry {
    private static final int M=96,W=2*M;
    private static int cell(int x,int z){return (z+M)*W+x+M;}

    static boolean[] accessible(Atlas a,PortPlan plan){
        String[][] cells=new String[W*W][];
        int base=Expedition.center(a);
        var placed=new ArrayList<>(MoonCity.build(a));
        placed.addAll(MoonCity.shutters(a,true));
        for(var c:placed){
            int y=c.y()-96;
            if(y<0||y>2)continue;
            int pos=cell(c.x(),c.z()-base);
            if(cells[pos]==null)cells[pos]=new String[3];
            cells[pos][y]=c.block().equals("air")?null:c.block();
        }
        for(int z=plan.gateZ-plan.base;z<=plan.gateZ-plan.base+1;z++){
            String[] v=cells[cell(plan.gateX,z)];
            assert v!=null&&"dark_oak_planks".equals(v[1]):"no rail "+a.seed();
            v[1]=null;
        }
        boolean[] seen=new boolean[W*W];
        var queue=new ArrayDeque<Integer>();
        queue.add(cell(a.node(0).x(),a.node(0).z()-base));
        final int[] delta={-1,1,W,-W};
        while(!queue.isEmpty()){
            int i=queue.remove();
            if(seen[i])continue;
            var v=cells[i];
            if(v==null||v[0]==null||v[1]!=null||v[2]!=null||v[0].equals("water")||v[0].equals("lily_pad"))continue;
            seen[i]=true;
            for(int d:delta)queue.add(i+d);
        }
        return seen;
    }
    public static void main(String... args){
        if(!PortGeometry.class.desiredAssertionStatus())throw new IllegalStateException("Use -ea");
        int samples=args.length>0?Integer.parseInt(args[0]):100;
        int[] rolls=new int[4],hidden=new int[6];
        for(int i=-1;i<samples;i++){
            int seed=(i<0?8743:i)|Moon.EXPEDITION;
            Atlas a=Atlas.generate(seed,0);
            PortPlan p=new PortPlan(a,4096);
            if(i<0)System.out.println(Arrays.toString(p.spots)+" z origin "+p.base+" pier "+p.pier);
            rolls[p.dock]++;hidden[p.hidden]++;
            assert p.spots[1].x()<p.gateX : "fish "+seed;
            assert p.spots[1].u()<p.gateX : "fish entrance "+seed;
            var all=new HashSet<String>();
            var route=accessible(a,p);
            for(int k=1;k<=9;k++){
                var t=k==9?p.pier:p.spots[k];
                assert Math.abs(t.x()-t.u())+Math.abs(t.z()-t.v())==1;
                assert all.add(t.x()+" "+t.z())&&all.add(t.u()+" "+t.v());
                assert route[cell(t.x(),t.z()-p.base)]&&route[cell(t.u(),t.v()-p.base)] : "blocked site "+k+" for seed "+seed+" "+t;
            }
        }
        System.out.println("Valid "+(samples+1)+" ports, dock & hidden cache: "+Arrays.toString(rolls)+Arrays.toString(hidden));
    }
}

