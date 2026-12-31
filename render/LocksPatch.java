import java.nio.file.*;
import java.util.zip.ZipFile;
import java.util.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Build-only adapters. Server edits are limited to replacing solid materials
 * inside lowered shutters. No new blocks, schedules, packets or collision rules. */
final class LocksPatch {
    static final String CLIENT="io/embercrypt/client/", LOCKS=CLIENT+"Locks",
        LEVEL="net/minecraft/client/multiplayer/ClientLevel", POS="net/minecraft/core/BlockPos",
        STATE="net/minecraft/world/level/block/state/BlockState";
    static final String GLASS="light_blue_stained_glass";
    static void patch(String base,String out) throws Exception {
        try (var in=new ZipFile(base)) {
            for(String name:List.of("PetalPort","WhiteDyke","Fleet","TideGate$Face","client/DepthCue","client/Locks")){
                String file="io/embercrypt/"+name+".class";
                var path=Path.of(out,file);
                byte[] code=Files.exists(path)?Files.readAllBytes(path):in.getInputStream(in.getEntry(file)).readAllBytes();
                var r=new ClassReader(code);
                var c=new ClassNode();
                r.accept(c,0);
                if(name.equals("client/DepthCue"))attach(c);
                else if(name.equals("client/Locks"))probes(c);
                else material(c,name);
                var w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
                c.accept(w);
                Files.createDirectories(path.getParent());
                Files.write(path,w.toByteArray());
            }
        }
    }
    private static void material(ClassNode c,String name) {
        String target=switch(name){case "PetalPort"->"close";case "TideGate$Face"->"shutter";default->"seal";};
        int count=0;
        for(MethodNode m:c.methods)if(m.name.equals(target)){
            // In Fleet skip the fixed jambs and their changing lanterns. In
            // TideGate only replace the closed leaf held in local 5.
            boolean interior=!name.equals("Fleet");
            for(var n:m.instructions.toArray()){
                if(name.equals("TideGate$Face")){
                    if(n instanceof VarInsnNode v && v.getOpcode()==ALOAD && v.var==5){
                        m.instructions.set(n,new LdcInsnNode(GLASS));
                        count++;
                    }
                }else if(n instanceof LdcInsnNode ldc && ldc.cst instanceof String id){
                    if(id.equals("air"))interior=true;
                    if(interior && switch(id){
                        case "shroomlight","polished_blackstone_bricks","orange_stained_glass","gold_block" -> true;
                        default -> false;
                    }){
                        ldc.cst=GLASS;
                        count++;
                    }
                }
            }
        }
        int expected=switch(name){case "TideGate$Face"->1;case "PetalPort"->2;default->3;};
        if(count!=expected)throw new IllegalStateException(name+" shutter materials: "+count);
    }
    private static void attach(ClassNode c){
        int hooks=0;
        for(MethodNode m:c.methods){
            if(m.name.equals("close")){
                m.instructions.insert(new MethodInsnNode(INVOKESTATIC,LOCKS,"close","()V",false));
                hooks++;
            }
            if(!m.name.equals("draw")) continue;
            for(var n:m.instructions.toArray()){
                if(!(n instanceof MethodInsnNode f && f.name.equals("glDepthFunc")
                     && n.getPrevious() instanceof VarInsnNode v && v.getOpcode()==ILOAD && v.var==17))continue;
                // First restore point after drawing the floor and facades, never in
                // the exception epilogue. Depth, blend and VAO are still configured.
                var l=new InsnList();
                l.add(new VarInsnNode(ALOAD,2)); // frame
                l.add(new VarInsnNode(ALOAD,4));
                l.add(new FieldInsnNode(GETFIELD,"net/minecraft/client/Minecraft","f_91073_","L"+LEVEL+";"));
                l.add(new VarInsnNode(ALOAD,0));
                l.add(new FieldInsnNode(GETFIELD,c.name,"transform","[F"));
                for(int k=0;k<3;k++){
                    l.add(new VarInsnNode(ALOAD,10));
                    l.add(new FieldInsnNode(GETFIELD,"net/minecraft/world/phys/Vec3","f_"+(82479+k)+"_","D"));
                }
                l.add(new VarInsnNode(ALOAD,1));
                l.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraftforge/client/event/RenderLevelStageEvent","getPartialTick","()F",false));
                l.add(new MethodInsnNode(INVOKESTATIC,LOCKS,"draw","(Lio/embercrypt/VaultNet$Frame;Ljava/lang/Object;[FDDDF)V",false));
                m.instructions.insertBefore(v,l);
                hooks++;
                break;
            }
        }
        if(hooks!=2)throw new IllegalStateException("DepthCue lock hooks");
    }
    // Use the mappings already present in the pinned GroundSight and DepthCue.
    private static void probes(ClassNode c){
        int count=0;
        for(var m:c.methods){
            InsnList l=new InsnList();
            if(m.name.equals("anchor")){
                l.add(new TypeInsnNode(NEW,POS));l.add(new InsnNode(DUP));
                for(int i=0;i<3;i++)l.add(new VarInsnNode(ILOAD,i));
                l.add(new MethodInsnNode(INVOKESPECIAL,POS,"<init>","(III)V",false));
                l.add(new InsnNode(ARETURN));
            }else if(Set.of("tick","loaded","empty").contains(m.name)){
                l.add(new VarInsnNode(ALOAD,0));
                l.add(new TypeInsnNode(CHECKCAST,LEVEL));
                if(m.name.equals("tick")){
                    l.add(new MethodInsnNode(INVOKEVIRTUAL,LEVEL,"m_46467_","()J",false));
                    l.add(new InsnNode(LRETURN));
                }else{
                    l.add(new VarInsnNode(ALOAD,1));
                    l.add(new TypeInsnNode(CHECKCAST,POS));
                    if(m.name.equals("loaded"))
                        l.add(new MethodInsnNode(INVOKEVIRTUAL,LEVEL,"m_46805_","(L"+POS+";)Z",false));
                    else {
                        l.add(new MethodInsnNode(INVOKEVIRTUAL,LEVEL,"m_8055_","(L"+POS+";)L"+STATE+";",false));
                        l.add(new MethodInsnNode(INVOKEVIRTUAL,STATE,"m_60795_","()Z",false));
                    }
                    l.add(new InsnNode(IRETURN));
                }
            }else continue;
            m.instructions=l; m.localVariables=null;
            count++;
        }
        if(count!=4)throw new IllegalStateException("Missing lock probes");
    }
}
