package io.embercrypt;

import java.util.*;
import static java.lang.Math.*;

/** Standalone geometry for the optional Petal Port encounter. All y values
 * are block layers. Deck and arena occupy y=0, feet are at y=1. */
public final class Isle {
    private static final int R=80, W=2*R+1, LOW=-7, HIGH=32;
    private final String[] cells=new String[W*W*(HIGH-LOW+1)];
    private final Random rng=new Random(4556191L);
    private static final String ROCK="deepslate", STONE="tuff", RIB="deepslate_bricks",
        WALL="polished_blackstone_bricks", FANG="bone_block", IVORY="calcite",
        TAN="smooth_sandstone", SAND="sandstone", GLOW="ochre_froglight",
        PEARL="sea_lantern", LOG="stripped_dark_oak_log", OAK="dark_oak_planks",
        DECK="spruce_planks", ROPE="stripped_oak_log", CRIMSON="red_wool", RED="red_terracotta",
        TILE="dark_prismarine", TEAL="prismarine_bricks", COPPER="waxed_cut_copper",
        BRASS="gold_block", INK="polished_blackstone", TURF="moss_block";
    static int at(int x,int y,int z){return ((y-LOW)*W+(z+R))*W+(x+R);}
    void put(int x,int y,int z,String id){
        if(abs(x)>R||abs(z)>R||y<LOW||y>HIGH)throw new IllegalArgumentException("out of build box "+x+","+y+","+z);
        cells[at(x,y,z)]="air".equals(id)?null:id;
    }
    String get(int x,int y,int z){return cells[at(x,y,z)];}
    void pole(int x,int z,int from,int to,String id){for(int y=from;y<=to;y++) put(x,y,z,id);}
    void box(int x1,int y1,int z1,int x2,int y2,int z2,String id){
        for(int x=x1;x<=x2;x++)for(int z=z1;z<=z2;z++)pole(x,z,y1,y2,id);
    }
    private String pick(String... a){return a[rng.nextInt(a.length)];}
    private int rnd(int k){return rng.nextInt(k);}
    private static int q(double d){return (int)round(d);}
    private static double sq(double a){return a*a;}
    private int cap(int x,int z){for(int y=HIGH;y>=LOW;y--)if(get(x,y,z)!=null)return y;return LOW;}
    private static double noise(int x,int z){
        return .48*cos(.57*x+.21*z)+.8*sin(.23*x-.34*z)+.36*cos(.81*z-.53*x);
    }
    private void coast(){
        for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
            double r=hypot(x,z),t=atan2(z,x);
            double b=36.7+2.25*cos(5*t+.6)+1.65*sin(3*t-.25)+sin(8*t)+noise(x,z)*.93;
            double d=b-r;
            int top=d>0?0:d>-1.35?-1:max(-7,(int)floor(-1.1+.38*d+.41*noise(x,z)));
            if(x>=6&&x<=12&&z>=18&&z<=33) top=0;
            boolean dry=top==0;
            String soil=dry&&d>5&&d<11&&noise(x+6,z+5)>1.1?TURF:
                dry?pick(TAN,TAN,TAN,TAN,SAND,"cut_sandstone"):d>-8?SAND:TILE;
            if(top>=-5)pole(x,z,max(-6,top-2),top-1,SAND);
            put(x,top,z,soil);
            if(top<-2)pole(x,z,top+1,-2,"water");
        }
    }
    private void court(){
        // Non-colliding ship's compass inlaid into a continuous deck.
        for(int x=-19;x<=19;x++)for(int z=-19;z<=19;z++){
            double d=hypot(x,z),theta=atan2(z,x);
            int u=abs(x),v=abs(z);
            int lo=min(u,v),hi=max(u,v);
            String block=pick(TAN,TAN,TAN,TAN,TAN,TAN,TAN,TAN,SAND,"cut_sandstone");
            if(d>=17.45&&d<18.42)block=abs(cos(theta*8))>.85?COPPER:"cut_sandstone";
            if(d>15.8&&d<=17.2 && (lo==0||hi-lo<=1))block=TILE;
            // Compass indexed in ground space, so orthographic projection
            // never distorts its relation to nearby floor tiles.
            if(abs(d-10.4)<.51)block="cut_sandstone";
            if(abs(d-8.85)<.52)block=pick("cut_sandstone",COPPER,"cut_sandstone");
            if(abs(d-8.1)<.50)block=pick(TEAL,"prismarine","prismarine");
            if(lo+hi*.34<=3.0)block=(x*z>0?u>v:u<v)?COPPER:"cut_sandstone";
            if(hi-lo==0&&hi<=9)block=TILE;
            if(hi-lo==1&&hi<=6)block=(x*z>0?u>v:u<v)?TEAL:TILE;
            if(hi-lo==2&&hi<=4)block=(x*z>0?u>v:u<v)?"prismarine":TEAL;
            if(hi==lo&&hi==9)block=BRASS;
            if(d<2.3)block="cut_sandstone";
            if(u+v<=1)block=COPPER;
            if(d<.5)block=BRASS;
            put(x,0,z,block);
            put(x,-1,z,TAN);
        }
    }
    private void rock(int x,int z,int w,int d,int h,boolean green){
        for(int i=-w;i<=w;i++)for(int j=-d;j<=d;j++){
            double t=sq(i/(w+.27))+sq(j/(d+.27));
            if(t>1.12)continue;
            int k=x+i,l=z+j;
            if(abs(k)<=19&&abs(l)<=19)continue;
            int y=(int)floor(h*pow(max(.01,1.1-t),.52)+.83*noise(k,l)-.33);
            y=max(-1,y);
            for(int a=-5;a<=y;a++){
                String co=a<-1?TILE:a<1?pick(RIB,ROCK,ROCK):pick(ROCK,ROCK,STONE,"andesite");
                if(a==y&&green&&a>1&&rnd(5)!=0)co=pick(TURF,TURF,"green_terracotta");
                if(a==y-1&&green&&a>2&&rnd(2)==0)co="mossy_cobblestone";
                String was=get(k,a,l);
                if(was==null||was.equals("water")||!green||a>=0&&was.equals(TAN))put(k,a,l,co);
            }
        }
    }
    private void palms(int x,int z,int h,int dx,int dz){
        int base=cap(x,z);
        while(base>0 && (get(x,base,z)==null||get(x,base,z).startsWith("green_")||get(x,base,z).equals("lime_terracotta"))) base--;
        for(int i=1;i<=h;i++){
            int X=x+q(dx*sq(i/(double)h)),Z=z+q(dz*sq(i/(double)h));
            put(X,base+i,Z,i%3==1?"jungle_log":"stripped_jungle_log");
            if(i<h){
                int nx=x+q(dx*sq((i+1)/(double)h)), nz=z+q(dz*sq((i+1)/(double)h));
                if(nx!=X||nz!=Z){put(X,base+i+1,Z,"jungle_log");put(nx,base+i+1,Z,"jungle_log");}
            }
        }
        x+=dx; z+=dz;
        int y=h+base;
        for(int i=0;i<8;i++){
            double angle=.79*i+rnd(10)*.02;
            int len=(h>7?5:4)+rnd(2);
            for(int j=1;j<=len;j++){
                int a=x+q(cos(angle)*j), b=z+q(sin(angle)*j);
                int t=y+(j<=1?1:j<=len-2?2:1)-(j==len?1:0)-(i%3==1?1:0);
                String leaf=j<=2?"green_concrete":pick("moss_block","green_wool","moss_block","lime_terracotta");
                put(a,t,b,leaf);
                if(j<=len-2)put(a+q(-sin(angle)),t-1,b+q(cos(angle)),j>=len-2?"green_wool":"green_terracotta");
                if(j==len&&rnd(3)>0)put(a,t-1,b,"green_concrete");
            }
        }
        put(x,y+1,z,"green_wool");put(x,y+2,z,"lime_terracotta");
        put(x+1,y,z,"brown_terracotta");put(x,y,z+1,"brown_terracotta");
    }
    private void lamp(int x,int base,int z,int h){
        pole(x,z,base+1,base+h,LOG);
        put(x,base+h,z,COPPER);put(x,base+h+1,z,GLOW);put(x,base+h+2,z,OAK);
    }
    private void crate(int x,int y,int z){
        box(x,y,z,x+1,y+1,z+1,pick(DECK,DECK,ROPE));
        put(x+1,y,z+1,LOG);put(x,y+1,z,LOG);
    }
    private void banner(int x,int y,int z,int dx,int dz){
        pole(x,z,y,y+6,LOG);put(x,y+7,z,BRASS);
        for(int i=1;i<=6;i++){
            int top=y+6-(i==4||i==5?1:0);
            for(int j=0;j<(i>=5?2:3);j++){
                if(i==5&&j==1)continue;
                put(x+i*dx,top-j,z+i*dz,i==1?RED:i==2&&j==1?BRASS:CRIMSON);
            }
        }
    }
    private void tower(int x,int z,int sign){
        rock(x,z,5,5,2,false);
        for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
            put(x+i,7,z+j,abs(i)==3||abs(j)==3?LOG:DECK);
            if(abs(i)==3&&abs(j)==3){pole(x+i,z+j,-2,9,LOG);put(x+i,6,z+j,COPPER);put(x+i,9,z+j,GLOW);}
            if(abs(i)==2&&abs(j)==2)pole(x+i,z+j,8,12,LOG);
            if(max(abs(i),abs(j))==3&&(i+j)%2!=0)put(x+i,8,z+j,ROPE);
            if(max(abs(i),abs(j))==3)put(x+i,12,z+j,OAK);
            put(x+i,13,z+j,TILE);
            if(max(abs(i),abs(j))<=2)put(x+i,14,z+j,TEAL);
            if(max(abs(i),abs(j))<=1)put(x+i,15,z+j,COPPER);
        }
        for(int i=-2;i<=2;i++){
            int y=3+abs(i);
            put(x+3,y,z+i,ROPE);put(x+i,y,z+3,ROPE);
            put(x+3,6,z+i,OAK);put(x+i,6,z+3,OAK);
        }
        box(x-1,10,z-1,x+1,11,z+1,"orange_stained_glass");
        for(int i=-1;i<=1;i++){put(x+i,10,z+1,GLOW);put(x+1,10,z+i,GLOW);}
        banner(x,16,z,sign>0?1:0,sign>0?0:1);
        // A red cloth stripe on the side facing the court.
        for(int i=-1;i<=1;i++)for(int y=4+abs(i);y<=7;y++)
            put(x+(sign<0?4:i),y,z+(sign>0?4:i),i==0&&y==6?BRASS:CRIMSON);
    }
    private void crag(){
        // Northwest-facing terminal ridge. Local s is a screen horizontal.
        for(int x=-40;x<=-6;x++)for(int z=-40;z<=-6;z++){
            int s=x-z,t=x+z;
            double hh=19-.032*sq(s)-.094*sq(t+52)+2*noise(x,z);
            if(t>=-41||t<=-66||hh<0)continue;
            int high=q(hh);
            for(int y=-5;y<=high;y++){
                String block=y<0?ROCK:y==high&&high>3?pick(TURF,TURF,"green_wool"):
                    pick(ROCK,ROCK,ROCK,"andesite",STONE,"cobbled_deepslate");
                put(x,y,z,block);
            }
        }
        // Skull relief. A recessed passage at ground level is the vault.
        for(int t=-60;t<=-40;t++)for(int s=-17;s<=17;s++){
            if(((t+s)&1)!=0)continue;
            int x=(s+t)/2,z=(t-s)/2;
            if(abs(s)<=9&&t>=-54){
                put(x,0,z,abs(s)<4?RIB:WALL);
                if(abs(s)<=5)pole(x,z,1,5,"air");
            }
            for(int y=1;y<=19;y++){
                int w=new int[]{0,6,7,8,8,9,11,11,12,12,12,12,12,11,11,10,9,8,5,2}[y];
                int front=-42-(abs(s)>7?1:0)-(abs(s)>10?1:0)-(y>=16?y-15:0);
                if(abs(s)>w||t>front||t<front-6)continue;
                if(y<5&&abs(s)<=5||y==5&&abs(s)<3)continue;
                int u=abs(s);
                boolean eye=(y==10&&u>=5&&u<=8)||(y==11&&u>=3&&u<=9)||
                    (y==12&&u>=3&&u<=9)||(y==13&&u>=5&&u<=9)||(y==14&&u>=7&&u<=8);
                boolean nose=y==8&&u<=2||y==9&&u<2||y==10&&u==0;
                boolean dent=y==5&&u==3||y==6&&u==0||y==6&&u==4;
                String id=pick(IVORY,IVORY,FANG,FANG,TAN,IVORY,"smooth_quartz");
                if(eye||nose||dent)id=t>=front-1?"air":INK;
                if(eye&&t==front-2&&y==11&&u==6)id="shroomlight";
                if(y>=16)id=y==16?RED:CRIMSON;
                if(y==17&&u<2)id=BRASS;
                put(x,y,z,id);
            }
        }
        // Small slits between the upper incisors and two projecting canines.
        for(int u:new int[]{-4,0,4}){
            int x=(-42+u)/2,z=(-42-u)/2;
            put(x,6,z,INK);put(x,5,z,"air");
        }
        for(int i:new int[]{-1,1}){
            int x=-20+2*i,z=-20-2*i;
            pole(x,z,4,6,FANG);
        }
        // Braziers and stash inside the rock arch.
        for(int i:new int[]{-1,1}){
            for(int j=0;j<=4;j++){
                int x=-22+i*(6+j)-1,z=-22-i*(6+j)-1;
                int h=cap(x,z);
                for(int k=0;k<min(1+rnd(6),h-2);k++)put(x+1,h-k,z+1,pick("green_wool",TURF));
            }
            int x=-20+6*i,z=-20-6*i;
            pole(x,z,1,3,WALL);put(x,3,z,COPPER);put(x,4,z,GLOW);put(x,5,z,"shroomlight");
            put(x+1,1,z,BRASS);put(x,1,z+1,COPPER);
            for(int j=0;j<15;j++){
                x=-22+i*(3+rnd(2))-rnd(3);z=-22-i*(3+rnd(2))-rnd(3);
                if(x+z<=-41)put(x,1,z,pick(COPPER,BRASS,BRASS,"raw_gold_block"));
            }
        }
        for(int u=-2;u<=2;u++)put(-25+u,1,-25-u,GLOW);
        box(-24,1,-24,-23,2,-23,OAK);box(-24,2,-24,-23,2,-23,BRASS);put(-23,2,-23,COPPER);
        put(-23,1,-23,BRASS);put(-23,3,-23,LOG);put(-24,3,-23,DECK);put(-23,3,-24,DECK);put(-24,3,-24,DECK);
        for(int i=-2;i<=2;i++)for(int j=-1;j<=1;j++)put(-21+i,0,-21+j,RED);
    }
    private void pier(){
        for(int z=31;z<=48;z++)for(int x=6;x<=12;x++){
            put(x,0,z,(x==6||x==12||z%6==0)?LOG:pick(DECK,DECK,DECK,ROPE));
            if((x==6||x==12)&&z%4==0&&!(x==6&&z>=40&&z<=44)){
                pole(x,z,-5,1,LOG);
                if((z%8==0||z==36)&&x==6){put(x,2,z,COPPER);put(x,3,z,GLOW);put(x,4,z,OAK);}
            }
        }
        for(int z=19;z<=31;z++){
            int x0=q(9*(z-19)/12.);
            for(int i=-2;i<=2;i++)put(x0+i,0,z,i==0&&z%4==0?COPPER:abs(i)==2?SAND:"cut_sandstone");
        }
        for(int i:new int[]{-1,1}){
            int x=3+5*i;
            lamp(x,0,23,3);
            pole(x,23,1,2,TILE);put(x,0,23,BRASS);
            lamp(9+5*i,0,30,2);
        }
        crate(7,1,46);crate(12,1,34);crate(14,1,32);crate(0,1,31);
        put(13,3,34,"red_wool");
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)put(9+i,0,42+j,abs(i)+abs(j)==1?COPPER:i==0&&j==0?PEARL:LOG);
        Ship.build(this);
    }
    private void camp(int x,int z,boolean west){
        for(int i=-4;i<=4;i++)for(int j=-3;j<=3;j++){
            int X=x+(west?j:i), Z=z+(west?i:j);
            put(X,0,Z,abs(i)==4?LOG:DECK);
            if(abs(i)==3&&abs(j)==2)pole(X,Z,1,5,ROPE);
            int h=6-abs(j);
            put(X,h,Z,i%3==0?"white_wool":(i%2==0?RED:CRIMSON));
            if(j==-3)pole(X,Z,1,3,OAK);
        }
        for(int i:new int[]{-1,1})put(x+(west?1:2*i),3,z+(west?2*i:1),GLOW);
        crate(x-1,1,z-1);
    }
    private void wreck(){
        // Half-buried ribbing on the southeastern spit.
        for(int j=-5;j<=5;j++){
            int w=abs(j)<4?3:2;
            for(int i=-w;i<=w;i++){
                int x=27+i,z=22+j;
                int y=(abs(i)==w?1:0)+(j>2?1:0);
                if(rnd(7)==0&&j<0)continue;
                put(x,y,z,i%2==0?OAK:DECK);
                if(abs(i)==w&&j%2==0)pole(x,z,y,y+1+rnd(2),LOG);
            }
        }
        pole(28,24,0,4,LOG);put(28,4,24,COPPER);
        put(27,3,24,RED);put(26,2,24,CRIMSON);
        crate(31,1,20);crate(20,1,25);
    }
    private Isle(){
        coast();
        for(int[] shape:new int[][]{
          {-34,0,6,10,6},{-31,-11,8,7,10},{-36,-17,6,6,13},
          {-33,10,5,4,4},{-32,19,5,6,4},{-27,23,4,4,3},
          {-6,-33,9,6,7},{-16,-35,7,5,12},{6,-33,6,6,5},{13,-34,5,5,4},
          {20,-32,6,6,5},{31,-15,6,9,6},{34,-5,5,5,4},
          {26,16,5,5,3},{34,7,6,6,4},{-18,29,6,4,3},{-8,32,5,4,3},{17,31,5,5,3},
          {-45,10,3,3,4},{-49,9,2,2,2},{-39,28,3,4,3},{-30,39,3,2,2},
          {5,-48,5,6,7},{13,-46,3,4,3},{35,-33,4,4,7},{40,-30,2,2,3},
          {-42,-30,6,7,12},{-28,-44,6,5,10},{-50,-25,3,4,6},
          {48,-9,4,4,5},{46,-2,3,2,2},{44,19,4,4,3},{29,35,3,2,2},{-5,55,4,3,2}
        })rock(shape[0],shape[1],shape[2],shape[3],shape[4],true);
        crag();
        tower(-25,15,-1); tower(15,-25,1);
        camp(-26,1,true);camp(0,-26,false);
        wreck();
        for(int[] p:new int[][]{
            {-32,7,9,2,-1},{-31,-10,8,-2,1},{-27,-8,6,0,-1},
            {-30,21,8,-1,2},{-21,23,7,-2,-1},{-14,26,8,-1,2},
            {-9,28,6,1,1},{-2,28,6,0,2},{21,30,5,0,1},
            {21,25,5,1,1},{30,14,6,1,-1},{29,6,6,2,-1},
            {29,-8,9,2,-1},{24,-15,8,-2,0},{22,-27,9,2,0},{8,-30,8,1,2},
            {-9,-29,6,2,-1},{-8,-36,6,2,0},{-42,-29,7,0,1},
            {5,-49,7,-1,2},{35,-33,6,1,1},{48,-10,5,2,0}
        })palms(p[0],p[1],p[2],p[3],p[4]);
        for(int s:new int[]{-1,1}){
            for(int u:new int[]{-13,-6,5,12}){
                int x=(s==1?22:20)*s,z=u;
                lamp(x,0,z,2);put(x,0,z,LOG);
                if(u!=5&&u!=12||s<0){lamp(z,0,x,2);put(z,0,x,LOG);}
            }
        }
        for(int[] c:new int[][]{{-23,7},{-24,9},{-23,-8},{10,-22},{-9,-23},{21,6},{21,-4},{-13,21},{14,21}})crate(c[0],1,c[1]);
        pier();court();
        // Reinforce the outer edge and the approach to the return boat.
        for(int x:new int[]{6,12}) for(int z=32;z<=47;z++){
            if(x==6&&z>=40&&z<=44)continue;
            if(get(x,1,z)==null)put(x,1,z,OAK);
        }
        for(int x=6;x<=12;x++) if(get(x,1,48)==null)put(x,1,48,LOG);
        // Keep the three-wide path unobstructed and open sight toward the shoreline.
        for(int x=8;x<=10;x++)for(int z=30;z<=44;z++) pole(x,z,1,2,"air");
    }
    public static List<Arena.Cell> build(int originX,int groundY,int originZ){
        Isle map=new Isle();
        List<Arena.Cell> blocks=new ArrayList<>();
        for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++)for(int y=LOW;y<=HIGH;y++){
            String id=map.get(x,y,z);
            if(id!=null) blocks.add(new Arena.Cell(originX+x,groundY+y,originZ+z,id));
        }
        return List.copyOf(blocks);
    }
}
