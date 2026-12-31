package io.embercrypt.mixin;

import java.lang.reflect.Method;

/** Run the packaged handler. No mixin transformation or actual OpenGL context here. */
public final class OffsetHook extends VaultChunkOffset {
    private final Method handler;
    public OffsetHook() throws Exception {
        handler = VaultChunkOffset.class.getDeclaredMethod("embercrypt$height",float.class,float.class,float.class);
        handler.setAccessible(true);
    }
    public float apply(float x, float y, float z) throws Exception {
        return (float)handler.invoke(this,x,y,z);
    }
}
