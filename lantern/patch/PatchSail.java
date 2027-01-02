import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.jar.JarFile;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/**
 * Hook the shared 3.4.0 gear window only after the original renderer reset
 * the click list and ruled out victory, loss and post-arrival receipts.
 * Retain the original decision sender and every server-side item check.
 */
public final class PatchSail {
    private static final String CLIENT="io/embercrypt/client/";
    private static final String OWNER=CLIENT+"TacticalScreen";
    private static final String GRAPHICS="net/minecraft/client/gui/GuiGraphics";

    public static void main(String[] args)throws Exception{
        ClassReader input;
        try(var jar=new JarFile(args[0])){
            input=new ClassReader(jar.getInputStream(jar.getJarEntry(OWNER+".class")));
        }
        var cn=new ClassNode();
        input.accept(cn,ClassReader.EXPAND_FRAMES);
        var fields=Set.of("leaving","hover","charmStart","charmPage");
        var methods=Set.of("leave","tab","iconSlot","item","turn","confirm");
        int found=0;
        for(var f:cn.fields)if(fields.contains(f.name)){f.access&=~ACC_PRIVATE;found++;}
        for(var m:cn.methods)if(methods.contains(m.name)){m.access&=~ACC_PRIVATE;found++;}
        if(found!=fields.size()+methods.size())throw new IllegalArgumentException("Unexpected 3.4.0 gear ABI");
        var screen=cn.methods.stream().filter(m->m.name.equals("m_88315_")&&m.desc.equals("(L"+GRAPHICS+";IIF)V")).findFirst().orElseThrow();
        JumpInsnNode guard=null;
        for(var i:screen.instructions.toArray()){
            if(i instanceof MethodInsnNode m && m.owner.equals(OWNER) && m.name.equals("receipt") && m.desc.equals("()Z")){
                if(guard!=null||m.getNext().getOpcode()!=IFEQ)throw new IllegalArgumentException("Unexpected receipt check");
                guard=(JumpInsnNode)m.getNext();
            }
        }
        if(guard==null)throw new IllegalArgumentException("No receipt check");
        AbstractInsnNode original=guard.label;
        while(original!=null&&original.getOpcode()<0)original=original.getNext();
        if(!(original instanceof VarInsnNode v)||v.getOpcode()!=ILOAD||v.var!=5)throw new IllegalArgumentException("Unknown renderer frame");
        var invoke=new InsnList();
        var resume=new LabelNode();
        invoke.add(new VarInsnNode(ALOAD,0));
        invoke.add(new VarInsnNode(ALOAD,1));
        for(int n:new int[]{5,6,2,3})invoke.add(new VarInsnNode(ILOAD,n));
        invoke.add(new MethodInsnNode(INVOKESTATIC,CLIENT+"LanternDeparture","draw","(L"+OWNER+";L"+GRAPHICS+";IIII)Z",false));
        invoke.add(new JumpInsnNode(IFEQ,resume));
        invoke.add(new InsnNode(RETURN));
        invoke.add(resume);
        invoke.add(new FrameNode(F_NEW,7,new Object[]{OWNER,GRAPHICS,INTEGER,INTEGER,FLOAT,INTEGER,INTEGER},0,null));
        screen.instructions.insertBefore(original,invoke);
        // Popup overlays receive keys or clicks before the gear screen.
        // Never fall through to confirm with Enter while reading mail.
        for(String method:new String[]{"m_7933_","m_6375_"}){
            boolean key=method.equals("m_7933_");
            String sig=key?"(III)Z":"(DDI)Z";
            var m=cn.methods.stream().filter(a->a.name.equals(method)&&a.desc.equals(sig)).findFirst().orElseThrow();
            var list=new InsnList();
            var pass=new LabelNode();
            list.add(new VarInsnNode(ALOAD,0));
            if(!key){
                list.add(new VarInsnNode(DLOAD,1));
                list.add(new VarInsnNode(DLOAD,3));
            }
            list.add(new VarInsnNode(ILOAD,key?1:5));
            list.add(new MethodInsnNode(INVOKESTATIC,CLIENT+"LanternDeparture",key?"intercept":"click","(L"+OWNER+";"+(key?"I":"DDI")+")Z",false));
            list.add(new JumpInsnNode(IFEQ,pass));
            list.add(new InsnNode(ICONST_1));
            list.add(new InsnNode(IRETURN));
            list.add(pass);
            list.add(new FrameNode(F_NEW,4,new Object[]{OWNER,key?INTEGER:DOUBLE,key?INTEGER:DOUBLE,INTEGER},0,null));
            m.instructions.insert(list);
            m.maxStack=Math.max(m.maxStack,6);
        }
        var writer=new ClassWriter(input,0);cn.accept(writer);
        Path file=Path.of(args[1],OWNER+".class");
        Files.createDirectories(file.getParent());
        Files.write(file,writer.toByteArray());
    }
}
