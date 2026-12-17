package com.foglurker.client;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;

/** Client-only atmosphere: the fog that rolls in while it hunts you, and the jolt when it reveals itself. */
public final class ClientEffects {
    private static float fogTarget;
    /** The light fog that is always there (Overworld), easing in and out with dimension changes. */
    private static float ambient;
    private static float ambientPrev;
    /** What the server says the fog that is always there is (/foglurker fog), 0..1. */
    /** None until a server with the mod says so (a server without it never does, and leaving a world clears it). */
    private static float alwaysFog = 0F;

    public static void setAlwaysFog(float level) {
        alwaysFog = Float.isNaN(level) ? 0F : Mth.clamp(level, 0F, 1F);
    }
    private static float fog;
    private static float fogPrev;
    private static int sinceFogPacket;
    private static int scareTicks;
    private static int scareTotal = 1;
    /** How long its face still shows (a jumpscare), in ticks. */
    private static int faceTicks;
    /** Ticks between heartbeats the server asks for (the night meeting: faster the closer it is); 0 = from the fog. */
    private static int beatGap;
    private static final int FACE_TICKS = 7;
    private static int heartbeatIn;
    private static final ResourceLocation VIGNETTE = ResourceLocation.tryParse("minecraft:textures/misc/vignette.png");

    /** True while a world was loaded last tick, so leaving one always clears what it left behind. */
    private static boolean inWorld;

    private ClientEffects() {
    }

    /** Current fog thickness (0..1) and what it is heading for; for the debug checks. */
    public static float currentFog() {
        return fog;
    }

    public static float fogTargetNow() {
        return fogTarget;
    }

    public static void setFogTarget(float intensity, int heartbeatGap) {
        setFogTarget(intensity);
        beatGap = Mth.clamp(heartbeatGap, 0, 60);
    }

    public static void setFogTarget(float intensity) {
        if (Float.isNaN(intensity)) {
            intensity = 0F; // never let a bad value freeze the fog for the rest of the session
        }
        fogTarget = Mth.clamp(intensity, 0F, 1F);
        sinceFogPacket = 0;
    }

    /** How thick the fog gets when it rushes in for no reason (a jumpscare), 0..1. */
    private static final float SURGE_FOG = 0.92F;
    /** Ticks the fog stays rushed in (counts down; it then lifts slowly, as when it leaves). */
    private static int surgeTicks;

    /** A jumpscare: the fog rushes in around you within about a second, stays a few seconds, then slowly lifts. */
    public static void fogSurge(int holdTicks) {
        if (!FogLurkerConfig.CLIENT.fogEffects.get() || Accessibility.calm()) {
            return; // fog effects switched off on this client
        }
        surgeTicks = Mth.clamp(holdTicks, 0, 20 * 20);
    }

    public static int surgeTicksLeft() {
        return surgeTicks;
    }

    /** A jolt; with {@code face}, its face lunges at the screen for a split second too. */
    public static void scare(int ticks, boolean face) {
        scare(ticks);
        faceTicks = face ? FACE_TICKS : 0;
    }

    public static void scare(int ticks) {
        if (Accessibility.calm()) {
            return; // (the warning is open)
        }
        scareTicks = ticks;
        scareTotal = Math.max(1, ticks);
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT.get(), 1.0F, 1.0F));
    }

    private static void reset() {
        FogWisps.clear();
        fog = fogPrev = fogTarget = 0;
        ambient = ambientPrev = 0;
        alwaysFog = 0F; // the next world's server says how thick its fog is
        scareTicks = 0;
        faceTicks = 0;
        beatGap = 0;
        surgeTicks = 0;
        DisguiseCache.clear();
        Apparitions.clear();
        Hallucinations.clear();
        UnderBed.clear();
        ClientOmens.clear();
        SleepVision.clear(); // (a sleep picture sent while in bed never shows in the next world)
        ChaseMusic.stopNow(); // (a chase never follows you into the next world)
        Footprints.clear();
        TreeApparition.clear();
        CandleOmens.clear();
        WaterReflection.clear();
        AftermathEffects.clear();
        winter = 0F;
        winterPrev = 0F;
        alwaysFog = com.foglurker.world.FogLurkerSavedData.DEFAULT_ALWAYS_FOG / 100F; // (each world sends its own)
    }

    /** The view last told to the server (null: not yet, in this world). */
    private static Boolean sentFirstPerson;

    /** End of every client tick (ClientSetup). */
    public static void onClientTick(Minecraft mc) {
        if (mc.level == null) {
            if (inWorld || fog != 0 || scareTicks != 0) {
                reset(); // also drops the disguise copies and apparitions of the world just left
                inWorld = false;
                sentFirstPerson = null;
            }
            return;
        }
        inWorld = true;
        ChaseMusic.tick(mc);
        FogWisps.preload(mc);
        // Tell the server which view we are in: only looking at it through your own eyes counts (not in F5).
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        if ((sentFirstPerson == null || sentFirstPerson != firstPerson)
                && net.minecraft.client.Minecraft.getInstance().getConnection() != null
                && net.minecraft.client.Minecraft.getInstance().getConnection().hasChannel(com.foglurker.network.CameraPacket.TYPE)) {
            sentFirstPerson = firstPerson;
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.foglurker.network.CameraPacket(firstPerson));
        }
        if (mc.isPaused()) {
            return;
        }
        if (mc.level.getGameTime() % 20 == 0) {
            fogEventsLastSecond = fogEvents;
            fogAppliedLastSecond = fogApplied;
            fogEvents = 0;
            fogApplied = 0;
            DepthFog.tickSecond();
        }
        if (++sinceFogPacket > 80) {
            fogTarget = 0; // the server stopped telling us it is near
            beatGap = 0;
        }
        ambientPrev = ambient;
        float ambientWanted = FogLurkerConfig.CLIENT.fogEffects.get() && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD
                ? alwaysFog : 0F;
        ambient += (ambientWanted - ambient) * 0.02F;
        winterPrev = winter;
        winter = com.foglurker.util.WinterFog.step(winter, winterTarget(mc));
        FogWisps.tick(mc, fogAt(1.0)); // (the aftermath thins or thickens the mist too)
        fogPrev = fog;
        // Rolls in faster than it lifts: thick within ~2 s when it attacks, a slow clear when it leaves.
        // A jumpscare surge rushes in within about a second instead.
        float target = fogTarget;
        boolean surging = surgeTicks > 0;
        if (surging) {
            surgeTicks--;
            target = Math.max(target, SURGE_FOG);
        }
        fog += (target - fog) * (target > fog ? (surging ? 0.1F : 0.06F) : 0.03F);
        if (Math.abs(fog - target) < 0.001F) {
            fog = target;
        }
        if (scareTicks > 0) {
            scareTicks--;
            if (faceTicks > 0) {
                faceTicks--;
            }
            if (scareTicks > 0 && scareTicks % 16 == 0) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT.get(), 1.1F, 0.9F));
            }
        }
        if (mc.level.getGameTime() % 100 == 0) {
            DisguiseCache.cleanup(mc.level);
        }
        Apparitions.tick(mc);
        Hallucinations.tick(mc);
        Footprints.tick(mc);
        TreeApparition.tick(mc);
        CandleOmens.tick(mc);
        WaterReflection.tick(mc);
        AftermathEffects.tick(mc);
        UnderBed.tick(mc);
        ClientOmens.tick(mc);
        // A heartbeat that gets faster and louder the closer it gets (the fog level is how close it is).
        if ((fog > 0.3F || beatGap > 0) && scareTicks <= 0 && FogLurkerConfig.CLIENT.screenEffects.get()) {
            if (beatGap > 0) {
                heartbeatIn = Math.min(heartbeatIn, beatGap); // (it came closer: the next beat comes sooner)
            }
            if (--heartbeatIn <= 0) {
                float closeness = beatGap > 0 ? Mth.clamp((30 - beatGap) / 24F, 0F, 1F) : Mth.clamp((fog - 0.3F) / 0.6F, 0F, 1F);
                heartbeatIn = beatGap > 0 ? beatGap : (int) Mth.lerp(closeness, 44F, 13F);
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT.get(), 0.9F + closeness * 0.2F,
                        0.25F + closeness * 0.6F));
            }
        } else {
            heartbeatIn = 0;
        }
    }

    /** Leaving a world or server (ClientSetup). */
    public static void onLoggingOut() {
        reset();
    }

    // World-fog bookkeeping, so /foglurker debugeverything can tell whether anything blocks it.
    private static int fogEvents;
    private static int fogEventsLastSecond;
    private static int fogApplied;
    private static int fogAppliedLastSecond;
    private static int fogColor = 0xC0C6CE;

    /** Minecraft asked for the world fog this many times in the last second (0 = something skips Forge's fog). */
    public static int fogEventsLastSecond() {
        return fogEventsLastSecond;
    }

    /** ...and this many of those used the creature's fog. */
    public static int fogAppliedLastSecond() {
        return fogAppliedLastSecond;
    }

    /** Set when Minecraft's fog step applied the creature's fog this frame; read (and reset) by {@link DepthFog}. */
    private static boolean worldFogApplied;

    static boolean takeWorldFogApplied() {
        boolean was = worldFogApplied;
        worldFogApplied = false;
        return was;
    }

    // Winter fog (Christmas update): cold places and falling snow, see util/WinterFog. Only through Minecraft's own fog
    // (so a shader pack's fog is left alone), and never in the fog veil or the wisps.
    private static float winter;
    private static float winterPrev;

    private static float winterTarget(Minecraft mc) {
        if (!FogLurkerConfig.CLIENT.fogEffects.get() || !FogLurkerConfig.CLIENT.winterFog.get() || mc.player == null
                || mc.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return 0F;
        }
        net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(mc.player.getEyePosition());
        net.minecraft.world.level.biome.Biome biome = mc.level.getBiome(at).value();
        boolean snowHere = biome.getPrecipitationAt(at) == net.minecraft.world.level.biome.Biome.Precipitation.SNOW;
        return com.foglurker.util.WinterFog.target(biome.coldEnoughToSnow(at), snowHere ? mc.level.getRainLevel(1F) : 0F,
                mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at), FogLurkerConfig.CLIENT.winterFogStrength.get());
    }

    static float winterAt(double partialTick) {
        float pt = (float) partialTick;
        return com.foglurker.util.AftermathMix.winter(Mth.lerp(pt, winterPrev, winter), AftermathEffects.divine(pt),
                AftermathEffects.failed(pt));
    }

    /** The fog to draw in the world: the creature's, or the light fog that is always there, whichever is thicker. */
    static float fogAt(double partialTick) {
        float pt = (float) partialTick;
        return com.foglurker.util.AftermathMix.fog(fogNow(partialTick), Mth.lerp(pt, ambientPrev, ambient),
                AftermathEffects.divine(pt), AftermathEffects.failed(pt));
    }

    private static float fogNow(double partialTick) {
        return Mth.lerp((float) partialTick, fogPrev, fog);
    }

    /**
     * Minecraft's fog for this frame was just worked out (FogRendererMixin): pull it in to the creature's fog. Called for
     * the sky and for the world ({@code terrain}); the distances go straight into the shader fog both read.
     */
    public static void applyFog(net.minecraft.client.Camera camera, boolean terrain, float renderDistance, float partialTick) {
        if (terrain) {
            fogEvents++; // once per frame (the sky pass comes here too)
        }
        if (!FogLurkerConfig.CLIENT.fogEffects.get() || camera.getFluidInCamera() != FogType.NONE) {
            return; // under water, in lava or powder snow Minecraft's own fog is the right one
        }
        float f = Math.max(fogAt(partialTick), winterAt(partialTick));
        if (DepthFog.SIMULATE_NO_WORLD_FOG) {
            return; // dev check only: as if another mod had switched Minecraft's fog off
        }
        if (f < 0.01F) {
            return;
        }
        fogApplied++;
        if (terrain) {
            worldFogApplied = true; // this frame Minecraft's own fog carries it: DepthFog stays out of the way
        }
        // Works the same from 2 to 32 chunks of render distance: see FogCurve.
        float start = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        float end = com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd();
        float far = com.foglurker.util.FogCurve.far(f, renderDistance);
        float near = com.foglurker.util.FogCurve.near(f, far, start);
        net.minecraft.client.player.LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && com.foglurker.armor.FogArmor.hasFullSet(me)) { // a full set of Armour of the Fog sees further
            far = com.foglurker.util.FogCurve.clearFar(far, end);
            near = com.foglurker.util.FogCurve.clearNear(near, far, start);
        }
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogStart(Math.min(start, near));
        com.mojang.blaze3d.systems.RenderSystem.setShaderFogEnd(Math.min(end, far));
        lastFogFar = Math.min(end, far);
    }

    /** How far the creature's fog reached this frame, as set in Minecraft's fog step (DepthFog checks it stuck). */
    private static float lastFogFar = Float.MAX_VALUE;

    static float lastFogFar() {
        return lastFogFar;
    }

    /** The fog colour last worked out (0xRRGGBB), for DepthFog's own fog. */
    static int fogColorRgb() {
        return fogColor;
    }


    public static void applyFogColor(org.joml.Vector4f c, float partialTick) {
        float f = FogLurkerConfig.CLIENT.fogEffects.get() ? fogAt(partialTick) * 0.8F : 0F;
        if (f >= 0.01F) {
            float avg = (c.x + c.y + c.z) / 3F;
            c.x = Mth.lerp(f, c.x, avg * 0.95F);
            c.y = Mth.lerp(f, c.y, avg * 0.98F);
            c.z = Mth.lerp(f, c.z, avg * 1.05F);
            // At night the fog is a dark grey you can see, not plain black.
            float floor = 0.11F * f;
            c.x = Math.max(c.x, floor * 0.95F);
            c.y = Math.max(c.y, floor * 0.98F);
            c.z = Math.max(c.z, floor * 1.05F);
        }
        // Winter fog: the same brightness, a colder, paler colour.
        float w = FogLurkerConfig.CLIENT.fogEffects.get() ? winterAt(partialTick) / com.foglurker.util.WinterFog.MAX * 0.5F : 0F;
        if (w >= 0.01F) {
            float top = Math.max(c.x, Math.max(c.y, c.z));
            c.x = Mth.lerp(w, c.x, top * 0.88F);
            c.y = Mth.lerp(w, c.y, top * 0.94F);
            c.z = Mth.lerp(w, c.z, top);
        }
        // After the Crucifix's scene: darker when it broke free, a touch golden when it was banished (adjusted only here).
        if (FogLurkerConfig.CLIENT.fogEffects.get() && AftermathEffects.active()) {
            float[] t = AftermathEffects.tint(Minecraft.getInstance(), c.x, c.y, c.z, partialTick);
            c.x = t[0];
            c.y = t[1];
            c.z = t[2];
        }
        // Always remember the colour (also before the fog starts) so the screen veil matches the sky now.
        fogColor = ((int) (Mth.clamp(c.x, 0F, 1F) * 255) << 16) | ((int) (Mth.clamp(c.y, 0F, 1F) * 255) << 8)
                | (int) (Mth.clamp(c.z, 0F, 1F) * 255);
    }

    /** The camera jolt when it reveals itself (GameRendererMixin, where Minecraft tilts the view when you are hurt). */
    public static void shakeCamera(com.mojang.blaze3d.vertex.PoseStack pose, float partialTick) {
        float strength = Accessibility.shake();
        if (scareTicks <= 0 || !FogLurkerConfig.CLIENT.screenEffects.get() || strength <= 0F) {
            return;
        }
        float t = scareTicks - partialTick;
        // Scaled by Minecraft's own Distortion Effects slider (0 = no shake at all), and by the screenShake setting.
        float amp = 4.0F * scareTicks / scareTotal * Minecraft.getInstance().options.screenEffectScale().get().floatValue() * strength;
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.sin(t * 1.7F) * amp));
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(Mth.cos(t * 2.3F) * amp * 0.5F));
    }

    /** Dark red pulse when it reveals itself; a faint darkening while the fog is thick. */
    /** Drawn under the hotbar, chat and messages (so "RUN!" stays readable): the fog veil and the dark edges. */
    public static void renderFogOverlay(GuiGraphics graphics, net.minecraft.client.DeltaTracker delta) {
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // The fog veil: a see-through layer of fog over the whole view, thicker toward the edges. It works
        // even when shaders or a rendering mod replace Minecraft's world fog.
        float veil = FogLurkerConfig.CLIENT.fogEffects.get() && FogLurkerConfig.CLIENT.fogOverlay.get() ? fogNow(partialTick) : 0F;
        if (veil > 0.02F) {
            // When real fog is on screen (Minecraft's, or Fog Lurker's own), only a light haze at the edges is added:
            // a flat gray layer over everything is only for when nothing else can show it (a shader pack).
            boolean realFog = DepthFog.worldFogFramesLastSecond() > 0 || DepthFog.framesLastSecond() > 0;
            int base = (int) (Mth.clamp(veil * (realFog ? 0.0F : 0.42F), 0F, 1F) * 255);
            int edge = (int) (Mth.clamp(veil * (realFog ? 0.3F : 0.72F), 0F, 1F) * 255);
            graphics.fill(0, 0, width, height, (base << 24) | fogColor);
            int band = height / 3;
            graphics.fillGradient(0, 0, width, band, ((edge - base) << 24) | fogColor, fogColor & 0xFFFFFF);
            graphics.fillGradient(0, height - band, width, height, fogColor & 0xFFFFFF, ((edge - base) << 24) | fogColor);
        }
        if (!FogLurkerConfig.CLIENT.screenEffects.get()) {
            return;
        }
        // The edges of the screen close in as it gets nearer (same vignette vanilla uses, driven by the fog).
        float dread = Mth.clamp(fogNow(partialTick) * 1.15F, 0F, 1F);
        if (dread > 0.02F) {
            com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
            com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(
                    com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ZERO, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);
            graphics.setColor(dread, dread, dread, 1.0F);
            graphics.blit(VIGNETTE, 0, 0, -90, 0.0F, 0.0F, width, height, width, height);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        }
    }

    /** Drawn over everything: the dark red pulse when it reveals itself. */
    public static void renderOverlay(GuiGraphics graphics, net.minecraft.client.DeltaTracker delta) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        if (!FogLurkerConfig.CLIENT.screenEffects.get() || Minecraft.getInstance().isPaused()) {
            return; // (paused: the jolt and the face wait, rather than stay frozen behind the menu)
        }
        if (scareTicks > 0 && FogLurkerConfig.CLIENT.flashes.get()) {
            float alpha = 0.55F * scareTicks / scareTotal;
            int a = (int) (Mth.clamp(alpha, 0, 1) * 255) << 24;
            graphics.fill(0, 0, width, height, a | 0x2A0000);
        }
        if (faceTicks > 0 && FogLurkerConfig.CLIENT.jumpscareFaces.get()) {
            graphics.fill(0, 0, width, height, 0xB0000000); // darkness behind it: never a bright flash
            SleepVision.face(graphics, width, height, faceTicks / (float) FACE_TICKS);
        }
    }
}
