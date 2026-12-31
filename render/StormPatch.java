import java.nio.file.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Extend the original, depth-tested StormFront batch inside its saved GL state. */
final class StormPatch {
    private static final String S="io/embercrypt/client/Squall", F="io/embercrypt/client/StormFront";
    private static final String MC="net/minecraft/client/Minecraft", WORLD="net/minecraft/client/multiplayer/ClientLevel";
    private static final String SOUNDS="net/minecraft/sounds/", REG="net/minecraftforge/registries/";
    private static final String ID="net/minecraft/resources/ResourceLocation";
    private static MethodInsnNode call(String owner,String name,String desc){
        return new MethodInsnNode(INVOKESTATIC,owner,name,desc,false);
    }
    private static void load(InsnList l,String name,String desc){
        l.add(new VarInsnNode(ALOAD,0));
        l.add(new FieldInsnNode(GETFIELD,F,name,desc));
    }
    private static InsnList body(ClassNode node,String name){
        var m=node.methods.stream().filter(n->n.name.equals(name)).findFirst().orElseThrow();
        m.instructions=new InsnList();
        m.localVariables=null;
        m.tryCatchBlocks.clear();
        return m.instructions;
    }
    // These bodies are injected after javac. The client call uses the same mapped
    // signature as FireAreaFX.play and obtains sounds through Forge's registry.
    private static void minecraft(ClassNode node){
        var l=body(node,"screen");
        l.add(call(MC,"m_91087_","()L"+MC+";"));
        l.add(new FieldInsnNode(GETFIELD,MC,"f_91080_","Lnet/minecraft/client/gui/screens/Screen;"));
        l.add(new InsnNode(ARETURN));

        l=body(node,"sound");
        l.add(call(MC,"m_91087_","()L"+MC+";"));
        l.add(new FieldInsnNode(GETFIELD,MC,"f_91073_","L"+WORLD+";"));
        l.add(call(MC,"m_91087_","()L"+MC+";"));
        l.add(new FieldInsnNode(GETFIELD,MC,"f_91074_","Lnet/minecraft/client/player/LocalPlayer;"));
        for(int i=1;i<=5;i+=2)l.add(new VarInsnNode(DLOAD,i));
        l.add(new FieldInsnNode(GETSTATIC,REG+"ForgeRegistries","SOUND_EVENTS","L"+REG+"IForgeRegistry;"));
        l.add(new TypeInsnNode(NEW,ID));
        l.add(new InsnNode(DUP));
        l.add(new LdcInsnNode("minecraft"));
        l.add(new VarInsnNode(ALOAD,0));
        l.add(new MethodInsnNode(INVOKESPECIAL,ID,"<init>","(Ljava/lang/String;Ljava/lang/String;)V",false));
        l.add(new MethodInsnNode(INVOKEINTERFACE,REG+"IForgeRegistry","getValue","(L"+ID+";)Ljava/lang/Object;",true));
        l.add(new TypeInsnNode(CHECKCAST,SOUNDS+"SoundEvent"));
        l.add(new FieldInsnNode(GETSTATIC,SOUNDS+"SoundSource","WEATHER","L"+SOUNDS+"SoundSource;"));
        l.add(new VarInsnNode(FLOAD,7));
        l.add(new VarInsnNode(FLOAD,8));
        l.add(new MethodInsnNode(INVOKEVIRTUAL,WORLD,"m_6263_","(Lnet/minecraft/world/entity/player/Player;DDDL"+
                SOUNDS+"SoundEvent;L"+SOUNDS+"SoundSource;FF)V",false));
        l.add(new InsnNode(RETURN));
    }
    private static void front(ClassNode node){
        var pulse=body(node,"flash");
        pulse.add(new VarInsnNode(FLOAD,0));
        pulse.add(call(S,"flash","(F)F"));
        pulse.add(new InsnNode(FRETURN));
        int count=0;
        for(MethodNode m:node.methods){
            if(m.name.equals("close")){
                m.instructions.insert(call(S,"close","()V"));count++;
            }
            for(var n:m.instructions.toArray()){
                if(m.name.equals("render") && n instanceof FieldInsnNode field &&
                        field.getOpcode()==PUTFIELD && field.name.equals("captured")){
                    m.instructions.insert(n,call(S,"silence","()V"));count++;
                }
                if(!m.name.equals("draw"))continue;
                if(n instanceof FieldInsnNode field && field.getOpcode()==PUTFIELD && field.name.equals("vertices")){
                    var l=new InsnList();
                    l.add(new VarInsnNode(FLOAD,13)); // 128 s level clock including partial tick
                    l.add(new VarInsnNode(ALOAD,7));  // Navigation.Camera
                    l.add(new VarInsnNode(ILOAD,10)); // world Z of court centre
                    l.add(call(S,"phase","(FLio/embercrypt/Navigation$Camera;I)V"));
                    m.instructions.insert(n,l);count++;
                }
                if(n instanceof MethodInsnNode k && k.owner.equals("org/lwjgl/opengl/GL33C") && k.name.equals("glDrawArrays")){
                    var l=new InsnList();
                    l.add(new VarInsnNode(ILOAD,3));
                    load(l,"layer","I");
                    load(l,"vertices","I");
                    load(l,"viewport","[I");
                    l.add(call(S,"paint","(ZII[I)V"));
                    m.instructions.insert(n,l);count++;
                }
            }
        }
        if(count!=4)throw new IllegalStateException("StormFront changed: "+count);
    }
    static void patch(String jar,String out)throws Exception{
        try(var z=new ZipFile(jar)){
            for(String type:new String[]{S,F}){
                var path=Path.of(out,type+".class");
                var orig=Files.exists(path)?Files.readAllBytes(path):z.getInputStream(z.getEntry(type+".class")).readAllBytes();
                var reader=new ClassReader(orig);
                var node=new ClassNode();
                reader.accept(node,0);
                if(type.equals(S))minecraft(node); else front(node);
                var writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                Files.write(path,writer.toByteArray());
            }
        }
    }
}
