package io.embercrypt.client;

import io.embercrypt.*;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import static java.lang.Math.*;

/** Water-city floor receivers and their static lighting, in court-local coordinates.
 * The worker reads only the immutable plan. No game or OpenGL objects cross threads. */
final class ShadeField {
    // A single low moon over the northwest bank. Keep its direction fixed
    // across floor receivers and water, independent of camera translation.
    static final float MOON_X=1.10f,MOON_Z=.48f,SPREAD=.0125f;
    static final int HALF=64, SIDE=128, SCALE=8, SIZE=SIDE*SCALE;
    static final int LIGHT_SCALE=4, LIGHT_SIZE=SIDE*LIGHT_SCALE;
    private static final int PLANE=SIDE*SIDE, HEIGHT=20;
    private static final byte GLOW_WATER=-2,WATER=-1,EMPTY=0,SOLID=1,GLASS=2,LEAVES=3,SLAB=4,RISER=5,PARTIAL=6,LIGHT=7,
        OCHRE=8,SHROOM=9,PEARL=10,VERDANT=11;
    private static final int[] COLOUR={0x27dcff,0xff9125,0xff5524,0xff83c8,0x6dff91};
    private static final int[] AROUND={-1,1,-SIDE,SIDE,-1-SIDE,1-SIDE,-1+SIDE,1+SIDE};
    private final byte[] water;
    private int ceiling;
    private final int[] casters=new int[PLANE];
    private final byte[] volume=new byte[HEIGHT*PLANE];
    private final float[] floors=new float[PLANE];
    private final boolean[] overhang=new boolean[PLANE];
    private final int center;
    record Row(int x,int z,float y,int width){}
    record Result(ByteBuffer pixels,List<Row> rows,ByteBuffer lighting,List<Row> walls){}
    // First-court combat also closes the new rear gate, unlike the arrival lobby.
    private static final int SOUTH_CLOSED=Moon.BOSS+1;
    record Key(int seed,int tier,int gates,int sealed){
        static Key from(VaultNet.Frame f){
            boolean closed=f.phase()==Journey.Phase.READY.ordinal()||f.phase()==Journey.Phase.COMBAT.ordinal();
            int site=closed?f.node():-1;
            if(site==Moon.SOUTH&&f.room()==0&&!f.atEntry()&&Moon.series(f.seed()))site=SOUTH_CLOSED;
            return new Key(f.seed(),f.room()/3,LagoonMap.gates(f.visited()),site);
        }
    }
    private static byte material(String block){
        if(block.equals("air")||block.equals("water")||block.equals("lily_pad")||block.equals("chain"))return EMPTY;
        if(block.equals("chiseled_stone_bricks"))return RISER;
        if(block.endsWith("_slab"))return SLAB;
        if(block.endsWith("_wall")||block.equals("chest"))return PARTIAL;
        if(block.endsWith("_glass"))return GLASS;
        if(block.endsWith("_leaves"))return LEAVES;
        return switch(block){
            case "sea_lantern"->LIGHT;
            case "ochre_froglight"->OCHRE;
            case "shroomlight"->SHROOM;
            case "pearlescent_froglight"->PEARL;
            case "verdant_froglight"->VERDANT;
            default->SOLID;
        };
    }
    private void load(List<Arena.Cell> cells){
        for(var c:cells){
            int h=c.y()-Arena.Y,x=c.x()+HALF,z=c.z()-center+HALF;
            if(x<0||z<0||x>=SIDE||z>=SIDE)continue;
            int p=z*SIDE+x;
            if(h>=0&&h<HEIGHT){
                volume[PLANE*h+p]=material(c.block());
                ceiling=max(ceiling,(h+1)*PLANE);
            }else if(water!=null){
                // Keep both the water surface and submerged ring of sea lanterns.
                // A raised segment can overwrite that column in a later load().
                if(h==-2&&c.block().equals("sea_lantern"))water[p]=GLOW_WATER;
                if(h==-1)water[p]=c.block().equals("water")?
                    (water[p]==GLOW_WATER?GLOW_WATER:WATER):material(c.block());
            }
        }
    }
    private ShadeField(Key key,boolean lit){
        water=lit?new byte[PLANE]:null;
        Atlas atlas=Atlas.generate(key.seed,key.tier);
        center=atlas.node(Moon.BOSS).z();
        load(MoonCity.build(atlas));
        load(MoonCity.shutters(atlas,key.gates==0));
        for(int gate:new int[]{Moon.WEST,Moon.EAST})if((key.gates&(1<<gate))!=0)
            for(int i=0;i<MoonCity.span(atlas,gate);i++)load(MoonCity.segment(atlas,gate,i));
        if(key.sealed==SOUTH_CLOSED&&MoonCity.hasEntry(atlas)){
            load(MoonCity.seal(atlas,Moon.SOUTH,true));
            load(MoonCity.entrySeal(atlas,true));
        }else if(key.sealed>=0&&key.sealed<atlas.nodes().size())load(MoonCity.seal(atlas,key.sealed,true));
        // Conservative footprint of the narrow moon disc, over receiver
        // heights 1..2. Empty courtyards need no rays, and near a post we
        // only visit the few occupied storeys which can cast onto a tile.
        for(int q=PLANE;q<ceiling;q++){
            if(volume[q]==EMPTY)continue;
            int h=q/PLANE,x=q%SIDE,z=q/SIDE%SIDE;
            int x0=x+(int)(max(0,h-2)*(MOON_X-SPREAD)),x1=min(SIDE-1,x+(int)ceil(h*(MOON_X+SPREAD)));
            int z0=max(0,z-(int)ceil(h*(MOON_Z+SPREAD))),z1=z-(int)(max(0,h-2)*(MOON_Z-SPREAD));
            for(int j=z0;j<=z1;j++)for(int i=x0;i<=x1;i++)casters[j*SIDE+i]|=1<<h;
        }
        // Mirror Ground.read's full-block risers, lower slabs and two cells of headroom.
        for(int p=0;p<PLANE;p++){
            if(volume[p]==EMPTY)continue;
            int h=volume[p]==RISER?1:0;
            if(volume[p+h*PLANE]==EMPTY)continue;
            boolean slab=volume[p+(h+1)*PLANE]==SLAB;
            int above=h+1+(slab?1:0);
            if(volume[p+above*PLANE]!=EMPTY||volume[p+(above+1)*PLANE]!=EMPTY)continue;
            floors[p]=h+1+(slab?.5f:0);
            for(int i=above+2;i<HEIGHT;i++)if(volume[p+i*PLANE]!=EMPTY){overhang[p]=true;break;}
        }
    }
    // All receivers share one of three elevations. Walk each moon ray once
    // per subtexel and reuse its ordered voxel offsets at every matching tile.
    // One dominant ray, with two close edge taps for a sub-block penumbra.
    private static final class Ray {
        private final int[] cells=new int[HEIGHT*3];
        private final float[] weights=new float[cells.length];
        private final int[] first=new int[HEIGHT+1];
        Ray(float u,float v,float height,float dx,float dz){
            int h=(int)height,x=0,z=0,count=0;
            float tx=u/dx,tz=(1-v)/dz,ty=h+1-height,time=0;
            while(h<HEIGHT){
                cells[count]=h*PLANE+z*SIDE+x;
                // Negative weight skips lower slabs when entering above half height.
                weights[count++]=max(.76f,1-.017f*time)*(height+time<h+.5f?1:-1);
                if(ty<=tx&&ty<=tz){first[++h]=count;time=ty;ty++;}
                else if(tx<tz){x--;time=tx;tx+=1/dx;}
                else{z++;time=tz;tz+=1/dz;}
            }
        }
        float cast(byte[] volume,int low,int high,int p,int sample){
            for(int i=first[low],end=first[high];i<end;i++){
                int q=p+cells[i];
                if(q>=volume.length)break;
                int type=volume[q];
                if(type==EMPTY||type==SLAB&&weights[i]<0)continue;
                if(q%SIDE>p%SIDE)break; // left edge
                float density=type==GLASS?.16f:type>=LIGHT?.53f:type==PARTIAL?.65f:1;
                if(type==LEAVES){
                    // Stable, clustered gaps in the canopy, shared by neighbouring taps.
                    int n=(sample^q*31)*0x9e3779b9;
                    density=((n^(n>>>13))&7)<2?.21f:.81f;
                }
                return density*abs(weights[i]);
            }
            return 0;
        }
    }
    private static final Ray[][] BEAMS=beams();
    private static Ray[][] beams(){
        var beams=new Ray[3*SCALE*SCALE][];
        for(int k=0;k<beams.length;k++){
            float u=(k%SCALE+.5f)/SCALE,v=(k/SCALE%SCALE+.5f)/SCALE,y=1+(k/(SCALE*SCALE))*.5f;
            beams[k]=new Ray[]{new Ray(u,v,y,MOON_X,MOON_Z),
                new Ray(u,v,y,MOON_X+SPREAD,MOON_Z-SPREAD),
                new Ray(u,v,y,MOON_X-SPREAD,MOON_Z+SPREAD)};
        }
        return beams;
    }
    private boolean blocked(int p,float y){
        return floors[p]==0?volume[p]!=EMPTY:floors[p]>y+.51f;
    }
    private static int byteValue(float a){return round(max(0,min(1,a))*255);}
    private void tile(ByteBuffer tex,int x,int z){
        int p=z*SIDE+x;
        float y=floors[p];
        int obstacles=0,entries=0;
        for(int k=0;k<8;k++){
            int next=p+AROUND[k];
            if(blocked(next,y))obstacles|=1<<k;
            else if(k<4&&overhang[p]&&!overhang[next]&&floors[next]>0&&abs(floors[next]-y)<=.51)
                entries|=1<<k;
        }
        int mask=casters[p];
        if((mask|obstacles|entries)==0)return;
        int low=Integer.numberOfTrailingZeros(mask),high=32-Integer.numberOfLeadingZeros(mask);
        boolean bright=volume[p+((int)y-1)*PLANE]>=LIGHT;
        for(int j=0;j<SCALE;j++)for(int i=0;i<SCALE;i++){
            float u=(i+.5f)/SCALE,v=(j+.5f)/SCALE;
            float cast=0;
            if(mask!=0){
                Ray[] rays=BEAMS[((int)(y*2)-2)*SCALE*SCALE+j*SCALE+i];
                int sample=(p*4+(j>>1))*4+(i>>1);
                cast=.66f*rays[0].cast(volume,low,high,p,sample)
                    +.17f*(rays[1].cast(volume,low,high,p,sample)+rays[2].cast(volume,low,high,p,sample));
            }
            float edge=1,contact=1,entry=1;
            for(int k=0;k<8;k++){
                if(((obstacles|entries)&1<<k)==0)continue;
                float d=switch(k){
                    case 0->u;case 1->1-u;case 2->v;case 3->1-v;
                    default->{float a=(k&1)==0?u:1-u,b=k<6?v:1-v;yield (float)sqrt(a*a+b*b);}
                };
                if((entries&1<<k)!=0)entry=min(entry,d);
                else{contact=min(contact,d);if(k<4)edge=min(edge,d);}
            }
            float occlusion=max(0,1-contact*1.3f);
            int offset=4*((z*SCALE+j)*SIZE+x*SCALE+i);
            // R directional darkness, G contact, B blocked edge, A clear overhead threshold.
            tex.putInt(offset,byteValue(cast*(bright?.22f:1))<<24|byteValue(occlusion*occlusion)<<16|
                (edge<.125f?0xff00:0)|(entry<.125f?255:0));
        }
    }
    // Short line-of-sight trace from a sample to a lamp. Self-intersection
    // is excluded only in the two endpoint voxels; an intermediate floor,
    // arch, or post still blocks the light. Glass and foliage filter it.
    private float transmission(float x,float y,float z,float dx,float dy,float dz){
        int ix=(int)x,iy=(int)y,iz=(int)z;
        int sx=dx<0?-1:1,sy=dy<0?-1:1,sz=dz<0?-1:1;
        float ux=1/abs(dx),uy=1/abs(dy),uz=1/abs(dz);
        float tx=(dx<0?x-ix:ix+1-x)*ux,ty=(dy<0?y-iy:iy+1-y)*uy,tz=(dz<0?z-iz:iz+1-z)*uz;
        float gain=1;
        for(;;){
            float t=min(tx,min(ty,tz));
            if(t>=1)return gain;
            if(t==tx){ix+=sx;tx+=ux;}
            if(t==ty){iy+=sy;ty+=uy;}
            if(t==tz){iz+=sz;tz+=uz;}
            float next=min(tx,min(ty,tz));
            if(next>=1)return gain;
            int type=volume[iy*PLANE+iz*SIDE+ix];
            if(type==EMPTY)continue;
            if(type==GLASS)gain*=.64f;
            else if(type==LEAVES)gain*=.35f;
            else if(type==PARTIAL)gain*=.44f;
            else if(type!=SLAB||y+dy*(dy<0?next:t)<iy+.5f)return 0;
            if(gain<.04f)return 0;
        }
    }
    // Scatter from each source into a bounded footprint, never all lamp/cell
    // pairs. Flush deck lamps emit just above the stone, not inside the floor.
    private void lamp(float[] light,int p,int h,int type){
        boolean flush=floors[p]==h+1&&h>=0;
        float y=h<0?.04f:flush?h+1.04f:h+.5f;
        float radius=h<0?3.2f:flush?2.35f:5.75f;
        float power=h<0?.48f:flush?.36f:1.44f;
        int colour=COLOUR[type-LIGHT];
        float r=(colour>>16)/255f,g=((colour>>8)&255)/255f,b=(colour&255)/255f;
        int cx=p%SIDE,cz=p/SIDE,reach=(int)(radius+.5f);
        float falloff=1/(radius*radius);
        for(int z=max(0,cz-reach);z<=min(SIDE-1,cz+reach);z++)
        for(int x=max(0,cx-reach);x<=min(SIDE-1,cx+reach);x++){
            int q=z*SIDE+x;
            // At blocked positions the atlas also lights exposed vertical faces.
            float surface=floors[q]>0?floors[q]+.04f:volume[q]==EMPTY?.04f:1.35f;
            float dy=y-surface,vertical=1-dy*dy/49;
            if(vertical<=0)continue;
            float intensity=power*vertical*vertical;
            for(int j=0;j<LIGHT_SCALE;j++)for(int i=0;i<LIGHT_SCALE;i++){
                float u=x+(i+.5f)/LIGHT_SCALE,v=z+(j+.5f)/LIGHT_SCALE;
                float dx=cx+.5f-u,dz=cz+.5f-v,d=1-(dx*dx+dz*dz)*falloff;
                if(d<=0)continue;
                float energy=intensity*d*d*transmission(u,surface,v,dx,dy,dz);
                int index=3*((z*LIGHT_SCALE+j)*LIGHT_SIZE+x*LIGHT_SCALE+i);
                light[index]+=r*energy;
                light[index+1]+=g*energy;
                light[index+2]+=b*energy;
            }
        }
    }
    private boolean wet(int p){return water[p]<0&&volume[p]==EMPTY;}
    // Distance from each shoreline texel to exposed water, in Euclidean
    // block units. Splat only boundary cells. Include piers and quay fronts.
    private byte[] shore(){
        byte[] alpha=new byte[LIGHT_SIZE*LIGHT_SIZE];
        for(int p=SIDE+1;p<PLANE-SIDE-1;p++){
            if(!wet(p))continue;
            int x=p%SIDE,z=p/SIDE;
            boolean boundary=!wet(p-1)||!wet(p+1)||!wet(p-SIDE)||!wet(p+SIDE);
            int reach=boundary?LIGHT_SCALE*5/2:0;
            for(int j=max(0,z*LIGHT_SCALE-reach);j<min(LIGHT_SIZE,(z+1)*LIGHT_SCALE+reach);j++){
                float dz=max(0,abs((j+.5f)/LIGHT_SCALE-z-.5f)-.5f);
                for(int i=max(0,x*LIGHT_SCALE-reach);i<min(LIGHT_SIZE,(x+1)*LIGHT_SCALE+reach);i++){
                    float dx=max(0,abs((i+.5f)/LIGHT_SCALE-x-.5f)-.5f);
                    float d=1-(dx*dx+dz*dz)/6.25f;
                    if(d<=0)continue;
                    int k=j*LIGHT_SIZE+i;
                    alpha[k]=(byte)max(alpha[k]&255,byteValue(d*d));
                }
            }
        }
        return alpha;
    }
    private ByteBuffer lighting(){
        int n=LIGHT_SIZE*LIGHT_SIZE;
        var light=new float[n*3];
        for(int q=0;q<min(9*PLANE,ceiling);q++)
            if(volume[q]>=LIGHT)lamp(light,q%PLANE,q/PLANE,volume[q]);
        for(int p=0;p<PLANE;p++)if(water[p]==GLOW_WATER&&wet(p))lamp(light,p,-2,LIGHT);
        var alpha=shore();
        var pixels=ByteBuffer.allocateDirect(n*4);
        for(int i=0;i<n;i++){
            float r=light[3*i],g=light[3*i+1],b=light[3*i+2];
            // Shared soft clipping preserves hue where several lamps overlap.
            float k=1/(.88f+max(r,max(g,b)));
            pixels.putInt(4*i,byteValue(r*k)<<24|byteValue(g*k)<<16|byteValue(b*k)<<8|(alpha[i]&255));
        }
        return pixels;
    }
    private boolean exposed(int p,int h,int step){
        byte[] layer=h<0?water:volume;
        int i=p+max(0,h)*PLANE;
        int a=layer[i],b=layer[i+step];
        return (a==SOLID||a==RISER)&&(b<=EMPTY||b==GLASS||b==LEAVES||b==PARTIAL);
    }
    // Camera-facing strips. Positive width runs along Z on a +X face;
    // negative runs along X on a +Z face. Origins are on the exposed plane.
    private List<Row> walls(){
        var rows=new ArrayList<Row>();
        for(int h=-1;h<=3;h++)for(int step:new int[]{1,SIDE})
        for(int a=0;a<SIDE-1;a++)for(int b=0;b<SIDE;){
            int p=step==1?b*SIDE+a:a*SIDE+b;
            if(!exposed(p,h,step)){b++;continue;}
            int start=b;
            do{p+=step==1?SIDE:1;b++;}
            while(b<SIDE&&exposed(p,h,step));
            rows.add(step==1?new Row(a+1-HALF,start-HALF,h,b-start):
                new Row(start-HALF,a+1-HALF,h,start-b));
        }
        return List.copyOf(rows);
    }
    static boolean crossing(int x,int z){
        return abs(z)<=2&&abs(x)>=10&&abs(x)<=28;
    }
    private Result build(){
        var pixels=ByteBuffer.allocateDirect(SIZE*SIZE*4);
        var rows=new ArrayList<Row>();
        for(int z=1;z<SIDE-1;z++)for(int x=1;x<SIDE-1;){
            float y=floors[z*SIDE+x];
            if(y==0){x++;continue;}
            int start=x;
            // Never span two chunks. Split at each step so a rising bridge
            // cannot receive a floating shadow while water is still below.
            do{tile(pixels,x++,z);}
            while(x%16!=0&&floors[z*SIDE+x]==y&&!crossing(start-HALF,z-HALF)&&!crossing(x-HALF,z-HALF));
            rows.add(new Row(start-HALF,z-HALF,y,x-start));
        }
        return new Result(pixels,List.copyOf(rows),water==null?null:lighting(),water==null?List.of():walls());
    }
    static Result bake(Key key){return bake(key,true);}
    static Result bake(Key key,boolean lit){return new ShadeField(key,lit).build();}
}
