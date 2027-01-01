import dev.embercrypt.encore.EncoreDJ;
public final class ExportDJ {
    public static void main(String[] args){
        for(var b:EncoreDJ.BONES)System.out.println("joint "+b.name()+" "+b.parent()+" "+b.x()+" "+b.y()+" "+b.z());
        for(var b:EncoreDJ.LOCAL.geometry())
            System.out.println("part "+b.bone()+" "+b.x()+" "+b.y()+" "+b.z()+" "+b.w()+" "+b.h()+" "+b.d()+" "+b.rgb());
    }
}
