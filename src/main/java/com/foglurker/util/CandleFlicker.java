package com.foglurker.util;

import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The candle mechanic's rules (Christmas feature 16), with no client classes so the game tests can check them. The
 * candles only go out on the player's own screen (client/CandleOmens): the world's candles never change.
 */
public final class CandleFlicker {
    /** How far from the player candles are looked for, and how many can be out at once. */
    public static final int RADIUS = 10;
    public static final int MAX_OUT = 8;
    /** A flicker (with flashes on) and a going-out last this long, in ticks. */
    public static final int FLICKER_MIN = 3;
    public static final int FLICKER_MAX = 7;
    public static final int OUT_MIN = 60;
    public static final int OUT_MAX = 160;
    /** No candle flickers again sooner than this (never a strobe). */
    public static final int REST_TICKS = 40;

    private CandleFlicker() {
    }

    /** A lit candle (or candle cake) that is not under water. */
    public static boolean canDim(BlockState s) {
        return s.getBlock() instanceof AbstractCandleBlock && s.hasProperty(BlockStateProperties.LIT)
                && s.getValue(BlockStateProperties.LIT)
                && !(s.hasProperty(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.WATERLOGGED));
    }

    public static BlockState dimmed(BlockState lit) {
        return lit.setValue(BlockStateProperties.LIT, false);
    }

    /**
     * Whether to light it again: only if it is still exactly as it was put out (the player, the server or anything else
     * changing it in the meantime wins, and it is left alone).
     */
    public static boolean mayRestore(BlockState now, BlockState dimmed) {
        return now == dimmed;
    }

    /** With flashes off, a candle only goes out slowly and comes back: it never flickers. */
    public static boolean mayFlicker(boolean flashes) {
        return flashes;
    }
}
