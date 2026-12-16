package com.foglurker.learning;

import com.foglurker.util.Ver;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;

/**
 * Santa's list for one player (saved with their profile, see brain/NaughtyOrNice): how long they have played since the
 * last check, their stats when that check was made (what they did since is the difference), and how far being bad has
 * made things worse for them.
 */
public final class NiceList {
    /** Ticks they have played since the last check. */
    public int playedTicks;
    /** Their counts (by stat name) at the last check; empty until the first one. */
    public final Map<String, Integer> snapshot = new HashMap<>();
    /** How many steps worse each one is (0 = as normal): spawns, speed and damage go to 3, the crucifix to 2. */
    public int spawnLevel;
    public int speedLevel;
    public int damageLevel;
    public int crucifixLevel;
    /** Checks so far, and how the last one went (1 nice, -1 naughty, 0 neither). */
    public int checks;
    public int lastVerdict;

    // ---- Santa is FURIOUS (the steps above are kept as they are, apart from all of this)

    /** Ticks they have played in all (it only runs while they are online: logging out stops nothing). */
    public long clock;
    /** Points their statistics do not show, for the next look: naughty points from killing sprees, and nice points from
     *  beating the FogLurker (those never count towards being forgiven). */
    public int streakPoints;
    public int bonusPoints;
    /** The innocent animals killed in the spree going on now, and when the last one was (on {@link #clock}). */
    public int streak;
    public long streakLastAt;
    /** This spree is judged twice as harshly, until then (on {@link #clock}). */
    public boolean streakDoubled;
    public long streakDoubleUntil;
    /** The next spree that counts is judged twice as harshly, if it starts before then (0: no). */
    public long doubleUntil;
    /** Innocent animals killed in sprees of 5 or more, and villagers killed, in all; and both where the count starts now. */
    public int lifetimeQualifying;
    public int lifetimeVillagers;
    public int baseQualifying;
    public int baseVillagers;
    /** The warning at 125 was given (since the count last started). */
    public boolean warned;
    /** Furious now; ever been Furious (then no present, and no step undone, ever again). */
    public boolean furious;
    public boolean everFurious;
    /** Good points earned since the fury began (forgiven at the setting's number), and the next spawn attempt for them. */
    public int redemption;
    public long nextFuriousSpawnAt;

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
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
        t.putInt("streakPoints", streakPoints);
        t.putInt("bonusPoints", bonusPoints);
        t.putInt("streak", streak);
        t.putLong("streakAt", streakLastAt);
        t.putBoolean("streakDoubled", streakDoubled);
        t.putLong("streakDoubleUntil", streakDoubleUntil);
        t.putLong("doubleUntil", doubleUntil);
        t.putInt("qualifying", lifetimeQualifying);
        t.putInt("villagers", lifetimeVillagers);
        t.putInt("baseQualifying", baseQualifying);
        t.putInt("baseVillagers", baseVillagers);
        t.putBoolean("warned", warned);
        t.putBoolean("furious", furious);
        t.putBoolean("everFurious", everFurious);
        t.putInt("redemption", redemption);
        t.putLong("furiousSpawnAt", nextFuriousSpawnAt);
        return t;
    }

    public void load(CompoundTag t) {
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
        // (Older saves have none of these: all start at nothing.)
        clock = Math.max(0, Ver.getLong(t, "clock", 0L));
        streakPoints = Math.max(0, Ver.getInt(t, "streakPoints", 0));
        bonusPoints = Math.max(0, Ver.getInt(t, "bonusPoints", 0));
        streak = Math.max(0, Ver.getInt(t, "streak", 0));
        streakLastAt = Ver.getLong(t, "streakAt", 0L);
        streakDoubled = Ver.getBool(t, "streakDoubled");
        streakDoubleUntil = Ver.getLong(t, "streakDoubleUntil", 0L);
        doubleUntil = Ver.getLong(t, "doubleUntil", 0L);
        lifetimeQualifying = Math.max(0, Ver.getInt(t, "qualifying", 0));
        lifetimeVillagers = Math.max(0, Ver.getInt(t, "villagers", 0));
        baseQualifying = Math.max(0, Math.min(lifetimeQualifying, Ver.getInt(t, "baseQualifying", 0)));
        baseVillagers = Math.max(0, Math.min(lifetimeVillagers, Ver.getInt(t, "baseVillagers", 0)));
        warned = Ver.getBool(t, "warned");
        furious = Ver.getBool(t, "furious");
        everFurious = Ver.getBool(t, "everFurious") || furious;
        redemption = Math.max(0, Ver.getInt(t, "redemption", 0));
        nextFuriousSpawnAt = Ver.getLong(t, "furiousSpawnAt", 0L);
    }

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }
}
