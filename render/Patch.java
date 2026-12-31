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
    // Reuse the validated viewport, actual ortho transform, current bake and
    // camera-relative base. Layout is pinned to the SHA checked by build.sh.
    static InsnList grade(ClassNode c) {
        var l=new InsnList();
        field(l,c,"transform","[F");
        for(int a=0;a<3;a++){
            if(a>0){
                field(l,c,a==1?"deck":"center","I");
                l.add(new InsnNode(I2D));
            }
            l.add(new VarInsnNode(ALOAD,10));
            l.add(new FieldInsnNode(GETFIELD,"net/minecraft/world/phys/Vec3","f_"+(82479+a)+"_","D"));
            l.add(new InsnNode(a==0?DNEG:DSUB));
            l.add(new InsnNode(D2F));
        }
        for(int i:new int[]{ICONST_2,ICONST_3}){
            field(l,c,"viewport","[I");l.add(new InsnNode(i));l.add(new InsnNode(IALOAD));
        }
        l.add(new VarInsnNode(ALOAD,6));
        l.add(new MethodInsnNode(INVOKEVIRTUAL,PKG+"ShadeField$Key","tier","()I",false));
        l.add(new VarInsnNode(ALOAD,7));
        l.add(new MethodInsnNode(INVOKEVIRTUAL,PKG+"DepthCue$Quality","ordinal","()I",false));
        l.add(new VarInsnNode(ILOAD,18));l.add(new InsnNode(IMUL));
        // World and water use the identical, pause-aware 128-second level clock.
        l.add(new VarInsnNode(ALOAD,4));
        l.add(new FieldInsnNode(GETFIELD,"net/minecraft/client/Minecraft","f_91073_","Lnet/minecraft/client/multiplayer/ClientLevel;"));
        l.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/client/multiplayer/ClientLevel","m_46467_","()J",false));
        l.add(new LdcInsnNode(2560));
        l.add(new MethodInsnNode(INVOKESTATIC,"java/lang/Math","floorMod","(JI)I",false));
        l.add(new InsnNode(I2F));
        l.add(new VarInsnNode(ALOAD,1));
        l.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraftforge/client/event/RenderLevelStageEvent","getPartialTick","()F",false));
        l.add(new InsnNode(FADD));
        l.add(new LdcInsnNode(.05f));
        l.add(new InsnNode(FMUL));
        l.add(new MethodInsnNode(INVOKESTATIC,PKG+"Look","draw","([FFFFIIIIF)V",false));
        return l;
    }
    static void change(ClassNode c,String type){
        boolean floor=type.equals("ShadeField");
        boolean surface=type.equals("DepthCue") || type.equals("Lagoon");
        if(surface)c.fields.add(new FieldNode(ACC_PRIVATE,"styleLoc","I",null,null));
        int edits=0;
        if(floor||type.equals("LagoonMap"))
            c.fields.add(new FieldNode(ACC_PRIVATE,"stillLife",PLAN,null,null));
        for(MethodNode m:c.methods){
            if(type.equals("Lagoon") && m.name.equals("close")){
                m.instructions.insert(new MethodInsnNode(INVOKESTATIC,PKG+"Drift","close","()V",false));
                edits++;
            }
            if(type.equals("DepthCue")&&m.name.equals("close")){
                m.instructions.insert(new MethodInsnNode(INVOKESTATIC,PKG+"WorldGrade","close","()V",false));
                edits++;
            }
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
                // Replace only the two Moon district colours. Preserve the
                // fog toggle, transition guard and the native Forge mixture.
                if(type.equals("VaultAir") && m.name.equals("fog")
                        && n instanceof LdcInsnNode color && color.cst instanceof Integer rgb
                        && (rgb==1197921 || rgb==1057353)){
                    m.instructions.insertBefore(n,new VarInsnNode(ILOAD,2));
                    m.instructions.set(n,new MethodInsnNode(INVOKESTATIC,PKG+"Look","fog","(I)I",false));
                    edits++;
                }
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
                    if(type.equals("Lagoon")&&m.name.equals("draw")){
                        if(a.owner.equals(PKG+"PortalSurface")&&a.name.equals("uploadRGBA")){
                            var l=new InsnList();
                            l.add(new VarInsnNode(ALOAD,16));
                            l.add(new MethodInsnNode(INVOKESTATIC,PKG+"Drift","install","(Ljava/nio/ByteBuffer;)V",false));
                            m.instructions.insert(n,l);edits++;
                        }
                        if(a.name.equals("glDrawArrays")){
                            var l=new InsnList();
                            field(l,c,"program","I");field(l,c,"transform","[F");
                            for(int idx=16;idx<=19;idx++)l.add(new VarInsnNode(FLOAD,idx));
                            field(l,c,"center","I");
                            l.add(new VarInsnNode(ALOAD,20));
                            l.add(new MethodInsnNode(INVOKEVIRTUAL,PKG+"DepthCue$Quality","ordinal","()I",false));
                            l.add(new VarInsnNode(ILOAD,21));field(l,c,"points","[F");field(l,c,"colors","[F");
                            l.add(new MethodInsnNode(INVOKESTATIC,PKG+"Drift","start","(I[FFFFFIII[F[F)V",false));
                            m.instructions.insertBefore(n,l);
                            m.instructions.insert(n,new MethodInsnNode(INVOKESTATIC,PKG+"Drift","draw","()V",false));edits++;
                        }
                    }
                    if(surface && a.owner.equals("org/lwjgl/opengl/GL33C") && a.name.equals("glUseProgram")){
                        var l=new InsnList();
                        if(m.name.equals("prepare")){
                            // Cache per linked program, including resource reload.
                            l.add(new VarInsnNode(ALOAD,0));
                            field(l,c,"program","I");
                            l.add(new LdcInsnNode("Style"));
                            l.add(new MethodInsnNode(INVOKESTATIC,a.owner,"glGetUniformLocation","(ILjava/lang/CharSequence;)I",false));
                            l.add(new FieldInsnNode(PUTFIELD,c.name,"styleLoc","I"));
                        }else if(m.name.equals("draw")){
                            field(l,c,"styleLoc","I");
                            l.add(new VarInsnNode(ALOAD,6));
                            String key=type.equals("DepthCue")?PKG+"ShadeField$Key":"io/embercrypt/Atlas";
                            l.add(new MethodInsnNode(INVOKEVIRTUAL,key,"tier","()I",false));
                            l.add(new MethodInsnNode(INVOKESTATIC,PKG+"Look","apply","(II)V",false));
                        }else throw new IllegalStateException("Unexpected program bind in "+m.name);
                        m.instructions.insert(n,l);edits++;
                    }
                    if(type.equals("DepthCue")&&m.name.equals("draw")&&a.name.equals("glUseProgram")){
                        m.instructions.insertBefore(n,grade(c));edits++;
                    }
                    if(edits==0&&type.equals("VaultView")&&m.name.equals("key")&&a.name.equals("getKey")
                            && n.getNext() instanceof VarInsnNode v && v.getOpcode()==ISTORE && v.var==1){
                        var l=new InsnList();
                        l.add(new VarInsnNode(ALOAD,0));
                        l.add(new MethodInsnNode(INVOKEVIRTUAL,a.owner,"getModifiers","()I",false));
                        l.add(new MethodInsnNode(INVOKESTATIC,PKG+"Look","key","(II)I",false));
                        m.instructions.insert(n,l);edits++;
                    }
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
        int expected=switch(type){case "VaultAir" -> 2;case "DepthCue" -> 6;case "Lagoon" -> 6;case "LagoonMap","ShadeField" -> 3;default -> 1;};
        if(edits!=expected)throw new IllegalStateException(type+" changed layout: "+edits);
    }
    // The client mappings are identical to the pinned DepthCue.save tail.
    // Reuse its exact instructions, without relying on an extra MC stub jar.
    static void notice(ClassNode cue,Path file)throws Exception{
        ClassNode look=new ClassNode();
        new ClassReader(Files.readAllBytes(file)).accept(look,0);
        var tip=look.methods.stream().filter(m->m.name.equals("tip")).findFirst().orElseThrow();
        var save=cue.methods.stream().filter(m->m.name.equals("save")).findFirst().orElseThrow();
        var l=new InsnList();
        for(var n:save.instructions.toArray()){
            if(n.getOpcode()<0)continue;
            if(l.size()==0 && !(n instanceof MethodInsnNode a && a.name.equals("m_91087_")))continue;
            if(n instanceof VarInsnNode v && v.var==2 && v.getOpcode()==ALOAD)
                l.add(new VarInsnNode(ALOAD,0));
            else l.add(n.clone(new HashMap<>()));
        }
        if(l.size()!=7 || l.getLast().getOpcode()!=RETURN)throw new IllegalStateException("Action bar hook");
        tip.instructions=l;tip.localVariables=null;
        var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);look.accept(w);
        Files.write(file,w.toByteArray());
    }
    public static void main(String[] args)throws Exception{
        try(var z=new ZipFile(args[0])){
            for(String type:List.of("Lagoon","LagoonMap","RiverLights","DepthCue","ShadeField","VaultView","VaultAir")){
                String path=PKG+type+".class";
                var r=new ClassReader(z.getInputStream(z.getEntry(path)));var c=new ClassNode();r.accept(c,0);
                if(type.equals("DepthCue"))notice(c,Path.of(args[1],PKG+"Look.class"));
                change(c,type);
                var w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);c.accept(w);
                var target=Path.of(args[1],path);Files.createDirectories(target.getParent());Files.write(target,w.toByteArray());
            }
        }
        LocksPatch.patch(args[0],args[1]);
        StormPatch.patch(args[0],args[1]);
        MoonGatePatch.patch(args[0],args[1]);
    }
}
