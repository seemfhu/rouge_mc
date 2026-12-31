package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Atlas;
import io.embercrypt.Moon;
import io.embercrypt.TideGate;
import java.nio.ByteBuffer;
import java.util.*;
import static java.lang.Math.*;

/**
 * One instance per worker snapshot. No client, GL, or mutable world references.
 * Positions use the 128-square district frame with y = cell.y - 96.
 * Each column records 20 blocks plus the walkable material below the receiver.
 */
final class StillLife {
    static final int N=128, P=N*N, H=20;
    static final int SCALE=Integer.getInteger("embercrypt.mirrorScale",8)==4 ? 4 : 8;
    static final int WOOD=1, BRICK=2, LEAF=3, GLASS=4, METAL=5, LAMP=6,
                     HALF=7, POST=8, CLOTH=9, MOSS=10, CHAIN=11;
    // High byte: material. The palette is also used for the diffuse bounce.
    private static int material(String id) {
        int type=BRICK;
        if(id.equals("air") || id.equals("water") || id.equals("lily_pad"))return 0;
        if(id.endsWith("planks")||id.endsWith("log"))type=WOOD;
        else if(id.endsWith("leaves"))type=LEAF;
        else if(id.endsWith("glass"))type=GLASS;
        else if(id.contains("copper")||id.equals("gold_block"))type=METAL;
        else if(id.endsWith("froglight")||id.equals("sea_lantern")||id.equals("shroomlight"))type=LAMP;
        else if(id.endsWith("_slab"))type=HALF;
        else if(id.endsWith("_wall")||id.endsWith("_fence"))type=POST;
        else if(id.endsWith("_wool"))type=CLOTH;
        else if(id.equals("moss_block"))type=MOSS;
        else if(id.equals("chain"))type=CHAIN;
        int rgb=switch(id){
            case "ochre_froglight" -> 0xffb947;
            case "shroomlight" -> 0xff702a;
            case "sea_lantern" -> 0x88faff;
            case "pearlescent_froglight" -> 0xffaddc;
            case "verdant_froglight" -> 0x96ffaf;
            case "cherry_leaves","pink_wool","pink_stained_glass" -> 0xff9cbe;
            case "cherry_planks" -> 0xe8a29a;
            case "azalea_leaves","flowering_azalea_leaves","moss_block" -> 0x548957;
            case "gold_block" -> 0xffbf51;
            case "waxed_cut_copper","orange_wool","orange_stained_glass" -> 0xd27642;
            case "waxed_exposed_cut_copper" -> 0xba805e;
            case "waxed_weathered_cut_copper","waxed_oxidized_cut_copper","warped_planks" -> 0x4caa9c;
            case "dark_prismarine" -> 0x285762;
            case "prismarine_bricks","prismarine_wall","prismarine" -> 0x639991;
            case "cyan_stained_glass","cyan_wool" -> 0x21aec1;
            case "light_blue_stained_glass","light_blue_glazed_terracotta" -> 0x73cafa;
            case "red_wool","red_terracotta","crimson_planks" -> 0xc64246;
            case "yellow_wool" -> 0xffc755;
            case "blue_terracotta" -> 0x454675;
            case "magenta_wool","magenta_stained_glass","purple_stained_glass" -> 0xbf66c1;
            case "calcite","white_wool","white_stained_glass" -> 0xeae4d5;
            case "smooth_sandstone","cut_sandstone","birch_planks" -> 0xe1c99a;
            case "dark_oak_planks","cherry_log","stripped_dark_oak_log" -> 0x623d34;
            case "spruce_planks" -> 0x986844;
            case "deepslate_tiles","polished_blackstone_bricks" -> 0x323950;
            case "smooth_stone" -> 0xaab0b7;
            default -> 0x798999;
        };
        return (type<<24)|rgb;
    }
    private final int[] blocks=new int[P*H];
    private final SurfaceTexture resources=SurfaceTexture.active();
    private final byte[][] detail=resources==null?null:new byte[P*H][];
    private final HashMap<String,byte[]> sprites=new HashMap<>();
    private final int[] visibility=new int[P];
    private final byte[] highest=new byte[P];
    private final HashMap<String,Integer> palette=new HashMap<>();
    private int top;
    // Called before every original load, including the overrides for gates.
    static StillLife capture(StillLife old,List<Arena.Cell> cells,int center,boolean enabled){
        if(!enabled)return null;
        StillLife s=old==null?new StillLife():old;
        s.load(cells,center);
        return s;
    }
    private void load(List<Arena.Cell> cells,int center){
        for(var c:cells){
            int x=c.x()+64,z=c.z()-center+64,y=c.y()-96;
            if((x|y|z)<0||x>=N||z>=N||y>=H)continue;
            int at=x+N*z;
            int m=palette.computeIfAbsent(c.block(),StillLife::material);
            blocks[at+y*P]=m;
            if(detail!=null){
                byte[] tone=m==0?null:sprites.computeIfAbsent(c.block(),resources::get);
                detail[at+y*P]=(tone==null||tone.length==0)?null:tone;
            }
            // Conservative bounds are fine on an 'air' override.
            if(m!=0){highest[at]=(byte)max(highest[at],y+1);top=max(top,y+1);}
        }
    }
    private static int channel(int rgb,int shift){return (rgb>>>shift)&255;}
    private static int u8(float v){return max(0,min(255,(int)(v+.5f)));}
    private static int rgb(float r,float g,float b){return (u8(r)<<16)|(u8(g)<<8)|u8(b);}
    private static float sat(float v){return min(1,max(0,v));}
    private static int hash(int x){
        x^=x>>>16; x*=0x7feb352d; x^=x>>>15; x*=0x846ca68b; return x^(x>>>16);
    }
    private static float noise(int x,int z){return (hash(x*113+z*397)&1023)/1023f;}
    private static float smooth(int x,int z,int k){
        int u=x>>k,v=z>>k;
        float a=(x-(u<<k))/(float)(1<<k),b=(z-(v<<k))/(float)(1<<k);
        a=a*a*(3-2*a); b=b*b*(3-2*b);
        return (1-b)*((1-a)*noise(u,v)+a*noise(u+1,v))+b*((1-a)*noise(u,v+1)+a*noise(u+1,v+1));
    }
    // Fixed reflected view vector for 38 degrees pitch. Trace once for each
    // subcell, then translate the same ordered intersections over the district.
    private static final double S=1/(sqrt(2)*tan(toRadians(38)));
    private static final class Path {
        final int[] index=new int[64], hit=new int[64], bound=new int[64];
        int n;
        final byte[] begin=new byte[H+1];
        Path(double x,double z,double y){
            double t=max(0.,-y);
            int face=0;
            while(t+y<H){
                double px=x-S*t,pz=z-S*t,py=y+t;
                int ix=(int)floor(px),iz=(int)floor(pz),iy=(int)floor(py);
                double u=px-ix,v=pz-iz,h=py-iy;
                double dx=u/S,dz=v/S,dy=1-h;
                double dt=min(dy,min(dx,dz));
                // Encode hit plane, face UV and the closest approach to a
                // narrow upright within the interval spent inside this voxel.
                double a=max(0.,min(dt,((u+v)-1.)/(2*S)));
                int cross=min(15,(int)(max(abs(u-S*a-.5),abs(v-S*a-.5))*32));
                int tx=(int)((face==1?v:u)*16),ty=(int)((face==0?v:h)*16);
                hit[n]=face<<21|cross<<17|((int)(h*16)<<13)|((int)t<<8)|min(15,ty)<<4|min(15,tx);
                index[n]=iy*P+iz*N+ix;
                bound[n]=iy<<16|(-iz)<<8|(-ix);
                n++;
                face=dt==dy?0:dt==dx?1:2;
                t+=dt+.0000001;
            }
            int k=0;
            for(int level=0;level<=H;level++){
                while(k<n&&(bound[k]>>16)<level)k++;
                begin[level]=(byte)k;
            }
        }
    }
    private static Path[] rays(int scale,double y){
        Path[] ans=new Path[scale*scale];
        for(int j=0;j<scale;j++)for(int i=0;i<scale;i++)ans[j*scale+i]=new Path((i+.5)/scale,(j+.5)/scale,y);
        return ans;
    }
    private static final Path[] WATER=rays(SCALE,-1./9.), GROUND=rays(4,0.), STEP=rays(4,.5);
    private final int[] lampField=new int[P];
    // Conservative projection bins for the water camera. Empty water cells
    // return the sky without walking the voxel grid. A geometry fragment
    // spanning several tiles is listed in all of them, even at grazing edges.
    private void project(){
        for(int y=0;y<top;y++){
            int a=(int)floor((y+1./9)*S),b=(int)ceil((y+1+1./9)*S);
            for(int i=0;i<P;i++){
                if(blocks[y*P+i]==0)continue;
                int x=i%N,z=i/N;
                for(int v=z+a;v<=min(z+b,N-1);v++)for(int u=x+a;u<=min(x+b,N-1);u++)
                    visibility[v*N+u]|=1<<y;
            }
        }
    }
    private void lamps(){
        for(int i=0;i<P*top;i++){
            int m=blocks[i]; if(m>>>24!=LAMP)continue;
            int cell=i%P,x=cell%N,z=cell/N;
            for(int v=max(0,z-4);v<=min(127,z+4);v++)for(int u=max(0,x-4);u<=min(127,x+4);u++){
                float e=sat(1-((u-x)*(u-x)+(v-z)*(v-z)+.36f*(i/P)*(i/P))/22f);
                if(e==0)continue;
                e*=e*.235f;
                int a=v*N+u,base=lampField[a];
                lampField[a]=rgb(channel(base,16)+channel(m,16)*e,channel(base,8)+channel(m,8)*e,channel(base,0)+channel(m,0)*e);
            }
        }
    }
    // RGBA. Alpha is also an optical class: sky < 64, diffuse < 176, lamps 255.
    private int reflect(int x,int z,int y,Path path){
        int cell=z*N+x,base=cell+y*P,glass=0;
        int first=0,last=path.n;
        if(y==0){
            int mask=visibility[cell];
            if(mask==0)return 0x294f792e;
            first=path.begin[Integer.numberOfTrailingZeros(mask)];
            last=path.begin[32-Integer.numberOfLeadingZeros(mask)];
        }
        for(int k=first;k<last;k++){
            int b=path.bound[k];
            if((b&255)>x||((b>>8)&255)>z||(b>>16)+y>=top)break;
            int i=base+path.index[k],m=blocks[i];
            if(m==0)continue;
            int type=m>>>24,f=path.hit[k],face=f>>>21,c=(f>>17)&15;
            if(type==HALF && (f&0x10000)!=0 || type==POST && c>9 || type==CHAIN && c>2)continue;
            int u=f&15,v=(f>>4)&15,grain=hash(i*191+u+v*16);
            byte[] tex=detail==null?null:detail[i];
            int sample=tex==null?0:tex[(15-v)*16+u];
            if(type==LEAF&&(tex==null?(grain&7)<2:sample==-128))continue;
            if(type==GLASS&&u>0&&u<15&&v>0&&v<15){glass=m;continue;}
            float tone=.92f+(grain&255)*.00057f;
            if(type==WOOD)tone*=v%4==0?.70f:1+((hash(v+i)&31)-15)*.009f;
            if(type==BRICK || type==METAL)tone*=(u==0||v==0)?.76f:(v==15?1.12f:1.f);
            if(type==LEAF)tone*=.72f+.4f*((grain>>>10)&31)/31;
            if(type==CLOTH)tone*=.90f+.10f*((u+v)&1);
            if(tex!=null&&sample!=-128)tone=tone*.27f+.73f+sample*.007f;
            if(type==LAMP){
                float edge=(u==0||u==15||v==0||v==15)?.69f:1f;
                float core=sat(1-((u-7.5f)*(u-7.5f)+(v-7.5f)*(v-7.5f))/64);
                int lit=rgb(channel(m,16)*edge+41*core,channel(m,8)*edge+35*core,channel(m,0)*edge+55*core);
                return (lit<<8)|(edge<1?209:255);
            }
            int l=lampField[i%P];
            float shade=face==0?.44f:face==1?.63f:.89f;
            if(highest[i%P]>i/P+1)shade*=.91f;
            // Compress neighbouring lights in a row of lanterns, so masonry
            // between them retains its material, hue and contrast.
            float spill=1/(1+.006f*max(channel(l,16),max(channel(l,8),channel(l,0))));
            float t=tone*shade;
            float r=channel(m,16)*t*.89f+channel(l,16)*.68f*spill;
            float g=channel(m,8)*t+channel(l,8)*.60f*spill;
            float bl=channel(m,0)*t*1.13f+channel(l,0)*.56f*spill+9;
            if(glass!=0){
                r=.72f*r+.28f*channel(glass,16);g=.72f*g+.28f*channel(glass,8);bl=.72f*bl+.28f*channel(glass,0);
            }
            int depth=min(19,f>>8&31);
            return rgb(r,g,bl)<<8 | (173-3*depth);
        }
        return glass==0 ? 0x294f792e : ((glass&0xffffff)<<8)|100;
    }
    static int side(){return N*SCALE;}
    static byte pad(ByteBuffer buffer,int at){
        // RiverLights asks for alpha at the centre of each block on a 512 grid.
        int factor=SCALE/4;
        return buffer.get((((at>>>11)*factor*side()+((at>>>2)&511)*factor)<<2)+3);
    }
    ByteBuffer water(ByteBuffer layout,Atlas atlas,int gates,int center){
        if(!Moon.storm(atlas)&&!Moon.explore(atlas)){
            for(int side:new int[]{Moon.WEST,Moon.EAST})
                load(TideGate.channel(atlas,side,(gates&(1<<side))==0),center);
        }
        lamps();
        project();
        int n=side(),k=SCALE/4;
        ByteBuffer out=ByteBuffer.allocateDirect(n*n*4);
        for(int z=0;z<N;z++)for(int x=0;x<N;x++){
            int old=(z*4*512+x*4)*4;
            if(layout.get(old+3)==0)continue;
            for(int j=0;j<SCALE;j++){
                int start=((z*SCALE+j)*n+x*SCALE)*4;
                for(int i=0;i<SCALE;i++){
                    int coast=layout.getInt(old+4*(j/k*512+i/k))&0x03030700;
                    int mirror=reflect(x,z,0,WATER[j*SCALE+i]);
                    out.putInt(start+i*4,(mirror&0xfcfcf8ff)|coast);
                }
            }
        }
        Orchard.publish(out,atlas,gates,center,blocks,highest,layout);
        return out;
    }
    // Upper hemisphere sampled along eight azimuths. Accumulate only the
    // first diffuse hit in each sector, using the source's actual lamp field.
    // The horizon estimate also drives ambient occlusion on the receiver.
    private int bounce(int x,int z,int h,ByteBuffer lit,byte[] water){
        float r=0,g=0,b=0,ao=0;
        for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++){
            if((dx|dz)==0)continue;
            for(int k=1;k<=5;k++){
                int u=x+k*dx,v=z+k*dz;
                if((u|v)<0||u>=N||v>=N)break;
                int a=u+N*v,level=h+((k-1)>>1);
                int m=blocks[a+level*P];
                float w=(dx*dz!=0?.76f:1.f)/(1+.33f*k*k);
                if(m==0||m>>>24==GLASS){
                    if(water[a]<0){g+=3.3f*w;b+=4.8f*w;break;}
                    continue;
                }
                float f=(m>>>24==LEAF?.48f:1.f)*w;
                ao+=f;
                int light=lit.getInt(((v*4+2)*512+u*4+2)*4);
                float sky=highest[a]<=level+1?.047f:.018f;
                r+=channel(m,16)*f*(sky*.78f+.00055f*channel(light,24));
                g+=channel(m,8)*f*(sky+.00047f*channel(light,16));
                b+=channel(m,0)*f*(sky*1.27f+.00048f*channel(light,8));
                break;
            }
        }
        return rgb(min(45,r),min(45,g),min(49,b))<<8|u8(ao*46);
    }
    static ShadeField.Result finish(ShadeField.Result result,StillLife plan,float[] floors,byte[] water){
        if(plan==null||result.lighting()==null)return result;
        return plan.finish(result,floors,water);
    }
    // Four 512-square pages share the existing irradiance texture binding:
    // lamps + shore, sharp mirror, surface attributes, rough mirror.
    private ShadeField.Result finish(ShadeField.Result src,float[] floors,byte[] water){
        lamps();
        ByteBuffer lit=src.lighting(), atlas=ByteBuffer.allocateDirect(1024*1024*4),shade=src.pixels();
        int materialPage=512*1024*4;
        int[] bounce=new int[P];
        for(int i=0;i<P;i++)
            bounce[i]=bounce(i%N,i/N,max(1,(int)floors[i]),lit,water);
        for(int i=0;i<P;i++){
            int x=i%N,z=i/N,h=(int)floors[i],t=0;
            if(h>0) t=blocks[i+((int)ceil(floors[i])-1)*P]>>>24;
            boolean half=floors[i]>h;
            int rough=switch(t){case METAL->39;case WOOD->155;case MOSS,LEAF,CLOTH->245;default->105;};
            // Four neighbouring probes filter the indirect term. The fixed
            // receiver heights keep AO independent from adjacent higher decks.
            int b=bounce[i];
            for(int j=0;j<4;j++)for(int k=0;k<4;k++){
                int u=x*4+k,v=z*4+j,at=4*(v*1024+u);
                int a=lit.getInt(4*(v*512+u));
                int near=bounce[i+(k<2&&x>0?-1:k>=2&&x<N-1?1:0)];
                int far=bounce[i+(j<2&&z>0?-N:j>=2&&z<N-1?N:0)];
                int mix=((b&0xfcfcfcfc)>>>1)+((near&0xfcfcfcfc)>>>2)+((far&0xfcfcfcfc)>>>2);
                int ir=rgb(channel(a,24)+channel(mix,24),channel(a,16)+channel(mix,16),channel(a,8)+channel(mix,8));
                atlas.putInt(at,ir<<8 | (a&255));
                if(h==0)continue;
                int ray=reflect(x,z,h,(half?STEP:GROUND)[j*4+k]);
                atlas.putInt(at+2048,ray);
                int s=4*(v*2*1024+u*2);
                float shore=(a&255)/255f;
                float old=min(1,(shade.get(s+2)&255)/92f);
                float pool=smooth(u,v,3)*.55f+smooth(u+51,v+18,2)*.34f+.11f*noise(u,v);
                float wet=sat((pool-.44f)*3.15f+.62f*shore+.24f*old);
                if(t==WOOD)wet*=.50f;
                if(t==BRICK)wet*=.88f;
                if(t==LEAF||t==CLOTH||t==MOSS||t==LAMP)wet=0;
                if(t==METAL)wet=.34f+.64f*wet;
                atlas.putInt(at+materialPage,rough<<24 | u8(255*wet)<<16 | (mix&255)<<8 | t);
            }
            if(h>0)soften(shade,x,z);
        }
        for(int i=0;i<P;i++){
            if(floors[i]<=0)continue;
            int x=i%N,z=i/N;
            for(int j=0;j<4;j++)for(int k=0;k<4;k++){
                int u=x*4+k,v=z*4+j,at=(v*1024+u+512)*4;
                int cur=atlas.getInt(at),r=channel(cur,24)*4,g=channel(cur,16)*4,b=channel(cur,8)*4,count=4;
                for(int n=0;n<8;n++){
                    int ox=(n&1)==0?1:-1,oy=(n&2)==0?1:-1;
                    if(n<4){if(n<2)oy=0;else{ox=0;oy=(n&1)==0?1:-1;}}
                    if(u+ox<0||u+ox>=512||v+oy<0||v+oy>=512)continue;
                    int cell=(v+oy)/4*N+(u+ox)/4;
                    if(floors[cell]!=floors[i])continue;
                    int val=atlas.getInt(at+4*(ox+oy*1024));
                    r+=channel(val,24);g+=channel(val,16);b+=channel(val,8);count++;
                }
                atlas.putInt(at+materialPage,(r/count)<<24|(g/count)<<16|(b/count)<<8|(cur&255));
            }
        }
        new Terrace(blocks).bake(atlas);
        return new ShadeField.Result(shade,src.rows(),atlas,src.walls());
    }
    // Variable penumbra on the existing directional shadow. Contact AO and
    // roof/obstacle bits are never filtered, nor are different elevations.
    private final byte[] samples=new byte[64];
    private void soften(ByteBuffer shade,int x,int z){
        int base=(z*8*1024+x*8)*4,lo=255,hi=0;
        for(int j=0;j<8;j++)for(int k=0;k<8;k++){
            byte v=shade.get(base+(j*1024+k)*4);
            samples[j*8+k]=v;
            lo=min(lo,v&255);hi=max(hi,v&255);
        }
        if(hi-lo<8)return;
        for(int j=0;j<8;j++)for(int k=0;k<8;k++){
            int idx=base+(j*1024+k)*4,mid=samples[j*8+k]&255;
            float contact=(shade.get(idx+1)&255)/255f;
            int sum=0;
            for(int v=max(0,j-1);v<=min(7,j+1);v++)
                for(int u=max(0,k-1);u<=min(7,k+1);u++)
                    sum+=(samples[v*8+u]&255)-mid;
            shade.put(idx,(byte)u8(mid+sum*.082f*(1-contact)));
        }
    }
}
