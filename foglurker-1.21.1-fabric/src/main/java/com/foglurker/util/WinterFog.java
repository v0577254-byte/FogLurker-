package com.foglurker.util;

/**
 * Winter fog (Christmas update, feature 8): how much fog cold places and snowfall add on their own, and how fast it
 * changes. Pure maths with no client classes, so the game tests can check it. The client feeds it what it sees
 * (ClientEffects) and the result goes through the same fog curve as the creature's fog (FogCurve), so the view never
 * closes in further than that allows.
 *
 * <p>It is light on purpose: at most {@link #MAX} (about 60 blocks of view at a long render distance), only under the
 * open sky, and it never comes in all at once: {@link #step} moves it a little every tick.</p>
 */
public final class WinterFog {
    /** Cold biome, clear sky. */
    public static final float COLD = 0.16F;
    /** ...and snow falling, at its heaviest. */
    public static final float SNOW = 0.24F;
    /** The most it ever adds (cold and heavy snow, strength 100%). */
    public static final float MAX = COLD + SNOW;
    /** Share of the way to its target it moves each tick (about 10 s to settle). */
    public static final float RATE = 0.012F;

    private WinterFog() {
    }

    /**
     * @param cold       the place is cold enough to snow
     * @param snowfall   how hard it is snowing right here, 0 to 1 (0 if it is not)
     * @param skyLight   sky light where you are, 0 to 15 (under a roof or in a cave it fades out)
     * @param strength   the client's winterFogStrength, 0 to 100 percent
     * @return the winter fog wanted right now, 0 to {@link #MAX}
     */
    public static float target(boolean cold, float snowfall, int skyLight, int strength) {
        if (!cold || strength <= 0) {
            return 0F;
        }
        float snow = Math.max(0F, Math.min(1F, snowfall));
        float open = Math.max(0, Math.min(15, skyLight)) / 15F;
        float s = Math.min(100, strength) / 100F;
        return (COLD + SNOW * snow) * open * s;
    }

    /** One tick toward {@code target}: gradual both ways, and it settles exactly once close. */
    public static float step(float current, float target) {
        float next = current + (target - current) * RATE;
        return Math.abs(next - target) < 0.001F ? target : next;
    }
}
