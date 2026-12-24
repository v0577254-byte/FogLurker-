package com.foglurker.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Santa's list: farmland trampled back to dirt by a player (Fabric has no event for it; Forge and NeoForge do). Only a
 * fall onto farmland passes the entity that did it. Optional: without it, trampling just counts nothing.
 */
@Mixin(FarmBlock.class)
public abstract class FarmBlockMixin {
    @Inject(method = "turnToDirt", at = @At("HEAD"))
    private static void foglurker$trampled(@Nullable Entity entity, BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
        if (entity instanceof ServerPlayer p && !level.isClientSide()) {
            com.foglurker.brain.NaughtyOrNice.onFarmlandTrampled(p);
        }
    }
}
