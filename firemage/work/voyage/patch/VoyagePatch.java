import java.util.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Keep the two-phase passage, real world render stage and server receipt. */
public final class VoyagePatch {
    static final String BASE="io/embercrypt/", CLIENT=BASE+"client/", SCREEN=CLIENT+"VoyageScreen",
        HOLD=BASE+"VoyageHold", WAIT=BASE+"Passage$Wait", EXIT=BASE+"Passage$Exit", CLIP=CLIENT+"FloorTide$Clip";
    static void expose(Map<String,ClassNode> classes,String name){
        for(var c:classes.values())for(var row:c.innerClasses)if(row.name.equals(name))row.access&=~ACC_PRIVATE;
    }
    static void fields(ClassNode c,String... names){
        for(var f:c.fields)if(Arrays.asList(names).contains(f.name))f.access&=~ACC_PRIVATE;
    }
    public static void patch(Map<String,ClassNode> classes){
        for(String name:List.of(WAIT,EXIT,CLIP))expose(classes,name);
        var server=classes.get(BASE+"Passage");
        fields(server,"trips");
        var join=Apply.get(classes.get(WAIT),"join");
        int sent=0;
        for(var ins:join.instructions.toArray())if(ins instanceof MethodInsnNode call&&call.owner.equals(BASE+"VaultNet")&&call.name.equals("cue")){
            join.instructions.insertBefore(call,new VarInsnNode(ALOAD,0));
            join.instructions.set(call,Apply.call(HOLD,"send",call.desc.replace(")V","L"+WAIT+";)V")));
            sent++;
        }
        if(sent!=1)throw new IllegalStateException("Voyage cue mismatch");
        var decide=Apply.get(classes.get(BASE+"Departure"),"decide");
        InsnList lease=new InsnList();lease.add(new VarInsnNode(ALOAD,0));lease.add(new VarInsnNode(ALOAD,1));
        lease.add(Apply.call(HOLD,"keep",decide.desc));decide.instructions.insert(lease);

        var tide=classes.get(CLIENT+"FloorTide");
        fields(tide,"clip");
        var clip=classes.get(CLIP);
        for(var f:clip.fields)if(f.name.equals("surface"))f.access&=~ACC_FINAL;
        // Incoming begin and arrive use the very same queue, including in
        // ScreenEvent.Render.Pre while a dimension is being loaded.
        var receive=Apply.get(tide,"receive");
        receive.name="voyage$receive";
        var wrapper=new MethodNode(ACC_STATIC,"receive",receive.desc,null,null);
        wrapper.visitVarInsn(ALOAD,0);wrapper.visitVarInsn(LLOAD,1);
        wrapper.instructions.add(Apply.call(SCREEN,"receive",receive.desc));wrapper.visitInsn(RETURN);
        tide.methods.add(wrapper);
        Apply.get(tide,"logout").instructions.insert(Apply.call(SCREEN,"logout","()V"));
        // The original scene fallback is removed. Only skywake or the regular
        // floor clouds can render the return. No null event from a GUI preview.
        var paint=Apply.get(clip,"paint");
        paint.instructions.clear();paint.tryCatchBlocks.clear();paint.localVariables=null;
        for(int i=0;i<3;i++)paint.visitVarInsn(ALOAD,i);
        paint.instructions.add(Apply.call(SCREEN,"paint","(L"+CLIP+";"+paint.desc.substring(1)));
        paint.visitInsn(RETURN);
        int gates=0;
        for(String name:List.of("hud","render","bridge")){
            var m=Apply.get(tide,name);
            for(var ins:m.instructions.toArray()){
                if(ins instanceof FieldInsnNode f&&f.getOpcode()==GETFIELD&&f.owner.equals(CLIP)&&f.name.equals("mode"))
                    m.instructions.set(f,Apply.call(SCREEN,"renderMode","(L"+CLIP+";)I"));
                if(ins instanceof MethodInsnNode call&&call.owner.equals(CLIP)&&call.name.equals("cover")){
                    m.instructions.set(call,Apply.call(SCREEN,"cover","(L"+CLIP+";)V"));gates++;
                }
            }
        }
        if(gates!=2)throw new IllegalStateException("Return gate count "+gates);
        for(var ins:Apply.get(tide,"skip").instructions)if(ins instanceof MethodInsnNode call&&call.name.equals("active")){
            call.owner=SCREEN;call.name="canSkip";
        }
        // 0.10.0 Rules.cameraAge(age,true) starts at the beginning of the
        // dolly. The old bridge skipped all eight seconds of camera keys.
        var film=classes.get(CLIENT+"SkywakeFilm");
        int keys=0;
        for(var ins:Apply.get(film,"draw").instructions)if(ins instanceof LdcInsnNode l&&Float.valueOf(8f).equals(l.cst)){
            l.cst=0f;keys++;
        }
        if(keys!=1)throw new IllegalStateException("Skywake camera mismatch");
        // Use the fog ending for this return without editing Skywake's own config.
        var init=Apply.get(film,"<init>");
        for(var ins:init.instructions.toArray())if(ins instanceof FieldInsnNode f&&f.getOpcode()==PUTFIELD&&f.name.equals("mistEnding")){
            var fog=new InsnList();fog.add(new InsnNode(POP));fog.add(new InsnNode(ICONST_1));
            init.instructions.insertBefore(ins,fog);
        }

        var flow=Apply.get(classes.get(CLIENT+"TacticalFlow"),"tick");
        InsnList watch=new InsnList();watch.add(new VarInsnNode(ALOAD,0));watch.add(new VarInsnNode(ILOAD,1));
        watch.add(Apply.call(SCREEN,"watch",flow.desc));flow.instructions.insert(watch);
        int victory=0,receipt=0;
        for(var ins:flow.instructions.toArray())if(ins instanceof MethodInsnNode call&&call.owner.equals(CLIENT+"TacticalScreen")){
            if(call.name.equals("victory")){call.owner=SCREEN;victory++;}
            if(call.name.equals("open")){call.owner=SCREEN;receipt++;}
        }
        if(victory!=2||receipt<1)throw new IllegalStateException("Voyage screen mismatch");
    }
}
