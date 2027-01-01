"""Test-only GeckoLib 4 fixtures. Run after the other signature generators."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "build" / "signatures"
GECKO = "software.bernie.geckolib."


def fixture(name, source):
    destination = ROOT / (name.replace(".", "/") + ".java")
    destination.parent.mkdir(parents=True, exist_ok=True)
    package = name.rsplit(".", 1)[0]
    destination.write_text(f"package {package};\n{source.strip()}\n", encoding="utf8")


def patch(name, old, new):
    path = ROOT / (name.replace(".", "/") + ".java")
    source = path.read_text(encoding="utf8")
    if new in source:
        return
    if source.count(old) != 1:
        raise ValueError(f"Signature changed in {path}: {old}")
    path.write_text(source.replace(old, new), encoding="utf8")


patch("net.minecraftforge.fml.ModList", "isLoaded(String id){",
      'isLoaded(String id){if("geckolib".equals(id))return Boolean.getBoolean("test.gecko");')
patch("net.minecraft.resources.ResourceLocation", "private final String value;", """
private final String value;
public boolean equals(Object other){return other instanceof ResourceLocation id && value.equals(id.value);}
public int hashCode(){return value.hashCode();}
""")
patch("com.mojang.blaze3d.vertex.PoseStack", "public Pose m_85850_(){return new Pose();}",
      "private final Pose pose=new Pose(); public Pose m_85850_(){return pose;}")
patch("com.mojang.blaze3d.vertex.PoseStack", "public Matrix4f m_252922_(){return new Matrix4f();}",
      "private final Matrix4f matrix=new Matrix4f(); public Matrix4f m_252922_(){return matrix;}")
patch("org.joml.Matrix4f", "public float[] get(float[] v){v[0]=v[5]=v[10]=v[15]=1;return v;}", """
public final float[] testData = {1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1};
public float[] get(float[] v){System.arraycopy(testData,0,v,0,16);return v;}
""")
fixture("org.joml.Vector3f", "public record Vector3f(float x,float y,float z) {}")
fixture(GECKO + "cache.GeckoLibCache", """
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
public final class GeckoLibCache {
    private static final Map<ResourceLocation,BakedGeoModel> models = new HashMap<>();
    public static Map<ResourceLocation,BakedGeoModel> getBakedModels(){return models;}
}
""")
fixture(GECKO + "cache.object.BakedGeoModel", """
import java.util.*;
public record BakedGeoModel(List<GeoBone> topLevelBones) {
    public Optional<GeoBone> getBone(String key) {
        Deque<GeoBone> pending = new ArrayDeque<>(topLevelBones);
        while (!pending.isEmpty()) {
            GeoBone candidate = pending.remove();
            if (candidate.getName().equals(key)) return Optional.of(candidate);
            pending.addAll(candidate.getChildBones());
        }
        return Optional.empty();
    }
}
""")
fixture(GECKO + "cache.object.GeoCube", "public record GeoCube(GeoQuad[] quads) {}")
fixture(GECKO + "cache.object.GeoQuad", "public record GeoQuad(GeoVertex[] vertices) {}")
fixture(GECKO + "cache.object.GeoVertex", "public record GeoVertex(org.joml.Vector3f position) {}")
fields = [prefix + axis for prefix in ("Rot", "Pivot") for axis in "XYZ"]
fixture(GECKO + "core.animatable.model.CoreGeoBone", "public interface CoreGeoBone {\n" +
        "".join(f"    float get{field}(); void set{field}(float n);\n" for field in fields) + "}")
fixture(GECKO + "cache.object.GeoBone", """
import java.util.*;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
public class GeoBone implements CoreGeoBone {
    private final GeoBone parent;
    private final String name;
    private final List<GeoBone> children = new ArrayList<>();
    private final List<GeoCube> cubes = new ArrayList<>();
    public GeoBone(GeoBone parent,String name,Boolean mirror,Double inflate,Boolean invisible,Boolean reset){
        this.parent=parent;
        this.name=name;
    }
    public GeoBone getParent(){return parent;}
    public String getName(){return name;}
    public List<GeoBone> getChildBones(){return children;}
    public List<GeoCube> getCubes(){return cubes;}
""" + "".join(f"""    private float {field};
    public float get{field}(){{return {field};}}
    public void set{field}(float n){{{field}=n;}}
""" for field in fields) + "}")
fixture(GECKO + "util.RenderUtils", """
import com.mojang.blaze3d.vertex.PoseStack;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
public final class RenderUtils {
    // Independent reference: rotate each basis vector and the translated origin.
    // No stack composition, scale or bone offsets are needed for this fixture.
    public static void prepMatrixForBone(PoseStack pose, CoreGeoBone bone) {
        double px=bone.getPivotX()/16d, py=bone.getPivotY()/16d, pz=bone.getPivotZ()/16d;
        double sx=Math.sin(bone.getRotX()), cx=Math.cos(bone.getRotX());
        double sy=Math.sin(bone.getRotY()), cy=Math.cos(bone.getRotY());
        double sz=Math.sin(bone.getRotZ()), cz=Math.cos(bone.getRotZ());
        float[] out=pose.m_85850_().m_252922_().testData;
        for(int i=0;i<4;i++){
            boolean origin=i==3;
            double x=origin?-px:(i==0?1:0), y=origin?-py:(i==1?1:0), z=origin?-pz:(i==2?1:0);
            double y1=cx*y-sx*z, z1=sx*y+cx*z;
            double x2=cy*x+sy*z1, z2=cy*z1-sy*x;
            out[i*4]=(float)(cz*x2-sz*y1+(origin?px:0));
            out[i*4+1]=(float)(sz*x2+cz*y1+(origin?py:0));
            out[i*4+2]=(float)(z2+(origin?pz:0));
            out[i*4+3]=origin?1:0;
        }
    }
}
""")
