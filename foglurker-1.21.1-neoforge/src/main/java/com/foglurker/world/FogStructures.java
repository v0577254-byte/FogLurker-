package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * The Fog Lurker's own structures, and what they change: it haunts its hotspots (the lookout tower, the abandoned
 * castle, the hunters' bunker) more at night, sleep there is more often sleep paralysis, the villagers by a fog well
 * or a warded stronghold's gate hide when it is about at night, and from the top of a lookout tower you see it out at
 * the edge of the fog.
 */
public final class FogStructures {
    public static final TagKey<Structure> LURKER_HOTSPOTS = TagKey.create(Registries.STRUCTURE, FogLurkerMod.id("lurker_hotspots"));
    public static final TagKey<Structure> WARDED_STRONGHOLDS = TagKey.create(Registries.STRUCTURE, FogLurkerMod.id("warded_strongholds"));
    public static final TagKey<Structure> FOG_WELLS = TagKey.create(Registries.STRUCTURE, FogLurkerMod.id("fog_wells"));
    public static final ResourceKey<Structure> LOOKOUT_TOWER = ResourceKey.create(Registries.STRUCTURE, FogLurkerMod.id("lookout_tower"));

    /** All seven, for the debug command and the tests. */
    public static final List<String> ALL = List.of("lookout_tower", "abandoned_campfire", "abandoned_castle", "fortified_castle",
            "hunters_bunker", "fog_well", "tower_destroyed");
    /** The two ships (2.10.0): moored out at sea, and its wreck run aground on a beach. Not kept off water. */
    public static final List<String> SHIPS = List.of("ship_moored", "ship_wreck");
    /** The storytelling places (psychological horror update): an abandoned shelter and a sighting post. */
    public static final List<String> STORY = List.of("abandoned_shelter", "sighting_post");
    /** The churches (Christmas update): abandoned (rare) and corrupted (extremely rare); where a Crucifix may be found. */
    public static final List<String> CHURCHES = List.of("abandoned_church", "corrupted_church");

    /** Game tests: pretend a position is (or is not) inside structures with this tag. Null in real play. */
    @Nullable
    public static volatile BiPredicate<BlockPos, TagKey<Structure>> testInside;
    /** Game tests: fog wells and stronghold gates to use instead of looking in the world. Null in real play. */
    @Nullable
    public static volatile List<BlockPos> testWells;
    @Nullable
    public static volatile List<BlockPos> testGates;

    private FogStructures() {
    }

    /** Inside one of the pieces of a structure with this tag. */
    public static boolean inside(ServerLevel level, BlockPos pos, TagKey<Structure> tag) {
        BiPredicate<BlockPos, TagKey<Structure>> test = testInside;
        if (test != null) {
            return test.test(pos, tag);
        }
        if (!level.isLoaded(pos)) {
            return false;
        }
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        return insideAny(level, pos, s -> registry.wrapAsHolder(s).is(tag));
    }

    /** Inside a piece of a structure that passes {@code which}, looking only at loaded chunks (never loads one). */
    private static boolean insideAny(ServerLevel level, BlockPos pos, java.util.function.Predicate<Structure> which) {
        for (StructureStart start : loadedStarts(level, new ChunkPos(pos), which)) {
            if (start.getBoundingBox().isInside(pos)) {
                for (StructurePiece piece : start.getPieces()) {
                    if (piece.getBoundingBox().isInside(pos)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * The starts of structures referenced by this (loaded) chunk, whose own start chunk is loaded too. Unlike the
     * vanilla lookups this never loads (or generates) a chunk to find out.
     */
    private static List<StructureStart> loadedStarts(ServerLevel level, ChunkPos at, java.util.function.Predicate<Structure> which) {
        List<StructureStart> out = new ArrayList<>();
        if (!level.hasChunk(at.x, at.z)) {
            return out;
        }
        var refs = level.getChunk(at.x, at.z).getAllReferences();
        for (var e : refs.entrySet()) {
            if (!which.test(e.getKey())) {
                continue;
            }
            for (long origin : e.getValue()) {
                int ox = ChunkPos.getX(origin);
                int oz = ChunkPos.getZ(origin);
                if (!level.hasChunk(ox, oz)) {
                    continue;
                }
                StructureStart start = level.getChunk(ox, oz).getStartForStructure(e.getKey());
                if (start != null && start.isValid() && !out.contains(start)) {
                    out.add(start);
                }
            }
        }
        return out;
    }

    /** Game tests: the lookout tower a position is in (or null). Null in real play. */
    @Nullable
    public static volatile java.util.function.Function<BlockPos, net.minecraft.world.level.levelgen.structure.BoundingBox> testLookout;

    /** The whole lookout tower {@code pos} is in (inside one of its pieces), or null. Never loads a chunk. */
    @Nullable
    public static net.minecraft.world.level.levelgen.structure.BoundingBox lookoutTowerAt(ServerLevel level, BlockPos pos) {
        var test = testLookout;
        if (test != null) {
            return test.apply(pos);
        }
        if (!level.isLoaded(pos)) {
            return null;
        }
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (StructureStart start : loadedStarts(level, new ChunkPos(pos), s -> registry.wrapAsHolder(s).is(LOOKOUT_TOWER))) {
            if (start.getBoundingBox().isInside(pos)) {
                for (StructurePiece piece : start.getPieces()) {
                    if (piece.getBoundingBox().isInside(pos)) {
                        return start.getBoundingBox();
                    }
                }
            }
        }
        return null;
    }

    public static boolean inHotspot(ServerLevel level, BlockPos pos) {
        return inside(level, pos, LURKER_HOTSPOTS);
    }

    /**
     * Up in a lookout tower: inside it and at least 8 blocks above the ground around it. From up there it shows itself
     * out at the edge of the fog.
     */
    public static boolean highInLookout(ServerLevel level, BlockPos pos) {
        BiPredicate<BlockPos, TagKey<Structure>> test = testInside;
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        boolean inTower = test != null ? test.test(pos, LURKER_HOTSPOTS)
                : level.isLoaded(pos) && insideAny(level, pos, s -> registry.wrapAsHolder(s).is(LOOKOUT_TOWER));
        if (!inTower) {
            return false;
        }
        int ground = Integer.MAX_VALUE;
        for (int[] d : new int[][]{{8, 0}, {-8, 0}, {0, 8}, {0, -8}}) {
            int x = pos.getX() + d[0];
            int z = pos.getZ() + d[1];
            if (level.hasChunk(x >> 4, z >> 4)) { // (an unloaded chunk would answer "the bottom of the world")
                ground = Math.min(ground, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
            }
        }
        return ground != Integer.MAX_VALUE && pos.getY() - ground >= 8;
    }

    /** Fog wells within {@code radius}: standalone ones, and the ones built into villages. Their middle. */
    public static List<BlockPos> fogWellsNear(ServerLevel level, BlockPos pos, int radius) {
        List<BlockPos> test = testWells;
        if (test != null) {
            return test.stream().filter(w -> w.closerThan(pos, radius)).toList();
        }
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<BlockPos> out = new ArrayList<>();
        for (StructureStart start : startsNear(level, pos, radius,
                s -> registry.wrapAsHolder(s).is(FOG_WELLS) || registry.wrapAsHolder(s).is(StructureTags.VILLAGE))) {
            boolean well = registry.wrapAsHolder(start.getStructure()).is(FOG_WELLS);
            for (StructurePiece piece : start.getPieces()) {
                if (well || pieceIs(piece, "fog_well_village")) {
                    BlockPos c = piece.getBoundingBox().getCenter();
                    if (c.closerThan(pos, radius)) {
                        out.add(c);
                    }
                    if (well) {
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** The gates of warded strongholds within {@code radius}: the middle of each gatehouse. */
    public static List<BlockPos> strongholdGatesNear(ServerLevel level, BlockPos pos, int radius) {
        List<BlockPos> test = testGates;
        if (test != null) {
            return test.stream().filter(w -> w.closerThan(pos, radius)).toList();
        }
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<BlockPos> out = new ArrayList<>();
        for (StructureStart start : startsNear(level, pos, radius, s -> registry.wrapAsHolder(s).is(WARDED_STRONGHOLDS))) {
            for (StructurePiece piece : start.getPieces()) {
                if (pieceIs(piece, "gatehouse")) {
                    BlockPos c = piece.getBoundingBox().getCenter();
                    if (c.closerThan(pos, radius)) {
                        out.add(c);
                    }
                }
            }
        }
        return out;
    }

    private static boolean pieceIs(StructurePiece piece, String template) {
        if (!(piece instanceof PoolElementStructurePiece p)) {
            return false;
        }
        String element = p.getElement().toString(); // (built once: a village has dozens of pieces)
        return element.contains("foglurker:") && element.contains(template);
    }

    /** Structure starts touching the loaded chunks within {@code radius} (each only once). */
    private static List<StructureStart> startsNear(ServerLevel level, BlockPos pos, int radius,
                                                   java.util.function.Predicate<Structure> which) {
        List<StructureStart> out = new ArrayList<>();
        int r = (radius >> 4) + 1;
        ChunkPos c = new ChunkPos(pos);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (StructureStart s : loadedStarts(level, new ChunkPos(c.x + dx, c.z + dz), which)) {
                    if (!out.contains(s) && s.getBoundingBox().inflatedBy(radius).isInside(pos)) {
                        out.add(s);
                    }
                }
            }
        }
        return out;
    }

    /** "inside a lurker hotspot", "near a fog well"... for the debug command. */
    public static String describe(ServerLevel level, BlockPos pos) {
        List<String> where = new ArrayList<>();
        if (inside(level, pos, LURKER_HOTSPOTS)) {
            where.add("inside a lurker hotspot" + (highInLookout(level, pos) ? " (high up a lookout tower)" : ""));
        }
        if (inside(level, pos, WARDED_STRONGHOLDS)) {
            where.add("inside a warded stronghold");
        }
        if (!fogWellsNear(level, pos, 16).isEmpty()) {
            where.add("within 16 blocks of a fog well");
        }
        return where.isEmpty() ? "not in or near any Fog Lurker structure" : String.join(", ", where);
    }

    /** The bounding box of a start, for messages. */
    public static String box(BoundingBox b) {
        return b.minX() + " " + b.minY() + " " + b.minZ() + " .. " + b.maxX() + " " + b.maxY() + " " + b.maxZ();
    }
}
