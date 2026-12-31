package io.embercrypt;
import java.util.*;
/** Offline fixture. Does not write to any save. */
public final class CheckIsle {
    private static void check(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    private static final int W=200;
    private static final boolean[][][] solid=new boolean[W][48][W];
    private static boolean clear(int x,int z){
        return solid[x+100][8][z+100]&&!solid[x+100][9][z+100]&&!solid[x+100][10][z+100];
    }
    private static void visible(int x,int z){
        double slope=Math.sqrt(2)*Math.tan(Math.toRadians(Navigation.PITCH));
        for(int i=0;i<=220;i++){
            double t=i/10.;
            int a=(int)Math.floor(x+t+.5),b=(int)Math.floor(z+t+.5),h=(int)Math.floor(1.15+slope*t);
            check(!solid[a+100][h+8][b+100],"blocked foot marker: "+x+", "+z+" by "+a+" "+h+" "+b);
        }
    }
    public static void main(String[] args){
        var level=Isle.build(0,0,0);
        check(level.equals(Isle.build(0,0,0)),"nondeterministic generation");
        Set<String> palette=new TreeSet<>();
        for(var c:level){
            palette.add(c.block());
            if(!c.block().equals("water"))solid[c.x()+100][c.y()+8][c.z()+100]=true;
        }
        check(Navigation.PITCH==38 && Navigation.YAW==135,"unverified camera");
        var cam=new Navigation.Camera(0,0,0,9.5,16/9.);
        for(int x=-19;x<=19;x++)for(int z=-19;z<=19;z++){
            check(clear(x,z),"not flat: "+x+" "+z);
            var p=cam.project(x,1,z);
            check(Math.abs(p.x()-(x-z)*Math.sqrt(.5)/(9.5*16/9.))<1e-6,"camera X");
            check(Math.abs(p.z()-((x+z)*Math.sqrt(.5)*Math.sin(Math.toRadians(38))-Math.cos(Math.toRadians(38)))/9.5)<1e-6,"camera Y");
            if(x*x+z*z<=19*19)visible(x,z);
        }
        for(int x=1;x<=9;x++) for(int z=41;z<=43;z++)check(clear(x,z),"gangway");
        for(int z=31;z<=45;z++) visible(9,z);
        for(int x=1;x<9;x++)visible(x,42);
        for(int z=19;z<=30;z++)visible((int)Math.round((z-19)*.75),z);
        boolean[][] seen=new boolean[W][W];
        Queue<int[]> queue=new ArrayDeque<>();
        queue.add(new int[]{9,42});seen[109][142]=true;
        int count=0;
        while(!queue.isEmpty()){
            var v=queue.remove();count++;
            for(int[] d:new int[][]{{1,0},{0,1},{-1,0},{0,-1}}){
                int x=v[0]+d[0],z=v[1]+d[1];
                if(clear(x,z)&&!seen[x+100][z+100]){
                    seen[x+100][z+100]=true;queue.add(new int[]{x,z});
                }
            }
        }
        check(seen[101][142]&&seen[100][100]&&seen[79][79],"missing flat route");
        System.out.println("PASS. Ground layer y=0. Walk component: "+count+" tiles. 39x39 clear. Radius 19 foot markers, approach, and 135/38 projection OK.");
        System.out.println("Total cells "+level.size()+". Palette "+palette.size()+".");
    }
}
