package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.learning.PlayerBehaviorProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import org.jetbrains.annotations.Nullable;
import java.util.List;

/**
 * Adaptive personality: what it learns about how each player plays, on top of how they move and type (see
 * BehaviorTracker), and how it changes what it does. All of it is about play, never about the person: no chat is
 * read here, and what is learned from chat (how fast they answer) is only learned while they let it learn from their
 * chat, and is forgotten with the rest when they opt out.
 * <ul>
 *   <li><b>Escape strategies:</b> each way they got away (into water, behind soul fire, with a bell) is counted. The
 *   second time a way works, it waits at the water's edge or outside the ward 15 seconds longer before giving up, and
 *   so on up to 45 seconds; after the second bell, bells keep it off them for longer before it learns to ignore them.</li>
 *   <li><b>Hiding places:</b> where they got away is remembered (a few places, the most used kept). Hiding in a place
 *   they have used twice, it waits another 20 seconds, and the knocking and the noises of the small scares come there
 *   more often: it knows where they hide.</li>
 *   <li><b>Routine:</b> at night, every 30 seconds, whether they are out (away from home, under the sky) is counted per
 *   part of the night. Once it knows (20 nights' worth of samples), its night visit is planned for when they are
 *   usually out.</li>
 *   <li><b>Disguise:</b> as them, its chat replies take as long as theirs usually do (see LurkerChat).</li>
 * </ul>
 */
public final class Adaptation {
    private Adaptation() {
    }

    public static final String WATER = "WATER";
    public static final String WARD = "WARD";
    public static final String BELL = "BELL";

    public static boolean on() {
        return FogLurkerConfig.COMMON.adaptive.get();
    }

    /** Ticks it waits longer at the water's edge or outside a ward before giving up on {@code t}. */
    public static int extraWait(@Nullable PlayerBehaviorProfile p, String kind, @Nullable ServerPlayer t) {
        if (!on() || p == null) {
            return 0;
        }
        int learned = Math.min(3, Math.max(0, p.escapeCount(kind) - 1)) * 15 * 20;
        int hideout = t != null && p.hideoutUses(t.level().dimension().location().toString(), t.blockPosition(), 8) >= 2 ? 20 * 20 : 0;
        return Math.min(65 * 20, learned + hideout);
    }

    /** They got away by {@code kind}, at where they are now. */
    public static void escaped(@Nullable PlayerBehaviorProfile p, String kind, @Nullable ServerPlayer t) {
        if (!on() || p == null) {
            return;
        }
        p.noteEscapeKind(kind);
        if (t != null) {
            p.noteHideout(t.level().dimension().location().toString(), t.blockPosition());
        }
    }

    /** How much longer a bell keeps it off them: 1x, then +50% for each bell escape after the first, up to 3x. */
    public static double bellFactor(@Nullable PlayerBehaviorProfile p) {
        if (!on() || p == null) {
            return 1.0;
        }
        return 1.0 + 0.5 * Math.min(4, Math.max(0, p.escapeCount(BELL) - 1));
    }

    /** True when they are in a place they have got away in at least twice. */
    public static boolean atHideout(@Nullable PlayerBehaviorProfile p, ServerPlayer t) {
        return on() && p != null && p.hideoutUses(t.level().dimension().location().toString(), t.blockPosition(), 8) >= 2;
    }

    /** Samples needed before the night visit follows their routine. */
    public static final int ROUTINE_SAMPLES = 20 * 6;

    /**
     * When in the night to come (ticks of the day), following when these players are usually out; -1 if it does not
     * know enough yet (the usual random moment then).
     */
    public static int plannedNightTime(List<PlayerBehaviorProfile> profiles, RandomSource r) {
        if (!on() || profiles.isEmpty()) {
            return -1;
        }
        int[] sum = new int[6];
        int total = 0;
        for (PlayerBehaviorProfile p : profiles) {
            for (int i = 0; i < 6; i++) {
                sum[i] += p.nightOut[i];
                total += p.nightOut[i];
            }
        }
        if (total < ROUTINE_SAMPLES) {
            return -1;
        }
        // (Never the last sixth: it leaves time to come before the dawn.)
        int pick = r.nextInt(Math.max(1, total - sum[5]));
        int sixth = 0;
        for (; sixth < 5; sixth++) {
            pick -= sum[sixth];
            if (pick < 0) {
                break;
            }
        }
        sixth = Math.min(4, sixth);
        int span = (LurkerDirector.NIGHT_END - LurkerDirector.NIGHT_START) / 6;
        return LurkerDirector.NIGHT_START + sixth * span + 200 + r.nextInt(Math.max(1, span - 400));
    }

    /** Every 30 seconds at night, for each player: are they out? (BehaviorTracker) */
    public static void sampleNight(ServerPlayer p, PlayerBehaviorProfile prof) {
        if (!on()) {
            return;
        }
        long time = Math.floorMod(p.serverLevel().getDayTime(), 24000L);
        if (time < LurkerDirector.NIGHT_START || time >= LurkerDirector.NIGHT_END) {
            return;
        }
        String dim = p.level().dimension().location().toString();
        BlockPos at = p.blockPosition();
        boolean away = !prof.homeKnown || !prof.isNearHome(dim, at, 32);
        if (away && p.serverLevel().canSeeSky(at.above())) {
            prof.noteNightOut((int) ((time - LurkerDirector.NIGHT_START) * 6 / (LurkerDirector.NIGHT_END - LurkerDirector.NIGHT_START)));
        }
    }
}
