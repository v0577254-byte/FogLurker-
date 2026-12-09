package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The one place that clears what the mod keeps in memory for a running world (creatures out, timers, who is AFK,
 * this sleep's scares...) when the server stops, so the next world opened in the same game starts clean.
 * Every class with such state registers its own reset here (in a static block, so a class that was never loaded,
 * and so holds nothing, is never asked). One failing reset never stops the others.
 */
@Mod.EventBusSubscriber(modid = FogLurkerMod.MOD_ID)
public final class ServerStateReset {
    private record Reset(String owner, Runnable run) {
    }

    private static final List<Reset> RESETS = new CopyOnWriteArrayList<>();

    private ServerStateReset() {
    }

    /** @param owner who it belongs to (for the log if it fails) */
    public static void register(String owner, Runnable reset) {
        RESETS.add(new Reset(owner, reset));
    }

    /** Who registered a reset (for the game tests). */
    public static List<String> owners() {
        return RESETS.stream().map(Reset::owner).toList();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        resetAll();
    }

    public static void resetAll() {
        for (Reset r : RESETS) {
            try {
                r.run().run();
            } catch (RuntimeException e) {
                FogLurkerMod.LOGGER.error("Fog Lurker: clearing the state of {} after the server stopped failed", r.owner(), e);
            }
        }
        // Last, so whatever the resets above queued (deleting clips...) is done first: the voice snippet thread stops.
        com.foglurker.voice.SnippetStore.stopIo();
    }
}
