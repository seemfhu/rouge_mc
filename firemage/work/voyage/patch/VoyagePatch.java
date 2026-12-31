import java.util.*;
import jdk.internal.org.objectweb.asm.tree.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Reuse the existing two-phase passage and receipt. Only the client presentation
 * and initial wait of an endless return change. Prize delivery remains untouched. */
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
        // Give the cloud-only tail the same low-graphics compatibility path
        // as a floor change, without changing mode 4's arrival or prize ACK.
        for(String name:List.of("hud","render","bridge")){
            var m=Apply.get(tide,name);
            for(var ins:m.instructions.toArray())if(ins instanceof FieldInsnNode f&&f.getOpcode()==GETFIELD&&f.owner.equals(CLIP)&&f.name.equals("mode")){
                m.instructions.set(f,Apply.call(SCREEN,"renderMode","(L"+CLIP+";)I"));
            }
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
