package com.foglurker.world;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which view each player is in, as their client says (first person, or one of the third-person views of F5). Only
 * looking at the creature through your own eyes counts as looking at it: the server cannot tell the views apart.
 */
public final class CameraModes {
    private static final Map<UUID, Boolean> FIRST_PERSON = new ConcurrentHashMap<>();
    static {
        com.foglurker.world.ServerStateReset.register("CameraModes", FIRST_PERSON::clear);
    }


    private CameraModes() {
    }

    public static void set(UUID player, boolean firstPerson) {
        FIRST_PERSON.put(player, firstPerson);
    }

    /** Through their own eyes? (Not said yet: yes.) */
    public static boolean firstPerson(ServerPlayer p) {
        return FIRST_PERSON.getOrDefault(p.getUUID(), Boolean.TRUE);
    }

    public static void forget(UUID player) {
        FIRST_PERSON.remove(player);
    }
}
