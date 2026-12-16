package com.foglurker.client;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.util.CandleFlicker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Candles near it (Christmas feature 16): while it is close, or at the midnight event, lit candles around the player
 * flicker and go out for a moment. Only on this screen: the client's copy of the block is put out and lit again, the
 * server's candle never changes (so nothing to protect, nothing to save, nothing another player sees). Bounded: at
 * most {@link CandleFlicker#MAX_OUT} at once, a small scan every two seconds, never a strobe.
 */
public final class CandleOmens {
    private record Out(BlockState lit, BlockState dimmed, long until) {
    }

    private static final Map<BlockPos, Out> OUT = new HashMap<>();
    private static final Map<BlockPos, Long> RESTING = new HashMap<>();
    private static final List<BlockPos> NEAR = new ArrayList<>();
    private static final int SCAN_EVERY = 40;
    /** Client block updates without neighbour or shape updates: only what is drawn (and its light) changes. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static long age;
    private static int scanIn;
    private static int forced;
    private static boolean near;

    private CandleOmens() {
    }

    /** The midnight event: the candles go out for about this long. */
    public static void force(int ticks) {
        forced = Math.max(0, Math.min(600, ticks));
        scanIn = 0;
    }

    /** How many candles are out on this screen now (debug, showcase). */
    public static int outCount() {
        return OUT.size();
    }

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        age++;
        boolean on = FogLurkerConfig.CLIENT.candles.get();
        restore(level, !on);
        if (!on) {
            forced = 0;
            return;
        }
        if (age % 20 == 0) {
            near = !level.getEntitiesOfClass(FogLurkerEntity.class, mc.player.getBoundingBox().inflate(24)).isEmpty()
                    || ClientEffects.fogTargetNow() > 0.5F;
        }
        boolean active = forced > 0 || near;
        if (forced > 0) {
            forced--;
        }
        if (!active) {
            return;
        }
        if (--scanIn <= 0) {
            scan(level, mc.player.blockPosition());
            scanIn = SCAN_EVERY;
        }
        if (age % 5 != 0) {
            return;
        }
        boolean flashes = FogLurkerConfig.CLIENT.flashes.get();
        float chance = forced > 0 ? 0.45F : 0.05F;
        for (BlockPos pos : NEAR) {
            if (OUT.size() >= CandleFlicker.MAX_OUT) {
                break;
            }
            if (OUT.containsKey(pos) || age < RESTING.getOrDefault(pos, 0L) || level.random.nextFloat() >= chance) {
                continue;
            }
            BlockState s = level.getBlockState(pos);
            if (!CandleFlicker.canDim(s)) {
                continue;
            }
            boolean flicker = forced <= 0 && CandleFlicker.mayFlicker(flashes) && level.random.nextBoolean();
            int ticks = flicker
                    ? CandleFlicker.FLICKER_MIN + level.random.nextInt(CandleFlicker.FLICKER_MAX - CandleFlicker.FLICKER_MIN + 1)
                    : Math.max(CandleFlicker.OUT_MIN + level.random.nextInt(CandleFlicker.OUT_MAX - CandleFlicker.OUT_MIN + 1),
                            forced + level.random.nextInt(40));
            BlockState dimmed = CandleFlicker.dimmed(s);
            level.setBlock(pos, dimmed, FLAGS);
            OUT.put(pos.immutable(), new Out(s, dimmed, age + ticks));
            RESTING.put(pos.immutable(), age + ticks + CandleFlicker.REST_TICKS);
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5, 0, 0.03, 0);
            if (!flicker) {
                level.playLocalSound(pos, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.9F, false);
            }
        }
    }

    /** Lights again what is due (or everything, when switched off), unless something else changed it meanwhile. */
    private static void restore(ClientLevel level, boolean all) {
        if (OUT.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<BlockPos, Out>> it = OUT.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Out> e = it.next();
            if (!all && e.getValue().until() > age) {
                continue;
            }
            it.remove();
            if (level.isLoaded(e.getKey()) && CandleFlicker.mayRestore(level.getBlockState(e.getKey()), e.getValue().dimmed())) {
                level.setBlock(e.getKey(), e.getValue().lit(), FLAGS);
            }
        }
    }

    /** Lit candles within the radius (at most 32 kept). */
    private static void scan(ClientLevel level, BlockPos at) {
        NEAR.clear();
        RESTING.values().removeIf(t -> t < age);
        int r = CandleFlicker.RADIUS;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dy = -4; dy <= 4 && NEAR.size() < 32; dy++) {
            for (int dx = -r; dx <= r && NEAR.size() < 32; dx++) {
                for (int dz = -r; dz <= r && NEAR.size() < 32; dz++) {
                    m.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
                    if (CandleFlicker.canDim(level.getBlockState(m))) {
                        NEAR.add(m.immutable());
                    }
                }
            }
        }
    }

    /** A new world (or leaving one): forget everything. The old world's blocks went with it. */
    public static void clear() {
        OUT.clear();
        RESTING.clear();
        NEAR.clear();
        forced = 0;
        near = false;
        scanIn = 0;
    }
}
