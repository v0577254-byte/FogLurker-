package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import net.minecraft.resources.ResourceLocation;

/** The client's accessibility settings that are not checked where they are drawn (see FogLurkerConfig.Client). */
public final class Accessibility {
    private Accessibility() {
    }

    /** 1 for every other sound; scareVolume/100 for the mod's own. Safe before the config has loaded (then 1). */
    public static float volumeFor(ResourceLocation sound) {
        if (sound == null || !FogLurkerMod.MOD_ID.equals(sound.getNamespace())) {
            return 1F;
        }
        try {
            return volume(FogLurkerConfig.CLIENT.scareVolume.get());
        } catch (IllegalStateException notLoadedYet) {
            return 1F;
        }
    }

    /** A percentage as a volume factor, clamped to 0..1 (a hand-edited config cannot make anything louder). */
    public static float volume(int percent) {
        return Math.max(0, Math.min(100, percent)) / 100F;
    }
}
