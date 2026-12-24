package com.foglurker.world;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Players it has just knocked off their tower: the blow is what hurts, so the fall that follows does not (once, and
 * only until they are down or 15 seconds have gone by). Also the creature itself, dropped from the hand when it breaks
 * free of the crucifix's scene.
 */
public final class KnockedOff {
    private static final Map<UUID, Long> UNTIL = new ConcurrentHashMap<>();

    static {
        ServerStateReset.register("KnockedOff", UNTIL::clear);
    }

    private KnockedOff() {
    }

    public static void mark(LivingEntity e, int ticks) {
        UNTIL.put(e.getUUID(), e.level().getGameTime() + ticks);
        e.fallDistance = 0F;
    }

    public static void clear(ServerPlayer p) {
        UNTIL.remove(p.getUUID());
    }

    /** True when this fall damage is to be dropped (and the mark is used up). */
    public static boolean spareFall(LivingEntity e) {
        Long until = UNTIL.remove(e.getUUID());
        return until != null && e.level().getGameTime() <= until;
    }
}
