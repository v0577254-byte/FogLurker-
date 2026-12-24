package com.foglurker.brain;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/** Finds places to appear, places to hide, and "the woods" to lure people into. Never loads chunks. */
public final class SpotFinder {
    private SpotFinder() {
    }

    public record Woods(Vec3 pos, int canopy, String direction) {
    }

    /** Where a player is right now. It hides differently in each. */
    public enum Place {
        /** Out in the open: it uses the woods. */
        SURFACE,
        /** Under a roof near the surface (your base): it stands outside, where a window lets you see it. */
        INDOORS,
        /** Down in a cave or mine: it waits in the darkest corners, just past your torches. */
        UNDERGROUND
    }

    public static Place placeOf(ServerLevel level, Entity e, @Nullable BlockPos home) {
        BlockPos p = e.blockPosition();
        if (!loaded(level, p.getX(), p.getZ())) {
            return Place.SURFACE;
        }
        if (level.dimensionType().hasCeiling()) {
            return Place.UNDERGROUND;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        if (p.getY() >= surface) {
            return Place.SURFACE;
        }
        boolean nearHome = home != null && home.closerThan(p, 32);
        return p.getY() >= surface - (nearHome ? 14 : 6) ? Place.INDOORS : Place.UNDERGROUND;
    }

    /**
     * Base perimeter: a spot out in the open 5-16 blocks from a player who is indoors, preferring one
     * they can see from where they stand (through a window or an open door).
     */
    @Nullable
    public static Vec3 findOutside(ServerLevel level, ServerPlayer target, RandomSource r) {
        Vec3 origin = target.position();
        Vec3 best = null;
        double bestScore = -Double.MAX_VALUE;
        for (int i = 0; i < 48; i++) {
            double angle = r.nextDouble() * Math.PI * 2;
            double radius = 5 + r.nextDouble() * 11;
            int x = Mth.floor(origin.x + Math.cos(angle) * radius);
            int z = Mth.floor(origin.z + Math.sin(angle) * radius);
            if (!loaded(level, x, z)) {
                continue;
            }
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos g = new BlockPos(x, surface, z);
            // Outside, on open ground at about your level. Never much higher: indoors, the top of a roof 4 blocks
            // over your head is also "the surface", and it would stand on your own roof.
            if (surface - origin.y > 2 || origin.y - surface > 5 || !isStandable(level, g) || !isDry(level, g)) {
                continue;
            }
            Vec3 spot = Vec3.atBottomCenterOf(g);
            boolean visible = canSee(target, spot.add(0, 1.0, 0));
            double score = r.nextDouble() + (visible ? 6 : 0) - radius * 0.05;
            if (score > bestScore) {
                bestScore = score;
                best = spot;
            }
        }
        return best;
    }

    /**
     * A place to hang upside down under a tree near the player: the underside of leaves or a log with room below it to
     * hang and drop, 5 to 14 blocks away (in front of them more often than not). @return where its hitbox
     * goes (its top against the wood), or null
     */
    @Nullable
    public static Vec3 findHangSpot(ServerLevel level, ServerPlayer p, float height, RandomSource r) {
        Vec3 look = p.getViewVector(1F).multiply(1, 0, 1);
        for (int tries = 0; tries < 80; tries++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double distance = 5 + r.nextDouble() * 9;
            Vec3 off = new Vec3(Math.cos(ang) * distance, 0, Math.sin(ang) * distance);
            if (tries < 50 && look.lengthSqr() > 1e-4 && off.normalize().dot(look.normalize()) < 0.2) {
                continue; // first look ahead of them: that is where they will walk
            }
            int x = Mth.floor(p.getX() + off.x);
            int z = Mth.floor(p.getZ() + off.z);
            if (!loaded(level, x, z)) {
                continue;
            }
            int base = Mth.floor(p.getY());
            for (int y = base + 3; y <= base + 10; y++) {
                BlockPos wood = new BlockPos(x, y, z);
                BlockState s = level.getBlockState(wood);
                if (!s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS)) {
                    continue;
                }
                boolean room = true;
                for (int d = 1; d <= Mth.ceil(height) + 1; d++) { // (room to hang, and a block more to drop)
                    BlockPos below = wood.below(d);
                    if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()
                            || !level.getFluidState(below).isEmpty()) {
                        room = false;
                        break;
                    }
                }
                if (!room) {
                    continue;
                }
                Vec3 at = new Vec3(x + 0.5, y - height - 0.01, z + 0.5);
                if (level.noCollision(net.minecraft.world.phys.AABB.ofSize(at.add(0, height / 2, 0), 0.9, height, 0.9))) {
                    return at;
                }
            }
        }
        return null;
    }

    public static boolean loaded(ServerLevel level, int x, int z) {
        return level.hasChunk(x >> 4, z >> 4);
    }

    public static boolean isStandable(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        if (!level.isInWorldBounds(feet)) {
            return false;
        }
        if (level.dimensionType().hasCeiling() && feet.getY() >= level.dimensionType().logicalHeight()) {
            return false; // on top of the Nether's bedrock roof: outside the world as far as anyone is concerned
        }
        BlockState ground = level.getBlockState(below);
        if (!ground.isFaceSturdy(level, below, Direction.UP) || ground.is(BlockTags.LEAVES)) {
            return false;
        }
        if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(below).isEmpty()
                || !level.getFluidState(feet.above()).isEmpty()) { // nor with its head in lava or water
            return false;
        }
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    /**
     * True when there is no water on or right next to the spot (3x3 around the feet and the block
     * below). It never appears in, on or at the edge of water.
     */
    public static boolean isDry(ServerLevel level, BlockPos feet) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.hasChunk((feet.getX() + dx) >> 4, (feet.getZ() + dz) >> 4)) {
                    return false; // at the edge of the loaded world: unknown ground, and never load a chunk to find out
                }
                for (int dy = -1; dy <= 1; dy++) {
                    if (level.getFluidState(feet.offset(dx, dy, dz)).is(FluidTags.WATER)) {
                        return false;
                    }
                }
            }
        }
        return !level.getBlockState(feet.below()).is(Blocks.LILY_PAD) && !level.getBlockState(feet).is(Blocks.LILY_PAD);
    }

    /** Ground under a column near a reference height (surface if the reference is on the surface). */
    @Nullable
    public static BlockPos ground(ServerLevel level, int x, int z, int refY) {
        return ground(level, x, z, refY, false);
    }

    /** @param requireDry reject anything in, on or touching water */
    @Nullable
    public static BlockPos ground(ServerLevel level, int x, int z, int refY, boolean requireDry) {
        if (!loaded(level, x, z)) {
            return null;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(surface - refY) <= 8) {
            BlockPos p = new BlockPos(x, surface, z);
            if (isStandable(level, p) && (!requireDry || isDry(level, p))) {
                return p;
            }
        }
        for (int dy = 6; dy >= -8; dy--) {
            BlockPos p = new BlockPos(x, refY + dy, z);
            if (isStandable(level, p) && (!requireDry || isDry(level, p))) {
                return p;
            }
        }
        return null;
    }

    /** How much a block hides something lying in it. Never sweet berry bushes (they hurt). */
    private static int coverValue(BlockState s) {
        if (s.is(Blocks.TALL_GRASS) || s.is(Blocks.LARGE_FERN)) {
            return 4;
        }
        if (s.is(BlockTags.LEAVES)) {
            return 3; // bushes, azaleas, low branches (it hides beside them: a leaf block itself is solid)
        }
        if (s.is(Blocks.SHORT_GRASS) || s.is(Blocks.FERN)) {
            return 1;
        }
        return 0;
    }

    /**
     * The best patch of tall grass, ferns or bushes within {@code radius} of {@code around} that is at
     * least {@code minDistFromPlayer} from the player, dry, and somewhere it can lie flat. Null if none
     * is good enough. Searches the whole box at once; the creature uses {@link CoverSearch} instead, which spreads the
     * same search over a few ticks.
     */
    @Nullable
    public static Vec3 findCover(ServerLevel level, BlockPos around, Vec3 player, int radius, double minDistFromPlayer) {
        CoverSearch search = new CoverSearch(around, player, radius, minDistFromPlayer);
        while (!search.step(level, Integer.MAX_VALUE)) {
            // (all rows in one go)
        }
        return search.result();
    }

    /**
     * The cover search spread over several ticks: the box is (2 radius + 1)^2 x 7 blocks (radius 14: about 5,900), so
     * each {@link #step} looks at a few rows of it ({@link #ROWS_PER_TICK}: radius 14 is done in 5 ticks). The radius
     * is capped by the config (coverSearchRadius), and an unloaded column is skipped as a whole. Same answer as
     * searching all at once.
     */
    public static final class CoverSearch {
        /** Rows (of 2 radius + 1 columns, 7 blocks each) looked at per tick: about 1,200 blocks at radius 14. */
        public static final int ROWS_PER_TICK = 6;
        private final BlockPos around;
        private final Vec3 player;
        private final int radius;
        private final double minDistFromPlayer;
        private int dx;
        private Vec3 best;
        private double bestScore;

        public CoverSearch(BlockPos around, Vec3 player, int radius, double minDistFromPlayer) {
            this.around = around.immutable();
            this.player = player;
            this.radius = Math.min(radius, com.foglurker.config.FogLurkerConfig.COMMON.coverSearchRadius.get());
            this.minDistFromPlayer = minDistFromPlayer;
            this.dx = -this.radius;
        }

        public boolean done() {
            return dx > radius;
        }

        /** Looks at up to {@code rows} more rows; true once the whole box has been looked at. */
        public boolean step(ServerLevel level, int rows) {
            for (int i = 0; i < rows && !done(); i++, dx++) {
                row(level, dx);
            }
            return done();
        }

        /** The best spot found (once {@link #done()}), or null if none is good enough. */
        @Nullable
        public Vec3 result() {
            return done() && bestScore >= 6 ? best : null;
        }

        private void row(ServerLevel level, int dx) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (!loaded(level, around.getX() + dx, around.getZ() + dz)) {
                    continue; // (the whole column: checked once, not for each of its 7 blocks)
                }
                for (int dy = -3; dy <= 3; dy++) {
                    BlockPos p = around.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    BlockPos below = p.below();
                    int score = coverValue(s) * 2;
                    if (score == 0 || !s.getCollisionShape(level, p).isEmpty()
                            || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                            || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                            || !isDry(level, p)) {
                        continue;
                    }
                    for (int ox = -1; ox <= 1; ox++) {
                        for (int oz = -1; oz <= 1; oz++) {
                            if ((ox != 0 || oz != 0) && level.hasChunk((p.getX() + ox) >> 4, (p.getZ() + oz) >> 4)) {
                                score += coverValue(level.getBlockState(p.offset(ox, 0, oz)));
                                score += coverValue(level.getBlockState(p.offset(ox, 1, oz))) / 2;
                            }
                        }
                    }
                    Vec3 spot = Vec3.atBottomCenterOf(p);
                    double total = score - Math.sqrt(dx * dx + dz * dz) * 0.35;
                    if (spot.distanceTo(player) >= minDistFromPlayer && total > bestScore) {
                        bestScore = total;
                        best = spot;
                    }
                }
            }
        }
    }

    // ---- water: only a real body of water counts (a single bucket poured on the ground does not stop it)

    private static boolean blockLoaded(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return !(level instanceof ServerLevel sl && !loaded(sl, pos.getX(), pos.getZ()));
    }

    /** A water source block (in a loaded chunk). */
    public static boolean isWaterSource(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (!blockLoaded(level, pos)) {
            return false;
        }
        net.minecraft.world.level.material.FluidState fs = level.getFluidState(pos);
        return fs.is(FluidTags.WATER) && fs.isSource();
    }

    /** Water can flow from {@code a} into its neighbour {@code b} (no solid face between them). */
    private static boolean waterConnects(net.minecraft.world.level.BlockGetter level, BlockPos a, BlockPos b, Direction dirFromA) {
        net.minecraft.world.phys.shapes.VoxelShape shapeA = level.getBlockState(a).getCollisionShape(level, a);
        net.minecraft.world.phys.shapes.VoxelShape shapeB = level.getBlockState(b).getCollisionShape(level, b);
        return shapeA.isEmpty() && shapeB.isEmpty() || !net.minecraft.world.phys.shapes.Shapes.mergedFaceOccludes(shapeA, shapeB, dirFromA);
    }

    /** A source block joined to at least one other source: part of a pond, river or sea, not one poured bucket. */
    public static boolean isWaterBodySource(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (!isWaterSource(level, pos)) {
            return false;
        }
        for (Direction dir : Direction.values()) {
            BlockPos nb = pos.relative(dir);
            if (isWaterSource(level, nb) && waterConnects(level, pos, nb, dir)) {
                return true;
            }
        }
        return false;
    }

    /** Water that belongs to a body of water (a source in one, or water flowing straight out of one). */
    public static boolean isWaterBodyBlock(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (!blockLoaded(level, pos)) {
            return false;
        }
        net.minecraft.world.level.material.FluidState fs = level.getFluidState(pos);
        if (!fs.is(FluidTags.WATER)) {
            return false;
        }
        if (fs.isSource()) {
            return isWaterBodySource(level, pos);
        }
        // Flowing water: follow it upstream (from above while it falls, else toward fuller water) to where it comes
        // from, so a waterfall or the run of a river is part of its body even many blocks below or away from it.
        BlockPos cur = pos;
        net.minecraft.world.level.material.FluidState here = fs;
        for (int step = 0; step < UPSTREAM_STEPS; step++) {
            BlockPos next = null;
            int best = here.getAmount();
            for (Direction dir : Direction.values()) {
                if (dir == Direction.DOWN) {
                    continue; // water never flows up
                }
                BlockPos nb = cur.relative(dir);
                if (!blockLoaded(level, nb) || !waterConnects(level, cur, nb, dir)) {
                    continue;
                }
                net.minecraft.world.level.material.FluidState f = level.getFluidState(nb);
                if (!f.is(FluidTags.WATER)) {
                    continue;
                }
                if (f.isSource()) {
                    if (isWaterBodySource(level, nb)) {
                        return true;
                    }
                    continue; // a lone poured bucket: only a spill
                }
                if (dir == Direction.UP) {
                    next = nb; // falling water is fed from above
                    break;
                }
                if (f.getAmount() > best) {
                    best = f.getAmount();
                    next = nb;
                }
            }
            if (next == null) {
                return false;
            }
            cur = next;
            here = level.getFluidState(cur);
        }
        return false;
    }

    /** How far flowing water is followed back toward its source (a bucket's spill spreads at most 7 blocks). */
    private static final int UPSTREAM_STEPS = 24;

    /** A body of water touching this block (the 26 around it). */
    public static boolean hasAdjacentWaterBody(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if ((dx != 0 || dy != 0 || dz != 0) && isWaterBodyBlock(level, pos.offset(dx, dy, dz))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Part of the entity is below the surface of a body of water. */
    public static boolean isInWaterBody(Entity e) {
        net.minecraft.world.level.Level level = e.level();
        net.minecraft.world.phys.AABB box = e.getBoundingBox().deflate(0.001);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int y = Mth.floor(box.minY); y <= Mth.floor(box.maxY); y++) {
                for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                    pos.set(x, y, z);
                    if (blockLoaded(level, pos)) {
                        net.minecraft.world.level.material.FluidState fs = level.getFluidState(pos);
                        if (fs.is(FluidTags.WATER) && box.minY < y + fs.getHeight(level, pos) && isWaterBodyBlock(level, pos)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** A boat (or anything ridden) floating on a body of water. */
    public static boolean isHullOnWaterBody(Entity vehicle) {
        if (isInWaterBody(vehicle)) {
            return true;
        }
        if (!vehicle.isInWater() && vehicle.onGround()) {
            return false;
        }
        net.minecraft.world.level.Level level = vehicle.level();
        net.minecraft.world.phys.AABB box = vehicle.getBoundingBox().deflate(0.001);
        int y = Mth.floor(box.minY - 0.15);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
            for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                pos.set(x, y, z);
                if (blockLoaded(level, pos)) {
                    net.minecraft.world.level.material.FluidState fs = level.getFluidState(pos);
                    if (fs.is(FluidTags.WATER) && box.minY - 0.15 < y + fs.getHeight(level, pos) && isWaterBodyBlock(level, pos)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * True if the player is swimming in, boating on or standing in a body of water: somewhere the attacking form cannot
     * follow. A single poured bucket does not count.
     */
    public static boolean isInOrOnWater(Entity e) {
        if (isInWaterBody(e)) {
            return true;
        }
        Entity vehicle = e.getVehicle();
        if (vehicle != null && isHullOnWaterBody(vehicle)) {
            return true;
        }
        if (!e.onGround()) {
            BlockPos below = e.blockPosition().below();
            return isWaterBodyBlock(e.level(), below) && e.level().getBlockState(below).getCollisionShape(e.level(), below).isEmpty();
        }
        return false;
    }

    /** Whether a step from where the mob stands toward {@code toward} would put its feet in (or over) a body of water. */
    public static boolean stepEntersWaterBody(ServerLevel level, Entity mob, Vec3 toward) {
        Vec3 dir = toward.subtract(mob.position()).multiply(1.0, 0.0, 1.0);
        double len = dir.length();
        if (len < 0.001) {
            return false;
        }
        net.minecraft.world.phys.AABB base = mob.getBoundingBox().deflate(0.05);
        double maxDist = Math.min(1.0, len);
        for (double frac : new double[]{0.5, 1.0}) {
            double d = maxDist * frac;
            double ox = dir.x * d / len;
            double oz = dir.z * d / len;
            int footY = Mth.floor(mob.getY() + 0.2);
            for (int x = Mth.floor(base.minX + ox); x <= Mth.floor(base.maxX + ox); x++) {
                for (int z = Mth.floor(base.minZ + oz); z <= Mth.floor(base.maxZ + oz); z++) {
                    BlockPos feet = new BlockPos(x, footY, z);
                    if (!blockLoaded(level, feet) || isWaterBodyBlock(level, feet)) {
                        return true; // (an unloaded chunk counts as water: never walks into the unknown)
                    }
                    if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) {
                        for (int dy = 1; dy <= 12; dy++) { // a drop: what is it falling into?
                            BlockPos below = feet.below(dy);
                            if (isWaterBodyBlock(level, below)) {
                                return true;
                            }
                            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                                break;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    /** The closest dry ground near {@code toward}, searched in rings: where it paces when you hide in water. */
    @Nullable
    public static Vec3 nearestDryGround(ServerLevel level, Vec3 toward, Vec3 from, int maxRadius) {
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        for (int r = 1; r <= maxRadius; r++) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                int x = Mth.floor(toward.x + Math.cos(a) * r);
                int z = Mth.floor(toward.z + Math.sin(a) * r);
                BlockPos g = ground(level, x, z, Mth.floor(toward.y), true);
                if (g == null) {
                    continue;
                }
                Vec3 spot = Vec3.atBottomCenterOf(g);
                double score = spot.distanceToSqr(toward) + 0.25 * spot.distanceToSqr(from);
                if (score < bestScore) {
                    bestScore = score;
                    best = spot;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /** Whether the player can see this block: the sight line may end on the block itself (a torch is solid to rays). */
    public static boolean canSeeBlock(ServerPlayer viewer, BlockPos pos) {
        Vec3 point = Vec3.atCenterOf(pos);
        Vec3 eye = viewer.getEyePosition();
        if (eye.distanceToSqr(point) > 128 * 128 || !viewer.level().hasChunkAt(pos)) {
            return false;
        }
        var hit = viewer.level().clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    public static boolean canSee(ServerPlayer viewer, Vec3 point) {
        Vec3 eye = viewer.getEyePosition();
        if (eye.distanceToSqr(point) > 128 * 128) {
            return false;
        }
        // The ray must not pass through chunks nobody has loaded (looking would load them): treat those as blocked.
        double len = eye.distanceTo(point);
        int lastCx = Integer.MIN_VALUE;
        int lastCz = Integer.MIN_VALUE;
        for (double d = 0; d <= len; d += 0.5) { // fine enough not to skip the corner of a chunk
            double f = len < 1e-6 ? 1 : d / len;
            int cx = Mth.floor(eye.x + (point.x - eye.x) * f) >> 4;
            int cz = Mth.floor(eye.z + (point.z - eye.z) * f) >> 4;
            if (cx == lastCx && cz == lastCz) {
                continue; // (each chunk along the ray is looked up once, not every half block)
            }
            lastCx = cx;
            lastCz = cz;
            if (!viewer.level().hasChunk(cx, cz)) {
                return false;
            }
        }
        if (!viewer.level().hasChunkAt(net.minecraft.core.BlockPos.containing(point))) {
            return false;
        }
        return viewer.level().clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer))
                .getType() == HitResult.Type.MISS;
    }

    /**
     * A spot between minR and maxR blocks from the player.
     *
     * @param preferDir  bias the direction (e.g. towards where the real friend is), may be null
     * @param wantHidden prefer spots the player cannot currently see
     * @param behind     prefer spots behind the player's back
     */
    @Nullable
    public static Vec3 findSpawn(ServerLevel level, ServerPlayer target, double minR, double maxR,
                                 @Nullable Vec3 preferDir, boolean wantHidden, boolean behind, RandomSource r) {
        Vec3 origin = target.position();
        Vec3 look = target.getViewVector(1F);
        Vec3 best = null;
        double bestScore = -Double.MAX_VALUE;
        boolean caverns = placeOf(level, target, null) == Place.UNDERGROUND;
        for (int i = 0; i < 40; i++) {
            double angle;
            if (preferDir != null && i < 24) {
                angle = Math.atan2(preferDir.z, preferDir.x) + (r.nextDouble() - 0.5) * Math.PI * 0.6;
            } else {
                angle = r.nextDouble() * Math.PI * 2;
            }
            double radius = minR + r.nextDouble() * (maxR - minR);
            int x = Mth.floor(origin.x + Math.cos(angle) * radius);
            int z = Mth.floor(origin.z + Math.sin(angle) * radius);
            BlockPos g = ground(level, x, z, Mth.floor(origin.y), true);
            if (g == null) {
                continue;
            }
            double dy = Math.abs(g.getY() - origin.y);
            if (dy > 6) {
                continue; // not up on a ledge or down in a pit it cannot climb out of
            }
            Vec3 spot = Vec3.atBottomCenterOf(g);
            boolean visible = canSee(target, spot.add(0, 1.5, 0));
            double score = r.nextDouble() - dy * 0.6;
            if (caverns) {
                // Caverns: the darker the better, just outside the reach of your torches.
                score += (7 - level.getMaxLocalRawBrightness(g)) * 0.7;
            }
            if (wantHidden) {
                score += visible ? -5 : 5;
            }
            if (behind) {
                Vec3 to = spot.subtract(origin).normalize();
                score += look.x * to.x + look.z * to.z < 0 ? 2 : -2;
            }
            if (score > bestScore) {
                bestScore = score;
                best = spot;
            }
        }
        return best;
    }

    /** How much tree canopy and how many trunks are around a point. */
    public static int canopyScore(ServerLevel level, int cx, int cz) {
        int score = 0;
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                int x = cx + dx;
                int z = cz + dz;
                if (!loaded(level, x, z)) {
                    return -1;
                }
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (top - ground >= 2) {
                    score++;
                }
                if (level.getBlockState(new BlockPos(x, ground - 1, z)).is(BlockTags.LOGS)) {
                    score++;
                }
            }
        }
        return score;
    }

    /** Picks the most "woods-like" place 28-64 blocks away, preferring directions away from {@code avoid}. */
    public static Woods findWoods(ServerLevel level, Vec3 origin, @Nullable Vec3 avoid, RandomSource r) {
        Vec3 bestPos = null;
        int bestCanopy = 0;
        double bestScore = -Double.MAX_VALUE;
        Vec3 away = avoid == null ? null : origin.subtract(avoid).multiply(1, 0, 1);
        if (away != null && away.lengthSqr() > 1e-4) {
            away = away.normalize();
        } else {
            away = null;
        }
        for (int i = 0; i < 28; i++) {
            double angle = r.nextDouble() * Math.PI * 2;
            double radius = 28 + r.nextInt(4) * 12;
            int x = Mth.floor(origin.x + Math.cos(angle) * radius);
            int z = Mth.floor(origin.z + Math.sin(angle) * radius);
            int canopy = canopyScore(level, x, z);
            if (canopy < 0) {
                continue;
            }
            BlockPos g = ground(level, x, z, Mth.floor(origin.y), true);
            if (g == null) {
                continue;
            }
            double score = canopy * 3 + r.nextDouble();
            if (away != null) {
                score += 4 * (away.x * Math.cos(angle) + away.z * Math.sin(angle));
            }
            if (score > bestScore) {
                bestScore = score;
                bestCanopy = canopy;
                bestPos = Vec3.atBottomCenterOf(g);
            }
        }
        if (bestPos == null) {
            // No dry loaded ground anywhere? Try the nearest dry ground "that way", else stay put.
            Vec3 dir = away != null ? away : new Vec3(r.nextDouble() - 0.5, 0, r.nextDouble() - 0.5).normalize();
            Vec3 dry = nearestDryGround(level, origin.add(dir.scale(32)), origin, 16);
            bestPos = dry != null ? dry : origin;
        }
        return new Woods(bestPos, bestCanopy, compass(origin, bestPos));
    }

    /** "north", "south-east"... as seen from {@code from}. Minecraft north is -Z. */
    public static String compass(Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        if (dx * dx + dz * dz < 1e-6) {
            return "north"; // no direction at all (it could not find woods): a fixed answer, not whatever -0.0 gives
        }
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        if (deg < 0) {
            deg += 360;
        }
        String[] names = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return names[(int) Math.round(deg / 45.0) % 8];
    }
}
