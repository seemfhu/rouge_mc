import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Exact pixel masks for eight 5x5 inlays and matching masonry.
 * One 128x128 frame per palette. Tile boundaries are aligned to the 4th mip. */
public final class Marquetry {
    // basalt, slab, bevel, bronze, gold, crystal, heart
    static final int[][] COLORS={
        {0x142731,0x334643,0x56756b,0xab6046,0xf2bc7e,0xff6893,0xffefca},
        {0x0b1b34,0x193657,0x3e6285,0x427b9e,0xb4ddee,0x35d7ff,0xedffff},
        {0x26131e,0x46202b,0x793833,0xa05429,0xeea249,0xff5626,0xffed83},
        {0x241b43,0x46335e,0x74538e,0x925f91,0xf3cbd7,0xd782ff,0xfff6ee},
        {0x18101f,0x301c36,0x533357,0xa25534,0xffba57,0xe83371,0xffc787},
        {0x091f2b,0x103941,0x216761,0x9f7754,0xfde09a,0x24ebc0,0xe4ffff},
        {0x10213f,0x23395d,0x3a5c7b,0xbb6b1c,0xffc552,0xff9c12,0xffffbb},
        {0x130f31,0x282453,0x484285,0x7353b1,0xd2a1f6,0x4fa6ff,0xf0fdff}
    };
    final int tier,ash,slab,edge,metal,gold,gem,white;
    double phase;
    Marquetry(int t){
        tier=t;
        int[] c=COLORS[t];
        ash=c[0];slab=c[1];edge=c[2];metal=c[3];gold=c[4];gem=c[5];white=c[6];
    }
    static int mix(int a,int b,double f){
        int n=max(0,min(256,(int)(f*256))),m=256-n;
        return (((a&0xff00ff)*m+(b&0xff00ff)*n)>>>8&0xff00ff)|
               (((a&0x00ff00)*m+(b&0x00ff00)*n)>>>8&0x00ff00);
    }
    static double grain(int x,int y){
        int n=x*44161+y*96221+x*y*937;
        n=(n^(n>>>13))*0x2a649;return ((n^(n>>>15))&255)/255.;
    }
    int jewel(double a){return mix(gem,white,.46+.36*cos(phase-a));}
    int stone(int x,int y){
        double v=grain(x,y)*.14+grain(x/4,y/4)*.23;
        int s=mix(slab,edge,v);
        if(x%16==0||y%16==0)return mix(s,edge,.4);
        if(x%16==15||y%16==15)return mix(s,ash,.6);
        return s;
    }
    static double seg(double x,double y,double u,double v,double i,double j){
        double p=i-u,q=j-v,k=max(0,min(1,((x-u)*p+(y-v)*q)/(p*p+q*q)));
        return hypot(x-u-k*p,y-v-k*q);
    }
    int medallion(int col,int row){
        double x=col-39.5,y=row-39.5,r=hypot(x,y),a=atan2(x,-y);
        double u=abs(x),v=abs(y),m=max(u,v),n=min(u,v),d=u+v;
        int c=stone(col,row),brass=mix(metal,gold,.46+.38*cos(a+.7)+.10*grain(col,row));
        // Recessed corbels at the four corners, two concentric copper rings and a ticking perimeter.
        if(r>38){
            double cut=80-d;
            if(m>38||cut==16||m==36.5&&n>20)c=brass;
            if(cut<15&&m<36)c=ash;
            if(abs(u-32)+abs(v-32)<3)c=jewel(r*.3);
            return c;
        }
        c=mix(ash,c,.37);
        if(r>=30){
            if(r>36.4||abs(r-30.5)<.65)return brass;
            if(r>=34.8&&r<35.6)return mix(ash,gem,.72+.2*cos(phase-4*a));
            double tick=abs(sin(12*a));
            if(tick<.25&&r<=34)return tick<.10?gold:metal;
            if(tick>.97&&r>32&&r<34)return jewel(3*a);
            return c;
        }
        if(m<2)return white;
        double pulse=.5+.5*cos(phase-.16*r),b,dx,dy,f;
        switch(tier){
            case 0: // Five cleft cherry petals with fine gold stamens
                b=acos(cos(5*a))/5;
                dx=r*sin(b);dy=r*cos(b);
                f=hypot(dx*1.5,dy-15)+max(0,4-2*dx);
                if(f<12&&b<.59)c=f>10.8?gold:mix(gem,white,dy/44+pulse*.22);
                if(r<10&&abs(sin(a*5+1))<.20||r<4)c=gold;
                if(dx<1.1&&r>9&&r<17)c=white;
                break;
            case 1: // Six faceted branches of rime
                b=acos(cos(6*a))/6;
                dx=r*sin(b);dy=r*cos(b);
                f=min(dx,min(seg(dx,dy,0,10,6,16),seg(dx,dy,0,17,7,24)));
                if(f<2.7)c=f<1.25?jewel(r*.23):gem;
                if(abs(dy-7)<1.1||r<4)c=white;
                if(dx+abs(dy-26)<2.7)c=white;
                break;
            case 2: // Asymmetric flames and a coal-white inner core
                dx=x+2*sin(y*.23);dy=y;
                f=min(seg(dx,dy,1,-19,0,9)-7*(1+dy/26),
                    min(seg(x,y,-14,-9,-8,12)-6,seg(x,y,14,-11,8,12)-5));
                if(f<0)c=mix(gem,gold,.2+dy/58+pulse*.28);
                if(hypot(x,y-9)<10||abs(x)+abs(y-3)*.52<6)c=jewel(r*.15);
                if(hypot(x,y-11)<5)c=white;
                if(hypot(x-10,y+19)<2.5||hypot(x+9,y+16)<1.7)c=gold;
                break;
            case 3: // Waxing moon, Venus and two satellites
                f=hypot(x+2,y);
                if(f<22&&hypot(x-6,y+6)>19)c=f>20?gold:jewel(a+.1*r);
                if(abs(x-9)+abs(y+5)<4||abs(x-9)*abs(y+5)<4&&hypot(x-9,y+5)<10)c=white;
                if(hypot(x-2,y+19)<2||hypot(x-21,y-6)<2)c=gold;
                break;
            case 4: // Gold lids, split garnet pupil
                f=.49*(27-u)*(1+u/54)-v;
                if(abs(f)<2.1)c=brass;
                if(f>2)c=mix(ash,metal,.28);
                if(r<11)c=jewel(r*.3);
                if(u+.38*v<4.8)c=ash;
                if(u<1.1&&v<7)c=white;
                if(abs(u*.5+v-22)<1&&u<15||abs(x)<1&&v>16)c=gold;
                break;
            case 5: // Three breaking crests
                b=a-.046*r;
                f=cos(3*b);
                if(f<.10&&f>-.83&&r<26)c=mix(gem,edge,r/46);
                if(abs(f-.06)<.16&&r<25||r<6)c=jewel(r*.18);
                if(abs(r-24)<1.7&&f<-.35)c=white;
                if(abs(r-18)<1.8&&f>.89)c=gold;
                break;
            case 6: // Solar wheel with eight stepped lapis rays
                f=cos(8*a);
                if(r<10)c=jewel(r*.28);
                if(abs(r-12)<1.6)c=gold;
                if(r>=15&&r<19+8*f&&f>.05)c=f>.8?jewel(r*.14):brass;
                if(r>18&&r<22&&f<-.93)c=gold;
                break;
            default: // A black sun pierced by two orbital ellipses
                double p=(x+y)*.707,q=(x-y)*.707;
                double e1=hypot(p,2.8*q),e2=hypot(q,2.8*p);
                if(abs(e1-27)<2.2)c=gold;
                if(abs(e2-27)<2.2)c=gem;
                if(r<11)c=r<7.8?ash:jewel(a);
                if(n<1.3&&m>12&&m<26||abs(r-26)<2.2&&n<2.5)c=white;
                if(r<3)c=gold;
        }
        return c;
    }
    int trim(int kind,int x,int y){
        int u=min(x,15-x),v=min(y,15-y),l=min(u,v),k=max(u,v),r=14-u-v;
        int c=stone(x,y),brass=x+y<14?gold:metal;
        switch(kind){
            case 0: // two interlocking courses of stone
                if(y%8==7||(x+(y/8)*8)%16==15)return ash;
                if(y%8==0)return edge;
                return c;
            case 1: // recessed square top
                if(l==0)return ash;
                if(l==1||r==4||u+v==6&&k<=5)return brass;
                return r<4?ash:c;
            case 2: // chevron fascia
                if(v==0||v==2)return brass;
                if(v==1)return ash;
                if(abs((x%8)-3)+abs(y-8)==3)return gold;
                if(abs((x%8)-3)+abs(y-8)<2)return gem;
                return c;
            case 3: // glass diamond in a four-claw setting
                if(r==6||r==7||l==1&&k<=3)return brass;
                if(r<6)return r<2?white:r<4?jewel(x*.3):gem;
                return ash;
            case 4:
                if(l<=1||r==6)return brass;
                if(l==2||r>6)return ash;
                return r<3?white:jewel(r*.45);
            case 5: // tapering lamp slats
                if(v==0||u==0||v==2&&u<4)return brass;
                if(u==1||v==1||u==4&&v<5||u+v<6)return ash;
                return v>=5&&u>=6?white:jewel(v*.35);
            default: // bridge pavement
                if(l==0)return ash;
                if((v==2||u==2)&&u+v<7&&l>=2)return brass;
                if(r==3)return edge;
                if(r<=1)return metal;
                return c;
        }
    }
    // Rotate facility symbols to read upright under the 135-degree orthographic camera.
    int service(int i,int j){
        double x=(i-j)*.707,y=(i+j-47)*.707,u=abs(x),r=hypot(x,y);
        int c=mix(ash,stone(i,j),.33);
        if(r>22)return min(min(i,j),min(47-i,47-j))==1?metal:c;
        if(r>19.5)return r>21?gold:metal;
        if(r>17&&abs(sin(atan2(y,x)*8))<.22)return jewel(r);
        boolean fill=switch(tier){
            case 0 -> hypot(u-6,y+4)<7||u+abs(y)<12; // heart
            case 1 -> u<13&&u>1&&abs(y+u*.33)<8; // open book
            case 2 -> abs(x+y+6)<6&&abs(x-y-3)<14||abs(x-y-3)<3&&abs(x+y-9)<10; // hammer
            case 3 -> (abs(y+3)<3&&u<13||u<10&&y>0&&u+y<11||u<2&&y>=8&&y<12||u<7&&abs(y-12)<1.5)
                        ||u+abs(y+11)<3; // cup
            case 4 -> abs(u-abs(y))<1.9&&u<11||abs(u+y-12)<1.7&&abs(y-6)<4; // crossed blades
            case 5 -> hypot(x,y-4)<9||abs(y-3)<16&&u<(y+13)*.6; // drop
            case 6 -> r<13&&(r>10||u+abs(y)<7); // coin
            default -> y<1&&x>.66*-y-9&&x<.44*-y+1&&y>-14 ||
                       y>=-1&&x>-.44*y-1&&x<9-.66*y&&y<14; // thunderbolt
        };
        if(tier==1&&u>3&&u<11&&abs(y+u*.33)%5<1)return metal;
        return fill?jewel(.12*y):c;
    }
    // Indexed-colour strips keep repeated details compact. Quantize to the closest
    // ramp once per RGB triplet; no runtime image processing or downloads.
    BufferedImage indexed(BufferedImage img){
        int[] ramps={ash,slab,edge,metal,gold,gem,white};
        int[] pal=new int[256];int k=1;
        for(int i=0;i<ramps.length;i++)for(int j=i+1;j<ramps.length;j++)
            for(int m=0;m<12;m++)pal[k++]=mix(ramps[i],ramps[j],m/11.);
        var colors=new java.awt.image.IndexColorModel(8,k,pal,0,false,-1,java.awt.image.DataBuffer.TYPE_BYTE);
        var out=new BufferedImage(128,1024,BufferedImage.TYPE_BYTE_INDEXED,colors);
        java.util.Map<Integer,Integer> cached=new java.util.HashMap<>();
        for(int y=0;y<1024;y++)for(int x=0;x<128;x++){
            int key=img.getRGB(x,y)&0xffffff;
            Integer idx=cached.get(key);
            if(idx==null){
                int best=999999;idx=0;
                for(int n=0;n<k;n++){
                    int a=(key>>16)-(pal[n]>>16),b=(key>>8&255)-(pal[n]>>8&255),c=(key&255)-(pal[n]&255);
                    int dist=a*a+b*b+c*c;
                    if(dist<best){best=dist;idx=n;}
                }
                cached.put(key,idx);
            }
            out.getRaster().setSample(x,y,0,idx);
        }
        return out;
    }
    BufferedImage frame(int tick){
        phase=2*PI*tick/8;
        BufferedImage img=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
        int[][] light=new int[80][80];
        for(int x=0;x<80;x++)for(int y=0;y<80;y++){
            int rgb=medallion(x,y);
            img.setRGB(x,y,rgb);
            if(rgb!=gold&&rgb!=metal&&max((rgb>>8)&255,max(rgb&255,rgb>>16))>181)light[x][y]=1;
        }
        // Bake a tight halo into the stone, keeping the centre readable without a shader pack.
        for(int x=0;x<80;x++)for(int y=0;y<80;y++)if(light[x][y]==0){
            double glow=0;
            for(int i=max(0,x-4);i<=min(79,x+4);i++)for(int j=max(0,y-4);j<=min(79,y+4);j++)
                if(light[i][j]==1)glow+=1./(1+(i-x)*(i-x)+(j-y)*(j-y));
            img.setRGB(x,y,mix(img.getRGB(x,y)&0xffffff,gem,min(.35,glow*.052)));
        }
        for(int k=0;k<7;k++)for(int x=0;x<16;x++)for(int y=0;y<16;y++)
            img.setRGB(80+x,16*k+y,trim(k,x,y));
        for(int x=0;x<48;x++)for(int y=0;y<48;y++)img.setRGB(x,80+y,service(x,y));
        return img;
    }
    public static void main(String[] args)throws Exception{
        Path dest=Path.of(args[0]);Files.createDirectories(dest);
        for(int i=0;i<8;i++){
            var design=new Marquetry(i);
            BufferedImage strip=new BufferedImage(128,1024,BufferedImage.TYPE_INT_RGB);
            var g=strip.createGraphics();
            for(int k=0;k<8;k++)g.drawImage(design.frame(k),0,128*k,null);
            g.dispose();
            ImageIO.write(design.indexed(strip),"png",dest.resolve("vault_"+i+".png").toFile());
        }
    }
}
