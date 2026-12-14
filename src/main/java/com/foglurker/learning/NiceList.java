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
    }

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }
}
