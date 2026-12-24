package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.world.FootprintTrails;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Draws the mysterious footprints (see world/FootprintTrails) on this player's game: flat prints lying on the snow,
 * appearing one after another as if something walked up just now, then fading. Nothing is placed in the world.
 */
public final class Footprints {
    private static final ResourceLocation TEXTURE = FogLurkerMod.id("textures/misc/footprint.png");
    private static final FootprintTrails.Store STORE = new FootprintTrails.Store();
    /** The world they were made in (a new world or dimension drops them). */
    private static ClientLevel level;

    private Footprints() {
    }

    public static void add(long[] data, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        List<FootprintTrails.Print> prints = FootprintTrails.decode(data);
        if (mc.level == null || prints.isEmpty()) {
            return;
        }
        if (level != mc.level) {
            STORE.clear();
            level = mc.level;
        }
        STORE.add(new FootprintTrails.Trail(prints, ticks));
    }

    public static void clear() {
        STORE.clear();
        level = null;
    }

    public static int trails() {
        return STORE.trails().size();
    }

    public static void tick(Minecraft mc) {
        if (STORE.trails().isEmpty()) {
            return;
        }
        if (mc.level == null || mc.level != level) {
            clear();
            return;
        }
        STORE.tick();
    }

    /** From the render stage after the weather (see DepthFog). */
    public static void render(Camera camera, Matrix4f pose) {
        Minecraft mc = Minecraft.getInstance();
        if (STORE.trails().isEmpty() || mc.level == null || mc.level != level) {
            return;
        }
        Vec3 cam = camera.getPosition();
        double maxSq = FootprintTrails.RENDER_DISTANCE * FootprintTrails.RENDER_DISTANCE;
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int quads = 0;
        for (FootprintTrails.Trail t : STORE.trails()) {
            float alpha = t.alpha() * 0.9F;
            List<FootprintTrails.Print> prints = t.prints;
            int shown = t.shown();
            for (int i = 0; i < shown; i++) {
                FootprintTrails.Print p = prints.get(i);
                // Facing along the trail; left and right feet side by side.
                FootprintTrails.Print a = prints.get(Math.max(0, i - 1));
                FootprintTrails.Print b = prints.get(Math.min(prints.size() - 1, i + 1));
                double fx = b.x() - a.x();
                double fz = b.z() - a.z();
                double len = Math.sqrt(fx * fx + fz * fz);
                if (len < 1e-4) {
                    fx = 0;
                    fz = 1;
                } else {
                    fx /= len;
                    fz /= len;
                }
                double side = (i % 2 == 0 ? 0.17 : -0.17);
                double x = p.x() - fz * side;
                double z = p.z() + fx * side;
                double y = surface(mc.level, p) + 0.012; // (just above the snow, so it never flickers into it)
                if ((x - cam.x) * (x - cam.x) + (y - cam.y) * (y - cam.y) + (z - cam.z) * (z - cam.z) > maxSq) {
                    continue;
                }
                // 0.26 wide, 0.42 long, toe forward.
                float hw = 0.13F;
                float hl = 0.21F;
                float ax = (float) (-fz * hw), az = (float) (fx * hw); // across
                float lx = (float) (fx * hl), lz = (float) (fz * hl);  // along
                float px = (float) (x - cam.x), py = (float) (y - cam.y), pz = (float) (z - cam.z);
                float c = 0.48F; // (a blue-grey hollow in the white)
                bb.vertex(pose, px - ax - lx, py, pz - az - lz).uv(0F, 1F).color(c, c + 0.03F, c + 0.1F, alpha).endVertex();
                bb.vertex(pose, px + ax - lx, py, pz + az - lz).uv(1F, 1F).color(c, c + 0.03F, c + 0.1F, alpha).endVertex();
                bb.vertex(pose, px + ax + lx, py, pz + az + lz).uv(1F, 0F).color(c, c + 0.03F, c + 0.1F, alpha).endVertex();
                bb.vertex(pose, px - ax + lx, py, pz - az + lz).uv(0F, 0F).color(c, c + 0.03F, c + 0.1F, alpha).endVertex();
                quads++;
            }
        }
        var built = bb.end();
        if (quads == 0) {
            built.release();
            return;
        }
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity(); // the vertices already carry the camera's turn (pose)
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

    /** The top of the snow at a print (a snow layer's own height, or the top of the block under it). */
    private static double surface(ClientLevel level, FootprintTrails.Print p) {
        BlockPos pos = BlockPos.containing(p.x(), p.y(), p.z());
        BlockState s = level.getBlockState(pos);
        var shape = s.getShape(level, pos);
        return shape.isEmpty() ? pos.getY() : pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
    }
}
