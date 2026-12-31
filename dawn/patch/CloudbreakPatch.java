import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Only method-boundary hooks on the pinned build. Keep TideFix's depth/routing safeguards. */
public final class CloudbreakPatch {
    static final String BASE="io/embercrypt/client/", FRAME="Lio/embercrypt/VaultNet$Frame;";
    static final String[] names={"StormFront","Squall","WorldGrade","DepthCue","Lagoon","MoonVista","FloorTide","Look"};
    static MethodInsnNode call(String name,String sig){
        return new MethodInsnNode(INVOKESTATIC,BASE+"Daybreak",name,sig,false);
    }
    static InsnList bind(int slot,boolean link){
        var list=new InsnList(); list.add(new IntInsnNode(BIPUSH,slot));
        list.add(link?call("linked","(II)I"):call("upload","(I)V"));return list;
    }
    public static void main(String[] args)throws Exception{
        var out=Path.of(args[1]);
        try(var jar=new ZipFile(args[0])){
            for(int slot=0;slot<names.length;slot++){
                String name=names[slot],path=BASE+name+".class";
                var c=new ClassNode();new ClassReader(jar.getInputStream(jar.getEntry(path))).accept(c,0);
                int link=0,uploads=0,extra=0;
                for(var m:c.methods){
                    var code=m.instructions;
                    if(name.equals("FloorTide")&&m.name.equals("logout")){code.insert(call("reset","()V"));extra++;}
                    if(name.equals("Squall")&&m.name.equals("age")){
                        var start=new InsnList();start.add(new VarInsnNode(FLOAD,0));
                        start.add(call("strikeTime","(F)F"));start.add(new VarInsnNode(FSTORE,0));
                        code.insert(start);extra++;
                    }
                    for(var i:code.toArray()){
                        if(i instanceof MethodInsnNode method){
                            if(method.owner.equals(BASE+"PortalSurface")&&method.name.equals("link")){
                                code.insert(i,bind(slot,true));link++;
                            }else if(method.name.equals("glUseProgram")&&!m.name.equals("prepare")){
                                code.insert(i,bind(slot,false));uploads++;
                            }else if(name.equals("MoonVista")&&method.owner.equals(BASE+"StormFront")&&method.name.equals("active")){
                                code.set(i,call("coast","("+FRAME+")Z"));extra++;
                            }
                        }
                        if(name.equals("Squall")&&m.name.equals("phase")&&i instanceof LdcInsnNode ld&&Float.valueOf(16f).equals(ld.cst)){
                            code.insertBefore(i,call("strikeTime","(F)F"));extra++;
                        }
                        if(name.equals("Squall")&&m.name.equals("flash")&&i.getOpcode()==FRETURN){
                            code.insertBefore(i,call("illuminate","(F)F"));extra++;
                        }
                        if(name.equals("StormFront")&&m.name.equals("active")&&i.getOpcode()==IRETURN){
                            code.insertBefore(i,new VarInsnNode(ALOAD,0));
                            code.insertBefore(i,call("precipitate","(Z"+FRAME+")Z"));extra++;
                        }
                        if(name.equals("Look")&&m.name.equals("fog")&&i.getOpcode()==IRETURN){
                            code.insertBefore(i,new VarInsnNode(ILOAD,0));
                            code.insertBefore(i,call("fog","(II)I"));extra++;
                        }
                        if(name.equals("FloorTide")&&m.name.equals("beforeWorldEffects")&&i.getOpcode()==RETURN){
                            code.insertBefore(i,new VarInsnNode(ALOAD,0));
                            code.insertBefore(i,call("frame","(Lnet/minecraftforge/client/event/RenderLevelStageEvent;)V"));extra++;
                        }
                    }
                }
                int programs=slot<6?1:0;
                if(link!=programs||uploads!=programs||extra!=new int[]{1,4,0,0,0,1,2,1}[slot])
                    throw new IllegalStateException(name+" link="+link+" uploads="+uploads+" extra="+extra);
                var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);
                Files.createDirectories(out.resolve(path).getParent());Files.write(out.resolve(path),w.toByteArray());
            }
        }
    }
}
