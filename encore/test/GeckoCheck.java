package io.embercrypt.client;
import dev.embercrypt.encore.EncoreDJ;
import java.util.*;
import java.nio.file.*;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.*;

public final class GeckoCheck {
    private static final ResourceLocation id=new ResourceLocation("embercrypt","geo/encore_dj.geo.json");
    private static BakedGeoModel fixture()throws Exception {
        var byName=new LinkedHashMap<String,GeoBone>();
        GeoBone bone=null;
        int n=0;
        for(String line:Files.readAllLines(Path.of("build/encore/baked.txt"))){
            String[] v=line.split(" ");
            if(v[0].equals("bone")){
                var parent=byName.get(v[2]);
                bone=new GeoBone(parent,v[1],false,0d,false,false);
                byName.put(v[1],bone);
                if(parent!=null)parent.getChildBones().add(bone);
                bone.setPivotX(Float.parseFloat(v[3]));bone.setPivotY(Float.parseFloat(v[4]));bone.setPivotZ(Float.parseFloat(v[5]));
            }else{
                var points=new GeoVertex[8];
                for(int i=0;i<8;i++)points[i]=new GeoVertex(new Vector3f(Float.parseFloat(v[1+(i&1)*3]),
                    Float.parseFloat(v[2+((i>>1)&1)*3]),Float.parseFloat(v[3+((i>>2)&1)*3])));
                bone.getCubes().add(new GeoCube(new GeoQuad[]{new GeoQuad(points)}));
                assert Integer.parseInt(v[7])==EncoreDJ.LOCAL.geometry()[n++].rgb();
            }
        }
        return new BakedGeoModel(List.of(byName.get("root")));
    }
    public static void main(String[] args)throws Exception {
        var cache=GeckoLibCache.getBakedModels();
        var local=EncoreDJ.LOCAL;
        assert EncoreGecko.current(local)==local;
        var model=fixture();
        cache.put(id,model);
        var rig=EncoreGecko.current(local);
        assert rig!=local && rig==EncoreGecko.current(rig);
        for(int i=0;i<rig.geometry().length;i++){
            var a=local.geometry()[i];var b=rig.geometry()[i];
            assert a.bone()==b.bone() && a.rgb()==b.rgb();
            assert Math.abs(a.x()-b.x())+Math.abs(a.y()-b.y())+Math.abs(a.z()-b.z())+
                Math.abs(a.w()-b.w())+Math.abs(a.h()-b.h())+Math.abs(a.d()-b.d())<.00001;
        }
        var a=new EncoreDJ(); var b=new EncoreDJ();
        for(int i=0;i<=2048;i++){
            float beat=i/64f, lift=EncoreDJ.lift(beat),yaw=EncoreDJ.turn(beat);
            a.pose(local,beat,lift,yaw);b.pose(rig,beat,lift,yaw);
            for(int j=0;j<9;j++)for(int k=0;k<16;k++)assert Math.abs(a.matrix(j)[k]-b.matrix(j)[k])<.00001;
        }
        var mesh=new EncoreMesh(24000);
        mesh.solid(8,1,true);
        assert mesh.vertices.position()>36*rig.geometry().length*8;
        assert model.getBone("armL").get().getRotZ()==0;
        cache.put(id,fixture());assert EncoreGecko.current(rig)!=rig;
        cache.clear();assert EncoreGecko.current(rig)==local;
        // Invalid replacement must never disable the rest of the stage.
        cache.put(id,new BakedGeoModel(List.of()));
        mesh.vertices.clear();mesh.solid(8,1,true);
        assert mesh.vertices.position()>36*rig.geometry().length*8;
        System.out.println("GeckoLib API fixtures: pivots, palette, 2049 poses, cache isolation/reload, malformed rig fallback OK");
    }
}
