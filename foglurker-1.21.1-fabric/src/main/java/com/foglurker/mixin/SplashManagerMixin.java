package com.foglurker.mixin;

import com.foglurker.FogLurkerMod;
import com.foglurker.client.SplashPool;
import com.foglurker.config.FogLurkerConfig;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.resources.SplashManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Let higher-priority menu replacements handle the request first. */
@Mixin(value = SplashManager.class, priority = 900)
public abstract class SplashManagerMixin {
    @Unique private final SplashPool foglurker$pool = new SplashPool();

    @Inject(method = "apply(Ljava/util/List;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("TAIL"), require = 0)
    private void foglurker$reload(List<String> vanilla, ResourceManager resources, ProfilerFiller profiler, CallbackInfo ci) {
        foglurker$pool.reload(() -> resources.open(FogLurkerMod.id("texts/splashes.txt")));
    }

    @Inject(method = "getSplash", at = @At("HEAD"), cancellable = true, require = 0)
    private void foglurker$select(CallbackInfoReturnable<SplashRenderer> cir) {
        int percent;
        try {
            percent = FogLurkerConfig.CLIENT.splashChance.get();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        String line = foglurker$pool.choose(percent, ThreadLocalRandom.current());
        if (line != null) {
            cir.setReturnValue(new SplashRenderer(line));
        }
    }
}
