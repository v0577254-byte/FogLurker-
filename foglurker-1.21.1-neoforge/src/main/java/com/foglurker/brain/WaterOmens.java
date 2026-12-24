package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.network.ModNetwork;
import com.foglurker.network.OmenPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

import org.jetbrains.annotations.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Corrupted reflections (Christmas update): for a few seconds, on still water ahead of them, the reflection of a tall
 * figure standing on the far side, where nothing stands. Only a flat shape drawn on that player's screen
 * (client/WaterReflection): no entity, nothing in the world, the camera never moved.
 */
public final class WaterOmens {
    /** How far ahead the water may be, and how wide of where they look. */
    static final double MIN = 6;
    static final double MAX = 20;
    static final float HALF_ANGLE = 40F;
    /** The figure's reflection: this many blocks of water from its feet towards them. */
    public static final int LENGTH = 3;
    public static final int TICKS = 140;
    /** At most one per player in this much game time. */
    public static final long COOLDOWN = 20L * 60 * 25;
    /** Samples per try: a bounded search, never a scan. */
    static final int SAMPLES = 40;

    private static final Map<UUID, Long> NEXT = new ConcurrentHashMap<>();
    /** For the game tests (they run under the ground): as if the sky were open over the water. */
    public static volatile boolean openSkyForTests;

    static {
        com.foglurker.world.ServerStateReset.register("WaterOmens", NEXT::clear);
    }

    private WaterOmens() {
    }

    /** The haunting: at night (or in rain), with still water ahead. @return true if it was shown */
    public static boolean reflection(ServerPlayer p, RandomSource r) {
        if (!FogLurkerConfig.COMMON.reflections.get() || p.level().dimension() != Level.OVERWORLD) {
            return false;
        }
        ServerLevel level = p.serverLevel();
        long t = Math.floorMod(level.getDayTime(), 24000L); // (the clock itself: never a tick behind a /time set)
        if (!(t >= 13000 && t < 23000) && !level.isRaining()) {
            return false;
        }
        long now = level.getGameTime();
        if (now < NEXT.getOrDefault(p.getUUID(), Long.MIN_VALUE)) {
            return false;
        }
        long[] spot = spot(p, r);
        if (spot == null) {
            return false;
        }
        NEXT.put(p.getUUID(), now + COOLDOWN);
        ModNetwork.send(p, OmenPacket.reflection(TICKS, spot));
        return true;
    }

    /**
     * A strip of still water surface ahead of them, {@link #LENGTH} blocks long, pointing at them: [far end, near end],
     * as block positions of the water. Null if none was found in {@link #SAMPLES} tries.
     */
    @Nullable
    public static long[] spot(ServerPlayer p, RandomSource r) {
        ServerLevel level = p.serverLevel();
        float yaw = p.getYRot();
        for (int i = 0; i < SAMPLES; i++) {
            float a = (yaw + (r.nextFloat() * 2F - 1F) * HALF_ANGLE) * Mth.DEG_TO_RAD;
            double d = MIN + r.nextDouble() * (MAX - MIN);
            int x = Mth.floor(p.getX() - Mth.sin(a) * d);
            int z = Mth.floor(p.getZ() + Mth.cos(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, Mth.floor(p.getY()), z))) {
                continue; // (never loads anything)
            }
            BlockPos far = surface(level, x, Mth.floor(p.getY()), z);
            if (far == null || !stillSurface(level, far)) {
                continue;
            }
            // Towards them, in whole blocks: every block of the strip must be still water open to the sky.
            double dx = p.getX() - (x + 0.5);
            double dz = p.getZ() - (z + 0.5);
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len < MIN - 1) {
                continue;
            }
            BlockPos near = far;
            boolean ok = true;
            for (int k = 1; k <= LENGTH && ok; k++) {
                BlockPos b = BlockPos.containing(x + 0.5 + dx / len * k, far.getY(), z + 0.5 + dz / len * k);
                ok = stillSurface(level, b) && (openSkyForTests || level.canSeeSky(b.above()));
                near = b;
            }
            if (ok) {
                return new long[]{far.asLong(), near.asLong()};
            }
        }
        return null;
    }

    /** The first block that is not air, from a little above them down to a little below (13 blocks at most). */
    @Nullable
    static BlockPos surface(ServerLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, y + 4, z);
        for (int i = 0; i < 13; i++, m.move(0, -1, 0)) {
            if (!level.getBlockState(m).isAir()) {
                return m.immutable();
            }
        }
        return null;
    }

    /** A water source with air above it. */
    public static boolean stillSurface(Level level, BlockPos pos) {
        FluidState f = level.getFluidState(pos);
        return f.is(FluidTags.WATER) && f.isSource() && level.getBlockState(pos.above()).isAir();
    }

    /** For the game tests. */
    public static void clearWaitForTests(ServerPlayer p) {
        NEXT.remove(p.getUUID());
    }
}
