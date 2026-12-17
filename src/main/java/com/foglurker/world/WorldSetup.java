package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.config.LurkerDifficulty;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The world setup: a new singleplayer world starts with the mod asleep, and the player sets it up first (see
 * client/WorldSetupScreen). Until they press Done, or SKIP CONFIG and PROCEED, nothing of Fog Lurker starts there: no grace
 * timer, no spawn countdown, no hauntings, omens, quiet spells, sleep scares, Santa's list, learning or join notices
 * (only housekeeping goes on, such as deleting voice clips past their 30 days).
 *
 * <p>What they choose is saved with the world: its difficulty and natural spawning as before, and every other setting
 * from the menu as this world's own values, put in place each time the world is opened and taken out again when it
 * closes (so another world, or the config file, never sees them). A world that skipped the setup simply uses the config
 * file and the commands, as every world did before. A dedicated server never shows it: its config file and commands
 * decide.</p>
 */
public final class WorldSetup {
    private WorldSetup() {
    }

    /** The menu's pages, in order. */
    public enum Page { CREATURE, RULES, SCARES, MIND, SEASON, CHAT }

    public enum Kind { BOOL, INT, PERCENT }

    /**
     * One setting on the menu: its config value, and the range the menu offers (within the config's own: a slider from
     * 10 seconds to 10 hours would be no use). PERCENT shows a 0..1 chance as 0..100 %.
     */
    public record Setting(String key, Page page, Kind kind, ForgeConfigSpec.ConfigValue<?> value, int min, int max) {
        /** Its value now, as the menu shows it (Boolean or Integer; a PERCENT as 0..100). */
        public Object current() {
            Object v = value.get();
            return kind == Kind.PERCENT ? (int) Math.round(((Number) v).doubleValue() * 100) : v;
        }

        /** A menu value (Boolean or Integer) checked and put in range. */
        public Object clean(Object v) {
            if (kind == Kind.BOOL) {
                return v instanceof Boolean b ? b : Boolean.TRUE.equals(current());
            }
            int i = v instanceof Number n ? n.intValue() : ((Number) current()).intValue();
            return Math.max(min, Math.min(max, i));
        }

        void put(CompoundTag t, Object v) {
            if (kind == Kind.BOOL) {
                t.putBoolean(key, (Boolean) clean(v));
            } else if (kind == Kind.PERCENT) {
                // (A chance left as it was keeps the config's exact value, not one rounded to a whole percent.)
                int pct = (Integer) clean(v);
                double exact = ((Number) value.get()).doubleValue();
                t.putDouble(key, pct == (int) Math.round(exact * 100) ? exact : pct / 100.0);
            } else {
                t.putInt(key, (Integer) clean(v));
            }
        }

        /** The saved value, ready for the config: Boolean, Integer, or a PERCENT as its 0..1 Double. */
        Object read(CompoundTag t) {
            return switch (kind) {
                case BOOL -> t.getBoolean(key);
                case INT -> clean(t.getInt(key));
                case PERCENT -> Math.max(min / 100.0, Math.min(max / 100.0, t.getDouble(key)));
            };
        }

        @SuppressWarnings("unchecked")
        void apply(Object stored) {
            ForgeConfigSpec.ConfigValue<Object> cv = (ForgeConfigSpec.ConfigValue<Object>) value;
            cv.set(stored);
        }

        /** The config's own value, as text for the restore file. */
        String rawText() {
            return String.valueOf(value.get());
        }

        @SuppressWarnings("unchecked")
        void setRaw(String text) {
            ForgeConfigSpec.ConfigValue<Object> cv = (ForgeConfigSpec.ConfigValue<Object>) value;
            switch (kind) {
                case BOOL -> cv.set(Boolean.parseBoolean(text));
                case INT -> cv.set(Integer.parseInt(text));
                case PERCENT -> cv.set(Double.parseDouble(text));
            }
        }
    }

    private static List<Setting> settings;

    /** Everything the menu offers (besides the world's difficulty and natural spawning). */
    public static List<Setting> settings() {
        if (settings == null) {
            var c = FogLurkerConfig.COMMON;
            List<Setting> l = new ArrayList<>();
            // The creature (with the world's difficulty and natural spawning, which the menu shows first)
            l.add(new Setting("spawnChance", Page.CREATURE, Kind.PERCENT, c.spawnChance, 0, 100));
            l.add(new Setting("spawnRollMinutes", Page.CREATURE, Kind.INT, c.spawnRollMinutes, 1, 60));
            l.add(new Setting("maxConcurrent", Page.CREATURE, Kind.INT, c.maxConcurrent, 1, 8));
            l.add(new Setting("encounterMaxMinutes", Page.CREATURE, Kind.INT, c.encounterMaxMinutes, 1, 30));
            l.add(new Setting("breakBlocks", Page.CREATURE, Kind.BOOL, c.breakBlocks, 0, 1));
            l.add(new Setting("sabotage", Page.CREATURE, Kind.BOOL, c.sabotage, 0, 1));
            l.add(new Setting("overworldOnly", Page.CREATURE, Kind.BOOL, c.overworldOnly, 0, 1));
            l.add(new Setting("alwaysFog", Page.CREATURE, Kind.BOOL, c.alwaysFog, 0, 1));
            // Its rules
            l.add(new Setting("allowDoppelganger", Page.RULES, Kind.BOOL, c.allowDoppelganger, 0, 1));
            l.add(new Setting("eyeContactRule", Page.RULES, Kind.BOOL, c.eyeContactRule, 0, 1));
            l.add(new Setting("escapeEscalation", Page.RULES, Kind.BOOL, c.escapeEscalation, 0, 1));
            l.add(new Setting("afkProtection", Page.RULES, Kind.BOOL, c.afkProtection, 0, 1));
            l.add(new Setting("afkMinutes", Page.RULES, Kind.INT, c.afkMinutes, 1, 60));
            l.add(new Setting("villagersHide", Page.RULES, Kind.BOOL, c.villagersHide, 0, 1));
            l.add(new Setting("bellCooldownMinutes", Page.RULES, Kind.INT, c.bellCooldownMinutes, 0, 120));
            l.add(new Setting("enragedChaseSeconds", Page.RULES, Kind.INT, c.enragedChaseSeconds, 10, 300));
            // Scares
            l.add(new Setting("hauntings", Page.SCARES, Kind.BOOL, c.hauntings, 0, 1));
            l.add(new Setting("jumpscares", Page.SCARES, Kind.BOOL, c.jumpscares, 0, 1));
            l.add(new Setting("hauntingMinSeconds", Page.SCARES, Kind.INT, c.hauntingMinSeconds, 10, 1200));
            l.add(new Setting("hauntingMaxSeconds", Page.SCARES, Kind.INT, c.hauntingMaxSeconds, 10, 1200));
            l.add(new Setting("footprints", Page.SCARES, Kind.BOOL, c.footprints, 0, 1));
            l.add(new Setting("frozenApparitions", Page.SCARES, Kind.BOOL, c.frozenApparitions, 0, 1));
            l.add(new Setting("falseDeathMessages", Page.SCARES, Kind.BOOL, c.falseDeathMessages, 0, 1));
            l.add(new Setting("reflections", Page.SCARES, Kind.BOOL, c.reflections, 0, 1));
            l.add(new Setting("midnightEvent", Page.SCARES, Kind.BOOL, c.midnightEvent, 0, 1));
            l.add(new Setting("midnightChance", Page.SCARES, Kind.INT, c.midnightChance, 0, 100));
            // Mind
            l.add(new Setting("adaptive", Page.MIND, Kind.BOOL, c.adaptive, 0, 1));
            l.add(new Setting("storytelling", Page.MIND, Kind.BOOL, c.storytelling, 0, 1));
            l.add(new Setting("disguiseTells", Page.MIND, Kind.BOOL, c.disguiseTells, 0, 1));
            l.add(new Setting("tellChance", Page.MIND, Kind.INT, c.tellChance, 0, 100));
            l.add(new Setting("hallucinations", Page.MIND, Kind.BOOL, c.hallucinations, 0, 1));
            l.add(new Setting("hallucinationWeight", Page.MIND, Kind.INT, c.hallucinationWeight, 0, 100));
            l.add(new Setting("falseMultiplayer", Page.MIND, Kind.BOOL, c.falseMultiplayer, 0, 1));
            l.add(new Setting("scheduleJitter", Page.MIND, Kind.INT, c.scheduleJitter, 0, 50));
            l.add(new Setting("quietSpells", Page.MIND, Kind.BOOL, c.quietSpells, 0, 1));
            l.add(new Setting("quietSpellChance", Page.MIND, Kind.INT, c.quietSpellChance, 0, 100));
            // Christmas and faith
            l.add(new Setting("naughtyOrNice", Page.SEASON, Kind.BOOL, c.naughtyOrNice, 0, 1));
            l.add(new Setting("christmasTree", Page.SEASON, Kind.BOOL, c.christmasTree, 0, 1));
            l.add(new Setting("corruptedPresents", Page.SEASON, Kind.BOOL, c.corruptedPresents, 0, 1));
            l.add(new Setting("prophecies", Page.SEASON, Kind.BOOL, c.prophecies, 0, 1));
            l.add(new Setting("falseSalvation", Page.SEASON, Kind.BOOL, c.falseSalvation, 0, 1));
            l.add(new Setting("churchBells", Page.SEASON, Kind.BOOL, c.churchBells, 0, 1));
            l.add(new Setting("crucifixBanishChance", Page.SEASON, Kind.PERCENT, c.crucifixBanishChance, 0, 100));
            // Chat, voice and Gemini (the key itself is on this page too, but saved apart: see client/WorldSetupScreen)
            l.add(new Setting("impersonateInChat", Page.CHAT, Kind.BOOL, c.impersonateInChat, 0, 1));
            l.add(new Setting("learnChat", Page.CHAT, Kind.BOOL, c.learnChat, 0, 1));
            l.add(new Setting("showChatNoticeOnJoin", Page.CHAT, Kind.BOOL, c.showChatNoticeOnJoin, 0, 1));
            l.add(new Setting("showVoiceNoticeOnJoin", Page.CHAT, Kind.BOOL, c.showVoiceNoticeOnJoin, 0, 1));
            l.add(new Setting("voiceCloning", Page.CHAT, Kind.BOOL, c.voiceCloning, 0, 1));
            l.add(new Setting("recordChance", Page.CHAT, Kind.PERCENT, c.recordChance, 0, 100));
            l.add(new Setting("maxSnippetsPerPlayer", Page.CHAT, Kind.INT, c.maxSnippetsPerPlayer, 1, 200));
            l.add(new Setting("voiceDistance", Page.CHAT, Kind.INT, c.voiceDistance, 4, 128));
            settings = List.copyOf(l);
        }
        return settings;
    }

    // ------------------------------------------------------------------ the server's side

    /** True while this server's world waits to be set up (read by the client's thread too: volatile). */
    private static volatile boolean pending;
    /** This game's menu was answered (Done or PROCEED); the server has not saved the answer yet. Client side only. */
    private static volatile boolean answered;
    /** The config's own values of what this world changed, put back when it closes. */
    private static final Map<String, String> ORIGINAL = new LinkedHashMap<>();
    /** What this world put in place (a value changed since, by hand, is the player's and is kept at close). */
    private static final Map<String, String> APPLIED = new LinkedHashMap<>();
    /** False when the values of a world left open at a crash could not be put back: no world's own are used then. */
    private static volatile boolean canApply = true;
    /** Game tests: pretend the server is a singleplayer one. */
    public static volatile boolean singleplayerForTests;

    static {
        ServerStateReset.register("WorldSetup", WorldSetup::restore);
    }

    /**
     * The menu was answered (Done or PROCEED): the mod may start at once. (The server thread then saves the answer; until
     * it has, the menu must not open again.)
     */
    public static void submitted() {
        answered = true; // (the mod itself starts only once the server has saved the answer: see finish and skip)
    }

    /** Game tests: as if this world were (or were no longer) waiting for its setup. */
    public static void pendingForTests(boolean on) {
        pending = on;
    }

    /** Game tests: the config's own values back, as when the world closes. */
    public static void restoreForTests() {
        restore();
    }

    /** The file that holds the config's own values while a world's are in place (game tests look for it). */
    public static Path restoreFileForTests() {
        return restoreFile();
    }

    /** True while nothing of the mod may run here (the world is not set up yet). */
    public static boolean dormant() {
        return pending;
    }

    /** For the client: this game's own world is waiting for its setup. */
    public static boolean waitingForSetup() {
        return pending && !answered;
    }

    private static boolean singleplayer(MinecraftServer server) {
        return server.isSingleplayer() || singleplayerForTests;
    }

    /** When the server has started: a new world waits for its setup; a set-up one gets its own values back. */
    public static void onStart(MinecraftServer server) {
        answered = false;
        canApply = restoreAfterCrash();
        if (!canApply) {
            FogLurkerMod.LOGGER.warn("Fog Lurker: the config's own values from last time could not be put back; this world's own "
                    + "values are not used this time (the config file's are).");
        }
        FogLurkerSavedData data = FogLurkerSavedData.get(server);
        if (!singleplayer(server)) {
            if (data.setupPending()) {
                // (A world made in singleplayer and moved before it was set up: here the config file decides.)
                data.setSetupPending(false);
                FogLurkerMod.LOGGER.info("Fog Lurker: this world was never set up; on a server the config file and commands decide.");
            }
            pending = false;
            return;
        }
        if (data.isNewWorld()) {
            data.setSetupPending(true);
        }
        applyOwn(data);
        pending = data.setupPending();
        if (pending) {
            FogLurkerMod.LOGGER.info("Fog Lurker: a new world; nothing of the mod starts until it is set up (or the setup is skipped).");
        }
    }

    /** Done: the chosen values become this world's, and the mod starts (its grace period first). */
    public static void finish(MinecraftServer server, LurkerDifficulty difficulty, boolean naturalSpawning, Map<String, Object> values) {
        FogLurkerSavedData data = FogLurkerSavedData.get(server);
        try {
            CompoundTag t = new CompoundTag();
            for (Setting s : settings()) {
                Object v = values.get(s.key());
                s.put(t, v == null ? s.current() : v);
            }
            data.setDifficulty(difficulty);
            data.setNaturalSpawning(naturalSpawning);
            data.setSetup(t);
            applyOwn(data);
            FogLurkerMod.LOGGER.info("Fog Lurker: the world is set up ({}, natural spawning {}); it starts now.",
                    difficulty.displayName(), naturalSpawning ? "on" : "off");
        } catch (RuntimeException e) {
            FogLurkerMod.LOGGER.error("Fog Lurker: the world's setup could not be saved ({}); it starts with the config file's values",
                    e.toString());
        } finally {
            data.setSetupPending(false); // (answered either way: the menu is not shown again, and the mod starts)
            pending = false;
        }
    }

    /** SKIP CONFIG, PROCEED: the config file and the commands decide, and the mod starts. */
    public static void skip(MinecraftServer server) {
        FogLurkerSavedData data = FogLurkerSavedData.get(server);
        data.setSetupPending(false);
        pending = false;
        FogLurkerMod.LOGGER.info("Fog Lurker: the setup was skipped; the config file and the commands decide. It starts now.");
    }

    /** This world's own values over the config's (remembering the config's, to put back). */
    private static synchronized void applyOwn(FogLurkerSavedData data) {
        CompoundTag t = data.setup();
        if (t == null || t.isEmpty() || !canApply) {
            return;
        }
        Map<String, String> original = new LinkedHashMap<>(ORIGINAL);
        Map<String, String> applied = new LinkedHashMap<>(APPLIED);
        for (Setting s : settings()) {
            if (t.contains(s.key())) {
                original.putIfAbsent(s.key(), s.rawText());
                applied.put(s.key(), String.valueOf(s.read(t)));
            }
        }
        // (The config's own values are written down first: if that fails, this world's are not put in place.)
        if (!writeRestoreFile(original, applied)) {
            FogLurkerMod.LOGGER.warn("Fog Lurker: this world's own values are not used this time (the config file's are).");
            return;
        }
        ORIGINAL.clear();
        ORIGINAL.putAll(original);
        APPLIED.clear();
        APPLIED.putAll(applied);
        for (Setting s : settings()) {
            if (t.contains(s.key())) {
                s.apply(s.read(t));
            }
        }
    }

    /** The world closed: the config's own values come back. */
    static synchronized void restore() {
        pending = false;
        answered = false;
        if (ORIGINAL.isEmpty()) {
            return;
        }
        for (Setting s : settings()) {
            putBack(s, ORIGINAL.get(s.key()), APPLIED.get(s.key()));
        }
        ORIGINAL.clear();
        APPLIED.clear();
        try {
            Files.deleteIfExists(restoreFile());
        } catch (IOException e) {
            FogLurkerMod.LOGGER.warn("Fog Lurker: could not delete {} ({})", restoreFile().getFileName(), e.toString());
        }
    }

    // (A world's own values can reach the config file while it is open. If the game stops without closing the world,
    // this file still holds the config's own values, and the next start puts them back before anything reads them.)
    private static Path restoreFile() {
        return FMLPaths.CONFIGDIR.get().resolve("foglurker-world-values-to-restore.properties");
    }

    /** Puts the config's own value back, unless it was changed since this world put its own in place (then it stays). */
    private static void putBack(Setting s, String original, String applied) {
        if (original == null) {
            return;
        }
        try {
            String now = s.rawText();
            if (applied != null && !now.equals(applied)) {
                FogLurkerMod.LOGGER.info("Fog Lurker: {} was changed while the world was open; the new value ({}) stays.", s.key(), now);
                return;
            }
            s.setRaw(original);
        } catch (RuntimeException e) {
            // (One setting that cannot be put back never stops the others, nor the server starting or stopping.)
            FogLurkerMod.LOGGER.warn("Fog Lurker: could not put {} back ({})", s.key(), e.toString());
        }
    }

    private static boolean writeRestoreFile(Map<String, String> original, Map<String, String> applied) {
        Properties p = new Properties();
        original.forEach((k, v) -> p.setProperty("original." + k, v));
        applied.forEach((k, v) -> p.setProperty("applied." + k, v));
        try (var out = Files.newBufferedWriter(restoreFile(), StandardCharsets.UTF_8)) {
            p.store(out, "Fog Lurker: the config's own values while a world with its own values is open (deleted when it closes)");
            return true;
        } catch (IOException e) {
            FogLurkerMod.LOGGER.warn("Fog Lurker: could not write {} ({})", restoreFile().getFileName(), e.toString());
            return false;
        }
    }

    /** @return false if a world's values were left in place at a crash and could not be put back (the file is kept) */
    private static synchronized boolean restoreAfterCrash() {
        Path f = restoreFile();
        if (!ORIGINAL.isEmpty() || !Files.isRegularFile(f)) {
            return true;
        }
        Properties p = new Properties();
        try (var in = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            p.load(in);
        } catch (IOException | RuntimeException e) {
            // Set aside (kept for a look), so only this start goes without a world's own values, not every one after.
            FogLurkerMod.LOGGER.warn("Fog Lurker: could not read {} ({}); it is set aside as .unreadable", f.getFileName(), e.toString());
            try {
                Files.move(f, f.resolveSibling(f.getFileName() + ".unreadable"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException | RuntimeException moveFailed) {
                FogLurkerMod.LOGGER.warn("Fog Lurker: could not set {} aside ({})", f.getFileName(), moveFailed.toString());
            }
            return false;
        }
        for (Setting s : settings()) {
            putBack(s, p.getProperty("original." + s.key()), p.getProperty("applied." + s.key()));
        }
        FogLurkerMod.LOGGER.info("Fog Lurker: put the config's own values back (the game had stopped with a world open).");
        try {
            Files.deleteIfExists(f);
        } catch (IOException ignored) {
            // (written over by the next world that has its own values)
        }
        return true;
    }
}
