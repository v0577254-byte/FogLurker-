package com.foglurker.brain;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.registry.ModSounds;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * False security: now and then it keeps away on purpose, for days.
 *
 * <p>A quiet spell has three parts, counted in in-game days (or 20-minute stretches of play where the sun stands
 * still): first it <b>wanes</b> for a day or two (it comes half as often and the small scares are half as frequent),
 * then it is <b>quiet</b> for {@code quietSpellMinDays}..{@code quietSpellMaxDays} days (it does not come on its own and
 * nothing haunts), and then it <b>returns</b>: that night it comes for sure, and before it does a roar is heard far
 * off. A spell is only ever planned after at least two visits since the last one ended.</p>
 *
 * <p>So the quiet is always planned: it is saved with the world, written to the log when it starts, and shown by
 * {@code /foglurker spawntimer} (operators), so an empty week is never a creature that stopped working.</p>
 *
 * <p>The visit nights themselves are jittered too ({@code scheduleJitter}): a planned night can pass without it, and a
 * night between can bring it. Which nights do is fixed per world and day, so a restart never re-rolls them.</p>
 */
public final class QuietSpells {
    public enum Phase { NONE, WANING, QUIET, RETURN }

    private QuietSpells() {
    }

    /** The day its counters use: the overworld's day, or 20-minute stretches of play where the daylight cycle is off. */
    public static long day(MinecraftServer server) {
        ServerLevel o = server.overworld();
        return sunMoves(server) ? Math.floorDiv(o.getDayTime(), 24000L) : Math.floorDiv(o.getGameTime(), 24000L);
    }

    private static boolean sunMoves(MinecraftServer server) {
        return server.overworld().getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
    }

    public static boolean enabled() {
        return FogLurkerConfig.COMMON.quietSpells.get();
    }

    /** What part of a spell (if any) {@code day} is in. */
    public static Phase phase(FogLurkerSavedData data, long day) {
        State s = data.quiet();
        if (s.quietUntil < 0 || !enabled()) {
            return Phase.NONE;
        }
        if (day < s.waneFrom) {
            return Phase.NONE; // (time went backwards past the start: as if it had not begun)
        }
        if (day < s.waneUntil) {
            return Phase.WANING;
        }
        if (day < s.quietUntil) {
            return Phase.QUIET;
        }
        return day == s.quietUntil ? Phase.RETURN : Phase.NONE;
    }

    /** Spawn-roll factor for the day: 0.5 while it wanes, 0 while it is quiet. */
    public static double spawnFactor(FogLurkerSavedData data, long day) {
        return switch (phase(data, day)) {
            case WANING -> 0.5;
            case QUIET -> 0.0;
            default -> 1.0;
        };
    }

    /** How much longer the waits between small scares are: 2x while it wanes; {@link Double#POSITIVE_INFINITY} while quiet. */
    public static double hauntingFactor(FogLurkerSavedData data, long day) {
        return switch (phase(data, day)) {
            case WANING -> 2.0;
            case QUIET -> Double.POSITIVE_INFINITY;
            default -> 1.0;
        };
    }

    /**
     * Whether it comes on the night of {@code day}: the usual every-other-night rhythm, jittered, then the spell: a
     * waning night comes half the time, a quiet night never, the night it returns always.
     */
    public static boolean visitTonight(MinecraftServer server, FogLurkerSavedData data, long day) {
        return visitTonight(server, data, day, day);
    }

    /**
     * The same, where the night's day ({@code day}, by the sun) and the spell's day ({@code spellDay}, see
     * {@link #day}) can differ: with the daylight cycle off the spell counts 20-minute stretches of play.
     */
    public static boolean visitTonight(MinecraftServer server, FogLurkerSavedData data, long day, long spellDay) {
        // (Asked every tick at night: the answer is kept until the night, the spell or the setting changes.)
        Phase ph = phase(data, spellDay);
        int pct = jitterForTests >= 0 ? jitterForTests : FogLurkerConfig.COMMON.scheduleJitter.get();
        long until = data.quiet().quietUntil;
        if (cached && day == cachedDay && ph == cachedPhase && pct == cachedPct && until == cachedUntil) {
            return cachedAnswer;
        }
        cachedAnswer = decide(server, data, day, ph);
        cachedDay = day;
        cachedPhase = ph;
        cachedPct = pct;
        cachedUntil = until;
        cached = true;
        return cachedAnswer;
    }

    // (Cleared when the server stops: a new world never sees the last one's answer.)
    private static boolean cached;
    private static long cachedDay;
    private static Phase cachedPhase;
    private static int cachedPct;
    private static long cachedUntil;
    private static boolean cachedAnswer;
    static {
        com.foglurker.world.ServerStateReset.register("QuietSpells", () -> cached = false);
    }

    private static boolean decide(MinecraftServer server, FogLurkerSavedData data, long day, Phase ph) {
        if (ph == Phase.QUIET) {
            return false;
        }
        if (ph == Phase.RETURN) {
            return true;
        }
        boolean base = LurkerDirector.isVisitNight(day);
        if (jittered(server, day, 1)) {
            base = !base;
        }
        if (ph == Phase.WANING && base && dayRoll(server, day, 2) < 0.5) {
            return false;
        }
        return base;
    }

    /** Whether the jitter flips this night (fixed per world and day). */
    static boolean jittered(MinecraftServer server, long day, int salt) {
        int pct = jitterForTests >= 0 ? jitterForTests : FogLurkerConfig.COMMON.scheduleJitter.get();
        return pct > 0 && dayRoll(server, day, salt) * 100 < pct;
    }

    /** Game tests: the jitter in percent (-1 = the setting). */
    public static volatile int jitterForTests = -1;

    /** A number in [0, 1) fixed by the world's seed, the day and {@code salt}. */
    static double dayRoll(MinecraftServer server, long day, int salt) {
        long seed = server.overworld().getSeed() ^ (day * 0x9E3779B97F4A7C15L) ^ (salt * 0xC2B2AE3D27D4EB4FL);
        return RandomSource.create(seed).nextDouble();
    }

    /** A visit it made on its own: counts toward the next spell. */
    public static void noteVisit(FogLurkerSavedData data) {
        data.quiet().visitsSince++;
        data.setDirty();
    }

    /**
     * Runs every tick (cheap: it only does anything when the day changes). Plans a spell at the start of a day, ends a
     * finished one, and at dusk of the night it returns, sends the roar.
     */
    public static void tick(MinecraftServer server, FogLurkerSavedData data) {
        long day = day(server);
        State s = data.quiet();
        int sun = sunMoves(server) ? 1 : 0;
        if (s.sun != sun) {
            // The daylight cycle was switched on or off: the spell's days were counted by the other clock (the sun's
            // day, or stretches of play). Move them onto this one as if no time passed, so the spell neither ends at
            // once nor jumps.
            if (s.sun >= 0 && s.quietUntil >= 0 && s.lastDay != Long.MIN_VALUE) {
                long shift = day - s.lastDay;
                s.waneFrom += shift;
                s.waneUntil += shift;
                s.quietUntil += shift;
            }
            s.sun = sun;
            s.lastDay = day;
            data.setDirty();
        }
        if (day != s.lastDay) {
            s.lastDay = day;
            data.setDirty();
            if (s.quietUntil >= 0 && (day > s.quietUntil || day < s.waneFrom)) {
                // Over (or /time set went back before it): the next spell needs two more visits first.
                FogLurkerMod.LOGGER.info("Fog Lurker: its quiet spell is over (day {}).", day);
                s.clear();
            }
            if (s.quietUntil < 0 && enabled() && s.visitsSince >= 2) {
                RandomSource r = server.overworld().getRandom();
                if (r.nextInt(100) < FogLurkerConfig.COMMON.quietSpellChance.get()) {
                    start(server, data, day, 1 + r.nextInt(2), quietDays(r));
                }
            }
        }
        if (phase(data, day) == Phase.RETURN && !s.roared && server.overworld().getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
            long time = Math.floorMod(server.overworld().getDayTime(), 24000L);
            if (time >= LurkerDirector.NIGHT_START - 400 && time < LurkerDirector.NIGHT_END) {
                s.roared = true;
                data.setDirty();
                roar(server);
            }
        }
    }

    public static int quietDaysFor(RandomSource r) {
        return quietDays(r);
    }

    static int quietDays(RandomSource r) {
        int min = FogLurkerConfig.COMMON.quietSpellMinDays.get();
        int max = Math.max(min, FogLurkerConfig.COMMON.quietSpellMaxDays.get());
        return min + r.nextInt(max - min + 1);
    }

    /** Starts a spell today: {@code wane} days of waning, then {@code quiet} quiet days, then it returns. */
    public static void start(MinecraftServer server, FogLurkerSavedData data, long day, int wane, int quiet) {
        State s = data.quiet();
        s.waneFrom = day;
        s.waneUntil = day + Math.max(0, wane);
        s.quietUntil = s.waneUntil + Math.max(1, quiet);
        s.visitsSince = 0;
        s.roared = false;
        s.lastDay = day;
        s.sun = sunMoves(server) ? 1 : 0;
        data.setDirty();
        FogLurkerMod.LOGGER.info("Fog Lurker: a quiet spell begins on day {} (planned, not a fault): it comes less for {} day(s), "
                + "keeps away until day {}, and returns that night.", day, s.waneUntil - day, s.quietUntil);
    }

    /** Ends any spell at once (commands, tests). */
    public static void stop(FogLurkerSavedData data) {
        data.quiet().clear();
        data.setDirty();
    }

    /** The night it returns: far off, for everyone who could hear it, its roar. */
    private static void roar(MinecraftServer server) {
        RandomSource r = server.overworld().getRandom();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || p.level() != server.overworld() || p.isSleeping()) {
                continue;
            }
            Vec3 look = Hauntings.flatLook(p);
            Vec3 side = new Vec3(-look.z, 0, look.x).scale(r.nextBoolean() ? 1 : -1);
            Hauntings.playScare(p, p.serverLevel(), ModSounds.Scare.ROAR_FAR, SoundSource.HOSTILE,
                    p.position().add(look.scale(-40)).add(side.scale(16)), 3.0F, 1.2F);
        }
    }

    /** For /foglurker spawntimer: one line, or null when there is no spell. */
    public static String describe(MinecraftServer server, FogLurkerSavedData data) {
        long day = day(server);
        State s = data.quiet();
        return switch (phase(data, day)) {
            case WANING -> "a quiet spell is starting (planned): it comes less until day " + s.waneUntil
                    + ", keeps away until day " + s.quietUntil + ", then returns";
            case QUIET -> "a quiet spell (planned): it keeps away until day " + s.quietUntil + " (today is day " + day
                    + "), then returns that night";
            case RETURN -> "its quiet spell ends tonight: it returns";
            case NONE -> null;
        };
    }

    /** Saved with the world (FogLurkerSavedData "quiet"). */
    public static final class State {
        long waneFrom = -1;
        long waneUntil = -1;
        /** The day it returns (-1: no spell). */
        long quietUntil = -1;
        int visitsSince;
        boolean roared;
        long lastDay = Long.MIN_VALUE;
        /** Which clock its days were counted by: 1 the sun's, 0 stretches of play, -1 not known yet. */
        int sun = -1;

        void clear() {
            waneFrom = -1;
            waneUntil = -1;
            quietUntil = -1;
            visitsSince = 0;
            roared = false;
        }

        public long quietUntil() {
            return quietUntil;
        }

        /** The last day it looked at (saved, so a restart on the same day is not a new day). */
        public long lastDay() {
            return lastDay;
        }

        public int visitsSince() {
            return visitsSince;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("waneFrom", waneFrom);
            t.putLong("waneUntil", waneUntil);
            t.putLong("quietUntil", quietUntil);
            t.putInt("visitsSince", visitsSince);
            t.putBoolean("roared", roared);
            t.putLong("lastDay", lastDay); // (so a restart on the same day does not roll for a spell again)
            t.putInt("sun", sun);
            return t;
        }

        public static State load(CompoundTag t) {
            State s = new State();
            if (t.contains("quietUntil")) {
                s.waneFrom = t.getLong("waneFrom");
                s.waneUntil = t.getLong("waneUntil");
                s.quietUntil = t.getLong("quietUntil");
                s.visitsSince = Math.max(0, t.getInt("visitsSince"));
                s.roared = t.getBoolean("roared");
                if (t.contains("lastDay")) {
                    s.lastDay = t.getLong("lastDay");
                }
                if (t.contains("sun")) {
                    s.sun = Math.max(-1, Math.min(1, t.getInt("sun")));
                }
                if (s.waneFrom > s.waneUntil || s.waneUntil > s.quietUntil) {
                    s.clear(); // damaged: no spell
                }
            }
            return s;
        }
    }
}
