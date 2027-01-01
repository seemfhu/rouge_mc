import dev.embercrypt.encore.EncoreDJ;
public class Sample implements EncoreDJ.Boxes {
    int count;
    float xMax = 0, yMax = 0, zMax = 0, minMax = 999, min=999, hi;
    int soles;
    public void box(float x,float y,float z,float w,float h,float d,int color) {
        count ++;
        if (w<=0 || h<=0 || d<=0 || (color>>>24)!=0) throw new AssertionError();
        xMax=Math.max(xMax,Math.abs(x)+w/2);
        hi=Math.max(hi,y+h/2);
        yMax=Math.max(yMax,hi);
        min=Math.min(min,y-h/2);
        if (y-h/2==0f) soles++;
        zMax=Math.max(zMax,Math.abs(z)+d/2);
    }
    public static void main(String[] args){
        if(args.length>0){
            for(int i=0; i<args.length; i+=2) {
                System.out.println("frame");
                EncoreDJ.draw((x,y,z,w,h,d,c)->System.out.println(x+" "+y+" "+z+" "+w+" "+h+" "+d+" "+c),Float.parseFloat(args[i]),Float.parseFloat(args[i+1]));
            }
            return;
        }
        for(int test=0;test<3;test++){
            var s=new Sample();
            for(int j=0;j<=(test==2 ? 128:0);j++){
                float lift=test==2 ? j/128f : test;
                for(int i=0;i<2048;i++){
                    s.count=0; s.hi=0; s.soles=0;
                    EncoreDJ.draw(s,i/512f,lift);
                    if (s.soles!=2) throw new AssertionError("soles "+s.soles);
                    s.minMax=Math.min(s.minMax,s.hi);
                }
            }
            System.out.println(s.count+" boxes | ±x "+s.xMax+" | ymin "+s.min+" | ymax "+s.minMax+".."+s.yMax+" | ±z "+s.zMax);
            if (s.min<0 || s.xMax>4 || s.zMax>2 || s.yMax>6.7) throw new AssertionError();
        }
    }
}
