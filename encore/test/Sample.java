import dev.embercrypt.encore.EncoreDJ;
import static dev.embercrypt.encore.EncoreDJ.*;
public final class Sample implements Surface {
    float maxX,maxY,maxZ,minY=100,minHand=100,peak=0;
    int soles;
    public void box(Box c,float[] m){
        boolean sole=false;
        for(int i=0;i<8;i++){
            float x=c.x()+((i&1)==0?-.5f:.5f)*c.w(),y=c.y()+((i&2)==0?-.5f:.5f)*c.h(),z=c.z()+((i&4)==0?-.5f:.5f)*c.d();
            float X=m[0]*x+m[4]*y+m[8]*z+m[12];
            float Y=m[1]*x+m[5]*y+m[9]*z+m[13];
            float Z=m[2]*x+m[6]*y+m[10]*z+m[14];
            if(!Float.isFinite(X+Y+Z))throw new AssertionError();
            if(Y==0)sole=true;
            minY=Math.min(minY,Y);
            maxX=Math.max(maxX,Math.abs(X));maxY=Math.max(maxY,Y);maxZ=Math.max(maxZ,Math.abs(Z));
            if(c.bone()>=3&&Z>=.947f&&Math.abs(X)<2.1f)minHand=Math.min(minHand,Y);
            if(c.bone()==5||c.bone()==8)peak=Math.max(peak,Y);
        }
        if(sole)soles++;
    }
    public static void main(String[] args){
        EncoreDJ dj=new EncoreDJ();
        Sample sample=new Sample();
        int frames=16384;
        for(int n=0;n<frames;n++){
            float b=n/512f;
            dj.pose(LOCAL,b,lift(b),turn(b));
            sample.soles=0;dj.emit(LOCAL,sample);
            assert sample.soles==2;
        }
        System.out.printf("DJ %d boxes, %d poses, ±x %.3f ymin %.3f ymax %.3f ±z %.3f high hand %.3f mixer minimum %.3f%n",
            LOCAL.geometry().length,frames,sample.maxX,sample.minY,sample.maxY,sample.maxZ,sample.peak,sample.minHand);
        assert sample.maxX<4&&sample.minY>=0&&sample.peak>5&&sample.maxY<6.7&&sample.maxZ<3.9;
        assert sample.minHand>=1.63f;
    }
}
