package com.foglurker.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Accessibility: the client's own volume cap for Fog Lurker's sounds (config scareVolume). A sound's volume is worked
 * out in two places: once when it starts (in play, from its volume and its slider) and again while it plays (for sounds
 * that change as they go, and when a slider moves). Both are capped. Optional: without it the mod's sounds simply
 * follow Minecraft's sliders.
 */
@Mixin(SoundEngine.class)
public abstract class ScareVolumeMixin {
    /** The sound being started right now (render thread only), so its starting volume can be capped too. */
    @Unique
    private static SoundInstance foglurker$starting;

    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("HEAD"), require = 0)
    private void foglurker$starting(SoundInstance sound, CallbackInfo ci) {
        foglurker$starting = sound;
    }

    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("RETURN"), require = 0)
    private void foglurker$started(SoundInstance sound, CallbackInfo ci) {
        foglurker$starting = null;
    }

    /** Its starting volume (only while it is being started: the other overload below covers every later change). */
    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true, require = 0)
    private void foglurker$scareVolumeAtStart(float volume, SoundSource source, CallbackInfoReturnable<Float> cir) {
        SoundInstance sound = foglurker$starting;
        if (sound != null) {
            cir.setReturnValue(cir.getReturnValue() * com.foglurker.client.Accessibility.volumeFor(sound.getLocation()));
        }
    }

    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"),
            cancellable = true, require = 0)
    private void foglurker$scareVolume(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValue() * com.foglurker.client.Accessibility.volumeFor(sound.getLocation()));
    }
}
