package com.foglurker.util;

/**
 * How the Crucifix's aftermath (Christmas features 19 and 20) mixes with the other fogs on the player's screen. Pure
 * maths, so the game tests can check it. The priority, highest first:
 * <ol>
 *   <li>the creature's own fog (its chase included): never thinned while it hunts, never made thicker by this;</li>
 *   <li>broke free ({@code failed}): a floor of {@link #FAILED_FOG} at most, a darker colour; never more fog than that,
 *       so the way out stays visible;</li>
 *   <li>banished ({@code divine}): every fog of the mod (the light fog, the winter fog, a leftover chase fog) cleared
 *       by up to {@link #DIVINE_CLEAR}, and a warm tint. Ignored while a failed aftermath is on (danger first);</li>
 *   <li>the winter fog, then the light fog that is always there.</li>
 * </ol>
 * Minecraft's own weather and fog are never touched. Each blend goes 0..1 in and out, so nothing pops.
 */
public final class AftermathMix {
    public static final float FAILED_FOG = 0.45F;
    public static final float DIVINE_CLEAR = 0.8F;
    /** How much darker the fog's colour gets after a failed intervention, at most. */
    public static final float FAILED_DARKEN = 0.45F;
    /** How far toward gold the fog's colour goes after a banishment, at most. */
    public static final float DIVINE_TINT = 0.18F;
    /** Fading in and out, in ticks. */
    public static final int FADE_IN = 40;
    public static final int FADE_OUT = 100;

    private AftermathMix() {
    }

    /**
     * @param creature the creature's fog (0..1), its chase included
     * @param ambient  the light fog that is always there
     * @param divine   the banished blend (0..1)
     * @param failed   the broke-free blend (0..1)
     */
    public static float fog(float creature, float ambient, float divine, float failed) {
        float c = clamp(creature);
        float a = clamp(ambient);
        float f = clamp(failed);
        float d = f > 0F ? 0F : clamp(divine);
        float base = Math.max(c, a);
        if (f > 0F) {
            return Math.max(base, FAILED_FOG * f); // (a floor, never above the chase's own)
        }
        return base * (1F - DIVINE_CLEAR * d);
    }

    /** The winter fog under the aftermath (cleared by a banishment; a failed one leaves it as it is). */
    public static float winter(float winter, float divine, float failed) {
        float d = clamp(failed) > 0F ? 0F : clamp(divine);
        return Math.max(0F, winter) * (1F - DIVINE_CLEAR * d);
    }

    /** The fog colour's brightness factor (1 = unchanged). */
    public static float brightness(float failed) {
        return 1F - FAILED_DARKEN * clamp(failed);
    }

    /** How far toward gold the colour goes (0 = unchanged); only under open sky, and never while it broke free. */
    public static float gold(float divine, float failed, boolean openSky) {
        return openSky && clamp(failed) <= 0F ? DIVINE_TINT * clamp(divine) : 0F;
    }

    /** The blend at {@code age} ticks of an effect that lasts {@code total} (fades in, holds, fades out). */
    public static float blend(int age, int total) {
        if (age < 0 || total <= 0 || age >= total) {
            return 0F;
        }
        float in = Math.min(1F, age / (float) FADE_IN);
        float out = Math.min(1F, (total - age) / (float) FADE_OUT);
        return Math.min(in, out);
    }

    private static float clamp(float v) {
        return Float.isNaN(v) ? 0F : Math.max(0F, Math.min(1F, v));
    }
}
