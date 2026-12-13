package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModList;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * /foglurker diagnostics: a report for bug reports, written only when an op asks for it, only to a local file, and
 * shown first. It holds versions, installed mods, the settings and a few counters, and never anything about a person:
 * no names, UUIDs, chat, recordings, keys or world coordinates. Nothing is ever uploaded.
 */
public final class Diagnostics {
    /** Settings whose value is left out (none hold secrets today: the Gemini key is not a setting). */
    private static final java.util.Set<String> HIDDEN = java.util.Set.of();

    private Diagnostics() {
    }

    /** The whole report, line by line (also what the preview shows). */
    public static List<String> report(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        out.add("Fog Lurker diagnostics (local only; no names, UUIDs, chat, recordings, keys or coordinates)");
        out.add("");
        out.add("[versions]");
        out.add("fog_lurker=" + modVersion(FogLurkerMod.MOD_ID));
        out.add("minecraft=" + server.getServerVersion());
        out.add("loader=forge " + modVersion("forge"));
        out.add("java=" + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        out.add("os=" + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        out.add("dedicated_server=" + server.isDedicatedServer());
        out.add("");
        out.add("[mods]");
        out.addAll(mods());
        out.add("");
        out.add("[settings]");
        Map<String, String> settings = new TreeMap<>();
        flatten("", FogLurkerConfig.COMMON_SPEC.getValues().valueMap(), settings);
        settings.forEach((k, v) -> out.add(k + "=" + (HIDDEN.contains(k) ? "(left out)" : v)));
        out.add("");
        out.add("[state]");
        FogLurkerSavedData data = FogLurkerSavedData.get(server);
        out.add("difficulty=" + data.difficulty().id());
        out.add("natural_spawning=" + data.naturalSpawning());
        out.add("gemini_key_set=" + (com.foglurker.security.ApiKeyStore.get() != null));
        out.add("voice_chat_active=" + com.foglurker.voice.VoiceBridge.isActive());
        out.add("geckolib_installed=" + ModList.get().isLoaded("geckolib"));
        out.add("players_online=" + server.getPlayerCount());
        out.add("creatures_out=" + com.foglurker.brain.LurkerDirector.active().size());
        out.add("average_tick_ms=" + String.format(java.util.Locale.ROOT, "%.2f", server.getAverageTickTime()));
        List<String> lost = MixinHealth.lost();
        out.add("mixin_features_missing=" + (lost.isEmpty() ? "none" : String.join("; ", lost)));
        Runtime rt = Runtime.getRuntime();
        out.add("memory_used_mb=" + (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024) + " of " + rt.maxMemory() / (1024 * 1024));
        return out;
    }

    /** Writes the report to {@code <game folder>/foglurker_diagnostics/}. @return the file */
    public static Path export(MinecraftServer server) throws IOException {
        Path dir = server.getServerDirectory().toPath().resolve("foglurker_diagnostics");
        Files.createDirectories(dir);
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path file = dir.resolve("diagnostics-" + stamp + ".txt");
        Files.write(file, String.join("\n", report(server)).concat("\n").getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static String modVersion(String id) {
        return ModList.get().getModContainerById(id).map(c -> c.getModInfo().getVersion().toString()).orElse("?");
    }

    private static List<String> mods() {
        List<String> out = new ArrayList<>();
        ModList.get().forEachModContainer((id, c) -> out.add(id + " " + c.getModInfo().getVersion()));
        out.sort(String::compareTo);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static void flatten(String prefix, Map<String, Object> values, Map<String, String> out) {
        values.forEach((k, v) -> {
            String key = prefix.isEmpty() ? k : prefix + "." + k;
            if (v instanceof com.electronwill.nightconfig.core.Config c) {
                flatten(key, c.valueMap(), out);
            } else if (v instanceof ForgeConfigSpec.ConfigValue<?> cv) {
                out.put(key, String.valueOf(cv.get()));
            } else {
                out.put(key, String.valueOf(v));
            }
        });
    }
}
