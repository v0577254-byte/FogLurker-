package com.foglurker.client;

import com.foglurker.config.FogLurkerConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;

/**
 * Keeps track of whether the creature's fog really reached the screen, and draws the wisps of mist.
 *
 * <p>On Fabric 1.21.1 the creature's fog goes into Minecraft's own fog step itself (FogRendererMixin), at the last
 * moment before the fog is sent to the graphics card and after other mods have had their say, so Sodium and
 * Distant Horizons keep it. If something still switches the fog off (a shader pack), the fog veil over the screen
 * shows it instead (ClientEffects). When Minecraft's fog step is skipped or pushed away, it draws the fog itself from the depth buffer, like the Forge version.</p>
 */
public final class DepthFog {
    /** Shader packs replace the whole picture: there, the fog veil over the screen does the job. */
    static final boolean SHADER_PACK_MOD = FabricLoader.getInstance().isModLoaded("iris")
            || FabricLoader.getInstance().isModLoaded("oculus");

    private static int frames;
    private static int framesLastSecond;
    private static int worldFrames;
    private static int worldFramesLastSecond;

    private DepthFog() {
    }

    /** How many wisps of mist are out (debug and tests). */
    public static int wispCount() {
        return FogWisps.count();
    }

    /** Frames in the last second where this drew the fog itself (because Minecraft's fog step did not carry it). */
    public static int framesLastSecond() {
        return framesLastSecond;
    }

    static void tickSecond() {
        framesLastSecond = frames;
        frames = 0;
        worldFramesLastSecond = worldFrames;
        worldFrames = 0;
    }

    /** Frames in the last second where Minecraft's own fog really showed the creature's fog. */
    public static int worldFogFramesLastSecond() {
        return SHADER_PACK_MOD ? 0 : worldFramesLastSecond;
    }

    @org.jetbrains.annotations.Nullable
    private static net.minecraft.client.renderer.ShaderInstance shader;
    @org.jetbrains.annotations.Nullable
    private static com.mojang.blaze3d.pipeline.TextureTarget depthCopy;
    private static boolean broken;
    /** Scratch matrix for {@link #draw} (render thread only: no new matrix every frame). */
    private static final org.joml.Matrix4f INV_VIEW_ROT = new org.joml.Matrix4f();
    /** Dev only (-Dfoglurker.forceDepthFog=true): always draw the fog here too, to check this path without such mods. */
    private static final boolean FORCE_OWN_FOG = Boolean.getBoolean("foglurker.forceDepthFog");
    /** Dev only, with the switch above: Minecraft's fog step carries none of the creature's fog (like such mods). */
    static final boolean SIMULATE_NO_WORLD_FOG = FORCE_OWN_FOG;

    /** The full-screen fog shader (registered in ClientSetup). */
    static void setShader(net.minecraft.client.renderer.ShaderInstance s) {
        shader = s;
    }

    /** At the end of the world's main pass (ClientSetup). */
    static void onEndMain(Camera camera, org.joml.Matrix4f pose, org.joml.Matrix4f projection, float partialTick) {
        Footprints.render(camera, pose); // (not fog: drawn whatever the fog settings)
        com.mojang.blaze3d.vertex.PoseStack stack = new com.mojang.blaze3d.vertex.PoseStack();
        stack.last().pose().set(pose);
        TreeApparition.render(camera, stack);
        Hallucinations.render(camera, stack);
        WaterReflection.render(camera, pose, partialTick);
        // Minecraft's fog step ran with the creature's fog... and nothing changed it afterwards. Some mods skip that
        // step (Sodium Extra's or OptiFine-style fog switches), and Distant Horizons lets it run and then pushes the
        // fog out of sight: then the creature's fog is drawn here itself, from the depth of the finished world.
        boolean worldFogDidIt = !FORCE_OWN_FOG && ClientEffects.takeWorldFogApplied()
                && com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd() <= ClientEffects.lastFogFar() + 2F;
        if (worldFogDidIt) {
            worldFrames++;
        }
        if (!FogLurkerConfig.CLIENT.fogEffects.get()) {
            return;
        }
        float f = ClientEffects.fogAt(partialTick);
        if (camera.getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) {
            return; // under water or lava Minecraft's own fog is the right one
        }
        if (SHADER_PACK_MOD) {
            return; // a shader pack draws its own world: wisps drawn over it float in front of everything (as on Forge)
        }
        if (f >= 0.01F && !worldFogDidIt && !broken && shader != null) {
            try {
                draw(net.minecraft.client.Minecraft.getInstance(), projection, pose, f);
                frames++;
            } catch (RuntimeException e) {
                broken = true; // never try again this session: the fog veil over the screen still shows it
                com.foglurker.FogLurkerMod.LOGGER.warn("Fog Lurker: could not draw its own fog ({}); the fog veil still shows it", e.toString());
            }
        }
        // The wisps of mist, on top of the finished world.
        FogWisps.render(camera, pose, partialTick, f);
    }

    private static void draw(net.minecraft.client.Minecraft mc, org.joml.Matrix4f proj, org.joml.Matrix4f view, float f) {
        com.mojang.blaze3d.pipeline.RenderTarget main = mc.getMainRenderTarget();
        if (depthCopy == null) {
            depthCopy = new com.mojang.blaze3d.pipeline.TextureTarget(main.width, main.height, true, net.minecraft.client.Minecraft.ON_OSX);
        } else if (depthCopy.width != main.width || depthCopy.height != main.height) {
            depthCopy.resize(main.width, main.height, net.minecraft.client.Minecraft.ON_OSX);
        }
        depthCopy.copyDepthFrom(main);
        main.bindWrite(false);

        // The same distances the normal path uses: Minecraft's own terrain fog, pulled in by the creature's.
        float vanillaFar = Math.max(mc.gameRenderer.getRenderDistance(), 32F);
        float vanillaNear = vanillaFar - net.minecraft.util.Mth.clamp(vanillaFar / 10F, 4F, 64F);
        float far = com.foglurker.util.FogCurve.far(f, vanillaFar);
        float near = com.foglurker.util.FogCurve.near(f, far, vanillaNear);
        if (mc.player != null && com.foglurker.armor.FogArmor.hasFullSet(mc.player)) { // a full set sees further
            far = com.foglurker.util.FogCurve.clearFar(far, vanillaFar);
            near = com.foglurker.util.FogCurve.clearNear(near, far, vanillaNear);
        }
        float zNear = proj.m32() / (proj.m22() - 1F);
        float zFar = proj.m32() / (proj.m22() + 1F);
        int c = ClientEffects.fogColorRgb();

        net.minecraft.client.renderer.ShaderInstance s = shader;
        s.setSampler("DepthSampler", depthCopy.getDepthTextureId());
        s.safeGetUniform("VeilColor").set((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F);
        s.safeGetUniform("ProjScale").set(1F / proj.m00(), 1F / proj.m11());
        s.safeGetUniform("Planes").set(zNear, zFar);
        s.safeGetUniform("FogRange").set(near, far);
        s.safeGetUniform("Alphas").set(1F, 1F);
        org.joml.Matrix4f invViewRot = INV_VIEW_ROT.set(view);
        invViewRot.setTranslation(0F, 0F, 0F);
        s.safeGetUniform("InvViewRot").set(invViewRot.invert());

        com.mojang.blaze3d.systems.RenderSystem.setShader(() -> s);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        com.mojang.blaze3d.systems.RenderSystem.disableCull();
        com.mojang.blaze3d.vertex.BufferBuilder bb = com.mojang.blaze3d.vertex.Tesselator.getInstance()
                .begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION);
        bb.addVertex(-1, -1, 0);
        bb.addVertex(1, -1, 0);
        bb.addVertex(1, 1, 0);
        bb.addVertex(-1, 1, 0);
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(bb.buildOrThrow());
        com.mojang.blaze3d.systems.RenderSystem.enableCull();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }
}
