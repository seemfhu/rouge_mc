package io.embercrypt.client;

import dev.embercrypt.encore.EncoreDJ;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** Positions in this builder use block-centre indices and height above the floor. */
final class EncoreMesh {
    final FloatBuffer vertices;
    private float r,g,b,a,kind;
    private static final float PI=(float)Math.PI;
    private static float sin(float n){return (float)Math.sin(n);}
    private static float cos(float n){return (float)Math.cos(n);}
    private static float random(int i){i=(i^(i>>>16))*0x7feb352d;i=(i^(i>>>15))*0x846ca68b;return ((i^(i>>>16))&65535)/65536f;}
    EncoreMesh(int count){vertices=ByteBuffer.allocateDirect(count*32).order(ByteOrder.nativeOrder()).asFloatBuffer();}
    private void colour(int rgb,float opacity,float value) {
        kind=0;a=opacity;
        r=(rgb>>16&255)*(value/255);g=(rgb>>8&255)*(value/255);b=(rgb&255)*(value/255);
    }
    private void v(float x,float y,float z){
        vertices.put(x+.5f).put(y+80).put(z+.5f).put(r).put(g).put(b).put(a).put(kind);
    }
    private void flat(float x,float y,float z,float X,float Z){
        v(x,y,z);v(x,y,Z);v(X,y,Z);v(x,y,z);v(X,y,Z);v(X,y,z);
    }
    private void front(float x,float y,float z,float X,float Y){
        v(x,y,z);v(X,y,z);v(X,Y,z);v(x,y,z);v(X,Y,z);v(x,Y,z);
    }
    void box(float x,float y,float z,float w,float h,float d,int rgb){
        // The projection always looks due north. Only top and south faces are visible.
        colour(rgb,1,.83f);
        front(x-w/2,y-h/2,z+d/2,x+w/2,y+h/2);
        colour(rgb,1,1.05f);
        flat(x-w/2,y+h/2,z-d/2,x+w/2,z+d/2);
    }
    private void beamVertex(float x,float y,float z,float axis,float t){
        r=axis;g=t;v(x,y,z);
    }
    private void beam(float x,float tx,float tz,float strength) {
        kind=3;a=strength;b=0;
        for(int i=0;i<2;i++){
            float l=i-1,h=i;
            beamVertex(x+l*.9f,21.52f,-37.95f,l,0);beamVertex(x+h*.9f,21.52f,-37.95f,h,0);beamVertex(tx+h*8,.02f,tz,h,1);
            beamVertex(x+l*.9f,21.52f,-37.95f,l,0);beamVertex(tx+h*8,.02f,tz,h,1);beamVertex(tx+l*8,.02f,tz,l,1);
        }
    }
    private void halo(float x,float y,float z,float size,float cool,float opacity){
        kind=4;a=opacity;b=cool;
        beamVertex(x-size,y-size,z,-1,-1);beamVertex(x+size,y-size,z,1,-1);beamVertex(x+size,y+size,z,1,1);
        beamVertex(x-size,y-size,z,-1,-1);beamVertex(x+size,y+size,z,1,1);beamVertex(x-size,y+size,z,-1,1);
    }
    private void stroke(float x,float y,float z,float X,float Y,float width){
        float inv=(float)(width/Math.max(.001,Math.hypot(X-x,Y-y)));
        float dx=(Y-y)*inv,dy=(x-X)*inv;
        v(x-dx,y-dy,z);v(x+dx,y+dy,z);v(X+dx,Y+dy,z);
        v(x-dx,y-dy,z);v(X+dx,Y+dy,z);v(X-dx,Y-dy,z);
    }
    // Only this dimension and only the DJ use GeckoLib. Keep its types out of the common class.
    private final EncoreDJ dj=new EncoreDJ();
    private final EncoreDJ.Surface surface=this::oriented;
    private EncoreDJ.Rig rig=EncoreDJ.LOCAL;
    private boolean probe=net.minecraftforge.fml.ModList.get().isLoaded("geckolib");
    private boolean reported;
    private final float[] corners=new float[24];
    private static final int[] FACES={0,4,6,2, 1,3,7,5, 0,1,5,4, 2,6,7,3, 0,2,3,1, 4,5,7,6};
    private void corner(int i){
        int k=3*i;
        v(corners[k],corners[k+1],corners[k+2]);
    }
    private void oriented(EncoreDJ.Box c,float[] m){
        for(int i=0;i<8;i++){
            float x=c.x()+((i&1)==0?-.5f:.5f)*c.w();
            float y=c.y()+((i&2)==0?-.5f:.5f)*c.h();
            float z=c.z()+((i&4)==0?-.5f:.5f)*c.d();
            int k=3*i;
            corners[k]=m[0]*x+m[4]*y+m[8]*z+m[12];
            corners[k+1]=m[1]*x+m[5]*y+m[9]*z+m[13]+5;
            corners[k+2]=m[2]*x+m[6]*y+m[10]*z+m[14]-54;
        }
        for(int f=0;f<6;f++){
            int k=f*4,q=(f/2)*4;
            float sign=(f%2==0?-1:1),nx=m[q]*sign,ny=m[q+1]*sign,nz=m[q+2]*sign;
            float key=Math.max(0,-.46f*nx+.63f*ny+.625f*nz);
            float rim=Math.max(0,.84f*nx+.39f*ny-.37f*nz);
            colour(c.rgb(),1,.58f+.64f*key+.32f*rim);
            r+=.039f*rim+.03f*key;g+=.022f*rim;b+=.05f*Math.max(nx,0);
            corner(FACES[k]);corner(FACES[k+1]);corner(FACES[k+2]);
            corner(FACES[k]);corner(FACES[k+2]);corner(FACES[k+3]);
        }
    }
    private void performer(float beat){
        float up=EncoreDJ.lift(beat),turn=EncoreDJ.turn(beat);
        if(probe){
            try {
                EncoreDJ.Rig next=EncoreGecko.current(rig);
                dj.pose(next,beat,up,turn);
                if(!reported||next!=rig){
                    System.err.println("[EmberCrypt] Encore DJ rig: "+(next==EncoreDJ.LOCAL?"local (waiting for model)":"GeckoLib 4"));
                    reported=true;
                }
                rig=next;
            } catch(RuntimeException|LinkageError ex){
                probe=false;rig=EncoreDJ.LOCAL;
                System.err.println("[EmberCrypt] Encore DJ using local rig for this visit: "+ex);
            }
        }
        if(!probe)dj.pose(rig,beat,up,turn);
        dj.emit(rig,surface);
    }
    private void mixer(float beat,float power){
        // Dressing sits at the same dimensions as the model. It has no collision in the arena.
        box(0,5.75f,-52.47f,3.92f,1.5f,1.1f,0x101723);
        box(0,6.46f,-52.45f,4.08f,.08f,1.17f,0xf29c37);
        box(0,6.54f,-52.45f,4.13f,.12f,1.2f,0x293140);
        box(0,5.34f,-51.91f,3.75f,.052f,.026f,0x674125);
        for(int k=0;k<28;k++){
            float level=.38f+.23f*sin(beat*PI*2+k*.52f)+.14f*cos(beat*PI+k*2.61f);
            box((k-13.5f)*.125f,5.48f+level*.5f,-51.895f,.081f,level,.052f,
                level>.55f?0xffc14c:0xad672a);
        }
        for(int s=-1;s<=1;s+=2){
            float a=beat*2.7f*s;
            for(int i=0;i<16;i++){
                float j=(i-7.5f)/8,r=.46f*(float)Math.sqrt(1-j*j);
                colour(0x090d17,1,1);
                flat(s*1.14f-r,6.606f,-52.45f+j*.46f-.029f,s*1.14f+r,-52.45f+j*.46f+.029f);
            }
            box(s*1.14f,6.619f,-52.45f,.143f,.021f,.143f,0xf48f31);
            box(s*1.14f+.33f*cos(a),6.62f,-52.45f+.33f*sin(a),.069f,.023f,.058f,0xffd77b);
            for(int j=0;j<5;j++)box(s*(.08f+j*.12f),6.64f,-52.1f,.071f,.07f,.07f,j%2==0?0x69b9dc:0x10141a);
        }
    }
    void solid(float beat,float power,boolean north){
        colour(0xffffff,1,1);kind=1;flat(-220,-1.36f,-220,220,220);
        if(north){
            for(int side:new int[]{-1,1}){
                for(int i=0;i<40;i++){
                    float d=(i-19.5f)/20,half=(float)Math.sqrt(1-d*d);
                    float z=-54+2.9f*d,x=side*8.1f;
                    colour(i==0||i==39?0xdaa453:0x111120,1,1);
                    flat(x-3.65f*half,5.025f,z-.074f,x+3.65f*half,z+.074f);
                    if(Math.abs(d)<.23) {
                        float w=(float)Math.sqrt(.23*.23-d*d)*3.65f;
                        colour(0xff9133,1,.42f+.5f*power);flat(x-w,5.04f,z-.074f,x+w,z+.074f);
                    }
                }
                float theta=beat*1.52f*side;
                box(side*8.1f+2.7f*cos(theta),5.07f,-54+2.1f*sin(theta),.26f,.09f,.23f,0xffefad);
                for(int i=0;i<7;i++)box(side*(2.35f+i*.46f),5.12f,-51.3f,.26f,.23f,.54f,i%3==0?0xffb146:0x576273);
            }
            mixer(beat,power);
            performer(beat);
        }
        for(int i=1;i<40;i++){
            if(Math.abs(i-20)<3)continue;
            float x=49.3f*sin(i*PI/20),z=49.3f*cos(i*PI/20);
            box(x,.1f,z,1.44f,1.82f,1.43f,0x263446);box(x,1.08f,z,1.29f,.16f,1.3f,0x986037);
            box(x,1.54f,z,.82f,.79f,.82f,0xffc55a);box(x,2.01f,z,1.14f,.16f,1.1f,0x55331a);
        }
    }
    void soft(float t,float fx,float fz,float width,float height,boolean high) {
        colour(0xffffff,1,1);kind=2;flat(-49,.018f,-49,49,72);
        int count=high?1650:420;
        float span=Math.min(185,width+6),depth=Math.min(240,height*1.72f+31);
        float left=(float)Math.floor((fx-span/2)/8)*8f, start=(float)Math.floor((fz-depth/2+12)/8)*8;
        // Stable world cells, including the streaks crossing the leading camera edge.
        int density=high?21:6;
        int cols=(int)Math.ceil(span/8)+1, rows=(int)Math.ceil(depth/8)+1;
        float amount=Math.min(density,(count*.87f)/(cols*rows));
        for(int ix=0;ix<span+8;ix+=8) for(int iz=0;iz<depth+8;iz+=8) {
            float x=left+ix,z=start+iz;
            int here=(int)(amount+random((int)x*7+(int)z*241));
            for(int i=0;i<here;i++){
                int seed=(int)x*2749+(int)z*14513+i*4217;
                float sx=x+8*random(seed),sz=z+8*random(seed+1);
                float y=(random(seed+2)+1-(t*(.98f+.27f*random(seed+3)))%1)*18%18;
                colour(0xb3d6ed,.1f+.14f*random(seed+4),1);
                front(sx,y,sz,sx+.043f,y+.39f+.62f*random(seed+5));
                if((vertices.position()/8)>count*6+6)return;
            }
        }
    }
    void lights(float beat,float power,boolean north,boolean audience) {
        float pulse=.5f+.5f*cos(beat*2*PI);
        for(int i=1;i<40;i++){
            if(Math.abs(i-20)<3)continue;
            float x=49.3f*sin(i*PI/20),z=49.3f*cos(i*PI/20);
            halo(x,1.57f,z+.51f,3.4f,0,(.18f+.67f*power)*(.82f+.17f*sin(i+beat)));
        }
        for(int s=-1;s<=1;s+=2){
            for(int z=49;z<72;z+=4)halo(5*s,.2f,z,2.2f,0,.61f);
            if(north){
                for(int q=-1;q<=1;q++) {
                    float x=46*s+q*2;
                    beam(x,s*(20+sin(beat*.44f)*6)+q*6,-7+5*cos(beat*.48f),.42f*power);
                    halo(x,21.48f,-37.9f,5,0,.61f*power);
                }
                for(int j=0;j<20;j++){
                    float x=s*Math.round(4.55+1.23*j);
                    float h=Math.min(18,Math.round(4+Math.min(13,1.1*j)+2.1*Math.sin(1.2*j)));
                    float value=.34f+.32f*pulse+.22f*sin(beat*1.9f+j*.65f)+.12f*cos(j*1.85f-beat*2.9f);
                    for(int l=0;l<14;l++){
                        float y=2+l*h/14;
                        colour(l<9?0xff9723:0xffda7d,power*Math.min(1,Math.max(.05f,14*value-l)),1);
                        front(x-.39f,y,-59.93f,x+.39f,y+h*.052f);
                    }
                    halo(x,2+h*value*.6f,-59.87f,4.4f,0,.11f*power);
                }
                for(int i=0;i<2;i++)for(int j=0;j<3-i;j++){
                    float x=s*(18+7*i),y=5.5f+7*j;
                    for(int k=0;k<28;k++) {
                        float th=k*PI/14, next=(k+.92f)*PI/14;
                        colour(0xffab33,power*(.26f+.66f*pulse),1);
                        stroke(x+2.18f*cos(th),y+2.18f*sin(th),-49.94f,x+2.18f*cos(next),y+2.18f*sin(next),.076f);
                    }
                    halo(x,y,-49.93f,4.8f,0,power*(.07f+.35f*pulse));
                }
            }
            if(audience)for(int j=0;j<7;j++){
                int count=48+j*2;
                for(int i=0;i<count;i++) {
                    if(i%16==0)continue;
                    float theta=((i+.5f)/count-.5f)*1.149f;
                    float r=56+j*2.42f,x=s*Math.round(r*cos(theta)),z=Math.round(r*sin(theta))+.51f;
                    float wave=sin(i*.25f+j*.6f+beat*PI*.5f),y=2.74f+j+.37f*wave;
                    boolean cool=(i+j*7)%5==2;
                    colour(cool?0x64e9ff:0xffcd63,.38f+.56f*power,1);
                    stroke(x-.44f*s,y,z,x-.57f*s+.33f*wave,y+1.25f,.081f);
                    halo(x-.47f*s,y+.52f,z+.03f,1.48f,cool?1:0,.39f*power);
                }
            }
        }
        if(north)for(int j=0;j<8;j++) {
            float u=j*PI/4;
            float x=cos(u)*8.9f,y=sin(u)*8.9f;
            colour(0xffbc58,.26f*power,1);
            stroke(x,16+y,-59,-y,16+x,.44f);
            colour(0xffedbb,.32f+.64f*power,1);
            stroke(x,16+y,-58.965f,-y,16+x,.136f);
            halo(x,16+y,-58.91f,2.2f,0,.44f*power);
        }
    }
}
