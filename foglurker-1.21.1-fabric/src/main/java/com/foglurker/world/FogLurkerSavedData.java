package com.foglurker.world;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.config.LurkerDifficulty;
import com.foglurker.learning.EntityBehaviorStats;
import com.foglurker.learning.PlayerBehaviorProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-world state: chosen mode, grace period progress, next spawn countdown and everything learned.
 * Stored in the overworld's data folder (world/data/foglurker.dat).
 */
public final class FogLurkerSavedData extends SavedData {
    private static final String NAME = "foglurker";

    private LurkerDifficulty difficulty;
    /** Ticks played (with at least one player online) since the world was first started with the mod. */
    private long graceElapsedTicks;
    /** Ticks until the next appearance; -1 = not scheduled yet. */
    private int nextSpawnTicks = -1;
    /** Set when a roll failed: the next roll always spawns it. */
    private boolean guaranteedNext;
    /** Whether it appears on its own (spawn rolls). Off: it only comes when summoned with a command. */
    private boolean naturalSpawning = true;
    /** The world waits for its setup (see WorldSetup): nothing of the mod runs here until it is done or skipped. */
    private boolean setupPending;
    /** The world's own values from the setup menu (null: none, the config file decides). */
    private CompoundTag setup;
    /** Made just now, not loaded: a world that never had the mod (see WorldSetup). Not saved. */
    private boolean newWorld;

    /** A world's first Fog Lurker data (not loaded from disk). */
    static FogLurkerSavedData createNew() {
        FogLurkerSavedData d = new FogLurkerSavedData();
        d.newWorld = true;
        return d;
    }

    public boolean isNewWorld() {
        return newWorld;
    }

    public boolean setupPending() {
        return setupPending;
    }

    public void setSetupPending(boolean on) {
        setupPending = on;
        newWorld = false;
        setDirty();
    }

    /** The world's own values from the setup menu, or null. */
    public CompoundTag setup() {
        return setup;
    }

    public void setSetup(CompoundTag t) {
        setup = t == null ? null : t.copy();
        setDirty();
    }
    /** The fog that is always there (Overworld), 0..100, set with /foglurker fog; -1 = the mode's own. */
    private int alwaysFog = -1;
    /** Before the server says (Medium's). */
    public static final int DEFAULT_ALWAYS_FOG = 45;
    /** Game time until which it rests after being killed: nothing appears and nothing haunts. */
    private long restUntil;
    private int encounters;
    private final Map<UUID, PlayerBehaviorProfile> profiles = new HashMap<>();
    private EntityBehaviorStats entityStats = new EntityBehaviorStats();
    private final Set<UUID> voiceNoticeShown = new HashSet<>();
    /**
     * What each player was told it does with chat ({@link #CHAT_LEARN}, {@link #CHAT_FAKE}, {@link #CHAT_GEMINI} bits):
     * they are told again only when something they were not told about is switched on.
     */
    private final Map<UUID, Integer> chatNoticeSeen = new HashMap<>();
    public static final int CHAT_LEARN = 1;
    public static final int CHAT_FAKE = 2;
    public static final int CHAT_GEMINI = 4;

    /** Saved as one compound tag, as before (world/data/foglurker.dat). */
    private static final SavedData.Factory<FogLurkerSavedData> FACTORY =
            new SavedData.Factory<>(FogLurkerSavedData::createNew, (tag, registries) -> load(tag), null);

    public static FogLurkerSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return save(tag);
    }

    public LurkerDifficulty difficulty() {
        if (difficulty == null) {
            difficulty = FogLurkerConfig.COMMON.parsedDefaultDifficulty();
            setDirty();
        }
        return difficulty;
    }

    public void setDifficulty(LurkerDifficulty d) {
        this.difficulty = d;
        setDirty();
    }

    public long graceRemainingTicks() {
        return Math.max(0, difficulty().graceTicks() - graceElapsedTicks);
    }

    public boolean inGrace() {
        return graceRemainingTicks() > 0;
    }

    private static long longestGrace() {
        long longest = 0;
        for (LurkerDifficulty d : LurkerDifficulty.values()) {
            longest = Math.max(longest, d.graceTicks());
        }
        return longest;
    }

    /** Ends the grace period now, whatever the mode (even if it is later switched to a longer one). */
    public void endGrace() {
        graceElapsedTicks = Math.max(graceElapsedTicks, longestGrace());
        nextSpawnTicks = -1; // the 5 minute roll timer starts on the next tick
        setDirty();
    }

    public void tickGrace() {
        if (!inGrace()) {
            // It ran out: it is out there now. Switching to a mode with a longer grace must not call it back.
            if (graceElapsedTicks < longestGrace()) {
                graceElapsedTicks = longestGrace();
                setDirty();
            }
            return;
        }
        graceElapsedTicks++;
        if (graceElapsedTicks % 200 == 0) {
            setDirty();
        }
    }

    public int nextSpawnTicks() {
        return nextSpawnTicks;
    }

    public void setNextSpawnTicks(int ticks) {
        this.nextSpawnTicks = ticks;
        setDirty();
    }

    public void countDownSpawn() {
        if (nextSpawnTicks > 0) {
            nextSpawnTicks--;
            if (nextSpawnTicks % 200 == 0) {
                setDirty();
            }
        }
    }

    /** False security: a planned quiet spell (see brain/QuietSpells). */
    private com.foglurker.brain.QuietSpells.State quiet = new com.foglurker.brain.QuietSpells.State();

    public com.foglurker.brain.QuietSpells.State quiet() {
        return quiet;
    }

    /** The day number of the night it last came on its night schedule (-1: never). */
    private long nightVisited = -1;

    /** The midnight event (brain/MidnightEvent): the last night it was rolled for, and the game time then (-1: never). */
    private long midnightNight = -1;
    private long midnightAt = -1;

    public long midnightNight() {
        return midnightNight;
    }

    public long midnightAt() {
        return midnightAt;
    }

    public void setMidnight(long night, long gameTime) {
        midnightNight = night;
        midnightAt = gameTime;
        setDirty();
    }

    public long nightVisited() {
        return nightVisited;
    }

    public void setNightVisited(long day) {
        this.nightVisited = day;
        setDirty();
    }

    public boolean nextIsGuaranteed() {
        return guaranteedNext;
    }

    public void setGuaranteedNext(boolean guaranteed) {
        this.guaranteedNext = guaranteed;
        setDirty();
    }

    /**
     * One spawn roll: guaranteed if the previous roll failed, otherwise {@code chance}.
     *
     * @param roll a random number in [0, 1)
     * @return true if it should appear now
     */
    public boolean rollSpawn(double roll, double chance) {
        // A chance of 0 means never: a miss must not turn into a guaranteed appearance.
        boolean spawn = chance > 0 && (guaranteedNext || roll < chance);
        guaranteedNext = !spawn && chance > 0;
        setDirty();
        return spawn;
    }

    public long restUntil() {
        return restUntil;
    }

    public boolean restingAt(long gameTime) {
        return gameTime < restUntil;
    }

    public void setRestUntil(long gameTime) {
        restUntil = gameTime;
        setDirty();
    }

    public boolean naturalSpawning() {
        return naturalSpawning;
    }

    /**
     * The fog that is always there right now: what /foglurker fog set for this world, or else the server's config
     * default (alwaysFog off: 0; alwaysFogStrength 0-100), or else the mode's own.
     */
    public int alwaysFog() {
        if (alwaysFog >= 0) {
            return alwaysFog;
        }
        return defaultFog(difficulty());
    }

    /** What a world with no fog setting of its own gets: the config's default, or the mode's own. */
    public static int defaultFog(com.foglurker.config.LurkerDifficulty mode) {
        if (!com.foglurker.config.FogLurkerConfig.COMMON.alwaysFog.get()) {
            return 0;
        }
        int strength = com.foglurker.config.FogLurkerConfig.COMMON.alwaysFogStrength.get();
        return strength >= 0 ? strength : mode.alwaysFog();
    }

    /** True while this world has no fog setting of its own (it follows the config default, or the mode). */
    public boolean alwaysFogFollowsMode() {
        return alwaysFog < 0;
    }

    public void setAlwaysFog(int level) {
        alwaysFog = Math.max(0, Math.min(100, level));
        setDirty();
    }

    /** Back to the default: the config's, or the mode's own (/foglurker fog default). */
    public void useModeFog() {
        alwaysFog = -1;
        setDirty();
    }

    public void setNaturalSpawning(boolean on) {
        if (on && !naturalSpawning) {
            nextSpawnTicks = -1; // starts a fresh 5-minute countdown (after grace, if any is left)
            guaranteedNext = false;
        }
        naturalSpawning = on;
        setDirty();
    }

    public void countEncounter() {
        encounters++;
        setDirty();
    }

    public PlayerBehaviorProfile profile(UUID id) {
        return profiles.computeIfAbsent(id, k -> {
            setDirty();
            return new PlayerBehaviorProfile();
        });
    }

    public PlayerBehaviorProfile profileOrNull(UUID id) {
        return profiles.get(id);
    }

    public Map<UUID, PlayerBehaviorProfile> profiles() {
        return java.util.Collections.unmodifiableMap(profiles);
    }

    public EntityBehaviorStats entityStats() {
        return entityStats;
    }

    /** @return true the first time it is called for this player. */
    public boolean markVoiceNoticeShown(UUID id) {
        boolean added = voiceNoticeShown.add(id);
        if (added) {
            setDirty();
        }
        return added;
    }

    /**
     * Records that this player is being told about {@code what} (bits); true when any of it is news to them (then they
     * should be told), false when they already know all of it.
     */
    public boolean markChatNoticeShown(UUID id, int what) {
        int seen = chatNoticeSeen.getOrDefault(id, 0);
        if ((what & ~seen) == 0) {
            return false;
        }
        chatNoticeSeen.put(id, seen | what);
        setDirty();
        return true;
    }

    public CompoundTag save(CompoundTag tag) {
        boolean keepChat;
        try {
            keepChat = FogLurkerConfig.COMMON.learnChat.get();
        } catch (IllegalStateException notLoaded) {
            keepChat = false; // when unsure, keep nothing anyone typed
        }
        // Someone not seen for a year is forgotten (their name, habits and chat), so the file cannot grow forever.
        // Never anyone who opted out of chat learning: forgetting them would forget that choice too.
        // (Profiles from older saves, with no date, get one now, so their year starts counting too. Anyone online
        // right now is never forgotten, whatever their date says.)
        long nowMillis = System.currentTimeMillis();
        MinecraftServer server = com.foglurker.FogLurkerMod.server();
        // A clock that jumped years ahead would make everyone look gone: never forget more than a quarter at once.
        long dueCount = profiles.entrySet().stream().filter(e -> e.getValue().lastSeenMillis != 0 && !e.getValue().chatLearningOff
                && nowMillis - e.getValue().lastSeenMillis > 365L * 24 * 60 * 60 * 1000).count();
        boolean pruneOk = dueCount <= Math.max(2, profiles.size() / 4);
        if (!pruneOk) {
            com.foglurker.FogLurkerMod.LOGGER.warn("Fog Lurker: {} of {} player profiles look unseen for a year; not forgetting "
                    + "them (has the system clock jumped?)", dueCount, profiles.size());
        }
        if (pruneOk) profiles.entrySet().removeIf(e -> {
            PlayerBehaviorProfile p = e.getValue();
            if (p.lastSeenMillis == 0) {
                // Not known (an old save): counted as a month ago, so the year before it is forgotten starts now but
                // the fake friend does not name them as if they had just been on.
                p.lastSeenMillis = nowMillis - 31L * 24 * 60 * 60 * 1000;
            }
            boolean online = server != null && server.getPlayerList().getPlayer(e.getKey()) != null;
            return !online && !p.chatLearningOff && nowMillis - p.lastSeenMillis > 365L * 24 * 60 * 60 * 1000;
        });
        if (!keepChat) {
            // learnChat off means nothing typed is kept: lines stored before it was switched off go too.
            profiles.values().forEach(PlayerBehaviorProfile::forgetChat);
        }
        if (difficulty != null) {
            tag.putString("difficulty", difficulty.id());
        }
        tag.putLong("graceElapsed", graceElapsedTicks);
        tag.putInt("nextSpawn", nextSpawnTicks);
        tag.putBoolean("guaranteedNext", guaranteedNext);
        tag.putLong("nightVisited", nightVisited);
        tag.putLong("midnightNight", midnightNight);
        tag.putLong("midnightAt", midnightAt);
        tag.putBoolean("naturalSpawning", naturalSpawning);
        tag.putInt("alwaysFog", alwaysFog);
        tag.putBoolean("alwaysFogByMode", true); // (-1 above means "the mode's own")
        tag.putLong("restUntil", restUntil);
        tag.putInt("encounters", encounters);
        tag.put("quiet", quiet.save());
        CompoundTag prof = new CompoundTag();
        profiles.forEach((id, p) -> prof.put(id.toString(), p.save()));
        tag.put("profiles", prof);
        tag.put("entityStats", entityStats.save());
        ListTag notice = new ListTag();
        for (UUID id : voiceNoticeShown) {
            notice.add(new net.minecraft.nbt.IntArrayTag(net.minecraft.core.UUIDUtil.uuidToIntArray(id)));
        }
        tag.put("voiceNotice", notice);
        CompoundTag chatSeen = new CompoundTag();
        chatNoticeSeen.forEach((id, what) -> chatSeen.putInt(id.toString(), what));
        tag.put("chatNoticeSeen", chatSeen);
        tag.putBoolean("setupPending", setupPending);
        if (setup != null) {
            tag.put("setup", setup.copy());
        }
        tag.put("timers", com.foglurker.brain.LurkerDirector.saveTimers());
        return tag;
    }

    public static FogLurkerSavedData load(CompoundTag tag) {
        FogLurkerSavedData d = new FogLurkerSavedData();
        if (tag.contains("difficulty")) {
            d.difficulty = LurkerDifficulty.byId(com.foglurker.util.Nbt.getStringOr(tag, "difficulty", ""));
        }
        d.setupPending = tag.getBoolean("setupPending");
        if (tag.contains("setup", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            d.setup = tag.getCompound("setup");
        }
        d.graceElapsedTicks = com.foglurker.util.Nbt.getLongOr(tag, "graceElapsed", 0L);
        d.nextSpawnTicks = tag.contains("nextSpawn") ? com.foglurker.util.Nbt.getIntOr(tag, "nextSpawn", 0) : -1;
        d.guaranteedNext = com.foglurker.util.Nbt.getBooleanOr(tag, "guaranteedNext", false);
        d.nightVisited = com.foglurker.util.Nbt.getLongOr(tag, "nightVisited", -1L);
        d.midnightNight = com.foglurker.util.Nbt.getLongOr(tag, "midnightNight", -1L);
        d.midnightAt = com.foglurker.util.Nbt.getLongOr(tag, "midnightAt", -1L);
        d.naturalSpawning = !tag.contains("naturalSpawning") || com.foglurker.util.Nbt.getBooleanOr(tag, "naturalSpawning", false);
        if (com.foglurker.util.Nbt.getBooleanOr(tag, "alwaysFogByMode", false)) {
            d.alwaysFog = Math.max(-1, Math.min(100, com.foglurker.util.Nbt.getIntOr(tag, "alwaysFog", 0)));
        } else {
            // 1.4.0 saved 45 when nobody had set it: that is "the mode's own"; any other number was chosen.
            int v = tag.contains("alwaysFog") ? com.foglurker.util.Nbt.getIntOr(tag, "alwaysFog", 0) : -1;
            d.alwaysFog = v == 45 || v < 0 ? -1 : Math.min(100, v);
        }
        d.restUntil = com.foglurker.util.Nbt.getLongOr(tag, "restUntil", 0L);
        d.encounters = com.foglurker.util.Nbt.getIntOr(tag, "encounters", 0);
        d.quiet = com.foglurker.brain.QuietSpells.State.load(tag.getCompound("quiet")); // (older saves: no spell)
        CompoundTag prof = com.foglurker.util.Nbt.getCompoundOrEmpty(tag, "profiles");
        for (String k : prof.getAllKeys()) {
            try {
                d.profiles.put(UUID.fromString(k), PlayerBehaviorProfile.load(com.foglurker.util.Nbt.getCompoundOrEmpty(prof, k)));
            } catch (RuntimeException damaged) {
                // one damaged profile is skipped; it must never cost everyone else's (Minecraft would drop the whole file)
            }
        }
        d.entityStats = EntityBehaviorStats.load(com.foglurker.util.Nbt.getCompoundOrEmpty(tag, "entityStats"));
        ListTag notice = com.foglurker.util.Nbt.getListOrEmpty(tag, "voiceNotice");
        for (Tag t : notice) {
            try {
                d.voiceNoticeShown.add(net.minecraft.core.UUIDUtil.uuidFromIntArray(((net.minecraft.nbt.IntArrayTag) t).getAsIntArray()));
            } catch (RuntimeException damaged) {
                // a damaged entry: at worst that player sees the notice once more
            }
        }
        // (2.4.0 and 2.4.1 kept only who was told: they knew about the learning and the fake chat then; if there was a
        // Gemini key they are told about it once more, which does no harm.)
        for (Tag t : com.foglurker.util.Nbt.getListOrEmpty(tag, "chatNotice")) {
            try {
                d.chatNoticeSeen.put(net.minecraft.core.UUIDUtil.uuidFromIntArray(((net.minecraft.nbt.IntArrayTag) t).getAsIntArray()),
                        CHAT_LEARN | CHAT_FAKE);
            } catch (RuntimeException damaged) {
                // the same: at worst they are told once more
            }
        }
        CompoundTag chatSeen = com.foglurker.util.Nbt.getCompoundOrEmpty(tag, "chatNoticeSeen");
        for (String key : chatSeen.getAllKeys()) {
            try {
                d.chatNoticeSeen.put(UUID.fromString(key), chatSeen.getInt(key));
            } catch (RuntimeException damaged) {
                // the same
            }
        }
        com.foglurker.brain.LurkerDirector.loadTimers(com.foglurker.util.Nbt.getCompoundOrEmpty(tag, "timers"));
        return d;
    }
}
