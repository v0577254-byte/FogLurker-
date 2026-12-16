package com.foglurker.client;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.registry.ModSounds;
import com.foglurker.util.AftermathMix;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * After the Crucifix's scene, on this screen only (Christmas features 19 and 20; see util/AftermathMix for how it
 * mixes with the other fogs):
 * <ul>
 *   <li>banished: golden motes round them, a quiet chime, a warmer and clearer sky for about 20 seconds. Under a roof
 *       or outside the overworld only the motes and the chime (no sky to clear);</li>
 *   <li>broke free: a darker sky and distorted, slowed-down sounds for as long as the chase lasts (a minute at most),
 *       never more fog than the chase's own.</li>
 * </ul>
 * Nothing is changed and then put back: the fog and its colour are only adjusted while drawn, so when it ends (in
 * time, when the chase stops, on death, on leaving the world) there is nothing to restore and nothing later is
 * overwritten.
 */
public final class AftermathEffects {
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.82F, 0.35F), 0.9F);

    private static int divineAge = -1;
    private static int divineTotal;
    private static int failedAge = -1;
    private static int failedTotal;
    private static boolean chaseSeen;
    private static int nextSound;

    private AftermathEffects() {
    }

    public static void divine(int ticks) {
        if (!FogLurkerConfig.CLIENT.aftermath.get()) {
            return;
        }
        divineAge = 0;
        divineTotal = Math.max(100, Math.min(1200, ticks));
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.getSoundManager().play(new SimpleSoundInstance(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 0.6F, 0.7F,
                    mc.player.getRandom(), mc.player.getX(), mc.player.getY() + 2, mc.player.getZ()));
        }
    }

    public static void failed(int ticks) {
        if (!FogLurkerConfig.CLIENT.aftermath.get()) {
            return;
        }
        failedAge = 0;
        failedTotal = Math.max(200, Math.min(2400, ticks));
        chaseSeen = false;
        nextSound = 60;
    }

    /** The banished blend now (0..1). */
    public static float divine(float partialTick) {
        return divineAge < 0 ? 0F : AftermathMix.blend(Math.round(divineAge + partialTick), divineTotal);
    }

    /** The broke-free blend now (0..1). */
    public static float failed(float partialTick) {
        return failedAge < 0 ? 0F : AftermathMix.blend(Math.round(failedAge + partialTick), failedTotal);
    }

    /** Whether the sky over them can be cleared (open sky, in the overworld). */
    static boolean openSky(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.level.dimension() == Level.OVERWORLD
                && mc.level.canSeeSky(BlockPos.containing(mc.player.getEyePosition()));
    }

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (!FogLurkerConfig.CLIENT.aftermath.get() || !mc.player.isAlive()) {
            clear(); // (switched off, or died: it ends here)
            return;
        }
        if (divineAge >= 0) {
            if (++divineAge >= divineTotal) {
                divineAge = -1;
            } else if (divineAge % 2 == 0 && divine(0F) > 0.1F) {
                var r = mc.player.getRandom();
                double a = r.nextDouble() * Math.PI * 2, d = 1.0 + r.nextDouble() * 2.5;
                mc.level.addParticle(GOLD, mc.player.getX() + Math.cos(a) * d, mc.player.getY() + 0.3 + r.nextDouble() * 2.2,
                        mc.player.getZ() + Math.sin(a) * d, 0, 0.02, 0);
            }
        }
        if (failedAge >= 0) {
            failedAge++;
            // It ends with the chase (after it had started), or at the latest when its time is up.
            if (ChaseMusic.playing()) {
                chaseSeen = true;
            } else if (chaseSeen && failedAge < failedTotal - AftermathMix.FADE_OUT) {
                failedAge = failedTotal - AftermathMix.FADE_OUT;
            }
            if (failedAge >= failedTotal) {
                failedAge = -1;
            } else if (--nextSound <= 0 && failed(0F) > 0.3F) {
                nextSound = 120 + mc.player.getRandom().nextInt(100);
                var r = mc.player.getRandom();
                double a = r.nextDouble() * Math.PI * 2;
                SoundEvent s = r.nextBoolean() ? ModSounds.BREATHE.get() : ModSounds.HANG_CREAK.get();
                // The creature's own sounds, slowed right down and far off: distorted, never loud.
                mc.getSoundManager().play(new SimpleSoundInstance(s, SoundSource.HOSTILE,
                        0.35F, // (capped by scareVolume like all its sounds: ScareVolumeMixin)
                        0.5F + r.nextFloat() * 0.1F, r,
                        mc.player.getX() + Math.cos(a) * 12, mc.player.getY() + 1, mc.player.getZ() + Math.sin(a) * 12));
            }
        }
    }

    /** The fog's colour, adjusted: darker after it broke free, a touch golden after a banishment (open sky only). */
    static float[] tint(Minecraft mc, float r, float g, float b, float partialTick) {
        float failed = failed(partialTick);
        float k = AftermathMix.brightness(failed);
        r *= k;
        g *= k;
        b *= k * (1F + 0.05F * failed); // (a little colder as it darkens)
        float gold = AftermathMix.gold(divine(partialTick), failed, openSky(mc));
        if (gold > 0F) {
            float top = Math.max(r, Math.max(g, b));
            r = Mth.lerp(gold, r, Math.min(1F, top * 1.05F));
            g = Mth.lerp(gold, g, top * 0.86F);
            b = Mth.lerp(gold, b, top * 0.55F);
        }
        return new float[]{r, g, b};
    }

    public static boolean active() {
        return divineAge >= 0 || failedAge >= 0;
    }

    public static void clear() {
        divineAge = -1;
        failedAge = -1;
        chaseSeen = false;
    }
}
