package com.foglurker.client;

import com.foglurker.config.FogLurkerConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Keeps track of whether the creature's fog really reached the screen, and draws the wisps of mist.
 *
 * <p>On Fabric 1.21.11 the creature's fog goes into Minecraft's own fog step itself (FogRendererMixin), at the last
 * moment before the fog is sent to the graphics card and after other mods have had their say, so Sodium and
 * Distant Horizons keep it. If something still switches the fog off (a shader pack), the fog veil over the screen
 * shows it instead (ClientEffects). When a mod skips Minecraft's fog step, it draws the fog itself from the depth buffer, like the Forge version.</p>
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

    /** Frames in the last second where this drew the fog itself (always 0 in this beta: see the class comment). */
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

    /** Dev only (-Dfoglurker.forceDepthFog=true): always draw the fog here too, to check this path without such mods. */
    private static final boolean FORCE_OWN_FOG = Boolean.getBoolean("foglurker.forceDepthFog");
    /** Dev only, with the switch above: Minecraft's fog step carries none of the creature's fog (like such mods). */
    static final boolean SIMULATE_NO_WORLD_FOG = FORCE_OWN_FOG;
    private static boolean broken;
    @org.jetbrains.annotations.Nullable
    private static com.mojang.blaze3d.pipeline.TextureTarget depthCopy;
    private static final net.minecraft.resources.Identifier DEPTH_TEXTURE = com.foglurker.FogLurkerMod.id("dynamic/depth_fog");
    /** The copy of the depth buffer, handed to the shader as a texture. */
    private static final class DepthCopyTexture extends net.minecraft.client.renderer.texture.AbstractTexture {
        void point(com.mojang.blaze3d.pipeline.TextureTarget target) {
            this.texture = target.getDepthTexture();
            this.textureView = target.getDepthTextureView();
            this.sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache()
                    .getClampToEdge(com.mojang.blaze3d.textures.FilterMode.NEAREST);
        }

        @Override
        public void close() {
            // (the target owns the texture)
        }
    }
    @org.jetbrains.annotations.Nullable
    private static DepthCopyTexture depthTexture;

    static final com.mojang.blaze3d.pipeline.RenderPipeline PIPELINE = com.mojang.blaze3d.pipeline.RenderPipeline.builder(
                    net.minecraft.client.renderer.RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(com.foglurker.FogLurkerMod.id("pipeline/depth_fog"))
            .withVertexShader(com.foglurker.FogLurkerMod.id("core/depth_fog"))
            .withFragmentShader(com.foglurker.FogLurkerMod.id("core/depth_fog"))
            .withSampler("DepthSampler")
            .withBlend(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT)
            .withDepthWrite(false)
            .withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withVertexFormat(com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR,
                    com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS)
            .build();
    private static final net.minecraft.client.renderer.rendertype.RenderType TYPE =
            net.minecraft.client.renderer.rendertype.RenderType.create("foglurker_depth_fog",
                    net.minecraft.client.renderer.rendertype.RenderSetup.builder(PIPELINE)
                            .withTexture("DepthSampler", DEPTH_TEXTURE).createRenderSetup());

    /** At the end of the world's main pass (ClientSetup). */
    static void onEndMain(Camera camera, MultiBufferSource buffers, PoseStack pose, float partialTick) {
        // Some mods skip Minecraft's fog step (Sodium Extra's or OptiFine-style fog switches), and with it the creature's
        // fog: then it is drawn here itself, from the depth of the finished world.
        boolean worldFogDidIt = ClientEffects.takeWorldFogApplied() && !FORCE_OWN_FOG;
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
        if (f >= 0.01F && !worldFogDidIt && !broken) {
            try {
                draw(net.minecraft.client.Minecraft.getInstance(), camera, buffers, f);
                frames++;
            } catch (RuntimeException e) {
                broken = true; // never try again this session: the fog veil over the screen still shows it
                com.foglurker.FogLurkerMod.LOGGER.warn("Fog Lurker: could not draw its own fog ({}); the fog veil still shows it", e.toString());
            }
        }
        // The wisps of mist, on top of the finished world.
        FogWisps.render(camera, buffers, pose, partialTick, f);
    }

    private static void draw(net.minecraft.client.Minecraft mc, Camera camera, MultiBufferSource buffers, float f) {
        com.mojang.blaze3d.pipeline.RenderTarget main = mc.getMainRenderTarget();
        if (depthCopy == null) {
            depthCopy = new com.mojang.blaze3d.pipeline.TextureTarget("Fog Lurker depth copy", main.width, main.height, true);
        } else if (depthCopy.width != main.width || depthCopy.height != main.height) {
            depthCopy.resize(main.width, main.height);
        }
        depthCopy.copyDepthFrom(main);
        if (depthTexture == null) {
            depthTexture = new DepthCopyTexture();
            mc.getTextureManager().register(DEPTH_TEXTURE, depthTexture);
        }
        depthTexture.point(depthCopy); // (again every frame: a resize makes new textures)

        // The same distances the normal path uses: Minecraft's own terrain fog, pulled in by the creature's.
        float vanillaFar = Math.max(mc.gameRenderer.getRenderDistance(), 32F);
        float vanillaNear = vanillaFar - net.minecraft.util.Mth.clamp(vanillaFar / 10F, 4F, 64F);
        float far = com.foglurker.util.FogCurve.far(f, vanillaFar);
        float near = com.foglurker.util.FogCurve.near(f, far, vanillaNear);
        if (mc.player != null && com.foglurker.armor.FogArmor.hasFullSet(mc.player)) { // a full set sees further
            far = com.foglurker.util.FogCurve.clearFar(far, vanillaFar);
            near = com.foglurker.util.FogCurve.clearNear(near, far, vanillaNear);
        }
        int c = ClientEffects.fogColorRgb();
        float r = (c >> 16 & 255) / 255F;
        float g = (c >> 8 & 255) / 255F;
        float b = (c & 255) / 255F;
        // A quad one block in front of the camera, wide enough to cover any field of view (what is off screen is cut).
        org.joml.Vector3fc fw = camera.forwardVector();
        org.joml.Vector3fc up = camera.upVector();
        org.joml.Vector3fc left = camera.leftVector();
        float s = 4F;
        com.mojang.blaze3d.vertex.VertexConsumer bb = buffers.getBuffer(TYPE);
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (float[] k : corners) {
            float x = fw.x() - left.x() * k[0] * s + up.x() * k[1] * s;
            float y = fw.y() - left.y() * k[0] * s + up.y() * k[1] * s;
            float z = fw.z() - left.z() * k[0] * s + up.z() * k[1] * s;
            bb.addVertex(x, y, z).setUv(near, far).setColor(r, g, b, 1F);
        }
    }
}
