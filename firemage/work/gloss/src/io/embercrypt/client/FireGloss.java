package io.embercrypt.client;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Wet paving in the same orthographic pass as the shadows. The level's existing
 * voxel snapshot is authoritative. No render-thread world reads or scene copies.
 */
final class FireGloss {
    private FireGloss(){}
    private static final int SIDE=128, PLANE=SIDE*SIDE, SKY=55;
    private static final int[][] RAYS=paths();

    /** Backwards mirror rays. Camera from +X,+Z, pitch 38. A floor may be on a half slab. */
    private static int[][] paths() {
        double slope=1/(Math.sqrt(2)*Math.tan(Math.toRadians(38)));
        int[][] paths=new int[128][];
        for(int sample=0;sample<paths.length;sample++){
            double u=((sample&7)+.5)/8, v=(((sample>>3)&7)+.5)/8, half=(sample>>6)*.5;
            int[] steps=new int[28];
            int count=0, face=0;
            for(double t=0;t<8;){
                int x=(int)Math.floor(u-slope*t), z=(int)Math.floor(v-slope*t), h=(int)Math.floor(half+t);
                int cell=h*PLANE+z*SIDE+x;
                // Relative cell, distance, face, above-slab flag and negative-edge clearance.
                steps[count++]=(cell<<12)|((int)t<<8)|face|(half+t-h>=.5?16:0)|Math.max(-x,-z);
                double a=(u-x)/slope,b=(v-z)/slope,c=h+1-half;
                t=Math.min(c,Math.min(a,b))+.000001;
                face=c<Math.min(a,b)?0:a<b?32:64;
            }
            paths[sample]=Arrays.copyOf(steps,count);
        }
        return paths;
    }

    static int trace(byte[] volume,int start,int edge,int[] path){
        for(int step:path){
            if((step&15)>edge)break;
            int index=start+(step>>12);
            if(index<0||index>=volume.length)break;
            int material=volume[index];
            if(material==0 || material==2 || (material==4 && (step&16)!=0))continue;
            int distance=step>>8&15;
            // Cool lanterns, dark structures, open sky and amber lamps use disjoint ranges.
            if(material==8 || material==9)return 108-2*distance;
            if(material>=7)return 4+distance;
            return 26+(step>>5&3)*5+distance+(material==3?5:0);
        }
        return SKY;
    }

    static void tile(ByteBuffer atlas,int x,int z,byte[] volume,float[] floors,byte[] lighting){
        if(lighting==null)return; // LOW and OFF do not bake lighting.
        int cell=z*SIDE+x, floor=(int)(floors[cell]*2);
        int start=cell+(floor>>1)*PLANE, edge=Math.min(x,z), sample=(floor&1)*64;
        int row=((z*8*1024+x*8)<<2)+3;
        // Alpha was binary. Keep the roof warning at 255 intact and use only
        // 4..108 for the mirror, below the warning threshold of 127.5.
        for(int j=0;j<8;j++,row+=4096)for(int i=0;i<8;i++,sample++){
            int at=row+(i<<2);
            if(atlas.get(at)==0)atlas.put(at,(byte)trace(volume,start,edge,RAYS[sample]));
        }
    }

    // The existing light mask bounds spell work to a small set of visible strips.
    private static final String SPARK="""
            if(Quality>0 && Kind!=3 && delta.y>=0.){
                vec2 h=delta.xz+vec2(.905055*delta.y);
                float across=h.x-h.y, along=h.x+h.y;
                float lens=max(0.,1.-across*across*1.8-along*along*.27);
                reflected+=Radiance[i].rgb*(Radiance[i].a*lens*lens*fall);
            }
        """;

    // Keep navigation marks, contact shadow and tint composition downstream.
    private static final String GLOSS="""
        if(shade.a>.006 && shade.a<.44 && film>.05){
            float mirror=shade.a*255.;
            float puddle=film*(.22+.65*wet+.13*shore);
            float bright=smoothstep(61.,102.,mirror);
            float blue=1.-smoothstep(8.,25.,mirror);
            float skyRay=smoothstep(33.,54.,mirror);
            float obstacle=(1.-skyRay)*(1.-blue);
            float streak=1.;
            if(Quality==2){
                float s=dot(local.xz,vec2(11.2,9.7));
                streak=.90+.10*sin(s+.54*sin(2.13*s+Time*.9817477));
            }
            vec3 lamp=vec3(1.,.46,.10)*bright+vec3(.24,.82,1.)*blue;
            vec3 waterSky=vec3(.074,.164,.239)*skyRay*(.48+.52*direct);
            float walkerMask=0.;
            if(Quality==2 && Walker.w>0. && d<4.0 && skyRay>.0 && height>-.08){
                walkerMask=playerCast(offset,height,vec2(.905055))*skyRay;
            }
            float silhouette=max(obstacle*.62,walkerMask);
            shadow+=(1.-shadow)*puddle*(.38*silhouette+.22*walkerMask);
            glow*=1.-puddle*.38*silhouette;
            glow+=puddle*streak*(1.-walkerMask)*(
                lamp*.93+waterSky+(.82*skyRay)*reflected/(1.+reflected));
        }
        """;

    /** Splice only when the pass links, not every frame. Preserve the existing GLSL 1.50 interface. */
    static String shader(String source) {
        int begin=source.indexOf("float playerCast(vec2 offset,float height){");
        int end=source.indexOf("// Premultiplied",begin);
        if(begin<0 || end<0)return source;
        String cast=source.substring(begin,end).replace("Moon","rayDir")
            .replace("float height){","float height,vec2 rayDir){");
        String s=source.substring(0,begin)+cast+source.substring(end);
        String energy="energy+=Radiance[i].rgb*(Radiance[i].a*fall*fall*(.45+.90*fall));";
        String horizon="shadow+=(1.-shadow)*(.035+.146*wet*film+.094*seam);";
        if(!s.contains(energy)||!s.contains(horizon))return source;
        return s.replace("vec3 light(out float shore){","vec3 light(out float shore,out vec3 reflected){ reflected=vec3(0.);")
            .replace("vec3 glow=light(shore);","vec3 reflected; vec3 glow=light(shore,reflected);")
            .replace("playerCast(offset,height)","playerCast(offset,height,Moon)")
            .replace(energy,energy+"\n"+SPARK)
            .replace(horizon,horizon+"\n"+GLOSS);
    }
}
