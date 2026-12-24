package com.foglurker.client;

import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * The sounds of the big one's body, played on each player's own game in time with its animations: a claw on every
 * footfall of its gait (heavier and faster when it runs, booming when it walks risen to full height), its tail dragging
 * behind it, slow breathing while it holds still, the jaw clacking and the bones cracking with its twitches and the head
 * that turns right over, a hiss when it notices you, the creak of rising, the thud of falling dead, the creak of the
 * branch it hangs from.
 *
 * <p>Everything here comes from what every player's game already knows (where it is, what it is doing, the world's time
 * and its id), so all players hear the same thing at the same moment, and nothing is sent over the network. It runs from
 * the entity's client tick, so it is heard even when it is behind you (not drawn). While it is drawn with the animated
 * body the footfalls follow that body's own walk cycle; otherwise they follow the same cycle worked out here.
 */
public final class LurkerSounds {
    /** Beyond this (blocks) its body makes no sounds worth playing. */
    private static final double RANGE = 40.0;
    /** How far it moves (model pixels) per walk, stalk, sprint and risen-walk cycle (from the animation file). */
    private static final float WALK_CYCLE = 24.19F;
    private static final float STALK_CYCLE = 13.89F;
    private static final float SPRINT_CYCLE = 73.68F;
    private static final float STAND_CYCLE = 26.67F;
    /** How much the renderer stretches it at full height (9.5 blocks over its 75.9 px standing model). */
    private static final float STRETCH = 9.5F * 16F / (1.05F * 75.89F);
    /** Where in each cycle a hand or foot comes down: four even beats crawling, a gallop sprinting, two feet risen. */
    private static final float[] CRAWL_BEATS = {0F, 0.25F, 0.5F, 0.75F};
    private static final float[] SPRINT_BEATS = {0F, 0.40F, 0.48F, 0.92F};
    private static final float[] STAND_BEATS = {0F, 0.5F};
    /** The tick of its death when it hits the ground (the death animation falls over in its first 13 ticks). */
    private static final int DEATH_LAND = 12;

    static final class State {
        boolean started;
        double lastX;
        double lastZ;
        float lastYaw;
        float speed;      // model pixels per tick, smoothed
        float phase;      // the crawl cycle
        float phase2;     // the risen walk cycle
        float lastPhase;
        float lastPhase2;
        int stillTicks;
        int nextBreath;
        int nextDrag;
        int nextCreak;
        boolean wasAggressive;
        boolean wasStanding;
        boolean wasUpright;
        boolean fell;
        long lastTime;
    }

    private LurkerSounds() {
    }

    public static void tick(FogLurkerEntity e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !e.isBig() || e.getDisguise() != Disguise.CRAWLER || e.isTransforming() || e.isFlopped()
                || e.isInvisible() || e.isSilent() || mc.player.distanceToSqr(e) > RANGE * RANGE) {
            if (e.soundState instanceof State s) {
                s.started = false; // (starts afresh when it comes back: no step for the distance it moved meanwhile)
            }
            return;
        }
        if (!(e.soundState instanceof State)) {
            e.soundState = new State();
        }
        State s = (State) e.soundState;
        long time = e.level().getGameTime();
        float yaw = e.yBodyRot;
        if (!s.started || time - s.lastTime > 5) {
            s.started = true;
            s.lastX = e.getX();
            s.lastZ = e.getZ();
            s.lastYaw = yaw;
            s.wasAggressive = e.isAggressive();
            s.wasStanding = e.isStanding();
            s.wasUpright = e.isUpright();
            s.fell = e.deathTime > DEATH_LAND;
            s.nextBreath = 20 + Math.floorMod(e.getId(), 40);
            s.lastTime = time;
            return;
        }
        s.lastTime = time;
        boolean dead = e.deathTime > 0 || !e.isAlive();
        float stand = Math.max(e.standProgress(1F), e.uprightProgress(1F));
        boolean giant = e.standProgress(1F) > 0.5F; // risen to its full height, not just upright at its normal size

        // --- one-off moments
        if (e.deathTime >= DEATH_LAND && !s.fell) {
            s.fell = true;
            play(e, ModSounds.DEATH_FALL.get(), giant ? 2.0F : 1.2F, giant ? 0.7F : 1.0F);
        }
        if (dead) {
            return;
        }
        boolean aggressive = e.isAggressive();
        if (aggressive && !s.wasAggressive) {
            play(e, ModSounds.ALERT.get(), 1.0F, 1.0F); // it has noticed you: the head comes up
        }
        s.wasAggressive = aggressive;
        if (e.isStanding() && !s.wasStanding) {
            play(e, ModSounds.STAND_CREAK.get(), 2.0F, 0.75F); // (rising until it is taller than the trees)
        } else if (e.isUpright() && !s.wasUpright) {
            play(e, ModSounds.STAND_CREAK.get(), 1.0F, 1.1F);
        }
        s.wasStanding = e.isStanding();
        s.wasUpright = e.isUpright();

        // --- how fast it moves, in the same units as its animation
        double dx = e.getX() - s.lastX;
        double dz = e.getZ() - s.lastZ;
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > 3.0) {
            dist = 0.0; // (teleported)
        }
        float yawStep = Math.abs(Mth.wrapDegrees(yaw - s.lastYaw));
        s.lastX = e.getX();
        s.lastZ = e.getZ();
        s.lastYaw = yaw;
        float scale = 1.05F * (1F + e.standProgress(1F) * (STRETCH - 1F));
        float travel = (float) (dist * 16.0 / scale) + yawStep * 0.12F;
        s.speed += (travel - s.speed) * 0.2F;
        boolean moving = s.speed > 0.35F;
        boolean sprinting = s.speed > (aggressive ? 3.0F : 3.8F);

        // --- footfalls: on the beats of its gait, from the drawn body's own cycle while it is being drawn
        float cycle = sprinting ? SPRINT_CYCLE : aggressive ? STALK_CYCLE : WALK_CYCLE;
        s.phase = (s.phase + travel / cycle) % 1F;
        s.phase2 = (s.phase2 + travel / STAND_CYCLE) % 1F;
        if (e.rigState instanceof BigLurkerRig.Smooth sm && e.tickCount - sm.lastAge < 1.5F) {
            s.phase = sm.phase;
            s.phase2 = sm.phase2;
        }
        if (moving && !e.isHanging()) {
            boolean risen = stand > 0.5F;
            float from = risen ? s.lastPhase2 : s.lastPhase;
            float to = risen ? s.phase2 : s.phase;
            int beats = crossed(from, to, risen ? STAND_BEATS : sprinting ? SPRINT_BEATS : CRAWL_BEATS);
            for (int k = 0; k < Math.min(beats, 2); k++) {
                float pitch = 0.9F + e.getRandom().nextFloat() * 0.2F;
                if (risen) {
                    play(e, ModSounds.STEP.get(), giant ? 2.2F : 0.9F, pitch * (giant ? 0.55F : 0.85F));
                } else if (sprinting) {
                    play(e, ModSounds.STEP_SPRINT.get(), 0.8F, pitch);
                } else {
                    play(e, ModSounds.STEP.get(), aggressive ? 0.22F : 0.45F, pitch); // (stalking, it barely makes a sound)
                }
            }
        }
        s.lastPhase = s.phase;
        s.lastPhase2 = s.phase2;

        // --- the tail dragging behind it (each clip is three seconds; they follow one another while it moves)
        if (moving && !e.isHanging() && --s.nextDrag <= 0) {
            play(e, ModSounds.TAIL_DRAG.get(), sprinting ? 0.5F : aggressive ? 0.18F : 0.3F, giant ? 0.7F : 1.0F);
            s.nextDrag = 56 + e.getRandom().nextInt(10);
        } else if (!moving) {
            s.nextDrag = Math.min(s.nextDrag, 6);
        }

        // --- breathing while it holds still, but not in its dead-still moments (then there is nothing at all)
        s.stillTicks = moving ? 0 : s.stillTicks + 1;
        boolean deadStill = !aggressive && BigLurkerRig.window(time, e.getId(), 9, 160F, 0.45F);
        if (s.stillTicks > 15 && !deadStill && !e.isHanging() && !e.isDancing() && --s.nextBreath <= 0) {
            play(e, ModSounds.BREATHE.get(), aggressive ? 0.25F : 0.35F, giant ? 0.7F : 0.95F + e.getRandom().nextFloat() * 0.1F);
            s.nextBreath = 80 + e.getRandom().nextInt(30);
        }

        // --- hanging from a branch, the wood creaks under it
        if (e.isHanging() && --s.nextCreak <= 0) {
            play(e, ModSounds.HANG_CREAK.get(), 0.5F, 0.9F + e.getRandom().nextFloat() * 0.2F);
            s.nextCreak = 80 + e.getRandom().nextInt(60);
        }

        // --- the twitches its animation plays (the same moments, worked out the same way)
        if (!e.isDancing()) {
            int seed = e.getId();
            if (starts(time, seed, 5, 70F, 12F)) {
                play(e, ModSounds.JAW_CLACK.get(), 0.5F, 0.9F + e.getRandom().nextFloat() * 0.2F);
            }
            if (starts(time, seed, 3, 130F, 5F)) {
                play(e, ModSounds.BONE_CRACK.get(), 0.35F, 1.1F); // the neck jerks
            }
            if (stand < 0.5F && !e.isHanging()) {
                // The head turning right over, and snapping back.
                float snap = (float) ((time + Math.floorMod(seed, 1000) * 21.9) % 430.0);
                float before = (float) ((time - 1 + Math.floorMod(seed, 1000) * 21.9) % 430.0);
                if (snap < before || (before < 13F && snap >= 13F)) {
                    play(e, ModSounds.BONE_CRACK.get(), 0.7F, snap < before ? 0.9F : 1.05F);
                }
            }
        }
    }

    /** How many of the beats the cycle passed going from {@code from} to {@code to} (forward, wrapping at 1). */
    static int crossed(float from, float to, float[] beats) {
        if (to == from) {
            return 0;
        }
        int n = 0;
        for (float b : beats) {
            if (to > from ? b > from && b <= to : b > from || b <= to) {
                n++;
            }
        }
        return n;
    }

    /** True on the tick a twitch on this channel begins. */
    private static boolean starts(long time, int seed, int channel, float period, float length) {
        return BigLurkerRig.twitch(time, seed, channel, period, length) != 0F
                && BigLurkerRig.twitch(time - 1, seed, channel, period, length) == 0F;
    }

    private static void play(FogLurkerEntity e, SoundEvent sound, float volume, float pitch) {
        e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), sound, SoundSource.HOSTILE, volume, pitch, false);
    }
}
