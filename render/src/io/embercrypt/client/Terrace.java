package io.embercrypt.client;

import java.nio.ByteBuffer;
import static io.embercrypt.client.StillLife.*;
import static java.lang.Math.*;

/** Lighting information for the upper city. Page 2 and 3 of the existing
 * irradiance atlas have spare alpha channels. Their 4x4 tile grid fits 16
 * height slices of the 128-square city. Neither extra uploads nor samplers. */
final class Terrace {
    private static final int PAGE=512*1024*4;
    private static final int LEVELS=16;
    private final int[] blocks;
    private final byte[] energy=new byte[P*LEVELS];

    Terrace(int[] blocks){this.blocks=blocks;}

    private boolean open(int x,int y,int z){
        if((x|z|y)<0 || x>=N || z>=N || y>=H)return true;
        int t=blocks[x+z*N+y*P]>>>24;
        return t==0 || t==GLASS || t==CHAIN || t==POST;
    }
    // Continuous light radius, attenuated vertically. Overlapping light
    // clusters use the strongest lamp of each family to avoid white strips.
    private void source(int x,int y,int z,boolean warm){
        for(int j=max(0,y-4);j<=min(LEVELS-1,y+3);j++)
            for(int v=max(0,z-4);v<=min(N-1,z+4);v++)
                for(int u=max(0,x-4);u<=min(N-1,x+4);u++){
                    int d=(u-x)*(u-x)+(v-z)*(v-z)+(j-y)*(j-y);
                    if(d>=20)continue;
                    int k=u+v*N+j*P;
                    if(blocks[k]==0)continue;
                    float factor=(20-d)*.05f;
                    if(d>=5&&!open((u+x)/2,(j+y+1)/2,(v+z)/2))factor*=.45f;
                    int s=round(15*factor*factor),prev=energy[k]&255;
                    if(warm)energy[k]=(byte)((prev&15)|(max(prev>>4,s)<<4));
                    else energy[k]=(byte)((prev&240)|max(prev&15,s));
                }
    }
    // Three rays around the same moon as the walking-surface pass.
    private int ray(int x,int y,int z,float offset){
        int light=5;
        for(int k=1;k+y<H;k++){
            int u=(int)floor(x+.5f-1.1f*(k-.48f)+offset);
            int v=(int)floor(z+.5f-.48f*(k-.48f)-offset);
            if(u<0||v<0||u>=N||v>=N)break;
            int t=blocks[u+v*N+(y+k)*P]>>>24;
            if(t==LEAF||t==POST)light=max(1,light-2);
            else if(t!=0&&t!=GLASS&&t!=CHAIN)return 0;
        }
        return light;
    }
    void bake(ByteBuffer atlas){
        for(int i=0;i<blocks.length;i++){
            int m=blocks[i];if(m>>>24!=LAMP)continue;
            source(i%N,i/P,i%P/N,(m>>16&255)>(m&255)+18);
        }
        for(int i=0;i<P*LEVELS;i++){
            int x=i%N,y=i/P,z=i%P/N;
            int at=PAGE+4*((z+N*(y/4))*1024+x+N*(y%4))+3;
            int t=blocks[i]>>>24,sky=0;
            if(t!=0){
                if(open(x,y+1,z)||t==LEAF)
                    sky=ray(x,y,z,-.35f)+ray(x,y,z,0)+ray(x,y,z,.35f);
                else sky=2;
            }
            if(t==LAMP){ int rgb=blocks[i]&0xffffff; sky=rgb==0xffaddc?2:(rgb==0x88faff||rgb==0x96ffaf?3:1); }
            atlas.put(at,(byte)((t<<4)|sky));
            atlas.put(at+2048,energy[i]);
        }
    }
}
