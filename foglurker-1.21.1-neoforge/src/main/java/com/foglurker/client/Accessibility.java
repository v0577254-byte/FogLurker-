package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/** The client's accessibility settings that are not checked where they are drawn (see FogLurkerConfig.Client). */
public final class Accessibility {
    private Accessibility() {
    }

    /** The sudden loud ones (sound events): with suddenLoudSounds off they are never loud. */
    static final Set<String> SUDDEN_LOUD = Set.of("lurker.scream", "lurker.reveal", "scare.scream_behind", "scare.face_scream",
            "scare.face_shriek", "scare.shriek", "scare.wall_slam", "scare.glass_break");
    /** How loud a sudden loud sound still is with suddenLoudSounds off. */
    public static final float SUDDEN_QUIET = 0.2F;

    /**
     * 1 for every other sound; for the mod's own: scareVolume/100, times jumpscareVolume/100 for the jumpscares, at most
     * {@link #SUDDEN_QUIET} for a sudden loud one with suddenLoudSounds off, and 0 while the warning is open.
     * Safe before the config has loaded (then 1).
     */
    public static float volumeFor(ResourceLocation sound) {
        if (sound == null || !FogLurkerMod.MOD_ID.equals(sound.getNamespace())) {
            return 1F;
        }
        if (WarningScreen.isOpen()) {
            return 0F; // nothing frightening while someone is reading the warning
        }
        try {
            var c = FogLurkerConfig.CLIENT;
            float v = volume(c.scareVolume.get());
            String path = sound.getPath();
            if (path.startsWith("scare.") || path.startsWith("scare/")) {
                v *= volume(c.jumpscareVolume.get());
            }
            if (!c.suddenLoudSounds.get() && isSuddenLoud(path)) {
                v = Math.min(v, SUDDEN_QUIET);
            }
            return v;
        } catch (IllegalStateException notLoadedYet) {
            return 1F;
        }
    }

    /** By sound event name ("scare.shriek") or file ("scare/shriek_1", "lurker/scream_1"). */
    static boolean isSuddenLoud(String path) {
        if (SUDDEN_LOUD.contains(path)) {
            return true;
        }
        int under = path.lastIndexOf('_');
        String event = path.replace('/', '.');
        return under > 0 && path.indexOf('/') > 0 && SUDDEN_LOUD.contains(event.substring(0, event.lastIndexOf('_')));
    }

    /** A percentage as a volume factor, clamped to 0..1 (a hand-edited config cannot make anything louder). */
    public static float volume(int percent) {
        return Math.max(0, Math.min(100, percent)) / 100F;
    }

    /** How strong the camera shake is, 0..1 (0 with cameraShake off). */
    public static float shake() {
        try {
            var c = FogLurkerConfig.CLIENT;
            return c.cameraShake.get() ? volume(c.screenShake.get()) : 0F;
        } catch (IllegalStateException notLoadedYet) {
            return 1F;
        }
    }

    public static boolean reducedGlitch() {
        try {
            return FogLurkerConfig.CLIENT.reducedGlitch.get();
        } catch (IllegalStateException notLoadedYet) {
            return false;
        }
    }

    /** Whether hallucinations may be shown (the setting is on, and the warning is not open). */
    public static boolean hallucinations() {
        try {
            return FogLurkerConfig.CLIENT.hallucinations.get() && !WarningScreen.isOpen();
        } catch (IllegalStateException notLoadedYet) {
            return true;
        }
    }

    /** True while the warning is open: no scare, omen or vision starts (they are dropped, not saved for later). */
    public static boolean calm() {
        return WarningScreen.isOpen();
    }
}
