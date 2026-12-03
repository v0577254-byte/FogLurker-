package com.foglurker.chat;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Learns how a player types (capitalisation, punctuation, slang, "u" for "you"...) from their real
 * chat messages, and rewrites any sentence so it reads like they typed it.
 */
public final class ChatStyle {
    private static final Set<String> SLANG = Set.of("bro", "lol", "lmao", "lmfao", "dude", "bruh", "ngl", "fr", "man",
            "xd", "omg", "tbh", "idk", "pls", "plz", "rn", "ye", "yea", "yeah", "nah", "haha", "mate", "guys", "fam",
            "yo", "bestie", "dawg", "rly", "srsly", "tho", "lowkey", "deadass", "bud", "buddy", ":)", ":d");

    private final boolean lowercase;
    private final boolean allCaps;
    private final boolean punctuates;
    private final boolean multiBang;
    private final boolean usesU;
    private final boolean usesUr;
    private final boolean dropsApostrophes;
    private final List<String> fillers;
    /** Their shorthand (the ones they used at least twice): "idk", "rn", "gonna", "k", "bc"... */
    private final List<Shorthand> shorthand;
    /** How they laugh ("lol", "lmao", "haha", "xd"...), or null. */
    private final String laugh;
    /** They stretch words ("heyyy", "nooo"). */
    private final boolean stretches;

    /** A short form, and the long one it stands for (a regex over whole words). */
    private record Shorthand(String shortForm, String longForm) {
    }

    private static final List<Shorthand> SHORTHANDS = List.of(
            new Shorthand("idk", "i (?:do not|don't|dont) know"),
            new Shorthand("rn", "right now"),
            new Shorthand("gonna", "going to"),
            new Shorthand("wanna", "want to"),
            new Shorthand("gotta", "got to|have to"),
            new Shorthand("k", "okay|ok"),
            new Shorthand("ok", "okay"),
            new Shorthand("pls", "please"),
            new Shorthand("plz", "please"),
            new Shorthand("bc", "because"),
            new Shorthand("cuz", "because"),
            new Shorthand("ty", "thank you|thanks"),
            new Shorthand("thx", "thank you|thanks"),
            new Shorthand("omw", "on my way"),
            new Shorthand("r", "are"),
            new Shorthand("ya", "you"),
            new Shorthand("wya", "where are you|where r u|where are u"),
            new Shorthand("tho", "though"),
            new Shorthand("prob", "probably"),
            new Shorthand("srsly", "seriously"));
    private static final List<String> LAUGHS = List.of("lol", "lmao", "lmfao", "haha", "hahaha", "xd", "kek", "lul", "💀");

    private ChatStyle(boolean lowercase, boolean allCaps, boolean punctuates, boolean multiBang, boolean usesU,
                      boolean usesUr, boolean dropsApostrophes, List<String> fillers) {
        this(lowercase, allCaps, punctuates, multiBang, usesU, usesUr, dropsApostrophes, fillers, List.of(), null, false);
    }

    private ChatStyle(boolean lowercase, boolean allCaps, boolean punctuates, boolean multiBang, boolean usesU,
                      boolean usesUr, boolean dropsApostrophes, List<String> fillers, List<Shorthand> shorthand,
                      String laugh, boolean stretches) {
        this.lowercase = lowercase;
        this.allCaps = allCaps;
        this.punctuates = punctuates;
        this.multiBang = multiBang;
        this.usesU = usesU;
        this.usesUr = usesUr;
        this.dropsApostrophes = dropsApostrophes;
        this.fillers = fillers;
        this.shorthand = shorthand;
        this.laugh = laugh;
        this.stretches = stretches;
    }

    /** Most players type casually; this is what we assume before we have seen them chat. */
    public static ChatStyle casualDefault() {
        return new ChatStyle(true, false, false, false, false, false, true, List.of());
    }

    public static ChatStyle analyze(Collection<String> samples) {
        if (samples == null || samples.size() < 3) {
            return casualDefault();
        }
        int lower = 0, caps = 0, punct = 0, bang = 0, u = 0, ur = 0, apostropheWords = 0, droppedApostrophes = 0;
        Map<String, Integer> slang = new HashMap<>();
        Map<String, Integer> shortUse = new HashMap<>();
        Map<String, Integer> laughs = new HashMap<>();
        int stretched = 0;
        for (String s : samples) {
            String trimmed = s.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            boolean hasLetters = trimmed.chars().anyMatch(Character::isLetter);
            if (hasLetters && trimmed.equals(trimmed.toLowerCase(Locale.ROOT))) {
                lower++;
            }
            if (hasLetters && trimmed.length() > 3 && trimmed.equals(trimmed.toUpperCase(Locale.ROOT))) {
                caps++;
            }
            char last = trimmed.charAt(trimmed.length() - 1);
            if (last == '.' || last == '!' || last == '?') {
                punct++;
            }
            if (trimmed.contains("!!") || trimmed.contains("??")) {
                bang++;
            }
            for (String w : trimmed.toLowerCase(Locale.ROOT).split("\\s+")) {
                String bare = w.replaceAll("[^a-z0-9':()]", "");
                if (bare.isEmpty()) {
                    continue;
                }
                if (bare.equals("u")) {
                    u++;
                }
                if (bare.equals("ur")) {
                    ur++;
                }
                if (bare.contains("'")) {
                    apostropheWords++;
                }
                if (bare.equals("dont") || bare.equals("im") || bare.equals("its") || bare.equals("cant")
                        || bare.equals("thats") || bare.equals("ill") || bare.equals("youre")) {
                    droppedApostrophes++;
                }
                if (SLANG.contains(bare)) {
                    slang.merge(bare, 1, Integer::sum);
                }
                for (Shorthand sh : SHORTHANDS) {
                    if (bare.equals(sh.shortForm())) {
                        shortUse.merge(sh.shortForm(), 1, Integer::sum);
                    }
                }
                String laughWord = bare.matches("(?:ha){2,}h?") ? "haha" : bare.matches("lo+l") ? "lol" : bare;
                if (LAUGHS.contains(laughWord)) {
                    laughs.merge(laughWord, 1, Integer::sum);
                }
                if (bare.matches(".*([a-z])\\1\\1$") && bare.length() >= 4) { // "heyyy", "nooo", "whaaat" ends
                    stretched++;
                }
            }
        }
        int n = samples.size();
        List<String> fillers = new ArrayList<>();
        slang.forEach((k, v) -> {
            if (v >= 2) {
                fillers.add(k);
            }
        });
        List<Shorthand> uses = new ArrayList<>();
        for (Shorthand sh : SHORTHANDS) {
            if (shortUse.getOrDefault(sh.shortForm(), 0) >= 2) {
                uses.add(sh);
            }
        }
        String laugh = laughs.entrySet().stream().filter(e -> e.getValue() >= 2).max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
        fillers.removeIf(f -> LAUGHS.contains(f) && !f.equals(laugh)); // (their laugh replaces the others)
        return new ChatStyle(lower > n * 0.6, caps > n * 0.5, punct > n * 0.5, bang > n * 0.2,
                u >= 2, ur >= 1, droppedApostrophes >= apostropheWords, fillers, uses, laugh, stretched >= 2);
    }

    public String apply(String text, RandomSource random) {
        String s = text.trim();
        if (usesU) {
            s = s.replaceAll("(?i)\\byou\\b", "u");
        }
        if (usesUr) {
            s = s.replaceAll("(?i)\\byour\\b", "ur").replaceAll("(?i)\\byou're\\b", "ur");
        }
        for (Shorthand sh : shorthand) {
            s = s.replaceAll("(?i)\\b(?:" + sh.longForm() + ")\\b", sh.shortForm());
        }
        if (laugh != null) {
            s = s.replaceAll("(?i)\\b(?:lol|lmao|lmfao|haha+|xd)\\b", java.util.regex.Matcher.quoteReplacement(laugh));
        }
        if (stretches && random.nextFloat() < 0.35F) {
            // "hey" -> "heyyy", "no" -> "nooo": the first short word ending in a stretchable letter.
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\\b([a-z]{1,4}?)([aeiouyh])\\b").matcher(s);
            if (m.find()) {
                String c = m.group(2);
                s = s.substring(0, m.end()) + c + c + s.substring(m.end());
            }
        }
        if (dropsApostrophes) {
            s = s.replace("'", "");
        }
        if (!fillers.isEmpty() && s.chars().anyMatch(Character::isLetter) && random.nextFloat() < 0.4F) {
            String f = fillers.get(random.nextInt(fillers.size()));
            if (!s.toLowerCase(Locale.ROOT).contains(f)) {
                s = random.nextBoolean() ? s + " " + f : f + " " + s;
            }
        }
        // Strip or keep sentence punctuation the way they do.
        String core = s.replaceAll("[.!?]+$", "");
        if (punctuates) {
            char end = text.trim().endsWith("?") ? '?' : (multiBang ? '!' : '.');
            s = core + end;
            if (multiBang && end != '.') {
                s += end;
            }
        } else {
            // ("?" on its own stays "?": dropping its only character would leave nothing to say)
            s = core.isBlank() ? text.trim() : text.trim().endsWith("?") && random.nextBoolean() ? core + "?" : core;
        }
        if (allCaps) {
            s = s.toUpperCase(Locale.ROOT);
        } else if (lowercase) {
            s = s.toLowerCase(Locale.ROOT);
        } else if (!s.isEmpty()) {
            s = Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
        return s;
    }
}
