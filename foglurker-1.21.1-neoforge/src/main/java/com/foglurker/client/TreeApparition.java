package com.foglurker.client;

import com.foglurker.config.FogLurkerConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Christmas tree apparition (Christmas update, feature 13): a dark spruce, hung with a few small lights and a cold
 * blue lantern on top, standing far off. Drawn on this player's game only, with block models: nothing is placed in the
 * world, nothing can be touched. Gone when they come within {@link #VANISH} blocks, when its time is up, or when they
 * leave the world. One at a time.
 */
public final class TreeApparition {
    /** Gone when they come this close (horizontally). */
    public static final double VANISH = 20;
    /** Never drawn from further than this. */
    static final double RENDER_DISTANCE = 128;

    private record Part(BlockState state, float x, float y, float z, float scale, boolean light) {
    }

    private static BlockPos at;
    private static ClientLevel level;
    private static int left;
    private static List<Part> parts = List.of();

    private TreeApparition() {
    }

    public static boolean showing() {
        return at != null;
    }

    /** @return true if it now stands there (false if one already does, or that place is not loaded here) */
    public static boolean show(BlockPos foot, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || at != null || !mc.level.hasChunkAt(foot)) {
            return false;
        }
        at = foot.immutable();
        level = mc.level;
        left = Math.max(20, Math.min(2400, ticks));
        parts = build(foot);
        return true;
    }

    public static void clear() {
        at = null;
        level = null;
        parts = List.of();
    }

    public static void tick(Minecraft mc) {
        if (at == null) {
            return;
        }
        if (mc.level == null || mc.level != level || mc.player == null || --left <= 0) {
            clear();
            return;
        }
        double dx = mc.player.getX() - (at.getX() + 0.5);
        double dz = mc.player.getZ() - (at.getZ() + 0.5);
        if (dx * dx + dz * dz < VANISH * VANISH) {
            clear(); // walked up to it: there is nothing there
        }
    }

    /** The trunk, the leaves in tiers, the little lights, and the lantern on top (relative to the foot block). */
    private static List<Part> build(BlockPos foot) {
        List<Part> out = new ArrayList<>();
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState();
        out.add(new Part(log, 0, 0, 0, 1, false));
        out.add(new Part(log, 0, 1, 0, 1, false));
        int[][] tiers = {{2, 2}, {3, 1}, {4, 2}, {5, 1}, {6, 0}}; // (height, radius)
        for (int[] tier : tiers) {
            int y = tier[0];
            int r = tier[1];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (r == 2 && Math.abs(dx) + Math.abs(dz) > 3) {
                        continue; // rounded corners
                    }
                    out.add(new Part(leaves, dx, y, dz, 1, false));
                }
            }
        }
        // A few small lights on the outside of the lower tiers, the same for the same spot.
        BlockState[] lights = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(),
                Blocks.SEA_LANTERN.defaultBlockState()};
        long seed = foot.asLong() * 0x9E3779B97F4A7C15L;
        float[][] spots = {{2.55F, 2.4F, 0.3F}, {-2.55F, 2.6F, -0.4F}, {0.4F, 2.3F, 2.55F}, {-0.3F, 2.5F, -2.55F},
                {1.55F, 3.5F, 1.0F}, {-1.55F, 3.4F, 0.5F}, {2.55F, 4.4F, -0.2F}, {-0.5F, 4.6F, 2.55F}, {1.55F, 5.5F, -0.3F}};
        for (int i = 0; i < spots.length; i++) {
            BlockState s = lights[(int) Math.floorMod(seed >>> (i * 3), lights.length)];
            out.add(new Part(s, spots[i][0], spots[i][1], spots[i][2], 0.3F, true));
        }
        out.add(new Part(Blocks.SOUL_LANTERN.defaultBlockState(), 0, 7, 0, 1, true)); // the cold light on top
        return out;
    }

    private static void drawParts(BlockRenderDispatcher blocks, MultiBufferSource.BufferSource buffers, PoseStack pose, Vec3 cam,
                                  int dark, boolean lights, boolean flicker, long t) {
        int i = 0;
        for (Part part : parts) {
            if (part.light() != lights) {
                continue;
            }
            int light = dark;
            if (part.light()) {
                boolean on = !flicker || ((t / 15 + i * 7L) % 5) != 0;
                light = on ? LightTexture.FULL_BRIGHT : dark;
                i++;
            }
            pose.pushPose();
            pose.translate(at.getX() - cam.x + part.x() + 0.5 - part.scale() / 2,
                    at.getY() - cam.y + part.y(),
                    at.getZ() - cam.z + part.z() + 0.5 - part.scale() / 2);
            pose.scale(part.scale(), part.scale(), part.scale());
            blocks.renderSingleBlock(part.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    /** From the render stage after the weather (see DepthFog). */
    public static void render(Camera camera, PoseStack pose) {
        Minecraft mc = Minecraft.getInstance();
        if (at == null || mc.level == null || mc.level != level) {
            return;
        }
        Vec3 cam = camera.getPosition();
        double fx = at.getX() + 0.5;
        double fz = at.getZ() + 0.5;
        if ((fx - cam.x) * (fx - cam.x) + (fz - cam.z) * (fz - cam.z) > RENDER_DISTANCE * RENDER_DISTANCE) {
            return;
        }
        // (The pose already carries the camera's turn: draw with a plain model-view, as the footprints do.)
        var modelView = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.identity();
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        BlockRenderDispatcher blocks = mc.getBlockRenderer();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int dark = LevelRenderer.getLightColor(level, at.above(2)); // (the leaves are as lit as the night round them)
        // The lights flicker slowly, unless flashing effects are off (then they glow steadily).
        boolean flicker = FogLurkerConfig.CLIENT.flashes.get();
        long t = level.getGameTime();
        // The tree itself, in the fog like everything else; then its lights, which the fog does not dim: far off in the
        // dark only the little lights and the cold lantern show.
        drawParts(blocks, buffers, pose, cam, dark, false, flicker, t);
        buffers.endBatch();
        float fogStart = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        float fogEnd = com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(1_000_000F);
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(1_000_001F);
        drawParts(blocks, buffers, pose, cam, dark, true, flicker, t);
        buffers.endBatch();
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(fogStart);
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(fogEnd);
        modelView.popMatrix();
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
    }
}
