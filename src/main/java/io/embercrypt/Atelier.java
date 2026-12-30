package io.embercrypt;

import static java.lang.Math.*;

/** Pure layout keys, shared by the world builder and the offline plates. */
final class Atelier {
    static final String NS="embercrypt:";
    static String lamp(int t){return NS+"lamp_"+t;}
    static String band(int t){return NS+"band_"+t;}
    static String pave(int t){return NS+"pave_"+t;}
    static String gem(int t){return NS+"gem_"+t;}
    static String seal(int t,int x,int z){
        return NS+"seal_"+t+"#"+((z+2)*5+x+2);
    }

    // Keep the old outline beyond the inlay. The luminous ring is wider in the boss hall.
    static String court(int room,Branch role,int x,int z,String previous){
        int t=room/3,a=abs(x),b=abs(z),d=a+b,r=max(a,b);
        if(room%3==1){
            // A service's seal identifies its function even after a route reroll.
            int motif=switch(role){
                case CAMP -> 0; case ARCHIVE -> 1; case FORGE -> 2; case BARGAIN -> 3;
                case HUNT -> 4; case WELL -> 5; case SHOP -> 6; case STORM -> 7;
                default -> throw new IllegalArgumentException("Missing service emblem");
            };
            if(r<=1)return NS+"seal_"+motif+"#"+(25+(z+1)*3+x+1);
            if(r==2)return d==4?gem(motif):band(motif);
            if(d>=4&&d<=6&&r==d)return r==5?role.gem:pave(t);
            if(r==3)return previous;
        }
        if(r<=2)return seal(t,x,z);
        if(r==3){
            boolean corner=d==6;
            if(room%3==0)return corner?gem(t):d==3?band(t):pave(t);
            return switch(t){
                case 0,3 -> corner?gem(t):d==5?previous:band(t);
                case 1,7 -> d==3?gem(t):corner?lamp(t):pave(t);
                case 2,4 -> corner||d==3?gem(t):band(t);
                default -> corner?band(t):d==3?gem(t):pave(t);
            };
        }
        if(room%3==2&&abs(x*x+z*z-36)<=4)return a*b==0?lamp(t):band(t);
        if(a==0&&b>=5||b==0&&a>=5)return r==7?gem(t):pave(t);
        if(a==b&&r==4||r==5&&d==6)return pave(t);
        if((a==2&&b>=6)||(b==4&&a>5))return r==7?gem(t):band(t);
        return previous;
    }

    static String span(int t,int a,int d,int u,int b,boolean island,String original){
        if(island){
            if(u+b==4&&u*b==0)return lamp(t);
            if(u+b==3)return band(t);
        }else if(a==0)return d%4==0?gem(t):pave(t);
        else if(a==1)return band(t);
        return original;
    }
    private Atelier(){}
}
