package com.foglurker.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Accessibility: the client's own volume cap for Fog Lurker's sounds (config scareVolume). */
@Mixin(SoundEngine.class)
public abstract class ScareVolumeMixin {
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"),
            cancellable = true, require = 0) // optional: without it the mod's sounds simply follow Minecraft's sliders
    private void foglurker$scareVolume(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValue() * com.foglurker.client.Accessibility.volumeFor(sound.getLocation()));
    }
}
