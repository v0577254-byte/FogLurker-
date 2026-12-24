package com.foglurker.mixin;

import com.mojang.math.Transformation;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Sets a display entity's transformation directly (Christmas feature 25: the crucifix's 66 hand and cloud parts are
 * moved every 2 ticks, and doing it through a full NBT save and load of each one was the mod's largest allocation in
 * the measured scene). Optional: if it does not apply, DivineIntervention goes back to the NBT way.
 */
@Mixin(Display.class)
public interface DisplayInvoker {
    @Invoker("setTransformation")
    void foglurker$setTransformation(Transformation transformation);

    @Invoker("setTransformationInterpolationDuration")
    void foglurker$setInterpolationDuration(int ticks);

    @Invoker("setTransformationInterpolationDelay")
    void foglurker$setInterpolationDelay(int ticks);
}
