package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/**
 * The wrong reflection (Christmas feature 17): a tall dark figure lying on still water, upside down, its feet on the far
 * side where nothing stands. A single flat textured quad on the water's surface, drawn after the world: no reflection
 * rendering, no entity, the camera untouched. Skipped with a shader pack (it would not match their water) and when
 * switched off. It ripples, fades in and out, and goes at once if they come close.
 */
public final class WaterReflection {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FogLurkerMod.MOD_ID, "textures/misc/reflection_silhouette.png");
    private static final boolean SHADER_PACK_MOD = net.minecraftforge.fml.ModList.get() != null
            && (net.minecraftforge.fml.ModList.get().isLoaded("oculus") || net.minecraftforge.fml.ModList.get().isLoaded("iris"));
    /** The water's surface sits this high in a source block. */
    private static final double SURFACE = 8.0 / 9.0 + 0.015;

    @Nullable
    private static BlockPos far;
    @Nullable
    private static BlockPos near;
    private static int age;
    private static int total;

    private WaterReflection() {
    }

    public static boolean supported() {
        return !SHADER_PACK_MOD && FogLurkerConfig.CLIENT.reflections.get();
    }

    public static void show(long[] strip, int ticks) {
        if (strip.length < 2 || !supported()) {
            return;
        }
        far = BlockPos.of(strip[0]);
        near = BlockPos.of(strip[1]);
        age = 0;
        total = Math.max(40, Math.min(400, ticks));
    }

    public static boolean showing() {
        return far != null;
    }

    static void tick(Minecraft mc) {
        if (far == null || mc.player == null || mc.level == null) {
            return;
        }
        age++;
        // Too close, or the water is gone: it goes, quickly.
        if (mc.player.position().distanceToSqr(Vec3.atCenterOf(near)) < 16 || !mc.level.getFluidState(far).isSource()) {
            total = Math.min(total, age + 12);
        }
        if (age >= total) {
            clear();
        }
    }

    public static void clear() {
        far = null;
        near = null;
        age = 0;
    }

    public static void render(Camera camera, Matrix4f pose, float partialTick) {
        if (far == null || near == null || !supported()) {
            return;
        }
        float t = age + partialTick;
        float alpha = Math.min(Math.min(1F, t / 25F), Math.max(0F, (total - t) / 30F)) * 0.85F;
        if (alpha <= 0.01F) {
            return;
        }
        Vec3 cam = camera.getPosition();
        double y = far.getY() + SURFACE;
        double fx = far.getX() + 0.5, fz = far.getZ() + 0.5;
        double dx = near.getX() + 0.5 - fx, dz = near.getZ() + 0.5 - fz;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-3) {
            return;
        }
        dx /= len;
        dz /= len;
        // Feet just past the far edge, head towards them: as a figure on the far bank would lie on the water.
        double length = len + 2.8; // (a tall figure: its reflection reaches well past the strip towards them)
        double half = 0.85;
        double sx = -dz * half, sz = dx * half;
        double feetX = fx - dx * 0.7, feetZ = fz - dz * 0.7;
        double headX = feetX + dx * length, headZ = feetZ + dz * length;
        float ripple = Mth.sin(t * 0.13F) * 0.09F; // (the head end sways with the water)
        double rx = -dz * ripple, rz = dx * ripple;
        float c = 0.03F;
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        // Texture: head at v=0, feet at v=1.
        bb.vertex(pose, (float) (feetX - sx - cam.x), (float) (y - cam.y), (float) (feetZ - sz - cam.z)).uv(0F, 1F).color(c, c, c + 0.02F, alpha).endVertex();
        bb.vertex(pose, (float) (feetX + sx - cam.x), (float) (y - cam.y), (float) (feetZ + sz - cam.z)).uv(1F, 1F).color(c, c, c + 0.02F, alpha).endVertex();
        bb.vertex(pose, (float) (headX + sx + rx - cam.x), (float) (y - cam.y), (float) (headZ + sz + rz - cam.z)).uv(1F, 0F).color(c, c, c + 0.02F, alpha).endVertex();
        bb.vertex(pose, (float) (headX - sx + rx - cam.x), (float) (y - cam.y), (float) (headZ - sz + rz - cam.z)).uv(0F, 0F).color(c, c, c + 0.02F, alpha).endVertex();
        var built = bb.end();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity(); // (the vertices already carry the camera's turn)
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(built);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
    }
}
