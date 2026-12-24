package com.foglurker.test;

import com.foglurker.FogLurkerMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Dev-only load-time check (never shipped): ./gradlew runClient -PfoglurkerLoadTest=NAME. Times game start to the
 * title screen, then creates a new world NAME (fixed seed) and times it until the player stands in it, then measures
 * 30 s in the world (server tick time, frames per second). Writes run/loadtest_NAME.txt and quits.
 */
@Mod.EventBusSubscriber(modid = FogLurkerMod.MOD_ID, value = Dist.CLIENT)
public final class LoadTimeProbe {
    private static final String NAME = System.getProperty("foglurker.loadtest", "");
    private static final long SEED = 20261211L;
    private static final int MEASURE_TICKS = 20 * 30;

    private static long jvmStart;
    private static long titleAt = -1;
    private static long createAt = -1;
    private static long inWorldAt = -1;
    private static int worldTicks;
    private static long fpsSum;
    private static int fpsSamples;
    private static double tickMsSum;
    private static int tickSamples;
    private static boolean done;

    private LoadTimeProbe() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (NAME.isEmpty() || done || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (titleAt < 0) {
            if (mc.screen instanceof TitleScreen) {
                jvmStart = ManagementFactory.getRuntimeMXBean().getStartTime();
                titleAt = now;
                createAt = System.currentTimeMillis();
                LevelSettings settings = new LevelSettings(NAME, GameType.CREATIVE, false, Difficulty.NORMAL, false,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(NAME, settings, new WorldOptions(SEED, true, false),
                        WorldPresets::createNormalWorldDimensions);
            }
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (inWorldAt < 0) {
            if (mc.level != null && mc.player != null && mc.screen == null && server != null) {
                inWorldAt = now;
            }
            return;
        }
        worldTicks++;
        if (worldTicks > 100) { // (the first 5 s settle: chunks still arriving)
            if (worldTicks % 20 == 0) {
                fpsSum += mc.getFps();
                fpsSamples++;
            }
            if (server != null) {
                tickMsSum += server.getAverageTickTime();
                tickSamples++;
            }
        }
        if (worldTicks >= 100 + MEASURE_TICKS) {
            done = true;
            String out = String.format(java.util.Locale.ROOT,
                    "world=%s%ngame start -> title screen: %.2f s%nnew world -> standing in it: %.2f s%n"
                            + "avg server tick: %.3f ms%navg fps: %.1f%n",
                    NAME, (titleAt - jvmStart) / 1000.0, (inWorldAt - createAt) / 1000.0,
                    tickSamples == 0 ? -1 : tickMsSum / tickSamples, fpsSamples == 0 ? -1 : (double) fpsSum / fpsSamples);
            try {
                Files.writeString(Path.of("loadtest_" + NAME + ".txt"), out);
            } catch (java.io.IOException e) {
                FogLurkerMod.LOGGER.error("load test: could not write the result", e);
            }
            FogLurkerMod.LOGGER.info("load test:\n{}", out);
            mc.stop();
        }
    }
}
