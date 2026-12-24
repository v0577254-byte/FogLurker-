package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.registry.ModSounds;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only atmosphere: the fog that rolls in while it hunts you, and the jolt when it reveals itself. */
@Mod.EventBusSubscriber(modid = FogLurkerMod.MOD_ID, value = Dist.CLIENT)
public final class ClientEffects {
    private static float fogTarget;
    /** The light fog that is always there (Overworld), easing in and out with dimension changes. */
    private static float ambient;
    private static float ambientPrev;
    /** What the server says the fog that is always there is (/foglurker fog), 0..1. */
    private static float alwaysFog = com.foglurker.world.FogLurkerSavedData.DEFAULT_ALWAYS_FOG / 100F;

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

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        WarningScreen.tick(mc);
        WorldSetupScreen.tick(mc);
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
        // Tell the server which view we are in: only looking at it through your own eyes counts (not in F5).
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        if (mc.getConnection() != null && (sentFirstPerson == null || sentFirstPerson != firstPerson)
                && com.foglurker.network.ModNetwork.CHANNEL.isRemotePresent(mc.getConnection().getConnection())) {
            sentFirstPerson = firstPerson;
            com.foglurker.network.ModNetwork.CHANNEL.sendToServer(new com.foglurker.network.CameraPacket(firstPerson));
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
        // Rolls in faster than it lifts: thick within ~2 s when it attacks, a slow clear when it leaves. A jumpscare surge
        // rushes in within about a second instead.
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

    /** The seasonal title screen's switch (see SeasonalMenu). */
    @SubscribeEvent
    public static void onScreenInit(net.minecraftforge.client.event.ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.TitleScreen && SeasonalMenu.initialize()) {
            event.addListener(SeasonalMenu.button());
        }
        WarningScreen.onScreenInit(event.getScreen()); // (the warning before a new world is made)
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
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

    /**
     * The fog to draw in the world: the creature's, or the light fog that is always there, whichever is thicker; then
     * the Crucifix's aftermath, if any (see util/AftermathMix for the order).
     */
    static float fogAt(double partialTick) {
        float pt = (float) partialTick;
        return com.foglurker.util.AftermathMix.fog(fogNow(partialTick), Mth.lerp(pt, ambientPrev, ambient),
                AftermathEffects.divine(pt), AftermathEffects.failed(pt));
    }

    static int fogColorRgb() {
        return fogColor;
    }

    private static float fogNow(double partialTick) {
        return Mth.lerp((float) partialTick, fogPrev, fog);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        boolean terrain = event.getMode() == net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN;
        if (terrain) {
            fogEvents++; // once per frame (the sky pass fires this event too)
        }
        if (!FogLurkerConfig.CLIENT.fogEffects.get() || event.getType() != FogType.NONE) {
            return;
        }
        float f = Math.max(fogAt(event.getPartialTick()), winterAt(event.getPartialTick()));
        if (f < 0.01F) {
            return;
        }
        fogApplied++;
        if (terrain) {
            worldFogApplied = true; // this frame Minecraft's own fog carries it: DepthFog stays out of the way
        }
        // Works the same from 2 to 32 chunks of render distance: see FogCurve.
        float far = com.foglurker.util.FogCurve.far(f, event.getFarPlaneDistance());
        float near = com.foglurker.util.FogCurve.near(f, far, event.getNearPlaneDistance());
        net.minecraft.client.player.LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && com.foglurker.armor.FogArmor.hasFullSet(me)) { // a full set of Armour of the Fog sees further
            far = com.foglurker.util.FogCurve.clearFar(far, event.getFarPlaneDistance());
            near = com.foglurker.util.FogCurve.clearNear(near, far, event.getNearPlaneDistance());
        }
        lastFar = far;
        event.setFarPlaneDistance(far);
        event.setNearPlaneDistance(near);
        event.setCanceled(true); // required for the new distances to apply
    }

    private static float lastFar = -1F;

    /** The fog distance drawn most recently (debug). */
    public static float lastFogFar() {
        return lastFar;
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float f = FogLurkerConfig.CLIENT.fogEffects.get() ? fogAt(event.getPartialTick()) * 0.8F : 0F;
        if (f >= 0.01F) {
            float avg = (event.getRed() + event.getGreen() + event.getBlue()) / 3F;
            event.setRed(Mth.lerp(f, event.getRed(), avg * 0.95F));
            event.setGreen(Mth.lerp(f, event.getGreen(), avg * 0.98F));
            event.setBlue(Mth.lerp(f, event.getBlue(), avg * 1.05F));
            // At night the fog is a dark grey you can see, not plain black.
            float floor = 0.11F * f;
            event.setRed(Math.max(event.getRed(), floor * 0.95F));
            event.setGreen(Math.max(event.getGreen(), floor * 0.98F));
            event.setBlue(Math.max(event.getBlue(), floor * 1.05F));
        }
        // Winter fog: the same brightness, a colder, paler colour.
        float w = FogLurkerConfig.CLIENT.fogEffects.get() ? winterAt(event.getPartialTick()) / com.foglurker.util.WinterFog.MAX * 0.5F : 0F;
        if (w >= 0.01F) {
            float top = Math.max(event.getRed(), Math.max(event.getGreen(), event.getBlue()));
            event.setRed(Mth.lerp(w, event.getRed(), top * 0.88F));
            event.setGreen(Mth.lerp(w, event.getGreen(), top * 0.94F));
            event.setBlue(Mth.lerp(w, event.getBlue(), top));
        }
        // After the Crucifix's scene: darker when it broke free, a touch golden when it was banished (adjusted only here).
        if (FogLurkerConfig.CLIENT.fogEffects.get() && AftermathEffects.active()) {
            float[] t = AftermathEffects.tint(Minecraft.getInstance(), event.getRed(), event.getGreen(), event.getBlue(),
                    (float) event.getPartialTick());
            event.setRed(t[0]);
            event.setGreen(t[1]);
            event.setBlue(t[2]);
        }
        // Always remember the colour (also before the fog starts) so the screen veil matches the sky now.
        fogColor = ((int) (Mth.clamp(event.getRed(), 0F, 1F) * 255) << 16) | ((int) (Mth.clamp(event.getGreen(), 0F, 1F) * 255) << 8)
                | (int) (Mth.clamp(event.getBlue(), 0F, 1F) * 255);
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float strength = Accessibility.shake();
        if (scareTicks <= 0 || !FogLurkerConfig.CLIENT.screenEffects.get() || strength <= 0F) {
            return;
        }
        float t = scareTicks - (float) event.getPartialTick();
        // Scaled by Minecraft's own Distortion Effects slider (0 = no shake at all).
        // (and by the screenShake setting)
        float amp = 4.0F * scareTicks / scareTotal * Minecraft.getInstance().options.screenEffectScale().get().floatValue() * strength;
        event.setRoll(event.getRoll() + Mth.sin(t * 1.7F) * amp);
        event.setYaw(event.getYaw() + Mth.cos(t * 2.3F) * amp * 0.5F);
    }

    /** Dark red pulse when it reveals itself; a faint darkening while the fog is thick. */
    /** Drawn under the hotbar, chat and messages (so "RUN!" stays readable): the fog veil and the dark edges. */
    public static void renderFogOverlay(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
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
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            graphics.setColor(dread, dread, dread, 1.0F);
            graphics.blit(VIGNETTE, 0, 0, -90, 0.0F, 0.0F, width, height, width, height);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
        }
    }

    /** Drawn over everything: the dark red pulse when it reveals itself. */
    public static void renderOverlay(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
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
