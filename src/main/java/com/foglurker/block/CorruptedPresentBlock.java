package com.foglurker.block;

import com.foglurker.brain.SignsOmens;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Corrupted Present (Christmas update, feature 11): a small wrapped box in old, stained paper. Using it unwraps it:
 * the box is gone and what was inside drops (the block's loot table, the same as breaking it), sometimes with a note.
 * It opens once: the block is removed before anything drops, so a second click (or a second player) finds nothing.
 */
public class CorruptedPresentBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 12, 15), box(4, 12, 4, 12, 15, 12));

    public CorruptedPresentBlock(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            SignsOmens.unwrap(server, pos, sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
