import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Independent client hook. Always keep normal listener rotation and channel volumes. */
public class HearingMixin {
    public static void main(String[] args)throws Exception{
        String key="io/embercrypt/mixin/VaultHearing";
        String v="Lnet/minecraft/world/phys/Vec3;";
        var cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(V17,ACC_ABSTRACT|ACC_SUPER,key,null,"java/lang/Object",null);
        var mix=cw.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;",false);
        var cls=mix.visitArray("value");cls.visit(null,Type.getObjectType("com/mojang/blaze3d/audio/Listener"));cls.visitEnd();
        mix.visit("remap",false);mix.visitEnd();
        var init=cw.visitMethod(0,"<init>","()V",null,null);
        init.visitCode();init.visitVarInsn(ALOAD,0);init.visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        init.visitInsn(RETURN);init.visitMaxs(0,0);init.visitEnd();
        String desc="("+v+")"+v;
        var mv=cw.visitMethod(ACC_PRIVATE,"embercrypt$anchorListener",desc,null,null);
        var hook=mv.visitAnnotation("Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",true);
        var names=hook.visitArray("method");
        names.visit(null,"m_83739_("+v+")V");names.visitEnd();
        var at=hook.visitAnnotation("at","Lorg/spongepowered/asm/mixin/injection/At;");
        at.visit("value","HEAD");at.visitEnd();
        hook.visit("remap",false);hook.visit("argsOnly",true);hook.visit("ordinal",0);hook.visit("require",0);hook.visitEnd();
        mv.visitCode();mv.visitVarInsn(ALOAD,1);
        mv.visitMethodInsn(INVOKESTATIC,"io/embercrypt/client/SoundFocus","locate",desc,false);
        mv.visitInsn(ARETURN);mv.visitMaxs(0,0);mv.visitEnd();
        cw.visitEnd();
        var dest=Path.of(args[0],key+".class");
        Files.createDirectories(dest.getParent());Files.write(dest,cw.toByteArray());
    }
}
