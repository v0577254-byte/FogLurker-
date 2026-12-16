package com.foglurker.learning;

import com.foglurker.util.Ver;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;

/**
 * Santa's list for one player (saved with their profile, see brain/NaughtyOrNice): their naughty-or-nice points, how
 * long they have played since the last look, their stats when that look was made (what they did since is the
 * difference), and how far being bad has made things worse for them.
 */
public final class NiceList {
    /** The points: one slider, nice above 0 and naughty below (never both at once). */
    public int points;
    /** The points at the last look (whether they were good or bad since is the difference). */
    public int lookFrom;
    /** Ticks they have played since the last look. */
    public int playedTicks;
    /** Their counts (by stat name) at the last look; empty until the first one. */
    public final Map<String, Integer> snapshot = new HashMap<>();
    /** How many steps worse each one is (0 = as normal): spawns, speed and damage go to 3, the crucifix to 2. */
    public int spawnLevel;
    public int speedLevel;
    public int damageLevel;
    public int crucifixLevel;
    /** Looks so far, and how the last one went (1 nice, -1 naughty, 0 neither). */
    public int checks;
    public int lastVerdict;

    // ---- killstreaks, and Santa is FURIOUS (the steps above are kept as they are, apart from all of this)

    /** Ticks they have played in all (it only runs while they are online: logging out stops nothing). */
    public long clock;
    /** The bad kills in the killstreak going on now, and when the last one was (on {@link #clock}). */
    public int streak;
    public long streakLastAt;
    /** The points when this killstreak began (its summary is the difference), the bad-kill points it has cost at the
     *  usual rate, and whether they were told it is a killstreak. */
    public int streakStart;
    public int streakBase;
    public boolean streakAnnounced;
    /** This killstreak is judged twice as harshly, until then (on {@link #clock}). */
    public boolean streakDoubled;
    public long streakDoubleUntil;
    /** The next killstreak is judged twice as harshly, if it starts before then (0: no). */
    public long doubleUntil;
    /** The warning was given (since the last time Santa forgave them, or ever). */
    public boolean warned;
    /** Furious now; ever been Furious (then no present, and no step undone, ever again). */
    public boolean furious;
    public boolean everFurious;
    /** The next time it comes for them while Santa is FURIOUS (on {@link #clock}). */
    public long nextFuriousSpawnAt;

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("points", points);
        t.putInt("lookFrom", lookFrom);
        t.putInt("played", playedTicks);
        CompoundTag s = new CompoundTag();
        snapshot.forEach(s::putInt);
        t.put("snapshot", s);
        t.putInt("spawn", spawnLevel);
        t.putInt("speed", speedLevel);
        t.putInt("damage", damageLevel);
        t.putInt("crucifix", crucifixLevel);
        t.putInt("checks", checks);
        t.putInt("verdict", lastVerdict);
        t.putLong("clock", clock);
        t.putInt("streak", streak);
        t.putLong("streakAt", streakLastAt);
        t.putInt("streakStart", streakStart);
        t.putInt("streakBase", streakBase);
        t.putBoolean("streakAnnounced", streakAnnounced);
        t.putBoolean("streakDoubled", streakDoubled);
        t.putLong("streakDoubleUntil", streakDoubleUntil);
        t.putLong("doubleUntil", doubleUntil);
        t.putBoolean("warned", warned);
        t.putBoolean("furious", furious);
        t.putBoolean("everFurious", everFurious);
        t.putLong("furiousSpawnAt", nextFuriousSpawnAt);
        return t;
    }

    public void load(CompoundTag t) {
        // (Older saves have no points: everyone starts at 0, neither naughty nor nice.)
        points = clampPoints(Ver.getInt(t, "points", 0));
        lookFrom = clampPoints(Ver.getInt(t, "lookFrom", points));
        playedTicks = Math.max(0, Ver.getInt(t, "played", 0));
        snapshot.clear();
        CompoundTag s = Ver.compound(t, "snapshot");
        for (String k : s.getAllKeys()) {
            if (snapshot.size() < 64) {
                snapshot.put(k, Ver.getInt(s, k, 0));
            }
        }
        // (Clamped: a hand-edited save can never make anything worse than the worst step.)
        spawnLevel = clamp(Ver.getInt(t, "spawn", 0), 3);
        speedLevel = clamp(Ver.getInt(t, "speed", 0), 3);
        damageLevel = clamp(Ver.getInt(t, "damage", 0), 3);
        crucifixLevel = clamp(Ver.getInt(t, "crucifix", 0), 2);
        checks = Math.max(0, Ver.getInt(t, "checks", 0));
        lastVerdict = Math.max(-1, Math.min(1, Ver.getInt(t, "verdict", 0)));
        clock = Math.max(0, Ver.getLong(t, "clock", 0L));
        streak = Math.max(0, Ver.getInt(t, "streak", 0));
        streakLastAt = Ver.getLong(t, "streakAt", 0L);
        streakStart = clampPoints(Ver.getInt(t, "streakStart", points));
        streakBase = Math.min(0, Ver.getInt(t, "streakBase", 0));
        streakAnnounced = Ver.getBool(t, "streakAnnounced");
        streakDoubled = Ver.getBool(t, "streakDoubled");
        streakDoubleUntil = Ver.getLong(t, "streakDoubleUntil", 0L);
        doubleUntil = Ver.getLong(t, "doubleUntil", 0L);
        warned = Ver.getBool(t, "warned");
        furious = Ver.getBool(t, "furious");
        everFurious = Ver.getBool(t, "everFurious") || furious;
        nextFuriousSpawnAt = Ver.getLong(t, "furiousSpawnAt", 0L);
    }

    /** The most points either way (a hand-edited save, or years of farming, stays in range). */
    public static final int MAX_POINTS = 1_000_000;

    public static int clampPoints(int v) {
        return Math.max(-MAX_POINTS, Math.min(MAX_POINTS, v));
    }

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }
}
