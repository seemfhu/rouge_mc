package io.embercrypt;

import java.util.*;

/** The docks and buildings vary with the map seed. Build a walkable mainland
 * mask once, before choosing a pair of adjacent cells for each encounter.
 * Local coordinates use the flower plaza as (0,0), not the world origin. */
final class PortPlan {
    static final int FISHER=1, TRADER=2, BOX=3;
    static final int[] DX={0,1,0,-1}, DZ={1,0,-1,0};
    final int dock, hidden, level, base;
    final int gateX, gateZ;
    final Spot[] spots=new Spot[9];
    final Spot pier;

    /** x,z locate the prop. u,v are the interaction cell in world space. */
    record Spot(int x,int z,int u,int v){
        double distance(double px,double pz){
            double a=px-u-.5,b=pz-v-.5;
            return a*a+b*b;
        }
        double propDistance(double px,double pz){
            double a=px-x-.5,b=pz-z-.5;
            return a*a+b*b;
        }
    }
    static int dockRoll(int n){return n<40?FISHER:n<60?TRADER:n<85?BOX:0;}

    PortPlan(Atlas a,int origin){
        base=origin+Expedition.center(a);
        level=Arena.height(a.tier()*3)+1;
        var rng=new SplittableRandom((long)a.seed()^0x504f52543333304cL);
        dock=dockRoll(rng.nextInt(100));
        hidden=rng.nextBoolean()?4:5;
        var ground=new Ground(a);
        gateX=a.node(1).x()-10;
        int passage=ground.passage(gateX,a.node(1).z()-Expedition.center(a)-2);
        gateZ=base+passage;
        ground.connect();
        spots[1]=ground.place(-46,25,0,base);
        spots[2]=ground.place(a.node(4).x()-2,a.node(4).z()-Expedition.center(a),1,base);
        spots[3]=ground.place(43,9,0,base);
        spots[4]=ground.place(-46,-15,1,base);
        spots[5]=ground.place(44,24,3,base);
        spots[6]=ground.place(-14,7,1,base);
        spots[7]=ground.place(-34,-37,0,base);
        int river=a.node(5).z()-Expedition.center(a);
        spots[8]=ground.place(a.node(5).x(),river+8,2,base);
        // Face the existing sloop at x=39, z=46 from the last dry board.
        pier=ground.place(39,river+10,2,base);
    }

    private static final class Ground {
        static final int M=64,W=2*M+1;
        final int[] field=new int[W*W];
        final boolean[] walk=new boolean[W*W];
        static int at(int x,int z){return x+M+(z+M)*W;}
        static boolean in(int x,int z){return Math.abs(x)<M&&Math.abs(z)<M;}
        Ground(Atlas a){
            int center=Expedition.center(a);
            for(var c:MoonCity.build(a)){
                int x=c.x(),z=c.z()-center,h=c.y()-96;
                if(!in(x,z)||h<0||h>2)continue;
                int i=at(x,z);
                String name=c.block();
                if(h==0){
                    if(!name.equals("water")&&!name.equals("air")&&!name.equals("lily_pad"))field[i]|=1;
                }else if(!name.equals("air")){
                    field[i]|=h==1&&name.equals("dark_oak_planks")?2:4;
                }
            }
        }
        // Only these two railing pieces are removed by the server after
        // clearing the fish market. Never cut a gate, tree, lamp or post.
        int passage(int x,int preferred){
            int pick=preferred,best=-1;
            for(int z=21;z<=27;z++){
                int score=0;
                for(int i=0;i<2;i++){
                    int c=at(x,z+i);
                    if(field[c]==3&&field[c-1]==1&&field[c+1]==1)score+=100;
                }
                score-=Math.abs(preferred-z);
                if(score>best){best=score;pick=z;}
            }
            for(int z=pick;z<=pick+1;z++)field[at(x,z)]&=~2;
            return pick;
        }
        void connect(){
            int[] q=new int[W*W];
            int len=0;
            for(int r=0;r<12&&len==0;r++)
                for(int x=-r;x<=r&&len==0;x++)
                    for(int z=-r;z<=r;z++)if(field[at(x,z)]==1){
                        q[len++]=at(x,z);walk[at(x,z)]=true;break;
                    }
            for(int i=0;i<len;i++){
                for(int d=0;d<4;d++){
                    int k=q[i]+DX[d]+W*DZ[d];
                    if(!walk[k]&&field[k]==1){walk[k]=true;q[len++]=k;}
                }
            }
        }
        Spot place(int x0,int z0,int facing,int offset){
            Spot pick=null;
            int best=Integer.MAX_VALUE;
            for(int x=x0-12;x<=x0+12;x++){
                for(int z=z0-12;z<=z0+12;z++){
                    if(!walk[at(x,z)])continue;
                    for(int d=0;d<4;d++){
                        int u=x+DX[d],v=z+DZ[d];
                        if(!walk[at(u,v)])continue;
                        int access=0;
                        for(int k=0;k<4;k++)if(walk[at(u+DX[k],v+DZ[k])])access++;
                        if(access<2)continue;
                        int score=10*((x-x0)*(x-x0)+(z-z0)*(z-z0))+(facing==d?0:5)+4-access;
                        if(score>=best)continue;
                        best=score;
                        pick=new Spot(x,z+offset,u,v+offset);
                    }
                }
            }
            if(pick==null)throw new IllegalStateException("No accessible flower-port site at "+x0+","+z0);
            return pick;
        }
    }
}
