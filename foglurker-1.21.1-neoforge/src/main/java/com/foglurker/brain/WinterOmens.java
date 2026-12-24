package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.network.OmenPacket;
import com.foglurker.registry.ModSounds;
import com.foglurker.world.FogLurkerSavedData;
import com.foglurker.world.FootprintTrails;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The winter omens (Christmas update, features 6, 7, 9 and 10), run as hauntings (see {@link Hauntings}): each one can
 * be switched off on its own, and each has its own wait per player on top of the hauntings' usual spacing.
 * <ul>
 *   <li>{@link #bell}: a cracked church bell tolls three times, far off (from a church if one is in a loaded chunk
 *       nearby, else from somewhere out in the dark). Only that player hears it.</li>
 *   <li>False Salvation: the sky opens over them and nothing comes (see {@link FalseSalvation}).</li>
 *   <li>{@link #footprints}: a trail of prints in the snow leads up to where they are and stops.</li>
 *   <li>{@link #frozen}: in falling snow, a figure stands still far off, and is gone when they come near.</li>
 * </ul>
 * None of them loads a chunk, changes a block or can hurt anyone.
 */
public final class WinterOmens {
    public enum Omen {
        BELL, FALSE_SALVATION, FOOTPRINTS, FROZEN
    }

    /** When each player may next have each omen (overworld game time). Cleared when the server stops. */
    private static final Map<UUID, EnumMap<Omen, Long>> NEXT = new HashMap<>();

    static {
        com.foglurker.world.ServerStateReset.register("WinterOmens", WinterOmens::reset);
    }

    /** The last bell, for the game tests: who heard it, and from where. */
    @Nullable
    private static Bell lastBell;

    public record Bell(UUID player, Vec3 from, boolean church) {
    }

    private WinterOmens() {
    }

    public static void reset() {
        NEXT.clear();
        lastBell = null;
    }

    /** They left: forget their waits (bounded by the players online). */
    public static void forget(UUID player) {
        NEXT.remove(player);
    }

    // =================================================================== waits

    static boolean ready(ServerPlayer p, Omen omen) {
        EnumMap<Omen, Long> m = NEXT.get(p.getUUID());
        Long at = m == null ? null : m.get(omen);
        return at == null || now(p) >= at;
    }

    static void used(ServerPlayer p, Omen omen) {
        NEXT.computeIfAbsent(p.getUUID(), k -> new EnumMap<>(Omen.class)).put(omen, now(p) + cooldownTicks(omen));
    }

    private static long now(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    static long cooldownTicks(Omen omen) {
        var c = FogLurkerConfig.COMMON;
        int minutes = switch (omen) {
            case BELL -> c.churchBellCooldownMinutes.get();
            case FALSE_SALVATION -> c.falseSalvationCooldownMinutes.get();
            case FOOTPRINTS -> c.footprintCooldownMinutes.get();
            case FROZEN -> c.frozenApparitionCooldownMinutes.get();
        };
        return minutes * 1200L;
    }

    static boolean enabled(Omen omen) {
        var c = FogLurkerConfig.COMMON;
        return switch (omen) {
            case BELL -> c.churchBells.get();
            case FALSE_SALVATION -> c.falseSalvation.get();
            case FOOTPRINTS -> c.footprints.get();
            case FROZEN -> c.frozenApparitions.get();
        };
    }

    /** Switched on, their wait is over, they have the mod on their game, and they are in the overworld. */
    private static boolean can(ServerPlayer p, Omen omen) {
        return enabled(omen) && ready(p, omen) && (everyoneHasModForTests || com.foglurker.util.Ver.hasMod(p))
                && p.level().dimension() == Level.OVERWORLD;
    }

    /** Game tests: their stand-in players have no mod on the other end; this lets the omens run for them anyway. */
    public static volatile boolean everyoneHasModForTests;

    // =================================================================== 6. church bells

    /** How far off the bell is when no church is near. */
    static final double BELL_MIN = 70;
    static final double BELL_MAX = 100;
    /** A church this far off (in a loaded chunk) rings instead. */
    static final double CHURCH_MIN = 24;
    static final double CHURCH_MAX = 160;

    public static boolean bell(ServerPlayer p, RandomSource r) {
        if (!can(p, Omen.BELL)) {
            return false;
        }
        ServerLevel level = p.serverLevel();
        Vec3 church = nearestChurch(level, p.position());
        Vec3 from;
        if (church != null) {
            from = church;
        } else {
            double a = r.nextDouble() * Math.PI * 2;
            double d = BELL_MIN + r.nextDouble() * (BELL_MAX - BELL_MIN);
            from = new Vec3(p.getX() + Math.cos(a) * d, p.getY() + 12, p.getZ() + Math.sin(a) * d);
        }
        // The sound's own range is 160 blocks (sounds.json), so it reaches them quietly, from the right direction.
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.CHURCH_BELL.get()),
                SoundSource.AMBIENT, from.x, from.y, from.z, 1.0F, 1.0F, r.nextLong()));
        lastBell = new Bell(p.getUUID(), from, church != null);
        used(p, Omen.BELL);
        com.foglurker.world.ModAdvancements.award(p, com.foglurker.world.ModAdvancements.SILENT_NIGHT);
        return true;
    }

    /**
     * The nearest church (abandoned or corrupted) whose start is in a chunk that is already loaded, between
     * {@link #CHURCH_MIN} and {@link #CHURCH_MAX} blocks off, or null. Never loads (or generates) a chunk to look.
     */
    @Nullable
    static Vec3 nearestChurch(ServerLevel level, Vec3 at) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        int cx = BlockPos.containing(at).getX() >> 4;
        int cz = BlockPos.containing(at).getZ() >> 4;
        int radius = (int) Math.ceil(CHURCH_MAX / 16);
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z); // (null if not loaded: then it is skipped)
                if (chunk == null) {
                    continue;
                }
                for (var e : chunk.getAllStarts().entrySet()) {
                    ResourceLocation id = registry.getKey(e.getKey());
                    if (id == null || !com.foglurker.FogLurkerMod.MOD_ID.equals(id.getNamespace())
                            || !com.foglurker.world.FogStructures.CHURCHES.contains(id.getPath()) || !e.getValue().isValid()) {
                        continue;
                    }
                    Vec3 c = Vec3.atCenterOf(e.getValue().getBoundingBox().getCenter()).add(0, 8, 0); // (up in the tower)
                    double d = c.distanceTo(at);
                    if (d >= CHURCH_MIN && d <= CHURCH_MAX && d < bestD) {
                        best = c;
                        bestD = d;
                    }
                }
            }
        }
        return best;
    }

    // =================================================================== 7. false salvation

    public static boolean falseSalvation(ServerPlayer p) {
        if (!can(p, Omen.FALSE_SALVATION)) {
            return false;
        }
        if (!FalseSalvation.start(p, FalseSalvation.skyOver(p))) {
            return false;
        }
        used(p, Omen.FALSE_SALVATION);
        return true;
    }

    // =================================================================== 9. footprints

    /** The trail ends this far from where they are (or from home, if they are near it). */
    static final double TRAIL_END_MIN = 4;
    static final double TRAIL_END_MAX = 7;
    /** ...and comes from this far beyond that. */
    static final double TRAIL_LENGTH_MIN = 16;
    static final double TRAIL_LENGTH_MAX = 26;
    /** A minute and a half on screen. */
    static final int TRAIL_LIFE = 1800;

    public static boolean footprints(ServerPlayer p, FogLurkerSavedData data, RandomSource r) {
        if (!can(p, Omen.FOOTPRINTS)) {
            return false;
        }
        List<FootprintTrails.Print> trail = footprintTrail(p, data, r);
        if (trail.isEmpty()) {
            return false; // no snow round here (or none that a trail fits on)
        }
        com.foglurker.util.Ver.send(p, OmenPacket.footprints(TRAIL_LIFE, FootprintTrails.encode(trail)));
        used(p, Omen.FOOTPRINTS);
        return true;
    }

    /** A trail of prints on the snow, leading up to them (or to their home, if they are near it); empty if none fits. */
    public static List<FootprintTrails.Print> footprintTrail(ServerPlayer p, @Nullable FogLurkerSavedData data, RandomSource r) {
        ServerLevel level = p.serverLevel();
        BlockPos home = data == null ? null : Hauntings.home(p, data);
        Vec3 center = home != null ? Vec3.atBottomCenterOf(home) : p.position();
        for (int attempt = 0; attempt < 6; attempt++) {
            double a = r.nextDouble() * Math.PI * 2;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 end = center.add(dir.scale(TRAIL_END_MIN + r.nextDouble() * (TRAIL_END_MAX - TRAIL_END_MIN)));
            Vec3 start = end.add(dir.scale(TRAIL_LENGTH_MIN + r.nextDouble() * (TRAIL_LENGTH_MAX - TRAIL_LENGTH_MIN)));
            List<FootprintTrails.Print> trail = FootprintTrails.compute(level, start, end, BlockPos.containing(center).getY());
            if (!trail.isEmpty()) {
                return trail;
            }
        }
        return List.of();
    }

    // =================================================================== 10. frozen apparitions

    static final double FROZEN_MIN = 22;
    static final double FROZEN_MAX = 34;
    /** Gone after this long, if they never come near (30 s). */
    static final int FROZEN_TICKS = 600;

    public static boolean frozen(ServerPlayer p, RandomSource r) {
        return frozen(p, r, snowingOn(p));
    }

    /** {@code snowing}: snow is falling on them (the game tests pass it, as their world has no snowfall). */
    public static boolean frozen(ServerPlayer p, RandomSource r, boolean snowing) {
        if (!snowing || !can(p, Omen.FROZEN)) {
            return false;
        }
        BlockPos spot = frozenSpot(p, r);
        if (spot == null) {
            return false;
        }
        com.foglurker.util.Ver.send(p, OmenPacket.frozen(FROZEN_TICKS, spot.asLong()));
        used(p, Omen.FROZEN);
        return true;
    }

    /** Snow is falling where they stand, out under the sky. */
    public static boolean snowingOn(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        return level.isRaining() && level.canSeeSky(at)
                && level.getBiome(at).value().getPrecipitationAt(at) == Biome.Precipitation.SNOW;
    }

    /**
     * Somewhere it could stand still and be seen: {@link #FROZEN_MIN}–{@link #FROZEN_MAX} blocks away, to one side of
     * where they look (never straight ahead, never behind them: no unfair surprise), on loaded ground with room to
     * stand upright, in plain sight from their eyes. Null if there is no such place.
     */
    @Nullable
    public static BlockPos frozenSpot(ServerPlayer p, RandomSource r) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        double yaw = Math.atan2(Hauntings.flatLook(p).z, Hauntings.flatLook(p).x);
        for (int attempt = 0; attempt < 12; attempt++) {
            double side = Math.toRadians(15 + r.nextDouble() * 40) * (r.nextBoolean() ? 1 : -1);
            double d = FROZEN_MIN + r.nextDouble() * (FROZEN_MAX - FROZEN_MIN);
            double x = p.getX() + Math.cos(yaw + side) * d;
            double z = p.getZ() + Math.sin(yaw + side) * d;
            BlockPos ground = SpotFinder.ground(level, BlockPos.containing(x, 0, z).getX(), BlockPos.containing(x, 0, z).getZ(),
                    p.getBlockY(), true);
            if (ground == null) {
                continue;
            }
            AABB body = new AABB(ground.getX() + 0.05, ground.getY(), ground.getZ() + 0.05,
                    ground.getX() + 0.95, ground.getY() + com.foglurker.entity.FogLurkerEntity.UPRIGHT_HEIGHT, ground.getZ() + 0.95);
            if (!level.noCollision(body)) {
                continue;
            }
            Vec3 chest = Vec3.atBottomCenterOf(ground).add(0, 2.0, 0);
            if (level.clip(new ClipContext(eye, chest, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
                continue;
            }
            return ground;
        }
        return null;
    }

    // =================================================================== for the game tests

    @Nullable
    public static Bell lastBellForTests() {
        return lastBell;
    }

    public static boolean readyForTests(ServerPlayer p, Omen omen) {
        return ready(p, omen);
    }

    public static void clearWaitForTests(ServerPlayer p) {
        NEXT.remove(p.getUUID());
    }
}
