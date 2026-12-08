package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * One creature clawing its way to its victim while it attacks: through a wall it keeps pressing against, down through
 * the floor they are under, up through a ceiling they are above. One block at a time, with the crack marks growing,
 * never protected blocks (deepslate, obsidian, bedrock...), nothing holding items, nothing holding back lava or a body
 * of water. Part of {@link LurkerBrain}, which decides when it digs.
 */
final class LurkerDigging {
    private final FogLurkerEntity mob;
    @Nullable
    private BlockPos breaking;
    private int breakProgress;
    private int breakTotal;
    /** Ticks it has been pressing against something without managing to climb it. */
    private int pushTicks;
    private BlockPos claimRefusedAt;
    private int claimRefusedUntil;

    LurkerDigging(FogLurkerEntity mob) {
        this.mob = mob;
    }

    private ServerLevel level() {
        return (ServerLevel) mob.level();
    }

    /** Busy with a block right now. */
    boolean isBreaking() {
        return breaking != null;
    }

    /** Takes down the crack marks of a block it was digging through, and forgets the progress. */
    void clear() {
        if (breaking != null) {
            level().destroyBlockProgress(mob.getId(), breaking, -1);
            breaking = null;
            breakProgress = 0;
        }
    }

    /** Takes down the crack marks only (it is leaving, or lies flat: it digs no more). */
    void removeCracks() {
        if (breaking != null) {
            level().destroyBlockProgress(mob.getId(), breaking, -1);
        }
    }

    /** A new victim: nothing dug or pushed toward the last one counts. */
    void forgetVictim() {
        clear();
        pushTicks = 0;
    }

    /**
     * Breaks whatever stands between it and you, except protected blocks.
     *
     * @param attackStall how long it has made no progress toward its victim
     * @return true when it just broke a block through (it is making progress again)
     */
    boolean dig(ServerPlayer t, int attackStall) {
        if (!FogLurkerConfig.COMMON.breakBlocks.get() || !level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING)) {
            clear(); // switched off mid-dig: no cracks left behind
            return false;
        }
        ServerLevel level = level();
        if (breaking != null) {
            BlockState state = level.getBlockState(breaking);
            if (state.isAir() || mob.distanceToSqr(Vec3.atCenterOf(breaking)) > 3.5 * 3.5 || !canBreak(breaking)) {
                level.destroyBlockProgress(mob.getId(), breaking, -1);
                breaking = null;
                return false;
            }
            breakProgress++;
            mob.getLookControl().setLookAt(Vec3.atCenterOf(breaking));
            if (breakProgress % 5 == 0) {
                mob.swing(InteractionHand.MAIN_HAND);
                level.playSound(null, breaking, state.getSoundType().getHitSound(), SoundSource.HOSTILE, 1.0F, 0.6F);
            }
            int stage = Math.min(9, breakProgress * 10 / breakTotal);
            if (breakProgress == 1 || stage != Math.min(9, (breakProgress - 1) * 10 / breakTotal)) {
                level.destroyBlockProgress(mob.getId(), breaking, stage); // only when the crack grows (it goes to every player)
            }
            if (breakProgress >= breakTotal) {
                level.destroyBlockProgress(mob.getId(), breaking, -1);
                level.destroyBlock(breaking, true, mob);
                breaking = null;
                pushTicks = 0;
                return true;
            }
            return false;
        }
        // Pressing against something without managing to climb it (a ceiling stops the climb).
        boolean pushing = mob.horizontalCollision && Math.abs(mob.getDeltaMovement().y) < 0.03;
        pushTicks = pushing ? pushTicks + 1 : Math.max(0, pushTicks - 1);
        double dy = t.getY() - mob.getY();
        double horizontal = Math.sqrt(Mth.square(t.getX() - mob.getX()) + Mth.square(t.getZ() - mob.getZ()));
        BlockPos feet = mob.blockPosition();
        BlockPos pick = null;
        boolean stalled = attackStall > 40 && !mob.isClimbing();
        if (dy < -1.5 && mob.onGround() && (horizontal < 1.5 || stalled && horizontal < 3)) {
            pick = solid(feet.below()) ? feet.below() : null;          // you are under it: dig down
        } else if (dy > 1.5 && !mob.isClimbing() && (horizontal < 1.5 || stalled && horizontal < 3)) {
            pick = solid(feet.above(2)) ? feet.above(2) : null;        // you are above a ceiling: dig up
        }
        if (pick == null && (pushTicks > 20 || stalled)) {
            Direction dir = Direction.getApproximateNearest(t.getX() - mob.getX(), 0, t.getZ() - mob.getZ());
            BlockPos front = feet.relative(dir);
            // tunnel two high toward you, or down at an angle if you are below
            pick = solid(front.above()) ? front.above() : solid(front) ? front
                    : dy < -1 && solid(front.below()) ? front.below() : null;
        }
        if (pick != null && canBreak(pick)) {
            float hardness = level.getBlockState(pick).getDestroySpeed(level, pick);
            breaking = pick;
            breakProgress = 0;
            int ticks = (int) Mth.clamp(6 + hardness * 6, 6, 60);
            // Anything past 1 s goes twice as fast: dirt 0.45 s, stone 0.75 s, planks 0.9 s, iron 1.4 s, at most 2 s.
            breakTotal = ticks > 20 ? 20 + (ticks - 20) / 2 : ticks;
        }
        return false;
    }

    boolean solid(BlockPos pos) {
        BlockState s = level().getBlockState(pos);
        return !s.isAir() && !s.getCollisionShape(level(), pos).isEmpty();
    }

    /** Lava, or water that is part of a body of water (a poured bucket is not a reason to stop digging). */
    private static boolean blocksDiggingFluid(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.material.FluidState fluid = level.getFluidState(pos);
        return !fluid.isEmpty() && (!fluid.is(net.minecraft.tags.FluidTags.WATER) || SpotFinder.isWaterBodyBlock(level, pos));
    }

    /** Never deepslate/obsidian/bedrock (tag), nothing as hard as obsidian, nothing holding items or data. */
    boolean canBreak(BlockPos pos) {
        ServerLevel level = level();
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || s.is(ModTags.UNBREAKABLE) || s.getCollisionShape(level, pos).isEmpty() || blocksDiggingFluid(level, pos)) {
            return false;
        }
        for (Direction d : Direction.values()) {
            if (blocksDiggingFluid(level, pos.relative(d))) {
                return false; // breaking it would let lava or water pour in on you
            }
        }
        float hardness = s.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness >= 50.0F || level.getBlockEntity(pos) != null) {
            return false;
        }
        if (s.is(net.minecraft.tags.BlockTags.WITHER_IMMUNE)) {
            return false;
        }
        // Claim and protection mods get their say: the same block-break check a player would cause, from a fake
        // player (which claim mods keep out of claims), as the torch haunting does. A refusal is remembered for 2 s,
        // so pressing against a claimed wall does not ask them again every tick.
        if (pos.equals(claimRefusedAt) && mob.tickCount < claimRefusedUntil) {
            return false;
        }
        boolean allowed = net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level,
                net.fabricmc.fabric.api.entity.FakePlayer.get(level), pos, s, level.getBlockEntity(pos));
        if (!allowed) {
            claimRefusedAt = pos.immutable();
            claimRefusedUntil = mob.tickCount + 40;
        }
        return allowed;
    }
}
