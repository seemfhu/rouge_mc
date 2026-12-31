package net.minecraftforge.client.event;
import net.minecraft.client.Camera;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
public class RenderLevelStageEvent {
 public static class Stage {
    public static final Stage AFTER_SKY=new Stage(), AFTER_CUTOUT_BLOCKS=new Stage(), AFTER_TRIPWIRE_BLOCKS=new Stage(), AFTER_LEVEL=new Stage();
 }
 public float getPartialTick(){return 0.25f;}
 public Stage getStage(){throw new AssertionError();}
 public int getRenderTick(){throw new AssertionError();}
 public Camera getCamera(){throw new AssertionError();}
 public PoseStack getPoseStack(){throw new AssertionError();}
 public Matrix4f getProjectionMatrix(){throw new AssertionError();}
}
