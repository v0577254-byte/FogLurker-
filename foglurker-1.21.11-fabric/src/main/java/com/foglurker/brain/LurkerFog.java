package com.foglurker.brain;

import com.foglurker.config.LurkerDifficulty;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.network.FogPacket;
import com.foglurker.network.ModNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The fog one creature sends the player it is after: how thick it should be for what it is doing now, sending it
 * (thicker at night, with its heartbeat), repeating it every second, and clearing it for everyone it fogged when it
 * leaves. (Taken out of LurkerBrain as it was.)
 */
final class LurkerFog {
    private final LurkerBrain owner;
    private final FogLurkerEntity mob;
    private final Supplier<LurkerDifficulty> difficulty;
    /** Its heartbeat right now (ticks between beats, 0 = none): sent with the fog. */
    private final IntSupplier beatGap;

    /** How thick the fog should be for its target right now (set by whatever it is doing). */
    float level;
    /** What was last sent, and to whom. */
    private float sent = -1F;
    @Nullable
    private UUID sentTo;
    /** Everyone it has sent fog to, so all of it clears when it leaves. */
    private final Set<UUID> fogged = new HashSet<>();

    LurkerFog(LurkerBrain owner, FogLurkerEntity mob, Supplier<LurkerDifficulty> difficulty, IntSupplier beatGap) {
        this.owner = owner;
        this.mob = mob;
        this.difficulty = difficulty;
        this.beatGap = beatGap;
    }

    /**
     * Sets the fog for what it is doing now. A big change (it attacks) goes out at once; otherwise
     * {@link #keepAlive} repeats it every second, whatever it is doing.
     */
    void set(ServerPlayer t, float intensity) {
        level = intensity;
        if (Math.abs(atNight(intensity) - sent) >= 0.2F || !t.getUUID().equals(sentTo)) {
            send(t);
        }
    }

    private float atNight(float intensity) {
        return mob.level().isDarkOutside() ? Math.min(1F, intensity * difficulty.get().nightFogMultiplier()) : intensity; // thicker at night
    }

    /** Sends the fog as it is now (with the heartbeat as it is now). */
    void send(ServerPlayer t) {
        float f = atNight(level);
        ModNetwork.send(t, new FogPacket(f, beatGap.getAsInt()));
        sent = f;
        sentTo = t.getUUID();
        fogged.add(t.getUUID());
    }

    /** Every second, even while it thrashes in water or does something without its own fog. */
    void keepAlive(ServerPlayer t, int age) {
        if (age % 20 == 1 && level > 0F) {
            send(t);
        }
    }

    /** Clears one victim's fog (unless another creature is still fogging them). */
    void clearFor(UUID id, @Nullable ServerPlayer player) {
        fogged.remove(id);
        if (player != null && !LurkerDirector.foggedByAnother(id, owner)) {
            ModNetwork.send(player, new FogPacket(0F));
        }
    }

    /** Clears the fog for everyone it hunted this time (not for anyone another creature is still fogging). */
    void clearAll(MinecraftServer server) {
        for (UUID id : List.copyOf(fogged)) {
            clearFor(id, server.getPlayerList().getPlayer(id));
        }
    }
}
