package com.foglurker.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;

/**
 * NeoForge only: the world's fog as it was during the world's render (saved at the weather stage), put back for what
 * the mod draws at the end of the world (see ClientSetup). Without it that is drawn with no fog at all on NeoForge.
 */
final class WorldFog {
    private static boolean saved;
    private static float start;
    private static float end;
    private static FogShape shape = FogShape.SPHERE;
    private static final float[] COLOR = new float[4];

    private WorldFog() {
    }

    static void save() {
        start = RenderSystem.getShaderFogStart();
        end = RenderSystem.getShaderFogEnd();
        shape = RenderSystem.getShaderFogShape();
        float[] c = RenderSystem.getShaderFogColor();
        System.arraycopy(c, 0, COLOR, 0, Math.min(4, c.length));
        saved = true;
    }

    /** Puts the saved fog back (once per frame: the next frame saves it again). */
    static void restore() {
        if (!saved) {
            return;
        }
        saved = false;
        RenderSystem.setShaderFogStart(start);
        RenderSystem.setShaderFogEnd(end);
        RenderSystem.setShaderFogShape(shape);
        RenderSystem.setShaderFogColor(COLOR[0], COLOR[1], COLOR[2], COLOR[3]);
    }
}
