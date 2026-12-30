package io.embercrypt.client;

import io.embercrypt.Spec;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphics;

/** Hand-drawn 16-pixel specialization emblems. Merge runs once, outside the HUD loop. */
final class Crests {
    private record Stroke(int x,int y,int end,int color){}
    private static final Stroke[][] ICONS=new Stroke[Spec.values().length][];
    static {
        // Paired blades, meteor, portal, comet, thorn bow, sprout, fan, ice peak.
        int[] shadows={0,0x9b352b,0xa82720,0x5a3795,0x493587,0x197767,0x2b8150,0x256598,0x45559e};
        int[] edge={0,0xff6730,0xff6d1d,0x975dde,0x906ce6,0x31be80,0x42c682,0x359cca,0x468fd4};
        int[] light={0,0xffcf63,0xffe470,0xf689ff,0x83dcff,0xe5ff83,0xbdff79,0x86ffff,0xbbefff};
        for(Spec s:Spec.values()){
            int id=s.ordinal();
            var art=new Pixel();
            switch(s){
                case BRAND -> {
                    for(int i=0;i<2;i++){
                        for(int j=0;j<8;j++){
                            int x=i==0?2+j:13-j,y=2+j,d=i==0?1:-1;
                            art.dot(x,y,4);art.dot(x+d,y,3);art.dot(x+2*d,y,2);
                            if(j>0)art.dot(x,y+1,1);
                        }
                        int a=i==0?10:5,d=i==0?1:-1;
                        art.line(a-2*d,12,a+2*d,8,3);art.line(a,11,a+3*d,14,1);
                        art.dot(a+3*d,14,3);art.dot(a+d,11,4);
                    }
                    art.diamond(8,4,1);
                }
                case PYRE -> {
                    for(int i=0;i<8;i++){
                        art.line(3+i,8,9+i/2,1+i%3,1+i%2);
                        art.line(6+i,11,14,5+i/2,2);
                    }
                    art.line(4,9,11,2,3);art.line(9,10,14,5,3);
                    art.disc(6,10,4,1);art.disc(6,10,3,2);art.disc(5,10,2,3);art.diamond(5,11,1);
                }
                case RIFT -> {
                    for(int j=0;j<20;j++){
                        double a=Math.PI*j/10;
                        int x=(int)Math.round(7.5+5*Math.cos(a)+1.8*Math.sin(a)),y=(int)Math.round(7.5-6*Math.sin(a));
                        art.dot(x+1,y,1);art.dot(x,y,2);art.dot(x,y-1,3);
                    }
                    art.line(3,12,11,4,3);art.line(3,13,12,4,4);
                    art.line(8,5,12,4,4);art.line(11,8,12,4,3);
                    art.diamond(3,4,1);art.diamond(12,12,1);
                }
                case ORBIT -> {
                    for(int j=0;j<40;j++){
                        double a=Math.PI*j/20;
                        art.dot((int)Math.round(7.5+6.5*Math.cos(a)),(int)Math.round(8-3*Math.cos(a)+2.6*Math.sin(a)),j%4==1?3:2);
                    }
                    art.diamond(8,8,3);art.diamond(4,3,1);art.diamond(12,13,1);
                    art.line(8,2,8,13,3);art.line(5,8,11,8,4);art.dot(8,7,4);
                }
                case THORN -> {
                    art.line(2,4,11,13,1);art.line(2,4,6,3,2);art.line(6,3,12,9,2);
                    art.line(5,4,11,10,3);art.line(12,9,11,13,2);
                    art.line(2,13,13,2,4);art.line(9,2,13,2,3);art.line(13,2,13,6,3);
                    art.dot(12,3,4);art.line(2,10,2,13,2);art.line(2,13,5,13,3);
                }
                case GROVE -> {
                    art.line(8,14,8,8,2);art.line(7,13,7,7,3);
                    for(int j=0;j<6;j++){
                        int width=Math.min(2,Math.min(j,5-j));
                        art.line(2+j-width,5+j,2+j+width,5+j,2);
                        art.line(13-j-width,3+j,13-j+width,3+j,3);
                    }
                    art.line(2,5,7,10,3);art.line(8,8,13,3,4);
                    art.line(3,13,7,14,2);art.line(8,14,12,13,2);
                    art.diamond(6,2,1);art.diamond(12,10,1);
                }
                case RIME -> {
                    for(int i=-2;i<=2;i++){
                        int end=8+3*i,y=1+Math.abs(i)*2;
                        art.line(8,14,end,y,2);art.line(7,13,end,y,3);
                        art.line(8,12,end,y,4);art.dot(end,y-1,3);
                    }
                    art.diamond(8,12,2);
                }
                case HAIL -> {
                    for(int i=0;i<3;i++){
                        int x=new int[]{4,12,8}[i],y=i==2?1:5;
                        for(int row=y;row<14;row++){
                            int w=Math.min(3,(row-y+1)/2);
                            art.line(x-w,row,x,row,3);art.line(x,row,x+w,row,2);
                            art.dot(x-w,row,4);art.dot(x+w,row,1);
                        }
                    }
                    art.line(2,13,8,14,2);art.line(8,14,14,13,3);art.diamond(12,2,1);
                }
                default -> {}
            }
            ICONS[id]=art.strokes(new int[]{0,shadows[id],edge[id],light[id],0xfffaff});
        }
    }
    static void draw(GuiGraphics g,Spec spec,int x,int y,int size){
        for(var a:ICONS[spec.ordinal()]){
            int l=x+(a.x*size)/16,t=y+(a.y*size)/16;
            int w=x+(a.end*size)/16-l,h=y+((a.y+1)*size)/16-t;
            if(w>0&&h>0)VaultHud.box(g,l,t,w,h,a.color);
        }
    }
    private static class Pixel {
        final int[][] p=new int[16][16];
        void dot(int x,int y,int c){if(x>=0&&x<16&&y>=0&&y<16)p[y][x]=c;}
        void line(int x,int y,int u,int v,int c){
            int n=Math.max(1,Math.max(Math.abs(u-x),Math.abs(v-y)));
            for(int i=0;i<=n;i++)dot(x+Math.round((u-x)*i/(float)n),y+Math.round((v-y)*i/(float)n),c);
        }
        void diamond(int x,int y,int r){
            for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++)if(Math.abs(i)+Math.abs(j)<=r)
                dot(x+i,y+j,Math.abs(i)+Math.abs(j)==r?3:4);
        }
        void disc(int x,int y,int r,int c){
            for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++)if(i*i+j*j<=r*r)dot(x+i,y+j,c);
        }
        Stroke[] strokes(int[] colors){
            var out=new ArrayList<Stroke>();
            for(int y=0;y<16;y++)for(int x=0;x<16;){
                int start=x,c=p[y][x++];
                while(x<16&&p[y][x]==c)x++;
                if(c!=0)out.add(new Stroke(start,y,x,0xff000000|colors[c]));
            }
            return out.toArray(Stroke[]::new);
        }
    }
}
