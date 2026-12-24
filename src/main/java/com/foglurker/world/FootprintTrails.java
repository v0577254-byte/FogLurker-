package com.foglurker.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Mysterious footprints in the snow (Christmas update, feature 9): a short trail of prints that leads up to where you
 * are and stops. They are only drawn on the game of the one player they were made for, never change a block, and fade
 * away after a minute.
 *
 * <p>This class has no client classes in it, so the game tests can check it: the server side works the trail out
 * ({@link #compute}), the packet carries it ({@link #encode}/{@link #decode}), and {@link Store} keeps a client's trails
 * (a few at most, each a few dozen prints, each gone after its life).</p>
 */
public final class FootprintTrails {
    /** Prints in one trail, at most. */
    public static final int MAX_PRINTS = 32;
    /** A trail shorter than this is not worth showing. */
    public static final int MIN_PRINTS = 6;
    /** Trails shown at once on a client, at most (the oldest goes first). */
    public static final int MAX_TRAILS = 3;
    /** Life of a trail, in ticks (the server picks within these). */
    public static final int MIN_LIFE = 200;
    public static final int MAX_LIFE = 2400;
    /** One print appears every this many ticks, as if something walked it just now. */
    public static final int REVEAL_EVERY = 5;
    /** The last ticks of a trail's life it fades out over. */
    public static final int FADE = 100;
    /** Drawn up to this far from the camera. */
    public static final double RENDER_DISTANCE = 48;
    /** Distance between two prints. */
    public static final double STRIDE = 0.85;

    private FootprintTrails() {
    }

    /** One print: where it is (x and z exactly, y the block it lies in). Left and right feet alternate along the trail. */
    public record Print(double x, int y, double z) {
    }

    // =================================================================== the server: working a trail out

    /**
     * Prints from {@code from} toward {@code to}, one every {@link #STRIDE} blocks, on snow only: the trail stops at the
     * first spot that is not snow, is water, climbs or drops more than one block, or is in a chunk that is not loaded
     * (nothing is ever loaded for it). @return the prints, or an empty list if fewer than {@link #MIN_PRINTS} fit
     */
    public static List<Print> compute(ServerLevel level, Vec3 from, Vec3 to) {
        return compute(level, from, to, BlockPos.containing(to).getY());
    }

    /** As above, the ground looked for near {@code refY} (the height of where the trail leads). */
    public static List<Print> compute(ServerLevel level, Vec3 from, Vec3 to, int refY) {
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        double len = d.length();
        if (len < STRIDE * MIN_PRINTS) {
            return List.of();
        }
        Vec3 step = d.scale(STRIDE / len);
        int n = Math.min(MAX_PRINTS, (int) (len / STRIDE));
        List<Print> out = new ArrayList<>();
        int lastY = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            double x = from.x + step.x * i;
            double z = from.z + step.z * i;
            BlockPos column = BlockPos.containing(x, refY, z);
            if (!level.hasChunkAt(column)) {
                break;
            }
            // The first print may be a few blocks above or below where the trail leads; after that, a step at a time.
            BlockPos top = lastY == Integer.MIN_VALUE ? snowTop(level, column.getX(), column.getZ(), refY, 6, 6)
                    : snowTop(level, column.getX(), column.getZ(), lastY, 2, 2);
            if (top == null || (lastY != Integer.MIN_VALUE && Math.abs(top.getY() - lastY) > 1)) {
                break; // no snow here, water, or too steep a step
            }
            lastY = top.getY();
            out.add(new Print(x, top.getY(), z));
        }
        return out.size() >= MIN_PRINTS ? out : List.of();
    }

    /**
     * The block a footprint in this column would lie in (a snow layer, or the air over a snow block), looking down from
     * {@code refY + up} to {@code refY - down} for the first floor with room over it; null if that floor is not snow, is
     * water, or there is none in that range.
     */
    public static BlockPos snowTop(ServerLevel level, int x, int z, int refY, int up, int down) {
        for (int y = refY + up; y >= refY - down; y--) {
            BlockPos here = new BlockPos(x, y, z);
            BlockState s = level.getBlockState(here);
            if (!s.isAir() && !s.is(Blocks.SNOW)) {
                continue; // inside the ground (or a roof): keep looking lower
            }
            if (!level.getBlockState(here.above()).isAir() && !s.is(Blocks.SNOW)) {
                continue; // no room over it
            }
            BlockState below = level.getBlockState(here.below());
            if (s.isAir() && (below.isAir() || below.is(Blocks.SNOW))) {
                continue; // still in the air (or just over a snow layer: the print lies in the layer, one lower)
            }
            if (!level.getFluidState(here).isEmpty() || !level.getFluidState(here.below()).isEmpty()) {
                return null; // water (or lava): no prints
            }
            if (s.is(Blocks.SNOW) || below.is(Blocks.SNOW_BLOCK) || below.is(Blocks.POWDER_SNOW)) {
                return here;
            }
            return null; // the floor here is not snow
        }
        return null;
    }

    // =================================================================== the packet

    /**
     * The prints as longs for the omen packet: the first is the first print's block, every other one its offset from
     * there in sixteenths of a block (16 bits each for x and z) and its block's y. Never more than {@link #MAX_PRINTS}.
     */
    public static long[] encode(List<Print> prints) {
        int n = Math.min(MAX_PRINTS, prints.size());
        if (n == 0) {
            return new long[0];
        }
        Print first = prints.get(0);
        BlockPos origin = BlockPos.containing(first.x(), first.y(), first.z());
        long[] out = new long[n + 1];
        out[0] = origin.asLong();
        for (int i = 0; i < n; i++) {
            Print p = prints.get(i);
            long dx = Math.round((p.x() - origin.getX()) * 16) & 0xFFFF;
            long dz = Math.round((p.z() - origin.getZ()) * 16) & 0xFFFF;
            long y = p.y() & 0xFFFF;
            out[i + 1] = (dx << 32) | (dz << 16) | y;
        }
        return out;
    }

    /** The other way round. A damaged or oversized list gives what it can (never more than {@link #MAX_PRINTS}). */
    public static List<Print> decode(long[] data) {
        if (data == null || data.length < 2) {
            return List.of();
        }
        BlockPos origin = BlockPos.of(data[0]);
        List<Print> out = new ArrayList<>();
        for (int i = 1; i < data.length && out.size() < MAX_PRINTS; i++) {
            long v = data[i];
            short dx = (short) ((v >>> 32) & 0xFFFF);
            short dz = (short) ((v >>> 16) & 0xFFFF);
            short y = (short) (v & 0xFFFF);
            out.add(new Print(origin.getX() + dx / 16.0, y, origin.getZ() + dz / 16.0));
        }
        return out;
    }

    // =================================================================== a client's trails

    /** One trail on a client: its prints, how old it is and how long it lives. */
    public static final class Trail {
        public final List<Print> prints;
        public final int life;
        int age;

        public Trail(List<Print> prints, int life) {
            this.prints = Collections.unmodifiableList(new ArrayList<>(prints.subList(0, Math.min(MAX_PRINTS, prints.size()))));
            this.life = Math.max(MIN_LIFE, Math.min(MAX_LIFE, life));
        }

        public int age() {
            return age;
        }

        /** How many of its prints have appeared so far. */
        public int shown() {
            return Math.min(prints.size(), age / REVEAL_EVERY + 1);
        }

        /** How strongly it is drawn now: 1, fading to 0 over its last {@link #FADE} ticks. */
        public float alpha() {
            return Math.max(0F, Math.min(1F, (life - age) / (float) FADE));
        }
    }

    /** A client's trails: bounded, and every one gone after its life. */
    public static final class Store {
        private final List<Trail> trails = new ArrayList<>();

        public void add(Trail t) {
            if (t.prints.isEmpty()) {
                return;
            }
            trails.add(t);
            while (trails.size() > MAX_TRAILS) {
                trails.remove(0);
            }
        }

        public void tick() {
            trails.removeIf(t -> ++t.age >= t.life);
        }

        public List<Trail> trails() {
            return Collections.unmodifiableList(trails);
        }

        public void clear() {
            trails.clear();
        }
    }
}
