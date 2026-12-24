package com.foglurker.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.random.RandomGenerator;

/** One immutable snapshot per resource reload. Missing or invalid packs clear the old pool. */
public final class SplashPool {
    private List<String> lines = List.of();

    @FunctionalInterface
    public interface Source {
        InputStream open() throws IOException;
    }

    public void reload(Source source) {
        try {
            var entries = new LinkedHashSet<String>();
            try (var reader = new BufferedReader(new InputStreamReader(source.open(),
                    StandardCharsets.UTF_8.newDecoder()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.isBlank()) {
                        entries.add(line);
                    }
                }
            }
            lines = List.copyOf(entries);
        } catch (IOException | RuntimeException unavailable) {
            lines = List.of();
        }
    }

    /** Null leaves Minecraft's own selection untouched. */
    public String choose(int percent, RandomGenerator random) {
        if (percent <= 0 || lines.isEmpty() || random.nextInt(100) >= percent) {
            return null;
        }
        return lines.get(random.nextInt(lines.size()));
    }
}
