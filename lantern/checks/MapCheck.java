package io.embercrypt;

import java.util.*;

/** Use -ea. Exercise the packaged map generators, not hard-coded diagram data. */
public final class MapCheck {
    static final int W=129;
    private static int index(int x,int z){return x+64+(z+64)*W;}
    private static int expected(int tier){
        return switch(tier){case 1->11;case 2->10;case 3->8;case 4->1;default->0;};
    }
    private static int count;

    private static void checkRoute(Atlas a,List<Arena.Cell> cells,List<MarketPlan.Site> points,int base){
        int[] field=new int[W*W];
        for(var c:cells){
            int h=c.y()-96, z=c.z()-base;
            if(h<0||h>2||Math.abs(z)>62||Math.abs(c.x())>62)continue;
            int k=index(c.x(),z);
            if(c.block().equals("air")||c.block().equals("water")||c.block().equals("lily_pad")){
                field[k]&=~(1<<h);
            }else field[k]|=1<<h;
        }
        var used=new HashSet<Integer>();
        for(var p:points){
            assert Math.abs(p.x()-p.u())+Math.abs(p.z()-p.v())==1;
            int prop=index(p.x(),p.z()-base),access=index(p.u(),p.v()-base);
            assert field[prop]==1 && field[access]==1 : a.seed()+" blocked "+p;
            assert used.add(prop)&&used.add(access):a.seed()+" overlapping "+p;
            field[prop]=8; // Conservative check, display models have no collision.
        }
        int[] q=new int[W*W];
        int n=1;
        q[0]=index(a.node(0).x(),a.node(0).z()-base);
        assert field[q[0]]==1;
        field[q[0]]=-1;
        int[] step={1,-1,W,-W};
        for(int i=0;i<n;i++) for(int d:step){
            int k=q[i]+d;
            if(field[k]==1){field[k]=-1;q[n++]=k;}
        }
        for(var p:points)assert field[index(p.u(),p.v()-base)]==-1 : a.seed()+" isolated "+p;
        if(a.tier()==3){
            assert field[index(a.node(3).x(),a.node(3).z()-base)]==-1;
        }else assert field[index(a.node(6).x(),a.node(6).z()-base)]==-1 : a.seed()+" no exit";
    }

    static void run(int seed, int tier){
        var a=Atlas.generate(Moon.EXPEDITION|seed,tier);
        int base=tier<3?Expedition.center(a):a.node(6).z();
        var cells=new ArrayList<>(MoonCity.build(a));
        var points=MarketPlan.place(a,cells,~0);
        assert points.size()==expected(tier):seed+" floor "+(tier+1)+" "+points;
        assert points.stream().noneMatch(s->s.id().equals("4b"));
        int mask=MarketPlan.roll(a.seed(),tier);
        var active=MarketPlan.place(a,cells,mask);
        assert active.size()==Integer.bitCount(mask);
        assert active.stream().allMatch(p->(p.bit()&mask)!=0);
        int n=(int)active.stream().filter(MarketPlan.Site::chest).filter(s->!s.id().equals("2h")).count();
        assert n==(tier<3?2:tier==3?1:0);
        if(seed==8743){
            System.out.println("Floor "+(tier+1)+" "+points);
            assert MarketPlan.sites(a).equals(active);
            assert MarketPlan.level(a)==97+12*tier;
        }
        if(tier==3)cells.addAll(MoonCity.shutters(a,false));
        checkRoute(a,cells,points,base);
        count+=points.size();
    }

    public static void main(String... args){
        if(!MapCheck.class.desiredAssertionStatus())throw new IllegalStateException("Use -ea");
        int samples=args.length==0?32:Integer.parseInt(args[0]);
        for(int i=-1;i<samples;i++)for(int t=1;t<=4;t++)run(i<0?8743:i,t);
        var counts=new int[4];
        for(int n=0;n<65536;n++)for(int t=1;t<=4;t++){
            int m=MarketPlan.roll(Moon.EXPEDITION|n,t);
            if(t<3){
                assert Integer.bitCount(m&7)<=1 && Integer.bitCount(m&24)==1 && Integer.bitCount(m&96)==1;
                counts[t-1]+=Integer.bitCount(m&7);
            }else if(t==3){
                assert (m&77)==77 && (m&2)==0 && Integer.bitCount(m&384)==1;
                counts[2]+=Integer.bitCount(m&48);
            }else counts[3]+=m;
        }
        double[] target={.75,.75,1.,.35};
        for(int i=0;i<4;i++)assert Math.abs(counts[i]/65536.-target[i])<.02;
        System.out.println((samples+1)+" seeds, "+count+" reachable sites. Complete roll counts over 65536 seeds "+Arrays.toString(counts));
    }
}

