import java.util.Map;
import java.util.Objects;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Keep the original client ABI, route helpers and server validation. The
 * old renderer used y=49 for the first three floors, over the new report. */
public final class VoyageReportPatch {
    private static final String C="io/embercrypt/client/";
    private static final String SHOW="(Lnet/minecraft/client/gui/GuiGraphics;IILio/embercrypt/VaultNet$Frame;II)I";
    public static void patch(Map<String,ClassNode> classes){
        var type=Objects.requireNonNull(classes.get(C+"VoyageBar"));
        var show=type.methods.stream().filter(m->m.name.equals("show")&&m.desc.equals(SHOW))
                .findFirst().orElseThrow();
        if((show.access&ACC_STATIC)==0)throw new IllegalStateException("VoyageBar.show ABI changed");
        show.instructions.clear();
        show.tryCatchBlocks.clear();
        if(show.localVariables!=null)show.localVariables.clear();
        show.instructions.add(new InsnNode(ICONST_M1));
        for(int i=0;i<6;i++)show.instructions.add(new VarInsnNode(i%3==0?ALOAD:ILOAD,i));
        show.instructions.add(new MethodInsnNode(INVOKESTATIC,C+"FireGateMenu","show","(I"+SHOW.substring(1),false));
        show.instructions.add(new InsnNode(IRETURN));
        show.maxStack=7;
        show.maxLocals=6;
    }
}
