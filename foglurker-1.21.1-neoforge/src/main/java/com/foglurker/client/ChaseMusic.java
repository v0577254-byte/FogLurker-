package com.foglurker.client;

import com.foglurker.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/**
 * The enraged chase's music, on this player's game only (the server sends it to the one being chased). It plays on
 * the Music slider (and the mod's own scareVolume), fades in over a second, fades out over a second when told to
 * stop, stops at once when leaving the world, and is never played twice at the same time. Minecraft's own music is
 * held back while it plays.
 */
public final class ChaseMusic {
    private static final float FADE_PER_TICK = 0.05F;
    private static Track current;

    private ChaseMusic() {
    }

    public static void set(boolean play) {
        Minecraft mc = Minecraft.getInstance();
        if (play) {
            if (current != null && !current.isStopped()) {
                current.fadingOut = false; // (already playing, or fading: it simply carries on)
                return;
            }
            current = new Track();
            mc.getMusicManager().stopPlaying();
            mc.getSoundManager().play(current);
        } else if (current != null) {
            current.fadingOut = true;
        }
    }

    /** Leaving the world: no fade, it just stops. */
    public static void stopNow() {
        if (current != null) {
            Minecraft.getInstance().getSoundManager().stop(current);
            current = null;
        }
    }

    public static boolean playing() {
        return current != null && !current.isStopped();
    }

    /** Once a client tick: keeps Minecraft's music quiet while the chase plays. */
    static void tick(Minecraft mc) {
        if (current == null) {
            return;
        }
        if (current.isStopped()) {
            current = null;
        } else if (mc.level != null && mc.level.getGameTime() % 20 == 0) {
            mc.getMusicManager().stopPlaying();
        }
    }

    private static final class Track extends AbstractTickableSoundInstance {
        boolean fadingOut;

        Track() {
            super(ModSounds.CHASE_MUSIC.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = FADE_PER_TICK;
        }

        @Override
        public void tick() {
            if (fadingOut) {
                this.volume -= FADE_PER_TICK;
                if (this.volume <= 0F) {
                    this.volume = 0F;
                    stop();
                }
            } else if (this.volume < 1F) {
                this.volume = Math.min(1F, this.volume + FADE_PER_TICK);
            }
        }
    }
}
