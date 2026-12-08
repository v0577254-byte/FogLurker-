package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.config.LurkerDifficulty;
import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where the encounters stand: picking the spot, the tower gazer, the stray and the big one, and the night meeting. Part of {@link LurkerDirector} (moved out of it as it was).
 */
final class LurkerPlacement {
    private LurkerPlacement() {
    }

    @Nullable
    /** The night meeting: 50/50 whether it means "i will not hurt you". */
    static Encounter nightMeeting(ServerPlayer target, LurkerDifficulty diff, boolean willAttack) {
        return new Encounter(target.getUUID(), LurkerBrain.Mode.NIGHT_MEETING, Disguise.CRAWLER, null, null, willAttack, diff, 0, null);
    }

    /**
     * Once a second: whoever just stepped into a lookout tower has a 5% chance that the big one is standing outside it,
     * staring in at them. Only when it could come at all (natural spawning on, no grace, not resting) and nothing is
     * after them already.
     */
    static void towerSightings(MinecraftServer server, FogLurkerSavedData data) {
        boolean allowed = !LurkerDirector.naturalSpawnsPaused && data.naturalSpawning() && !data.inGrace() && !LurkerDirector.isResting(server);
        java.util.Set<java.util.UUID> online = new java.util.HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            online.add(p.getUUID());
            var box = com.foglurker.world.FogStructures.lookoutTowerAt(p.serverLevel(), p.blockPosition());
            Long key = box == null ? null : net.minecraft.world.level.ChunkPos.asLong(box.minX() >> 4, box.minZ() >> 4);
            Long was = key == null ? LurkerDirector.IN_TOWER.remove(p.getUUID()) : LurkerDirector.IN_TOWER.put(p.getUUID(), key);
            if (key == null || key.equals(was) || !allowed || !LurkerDirector.eligible(p) || LurkerDirector.isHunted(p.getUUID())
                    || LurkerDirector.ACTIVE.size() >= FogLurkerConfig.COMMON.maxConcurrent.get()
                    || com.foglurker.world.AfkTracker.isAfk(p) || LurkerDirector.leftAloneTicks(p) > 0) {
                continue; // (only on the way in, and only for someone it could come for)
            }
            long now = server.overworld().getGameTime();
            long[] last = LurkerDirector.TOWER_ROLLED.get(p.getUUID());
            if (last != null && last[0] == key && now - last[1] < LurkerDirector.TOWER_REROLL_TICKS) {
                continue; // same tower, just in and out of the door: one roll per visit
            }
            LurkerDirector.TOWER_ROLLED.put(p.getUUID(), new long[]{key, now});
            if (p.getRandom().nextFloat() < LurkerDirector.TOWER_SIGHTING_CHANCE) {
                spawnTowerGazer(p, box);
            }
        }
        LurkerDirector.IN_TOWER.keySet().retainAll(online);
        LurkerDirector.TOWER_ROLLED.keySet().retainAll(online);
    }

    /** The big one, standing outside the tower {@code box} (10 to 22 blocks from {@code target}), staring in. */
    @Nullable
    static FogLurkerEntity spawnTowerGazer(ServerPlayer target, @Nullable net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        ServerLevel level = target.serverLevel();
        RandomSource r = level.getRandom();
        Encounter enc = new Encounter(target.getUUID(), LurkerBrain.Mode.TOWER_GAZER, Disguise.CRAWLER, null, null, false,
                FogLurkerSavedData.get(target.server).difficulty(), 0, null);
        // Around the tower (or the player), out on the ground, whatever height they are at: a dry spot outside the
        // tower, ideally with room to stand up and in sight of them.
        Vec3 center = box != null ? Vec3.atCenterOf(box.getCenter()) : target.position();
        double inner = box != null ? Math.max(box.getXSpan(), box.getZSpan()) / 2.0 + 3 : 8;
        Vec3 best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < 80; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double rad = inner + r.nextDouble() * 14;
            int x = net.minecraft.util.Mth.floor(center.x + Math.cos(ang) * rad);
            int z = net.minecraft.util.Mth.floor(center.z + Math.sin(ang) * rad);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            // From the surface down (the top of the ground, under the trees), or near them where there is a roof
            // over the world (the Nether) or no sky above them (a cave, a test room).
            int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int top;
            int bottom;
            if (box != null) {
                // Around a tower: between the top of the tower and a little below its foot, wherever they are in it.
                top = Math.min(surface, box.maxY() + 2);
                bottom = box.minY() - 16;
            } else {
                top = level.dimensionType().hasCeiling() ? target.getBlockY() + 12 : Math.min(surface, target.getBlockY() + 24);
                bottom = target.getBlockY() - 48;
            }
            // Around a tower, look at the level of its foot first (under any roof or overhang), then from the top down.
            BlockPos feet = box != null ? groundIn(level, x, z, box.minY() + 4, box.minY() - 16) : null;
            if (feet == null) {
                feet = groundIn(level, x, z, top, bottom);
            }
            if (feet == null || !level.getFluidState(feet.below()).isEmpty() || !level.getFluidState(feet).isEmpty()
                    || !SpotFinder.isDry(level, feet) || box != null && box.inflatedBy(2).isInside(feet)) { // (clear of its walls)
                continue;
            }
            Vec3 spot = Vec3.atBottomCenterOf(feet);
            int score = r.nextInt(3) - (box != null
                    ? Math.abs(feet.getY() - box.minY()) / 2 // the ground at the tower's foot, not a roof or a ledge
                    : Math.abs(feet.getY() - target.getBlockY()) / 8); // (near their own level beats a cave far above)
            if (level.noCollision(net.minecraft.world.phys.AABB.ofSize(spot.add(0, FogLurkerEntity.STANDING_HEIGHT / 2 + 0.05, 0),
                    0.9, FogLurkerEntity.STANDING_HEIGHT, 0.9))) {
                score += 10; // room to stand up
            }
            if (SpotFinder.canSee(target, spot.add(0, 5, 0))) {
                score += 5; // where they can see it
            }
            if (score > bestScore) {
                bestScore = score;
                best = spot;
            }
        }
        if (best != null) {
            return LurkerDirector.place(level, target, best, enc);
        }
        return null;
    }

    /**
     * The first place to stand going down this column from {@code fromY} to {@code toY}: solid ground (not leaves) with
     * two blocks of room above it. Works from the top of a tower as well as in a cave.
     */
    @Nullable
    static BlockPos groundIn(ServerLevel level, int x, int z, int fromY, int toY) {
        fromY = Math.min(fromY, level.getMaxBuildHeight() - 2);
        toY = Math.max(toY, level.getMinBuildHeight() + 1);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, fromY, z);
        for (int y = fromY; y >= toY; y--) {
            p.setY(y - 1);
            var below = level.getBlockState(p);
            if (below.isAir() || below.is(net.minecraft.tags.BlockTags.LEAVES) || below.getCollisionShape(level, p).isEmpty()
                    || below.is(net.minecraft.tags.BlockTags.PLANKS) || below.is(net.minecraft.tags.BlockTags.SLABS)
                    || below.is(net.minecraft.tags.BlockTags.STAIRS) || below.is(net.minecraft.tags.BlockTags.FENCES)) {
                continue;
            }
            p.setY(y);
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                return p.immutable();
            }
        }
        return null;
    }

    /** The beaten-up stray (the big one comes after it, and that one can attack). */
    static Encounter stray(ServerPlayer target, LurkerDifficulty diff) {
        return new Encounter(target.getUUID(), LurkerBrain.Mode.STRAY, Disguise.CRAWLER, null, null, false, diff, 0, null);
    }

    /** The stray limps up to {@code target} now (tests and /foglurker force stray). */
    @Nullable
    static FogLurkerEntity spawnStray(ServerPlayer target) {
        ServerLevel level = target.serverLevel();
        Encounter enc = stray(target, LurkerDifficulty.DEATHWISH);
        Vec3 pos = pickSpot(level, target, enc, level.getRandom());
        return pos == null ? null : LurkerDirector.place(level, target, pos, enc);
    }

    /**
     * The big one of a scene ({@code mode} FOLLOWER or KICKER) appears at {@code pos}, going after {@code target},
     * with {@code partner} as the other creature of the scene. It can attack unless the world is on Peaceful.
     */
    @Nullable
    static FogLurkerEntity spawnPartner(ServerPlayer target, FogLurkerEntity partner, LurkerBrain.Mode mode, Vec3 pos) {
        ServerLevel level = target.serverLevel();
        boolean attack = level.getDifficulty() != Difficulty.PEACEFUL;
        Encounter enc = new Encounter(target.getUUID(), mode, Disguise.CRAWLER, null, null, attack, LurkerDifficulty.DEATHWISH, 0, null);
        FogLurkerEntity big = LurkerDirector.place(level, target, pos, enc);
        if (big != null && big.brain() != null) {
            big.brain().setPartner(partner);
        }
        return big;
    }

    /** The big one, right behind {@code target} (4 to 6 blocks, where they are not looking), after the stray. */
    @Nullable
    static FogLurkerEntity spawnBigBehind(ServerPlayer target, FogLurkerEntity stray) {
        ServerLevel level = target.serverLevel();
        Vec3 back = target.getViewVector(1F).multiply(-1, 0, -1);
        back = back.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : back.normalize();
        // First where it has room to stand up behind them (taller than the trees), then anywhere it fits.
        for (boolean tall : new boolean[]{true, false}) {
            for (double d : new double[]{4.5, 3.5, 5.5}) {
                for (double turn : new double[]{0, 0.4, -0.4, 0.8, -0.8}) {
                    Vec3 dir = back.yRot((float) turn);
                    Vec3 at = target.position().add(dir.scale(d));
                    BlockPos g = SpotFinder.ground(level, net.minecraft.util.Mth.floor(at.x), net.minecraft.util.Mth.floor(at.z), target.getBlockY());
                    if (g == null || Math.abs(g.getY() - target.getY()) > 2 || !SpotFinder.isDry(level, g)) {
                        continue;
                    }
                    double h = tall ? FogLurkerEntity.STANDING_HEIGHT : 1.3;
                    if (level.noCollision(net.minecraft.world.phys.AABB.ofSize(Vec3.atBottomCenterOf(g).add(0, h / 2 + 0.05, 0), 0.9, h, 0.9))) {
                        return spawnPartner(target, stray, LurkerBrain.Mode.FOLLOWER, Vec3.atBottomCenterOf(g));
                    }
                }
            }
        }
        return null;
    }

    /** Starts a night meeting with {@code target} right now (tests and /foglurker force meet). */
    @Nullable
    static FogLurkerEntity spawnNightMeeting(ServerPlayer target, boolean willAttack) {
        ServerLevel level = target.serverLevel();
        Encounter enc = nightMeeting(target, LurkerDifficulty.DEATHWISH, willAttack);
        Vec3 pos = pickSpot(level, target, enc, level.getRandom());
        return pos == null ? null : LurkerDirector.place(level, target, pos, enc);
    }

    static Vec3 pickSpot(ServerLevel level, ServerPlayer target, Encounter enc, RandomSource r) {
        switch (enc.mode()) {
            case STRAY -> {
                // Limping out of the fog ahead of you.
                Vec3 ahead = target.getViewVector(1F).multiply(1, 0, 1);
                Vec3 spot = SpotFinder.findSpawn(level, target, 12, 18, ahead.lengthSqr() < 1e-4 ? null : ahead, false, false, r);
                return spot != null ? spot : SpotFinder.findSpawn(level, target, 8, 18, null, false, false, r);
            }
            case NIGHT_MEETING -> {
                // Right in front of you, a few steps away: you walk straight into it.
                Vec3 ahead = target.getViewVector(1F).multiply(1, 0, 1);
                Vec3 spot = SpotFinder.findSpawn(level, target, 6, 10, ahead.lengthSqr() < 1e-4 ? null : ahead, false, false, r);
                return spot != null ? spot : SpotFinder.findSpawn(level, target, 6, 14, null, false, false, r);
            }
            case MIMIC -> {
                ServerPlayer friend = enc.copiedId() == null ? null : target.level().getServer().getPlayerList().getPlayer(enc.copiedId());
                Vec3 dir = friend != null && friend.level() == target.level()
                        ? friend.position().subtract(target.position()) : null;
                // Walk in from the direction the real friend went: it is "them coming back".
                return SpotFinder.findSpawn(level, target, 26, 38, dir, true, false, r);
            }
            case DOG -> {
                return SpotFinder.findSpawn(level, target, 18, 28, null, true, false, r);
            }
            case HERD -> {
                Vec3 herd = herdSpot(level, target, enc.disguise());
                if (herd != null) {
                    Vec3 p = nearHidden(level, target, herd, r);
                    if (p != null) {
                        return p;
                    }
                }
                return SpotFinder.findSpawn(level, target, 14, 26, null, true, false, r);
            }
            case ZOMBIE -> {
                return SpotFinder.findSpawn(level, target, 18, 30, null, true, false, r);
            }
            case PATROL -> {
                // A patrol coming over the rise: far enough to be seen walking up, unseen when it appears.
                return SpotFinder.findSpawn(level, target, 26, 40, null, true, false, r);
            }
            case WATCHER -> {
                if (com.foglurker.world.FogStructures.highInLookout(level, target.blockPosition())) {
                    // Up a lookout tower: it stands out at the edge of the fog, 60 to 80 blocks away, where you can see it.
                    Vec3 far = SpotFinder.findSpawn(level, target, 60, 80, null, false, false, r);
                    if (far != null) {
                        return far;
                    }
                }
                PlayerBehaviorProfile prof = FogLurkerSavedData.get(target.level().getServer()).profileOrNull(target.getUUID());
                BlockPos home = prof != null && prof.isNearHome(level.dimension().location().toString(), target.blockPosition(), 48)
                        ? prof.home() : null;
                SpotFinder.Place place = SpotFinder.placeOf(level, target, home);
                if (place == SpotFinder.Place.INDOORS) {
                    // You are inside: it stands outside, where you can see it through the window.
                    Vec3 outside = SpotFinder.findOutside(level, target, r);
                    if (outside != null) {
                        return outside;
                    }
                }
                if (place == SpotFinder.Place.UNDERGROUND) {
                    // In a cave there is no "far away": it waits in the dark at the end of the tunnel.
                    Vec3 dark = SpotFinder.findSpawn(level, target, 12, 28, null, false, true, r);
                    if (dark != null) {
                        return dark;
                    }
                }
                return SpotFinder.findSpawn(level, target, 36, 56, null, false, true, r);
            }
            case DOPPELGANGER -> {
                return SpotFinder.findSpawn(level, target, 22, 34, null, false, true, r);
            }
            case UPRIGHT -> {
                // Out in the open where it has room to stand, 18 to 32 blocks off, behind them: they turn round and
                // there it is.
                for (int i = 0; i < 10; i++) {
                    Vec3 p = SpotFinder.findSpawn(level, target, 18, 32, null, true, i < 6, r);
                    if (p != null && level.noCollision(net.minecraft.world.phys.AABB.ofSize(p.add(0, FogLurkerEntity.UPRIGHT_HEIGHT / 2 + 0.05, 0),
                            0.9, FogLurkerEntity.UPRIGHT_HEIGHT, 0.9))) {
                        return p;
                    }
                }
                return null;
            }
        }
        return null;
    }

    @Nullable
    static Vec3 herdSpot(ServerLevel level, ServerPlayer target, Disguise type) {
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(48),
                m -> m.isAlive() && Disguise.of(m) == type && m.distanceTo(target) > 10);
        return mobs.isEmpty() ? null : mobs.get(level.getRandom().nextInt(mobs.size())).position();
    }

    @Nullable
    static Vec3 nearHidden(ServerLevel level, ServerPlayer target, Vec3 around, RandomSource r) {
        Vec3 fallback = null;
        for (int i = 0; i < 16; i++) {
            int x = (int) Math.floor(around.x + (r.nextDouble() - 0.5) * 8);
            int z = (int) Math.floor(around.z + (r.nextDouble() - 0.5) * 8);
            var g = SpotFinder.ground(level, x, z, (int) Math.floor(around.y), true);
            if (g == null) {
                continue;
            }
            Vec3 spot = Vec3.atBottomCenterOf(g);
            if (!SpotFinder.canSee(target, spot.add(0, 1, 0))) {
                return spot;
            }
            fallback = spot;
        }
        return fallback;
    }
}
