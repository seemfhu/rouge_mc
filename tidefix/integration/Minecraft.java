package net.minecraft.client;
import com.mojang.blaze3d.pipeline.RenderTarget;
public class Minecraft{
    public net.minecraft.client.multiplayer.ClientLevel f_91073_=new net.minecraft.client.multiplayer.ClientLevel();
    public net.minecraft.client.player.LocalPlayer f_91074_=new net.minecraft.client.player.LocalPlayer();
    public net.minecraft.client.gui.screens.Screen f_91080_;
    public net.minecraft.client.renderer.LevelRenderer f_91060_=new net.minecraft.client.renderer.LevelRenderer();
    static final Minecraft LIVE=new Minecraft();
    public static Minecraft m_91087_(){return LIVE;}
    public RenderTarget m_91385_(){return new RenderTarget();}
}
