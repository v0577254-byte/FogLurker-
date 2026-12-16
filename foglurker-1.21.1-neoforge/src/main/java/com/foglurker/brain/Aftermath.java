package com.foglurker.brain;

import com.foglurker.network.ModNetwork;
import com.foglurker.network.OmenPacket;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * After the Crucifix's scene (Christmas update), on the saved player's screen only (see client/AftermathEffects):
 * <ul>
 *   <li>{@link #divine}: it was banished. Golden light, a quiet sound, and for a while a clearer sky and less fog.</li>
 *   <li>{@link #failed}: it broke free. A darker sky and distorted sounds for the chase that follows (never more fog
 *       than the chase's own: the way out stays visible).</li>
 * </ul>
 * Nothing changes in the world: no weather, no blocks, nothing another player sees.
 */
public final class Aftermath {
    /** How long each lasts at most (the failed one ends sooner when the chase does). */
    public static final int DIVINE_TICKS = 400;
    public static final int FAILED_TICKS = 1200;

    /** For the game tests: the last one sent to each player. */
    private static final Map<UUID, Byte> SENT = new ConcurrentHashMap<>();

    static {
        com.foglurker.world.ServerStateReset.register("Aftermath", SENT::clear);
    }

    private Aftermath() {
    }

    public static void divine(@Nullable ServerPlayer saved) {
        send(saved, OmenPacket.DIVINE, DIVINE_TICKS);
    }

    public static void failed(@Nullable ServerPlayer saved) {
        send(saved, OmenPacket.FAILED, FAILED_TICKS);
    }

    private static void send(@Nullable ServerPlayer p, byte kind, int ticks) {
        if (p == null || p.hasDisconnected() || p.server.getPlayerList().getPlayer(p.getUUID()) != p) {
            return; // (gone, or this is an old copy of someone who died or left since)
        }
        SENT.put(p.getUUID(), kind);
        ModNetwork.send(p, new OmenPacket(kind, ticks, new long[0]));
    }

    /** For the game tests: the kind last sent to this player (-1: none). */
    public static byte lastSentForTests(UUID player) {
        return SENT.getOrDefault(player, (byte) -1);
    }

    public static void clearForTests() {
        SENT.clear();
    }
}
