package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * One of the mod's structures, kept off water: it is laid out as usual (by the structure inside, a jigsaw), then the
 * ground under every piece of it, and a few blocks round, is checked in the world generator's own terrain. If any of it
 * is under water (the sea, a river, or a lake or pond: since 1.18 those are part of the terrain itself, not features
 * added later), the structure is not built there at all. Everything else
 * (biomes, how the ground is blended in, the generation step) is the inner structure's.
 *
 * <pre>{"type": "foglurker:dry_land", "structure": { ...an ordinary "minecraft:jigsaw" structure... }}</pre>
 */
public final class DryLandStructure extends Structure {
    public static final MapCodec<DryLandStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Structure.DIRECT_CODEC.fieldOf("structure").forGetter(DryLandStructure::inner),
            Codec.INT.optionalFieldOf("ground").forGetter(DryLandStructure::ground),
            Codec.INT.optionalFieldOf("max_slope", 8).forGetter(DryLandStructure::maxSlope),
            Codec.INT.optionalFieldOf("slope_margin", 0).forGetter(DryLandStructure::slopeMargin),
            Codec.INT.optionalFieldOf("water_line").forGetter(DryLandStructure::waterLine),
            Codec.BOOL.optionalFieldOf("story", false).forGetter(DryLandStructure::story))
            .apply(i, DryLandStructure::new));

    public static final StructureType<DryLandStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
            FogLurkerMod.id("dry_land"), (StructureType<DryLandStructure>) () -> CODEC);

    /** Called from the mod's initializer, so the type is registered before any data pack is read. */
    public static void register() {
    }

    /** How far round each piece the ground must be dry too (so no wall stands at the water's edge). */
    public static final int MARGIN = 3;
    /** Checked every this many blocks across each piece (and always at its edges). */
    private static final int STEP = 4;

    /** Where else it may stand if the ground is too steep where it was laid out (blocks, in steps of the grid). */
    private static final int[][] NUDGES = {{0, 0}, {16, 0}, {-16, 0}, {0, 16}, {0, -16}, {16, 16}, {-16, -16}, {16, -16},
            {-16, 16}, {32, 0}, {-32, 0}, {0, 32}, {0, -32}};

    /** Said once: the optional ground accessor did not go in. */
    private static volatile boolean warnedNoAccessor;

    private final Structure inner;
    /**
     * Where its ground is: the first air above the ground, in blocks above the bottom of its first piece (for a
     * castle, the keep's hall floor over its crypt). Empty: placed as the inner structure says, not levelled.
     */
    private final Optional<Integer> ground;
    private final int maxSlope;
    /**
     * How far round its pieces the ground counts for {@link #maxSlope} too (blocks). The terrain is blended only a
     * few blocks up or down to meet it, so a small structure on a slope that drops away just outside it would stand
     * above the ground on that side.
     */
    private final int slopeMargin;
    /**
     * Set for a ship: the other way round, it stands only on open water, with the sea's surface (the top water block)
     * at this height in its first piece, and the water under all of it (and {@link #MARGIN} round it) deep enough for
     * its keel.
     */
    private final Optional<Integer> waterLine;

    public DryLandStructure(Structure inner, Optional<Integer> ground, int maxSlope, int slopeMargin) {
        this(inner, ground, maxSlope, slopeMargin, Optional.empty());
    }

    public DryLandStructure(Structure inner, Optional<Integer> ground, int maxSlope, int slopeMargin, Optional<Integer> waterLine) {
        this(inner, ground, maxSlope, slopeMargin, waterLine, false);
    }

    public DryLandStructure(Structure inner, Optional<Integer> ground, int maxSlope, int slopeMargin, Optional<Integer> waterLine,
                            boolean story) {
        super(new StructureSettings(inner.biomes(), inner.spawnOverrides(), inner.step(), inner.terrainAdaptation()));
        this.inner = inner;
        this.ground = ground;
        this.maxSlope = maxSlope;
        this.slopeMargin = slopeMargin;
        this.waterLine = waterLine;
        this.story = story;
    }

    /**
     * One of the storytelling structures (an abandoned shelter, a sighting post): with storytelling off in the config
     * none is built in new chunks (the ones already there stay).
     */
    private final boolean story;

    public boolean story() {
        return story;
    }

    private static boolean storyAllowed() {
        try {
            return com.foglurker.config.FogLurkerConfig.COMMON.storytelling.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public Optional<Integer> waterLine() {
        return waterLine;
    }

    public Structure inner() {
        return inner;
    }

    public Optional<Integer> ground() {
        return ground;
    }

    public int maxSlope() {
        return maxSlope;
    }

    public int slopeMargin() {
        return slopeMargin;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (story && !storyAllowed()) {
            return Optional.empty();
        }
        Optional<GenerationStub> stub = inner.findValidGenerationPoint(context);
        if (stub.isEmpty()) {
            return stub;
        }
        // Lay it out once, look at where its pieces would stand, and hand on that same layout (laying it out again
        // would draw new random numbers and could give a different one).
        StructurePiecesBuilder pieces = stub.get().getPiecesBuilder();
        List<StructurePiece> list = pieces.build().pieces();
        if (waterLine.isPresent()) {
            // Afloat: lifted or lowered so the sea comes up to its water line, then only where it is all open water.
            int want = context.chunkGenerator().getSeaLevel() - 1 - waterLine.get();
            int dy = want - list.get(0).getBoundingBox().minY();
            for (StructurePiece piece : list) {
                shift(piece, 0, dy, 0);
            }
            if (!onOpenWater(context, list)) {
                return Optional.empty();
            }
            return Optional.of(new GenerationStub(stub.get().position().offset(0, dy, 0), Either.right(pieces)));
        }
        if (ground.isEmpty()) {
            if (!onDryLand(context.chunkGenerator(), context.heightAccessor(), context.randomState(), list)) {
                return Optional.empty();
            }
            return Optional.of(new GenerationStub(stub.get().position(), Either.right(pieces)));
        }
        // Stood on the ground as a whole, not by the one spot under its middle: at the middle height of the ground
        // under all of it, somewhere (here, or a little way off) the ground is flat enough and dry.
        java.util.Map<Long, Integer> heights = new java.util.HashMap<>();
        java.util.Map<Long, Boolean> wet = new java.util.HashMap<>(); // (positions overlap: each column is read once)
        int movedX = 0;
        int movedZ = 0;
        for (int[] nudge : NUDGES) {
            int dx = nudge[0] - movedX;
            int dz = nudge[1] - movedZ;
            if (dx != 0 || dz != 0) {
                for (StructurePiece piece : list) {
                    shift(piece, dx, 0, dz);
                }
                movedX = nudge[0];
                movedZ = nudge[1];
            }
            // Too steep is decided first, by the corners (where it is steepest, mostly): a spot that fails then costs a
            // few columns, not the whole grid. The answer is the same, as every corner is a spot of the grid too.
            if (!flatEnough(context, list, heights, slopeMargin, maxSlope)
                    || !onDryLand(context.chunkGenerator(), context.heightAccessor(), context.randomState(), list, wet)) {
                continue;
            }
            int level = groundLevel(context, list, heights, new int[2], slopeMargin);
            int want = list.get(0).getBoundingBox().minY() + ground.get();
            for (StructurePiece piece : list) {
                shift(piece, 0, level - want, 0);
            }
            int groundY = level;
            for (StructurePiece piece : list) {
                // The terrain round each piece is shaped to meet the structure's ground, not the bottom of its box. (The
                // accessor is an optional mixin: if another mod kept it out, the land is shaped as vanilla does it.)
                if (piece instanceof com.foglurker.mixin.PoolPieceGroundAccessor pool) {
                    pool.foglurker$setGroundLevelDelta(groundY - piece.getBoundingBox().minY());
                } else if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece && !warnedNoAccessor) {
                    warnedNoAccessor = true;
                    FogLurkerMod.LOGGER.warn("Fog Lurker: another mod kept its optional ground mixin out; its structures are "
                            + "placed as before, but the land round them is shaped the vanilla way");
                }
            }
            net.minecraft.core.BlockPos at = stub.get().position().offset(movedX, level - want, movedZ);
            return Optional.of(new GenerationStub(at, Either.right(pieces)));
        }
        return Optional.empty();
    }

    /**
     * Moves a piece, and its jigsaw joints with it: the terrain is shaped round those too, so left behind they would
     * raise a lump (or dig a dent) where the piece used to be.
     */
    static void shift(StructurePiece piece, int dx, int dy, int dz) {
        piece.move(dx, dy, dz);
        if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pool) {
            List<net.minecraft.world.level.levelgen.structure.pools.JigsawJunction> joints = pool.getJunctions();
            for (int i = 0; i < joints.size(); i++) {
                var j = joints.get(i);
                joints.set(i, new net.minecraft.world.level.levelgen.structure.pools.JigsawJunction(j.getSourceX() + dx,
                        j.getSourceGroundY() + dy, j.getSourceZ() + dz, j.getDeltaY(), j.getDestProjection()));
            }
        }
    }

    /** The ground height of one column, kept in {@code heights}. */
    private static int heightAt(GenerationContext context, java.util.Map<Long, Integer> heights, int x, int z) {
        long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
        Integer h = heights.get(key);
        if (h == null) {
            h = context.chunkGenerator().getFirstFreeHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
                    context.heightAccessor(), context.randomState());
            heights.put(key, h);
        }
        return h;
    }

    /**
     * Whether the ground under these pieces and up to {@code margin} round them rises and falls by no more than
     * {@code maxSlope} (the same spots as {@link #groundLevel}): the corners first, then the rest, stopping as soon as
     * it is too steep.
     */
    private static boolean flatEnough(GenerationContext context, List<StructurePiece> pieces, java.util.Map<Long, Integer> heights,
                                      int margin, int maxSlope) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int pass = 0; pass < 2; pass++) {
            for (StructurePiece piece : pieces) {
                BoundingBox b = piece.getBoundingBox();
                int[] xs = across(b.minX() - margin, b.maxX() + margin);
                int[] zs = across(b.minZ() - margin, b.maxZ() + margin);
                for (int i = 0; i < xs.length; i++) {
                    for (int k = 0; k < zs.length; k++) {
                        boolean corner = (i == 0 || i == xs.length - 1) && (k == 0 || k == zs.length - 1);
                        if (corner != (pass == 0)) {
                            continue;
                        }
                        int h = heightAt(context, heights, xs[i], zs[k]);
                        low = Math.min(low, h);
                        high = Math.max(high, h);
                        if (high - low > maxSlope) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /**
     * The middle height of the ground (first air above the terrain, before anything is built) under these pieces;
     * {@code lowHigh} gets the lowest and highest, under them and up to {@code margin} blocks round them. Heights are
     * kept in {@code heights} by column.
     */
    private static int groundLevel(GenerationContext context, List<StructurePiece> pieces, java.util.Map<Long, Integer> heights,
                                   int[] lowHigh, int margin) {
        java.util.List<Integer> all = new java.util.ArrayList<>();
        Set<Long> seen = new HashSet<>();
        lowHigh[0] = Integer.MAX_VALUE;
        lowHigh[1] = Integer.MIN_VALUE;
        for (StructurePiece piece : pieces) {
            BoundingBox b = piece.getBoundingBox();
            for (int x : across(b.minX() - margin, b.maxX() + margin)) {
                for (int z : across(b.minZ() - margin, b.maxZ() + margin)) {
                    long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
                    if (seen.add(key)) {
                        int h = heightAt(context, heights, x, z);
                        lowHigh[0] = Math.min(lowHigh[0], h);
                        lowHigh[1] = Math.max(lowHigh[1], h);
                        if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) {
                            all.add(h); // (the middle height: under it only)
                        }
                    }
                }
            }
        }
        java.util.Collections.sort(all);
        return all.get(all.size() / 2);
    }

    /** No water under any of these pieces, or within {@link #MARGIN} blocks of them. */
    public static boolean onDryLand(ChunkGenerator generator, LevelHeightAccessor height, RandomState random, List<StructurePiece> pieces) {
        return onDryLand(generator, height, random, pieces, new java.util.HashMap<>());
    }

    /**
     * As {@link #onDryLand(ChunkGenerator, LevelHeightAccessor, RandomState, List)}, with the columns already looked at
     * kept in {@code wet}. The corners and middle of each piece are looked at first (a shore runs through those as often
     * as not), then the rest: the answer is the same, but wet ground is found sooner.
     */
    public static boolean onDryLand(ChunkGenerator generator, LevelHeightAccessor height, RandomState random, List<StructurePiece> pieces,
                                    java.util.Map<Long, Boolean> wet) {
        // Each column is worked out from the terrain noise all the way down, so each spot is looked at only once (the
        // pieces and their margins overlap, and the grid is lined up with the world so they share spots).
        for (int pass = 0; pass < 2; pass++) {
            for (StructurePiece piece : pieces) {
                BoundingBox b = piece.getBoundingBox();
                int[] xs = across(b.minX() - MARGIN, b.maxX() + MARGIN);
                int[] zs = across(b.minZ() - MARGIN, b.maxZ() + MARGIN);
                for (int i = 0; i < xs.length; i++) {
                    for (int k = 0; k < zs.length; k++) {
                        boolean first = (i == 0 || i == xs.length - 1 || i == xs.length / 2)
                                && (k == 0 || k == zs.length - 1 || k == zs.length / 2);
                        if (first != (pass == 0)) {
                            continue;
                        }
                        int x = xs[i];
                        int z = zs[k];
                        long key = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
                        Boolean w = wet.get(key);
                        if (w == null) {
                            w = wetAt(generator, height, random, x, z);
                            wet.put(key, w);
                        }
                        if (w) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /**
     * Water at the top of the terrain under all of these pieces and {@link #MARGIN} round them, and under the pieces
     * deep enough that the sea floor stays below their bottom (so a ship floats clear of the bed and of the shore).
     */
    private static boolean onOpenWater(GenerationContext context, List<StructurePiece> pieces) {
        ChunkGenerator gen = context.chunkGenerator();
        Set<Long> seen = new HashSet<>();
        for (StructurePiece piece : pieces) {
            BoundingBox b = piece.getBoundingBox();
            for (int x : across(b.minX() - MARGIN, b.maxX() + MARGIN)) {
                for (int z : across(b.minZ() - MARGIN, b.maxZ() + MARGIN)) {
                    if (!seen.add(((long) x << 32) ^ (z & 0xFFFFFFFFL))) {
                        continue;
                    }
                    if (!wetAt(gen, context.heightAccessor(), context.randomState(), x, z)) {
                        return false;
                    }
                    boolean under = x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ();
                    if (under && gen.getFirstFreeHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                            context.heightAccessor(), context.randomState()) > b.minY()) {
                        return false; // (too shallow: the bed would come up through its hull)
                    }
                }
            }
        }
        return true;
    }

    /** Whether the top of the generator's terrain here (before anything is built or grown) is water or another fluid. */
    public static boolean wetAt(ChunkGenerator generator, LevelHeightAccessor height, RandomState random, int x, int z) {
        NoiseColumn column = generator.getBaseColumn(x, z, height, random);
        for (int y = height.getMaxBuildHeight() - 1; y >= height.getMinBuildHeight(); y--) {
            BlockState state = column.getBlock(y);
            if (!state.isAir()) {
                return !state.getFluidState().isEmpty();
            }
        }
        return false;
    }

    /** From {@code lo} to {@code hi}: both ends, and every multiple of {@link #STEP} between (no gap is wider than that). */
    private static int[] across(int lo, int hi) {
        int first = Math.floorDiv(lo, STEP) * STEP + STEP;
        int inner = first < hi ? (hi - 1 - first) / STEP + 1 : 0;
        int[] out = new int[inner + 2];
        out[0] = lo;
        for (int k = 0; k < inner; k++) {
            out[k + 1] = first + k * STEP;
        }
        out[inner + 1] = hi;
        return out;
    }

    @Override
    public StructureType<?> type() {
        return TYPE;
    }
}
