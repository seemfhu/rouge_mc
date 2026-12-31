import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;
import java.util.zip.*;
import java.nio.file.*;
import java.util.*;

/** Build-time only. Fail closed on an unknown parent layout. */
public final class Patch {
    static final String PKG="io/embercrypt/client/", SCENE=PKG+"StillLife", PLAN="L"+SCENE+";",
            RESULT="L"+PKG+"ShadeField$Result;", BUF="Ljava/nio/ByteBuffer;";
    static MethodInsnNode call(String name,String desc){return new MethodInsnNode(INVOKESTATIC,SCENE,name,desc,false);}
    static void field(InsnList l,ClassNode c,String name,String desc){
        l.add(new VarInsnNode(ALOAD,0));l.add(new FieldInsnNode(GETFIELD,c.name,name,desc));
    }
    static void change(ClassNode c,String type){
        boolean floor=type.equals("ShadeField");
        int edits=0;
        if(floor||type.equals("LagoonMap"))
            c.fields.add(new FieldNode(ACC_PRIVATE,"stillLife",PLAN,null,null));
        for(MethodNode m:c.methods){
            if(m.name.equals("load")&&(floor||type.equals("LagoonMap"))){
                InsnList l=new InsnList();
                l.add(new VarInsnNode(ALOAD,0));
                field(l,c,"stillLife",PLAN);l.add(new VarInsnNode(ALOAD,1));
                field(l,c,"center","I");
                if(floor){field(l,c,"water","[B");l.add(new MethodInsnNode(INVOKESTATIC,"java/util/Objects","nonNull","(Ljava/lang/Object;)Z",false));}
                else l.add(new InsnNode(ICONST_1));
                l.add(call("capture","("+PLAN+"Ljava/util/List;IZ)"+PLAN));
                l.add(new FieldInsnNode(PUTFIELD,c.name,"stillLife",PLAN));
                m.instructions.insert(l);edits++;
            }
            for(var n:m.instructions.toArray()){
                if(floor&&m.name.equals("build")&&n.getOpcode()==ARETURN){
                    InsnList l=new InsnList();
                    field(l,c,"stillLife",PLAN);field(l,c,"floors","[F");field(l,c,"water","[B");
                    l.add(call("finish","("+RESULT+PLAN+"[F[B)"+RESULT));
                    m.instructions.insertBefore(n,l);edits++;
                }
                if(type.equals("LagoonMap")&&m.name.equals("bake")&&n.getOpcode()==ARETURN){
                    InsnList l=new InsnList();
                    l.add(new VarInsnNode(ALOAD,2));l.add(new FieldInsnNode(GETFIELD,c.name,"stillLife",PLAN));
                    l.add(new InsnNode(SWAP));l.add(new VarInsnNode(ALOAD,0));l.add(new VarInsnNode(ILOAD,1));
                    l.add(new VarInsnNode(ALOAD,2));l.add(new FieldInsnNode(GETFIELD,c.name,"center","I"));
                    l.add(new MethodInsnNode(INVOKEVIRTUAL,SCENE,"water","("+BUF+"Lio/embercrypt/Atlas;II)"+BUF,false));
                    m.instructions.insertBefore(n,l);edits++;
                }
                if(m.name.equals("draw")&&n instanceof IntInsnNode a&&a.operand==512){
                    if(type.equals("DepthCue")){a.operand=1024;edits++;}
                    if(type.equals("Lagoon")){m.instructions.set(n,call("side","()I"));edits++;}
                }
                if(n instanceof MethodInsnNode a){
                    if(type.equals("RiverLights")&&m.name.equals("clear")&&a.name.equals("get")&&a.desc.equals("(I)B")){
                        m.instructions.set(n,call("pad","("+BUF+"I)B"));edits++;
                    }
                    if(type.equals("DepthCue")&&a.owner.equals(PKG+"FireGloss")&&a.name.equals("shader")){
                        // The new shader contains the existing spell and walker code.
                        m.instructions.remove(n);edits++;
                    }
                    if(floor&&a.owner.equals(PKG+"FireGloss")&&a.name.equals("tile")){
                        // Mirror has moved to irradiance page 1. Keep alpha for roof warnings.
                        InsnList drop=new InsnList();
                        for(int i=0;i<3;i++)drop.add(new InsnNode(POP2));
                        m.instructions.insertBefore(n,drop);m.instructions.remove(n);edits++;
                    }
                    if(type.equals("LagoonMap")&&m.name.equals("bake")&&a.name.equals("cast")){
                        // Reuse the original shore and shadow calculations only.
                        InsnList drop=new InsnList();
                        for(int i=0;i<3;i++)drop.add(new InsnNode(POP2));
                        drop.add(new InsnNode(POP));drop.add(new LdcInsnNode(0xff000000));
                        m.instructions.insertBefore(n,drop);m.instructions.remove(n);edits++;
                    }
                }
            }
        }
        int expected=switch(type){case "DepthCue" -> 2;case "LagoonMap","ShadeField" -> 3;default -> 1;};
        if(edits!=expected)throw new IllegalStateException(type+" changed layout: "+edits);
    }
    public static void main(String[] args)throws Exception{
        try(var z=new ZipFile(args[0])){
            for(String type:List.of("Lagoon","LagoonMap","RiverLights","DepthCue","ShadeField")){
                String path=PKG+type+".class";
                var r=new ClassReader(z.getInputStream(z.getEntry(path)));var c=new ClassNode();r.accept(c,0);
                change(c,type);
                var w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);c.accept(w);
                var target=Path.of(args[1],path);Files.createDirectories(target.getParent());Files.write(target,w.toByteArray());
            }
        }
    }
}
