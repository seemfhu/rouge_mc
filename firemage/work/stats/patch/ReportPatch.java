import java.util.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** The input already has the fire-mage and render.4 transformers applied. */
public final class ReportPatch {
    static String title(String s){
        return s.contains("3.1.0-render.4")?s.replace("3.1.0-render.4","3.2.0").replace("花港远航","聚聚爆"):s;
    }
    public static void patch(Map<String,ClassNode> c){
        String root="io/embercrypt/",cl=root+"client/";
        for(var m:c.get(root+"EmberCrypt").methods)for(var i:m.instructions){
            if(i instanceof LdcInsnNode l&&l.cst instanceof String s)l.cst=title(s);
            if(i instanceof InvokeDynamicInsnNode d)for(int j=0;j<d.bsmArgs.length;j++)
                if(d.bsmArgs[j] instanceof String s)d.bsmArgs[j]=title(s);
        }
        var net=c.get(root+"VaultNet");
        int n=0;
        for(var m:net.methods)for(var i:m.instructions)
            if(i instanceof LdcInsnNode l&&"43".equals(l.cst)){l.cst="44";n++;}
        if(n!=3)throw new AssertionError("Protocol 43 expected, got "+n+" occurrences");
        for(var f:c.get(root+"Criticals").fields)
            if(f.name.equals("CHANCE")||f.name.equals("DAMAGE"))f.access&=~ACC_PRIVATE;
        for(var f:c.get(root+"Raid").fields)if(f.name.equals("PLAYERS"))f.access&=~ACC_PRIVATE;
        // Preserve the existing mouse and render hooks. The compact report gets
        // first refusal only where its buttons were actually painted.
        int linked=0;
        for(var m:c.get(cl+"WaterHud").methods)
            for(var i:m.instructions)if(i instanceof MethodInsnNode a&&a.owner.equals(cl+"FireHud")&&
                (a.name.equals("click")||a.name.equals("render"))){
                a.owner=cl+"FireReport";linked++;
            }
        if(linked!=2)throw new AssertionError("water HUD "+linked);
    }
}
