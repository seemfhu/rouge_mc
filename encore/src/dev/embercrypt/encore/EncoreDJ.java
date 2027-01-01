package dev.embercrypt.encore;

import java.util.ArrayList;
import java.util.List;

/** Block-space pose shared by the optional GeckoLib bridge and the independent stage renderer.
 *  Column-major matrices, feet at the origin, looking toward +Z. */
public final class EncoreDJ {
    public record Bone(String name,int parent,float x,float y,float z) {}
    public record Box(int bone,float x,float y,float z,float w,float h,float d,int rgb) {}
    public interface Rig {
        Box[] geometry();
        void local(int joint,float rx,float ry,float rz,float[] out);
    }
    @FunctionalInterface public interface Surface {
        void box(Box cube,float[] transform);
    }
    public static final List<Bone> BONES=List.of(
        new Bone("root",-1,0,0,0),new Bone("body",0,0,1.82f,0),new Bone("head",1,0,3.68f,0),
        new Bone("armL",1,.975f,3.36f,0),new Bone("foreL",3,.975f,2.54f,0),new Bone("handL",4,.975f,1.73f,0),
        new Bone("armR",1,-.975f,3.36f,0),new Bone("foreR",6,-.975f,2.54f,0),new Bone("handR",7,-.975f,1.73f,0));
    private static final float TAU=(float)(Math.PI*2);
    private static final Box[] STOCK=stock();
    private static Box[] stock(){
        ArrayList<Box> list=new ArrayList<>();
        DJShape.build((name,x,y,z,w,h,d,rgb)->{
            int i=0;
            while(!BONES.get(i).name.equals(name))i++;
            if(!(w>0&&h>0&&d>0))throw new IllegalArgumentException(name);
            list.add(new Box(i,x,y,z,w,h,d,rgb));
        });
        // Stable order within each bone is also the colour index in the Bedrock export.
        list.sort(java.util.Comparator.comparingInt(Box::bone));
        return list.toArray(Box[]::new);
    }
    public static final Rig LOCAL=new Rig(){
        public Box[] geometry(){return STOCK;}
        public void local(int j,float x,float y,float z,float[] m){
            Bone p=BONES.get(j);
            float cx=cos(x),sx=sin(x),cy=cos(y),sy=sin(y),cz=cos(z),sz=sin(z);
            m[0]=cz*cy; m[4]=cz*sy*sx-sz*cx; m[8]=cz*sy*cx+sz*sx;
            m[1]=sz*cy; m[5]=sz*sy*sx+cz*cx; m[9]=sz*sy*cx-cz*sx;
            m[2]=-sy; m[6]=cy*sx; m[10]=cy*cx;
            m[12]=p.x-m[0]*p.x-m[4]*p.y-m[8]*p.z;
            m[13]=p.y-m[1]*p.x-m[5]*p.y-m[9]*p.z;
            m[14]=p.z-m[2]*p.x-m[6]*p.y-m[10]*p.z;
            m[3]=m[7]=m[11]=0;m[15]=1;
        }
    };
    private final float[][] matrices=new float[BONES.size()][16];
    private final float[] local=new float[16];
    private static float cos(float n){return (float)Math.cos(n);}
    private static float sin(float n){return (float)Math.sin(n);}
    private static float mix(float a,float b,float t){return a+(b-a)*t;}
    private static float ease(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    public static float lift(float beat){
        float t=beat%32;
        return ease((t-5)/2)*ease((13-t)/2);
    }
    /** The turn only occurs while both hands are clear of the console. */
    public static float turn(float beat){return TAU*ease((beat%32-7.5f)/3);}
    private void place(Rig rig,int j,float x,float y,float z){
        float[] m=matrices[j];
        if(j==0){rig.local(0,x,y,z,m);return;}
        rig.local(j,x,y,z,local);
        float[] p=matrices[BONES.get(j).parent];
        for(int k=0;k<16;k+=4)for(int i=0;i<3;i++)
            m[k+i]=p[i]*local[k]+p[i+4]*local[k+1]+p[i+8]*local[k+2]+(k==12?p[i+12]:0);
        m[15]=1;
    }
    public void pose(Rig rig, float beat,float up,float yaw){
        float a=(beat%32)*TAU, rock=sin(a*.5f-.3f), pulse=.5f+.5f*cos(a);
        float look=sin(a*.125f);
        place(rig,0,0,yaw,0);
        place(rig,1,mix(.055f+.048f*pulse,-.06f+.04f*pulse,up),(.084f+.139f*up)*rock,
            (.028f+.075f*up)*sin(a*.5f));
        place(rig,2,-.18f+.155f*pulse-.16f*up,.32f*look-.05f*rock,-.085f*rock);
        for(int s=-1;s<=1;s+=2){
            int j=s==1?3:6;
            float tap=s*cos(a-.12f), swing=s*rock;
            // Arms open sideways first, then extend above the head. No scaling or detached hands.
            float elbow=mix(-1.01f+.14f*tap,-.32f-.22f*swing,up);
            place(rig,j,mix(-.45f-.11f*tap,-.1f,up),s*mix(-.16f+.105f*tap,.16f,up),
                s*mix(.29f+.055f*swing,2.51f+.21f*swing,up));
            place(rig,j+1,elbow,s*mix(-.129f,.105f,up),s*mix(-.21f,.18f,up));
            place(rig,j+2,mix(.43f+.18f*tap,-.02f+.22f*tap,up),s*.19f*rock,s*.132f*cos(a));
        }
    }
    public void emit(Rig rig,Surface out){
        for(Box box:rig.geometry())out.box(box,matrices[box.bone]);
    }
    public float[] matrix(int joint){return matrices[joint];}
}
