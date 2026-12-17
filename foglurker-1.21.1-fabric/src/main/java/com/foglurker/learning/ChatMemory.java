package com.foglurker.learning;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Learns, from what players type, how each of them greets people and how they answer things: when someone says
 * something and another player answers within a few seconds, that answer is remembered for them. A copy of that
 * player then greets you their way, and answers you the way they answered something like it before.
 * Names are kept as {t} (whoever is being talked to). Only from players whose chat may be learned (both of them).
 */
public final class ChatMemory {
    /** An answer counts if it comes this soon after what it answers (ticks). */
    public static final int ANSWER_WINDOW_TICKS = 20 * 15;
    /** How alike what you say must be to something they answered before (shared words over all words). */
    public static final double MATCH = 0.45;

    private static final Set<String> GREETING_WORDS = Set.of("hi", "hii", "hey", "heya", "hello", "helo", "yo", "sup",
            "wassup", "wasup", "wazzup", "whatsup", "whassup", "howdy", "hiya", "ello", "oi", "gm", "hola", "greetings",
            "morning", "evening", "wsg", "wsp", "ayo", "aye", "henlo", "hallo");
    /** Shorthand read as the long form when comparing what was said. */
    private static final String[][] SAME = {{"u", "you"}, {"ya", "you"}, {"r", "are"}, {"ur", "your"}, {"y", "why"},
            {"wat", "what"}, {"wut", "what"}, {"wya", "where are you"}, {"rn", "now"}, {"pls", "please"}, {"plz", "please"},
            {"k", "ok"}, {"okay", "ok"}, {"ye", "yes"}, {"yea", "yes"}, {"yeah", "yes"}, {"yep", "yes"}, {"nah", "no"},
            {"nope", "no"}, {"cuz", "because"}, {"bc", "because"}, {"im", "i am"}, {"whats", "what is"}};
    private static final Pattern NOT_WORD = Pattern.compile("[^a-z0-9' ]");

    /** The last thing said in chat, to pair the next answer with. */
    private record Said(UUID who, String text, long tick, boolean learnable) {
    }

    private static Said last;
    static {
        com.foglurker.world.ServerStateReset.register("ChatMemory", ChatMemory::reset);
    }


    private ChatMemory() {
    }

    /** A player said {@code text} (server thread). {@code learnable}: their chat may be learned. */
    public static void onChat(MinecraftServer server, ServerPlayer p, String text, boolean learnable,
                              @Nullable PlayerBehaviorProfile prof) {
        long now = server.getTickCount();
        Said before = last;
        // (Only who spoke and when is kept for someone who turned learning off: never their words, not even in memory.)
        last = new Said(p.getUUID(), learnable ? text : "", now, learnable);
        if (!learnable || prof == null) {
            return;
        }
        String mine = names(server, text.strip());
        if (isGreeting(text)) {
            prof.addGreeting(mine);
        }
        // Someone else just said something (and may be learned from): this is how this player answers that.
        if (before != null && before.learnable() && !before.who().equals(p.getUUID())
                && now - before.tick() <= ANSWER_WINDOW_TICKS) {
            prof.addReplyPair(names(server, before.text().strip()), mine, before.who().toString());
            prof.noteReplyDelay(now - before.tick()); // (and how quickly they answer: its replies as them take as long)
        }
    }

    /**
     * They opted out of chat learning: their words are taken out of everyone else's learned answers too (what they
     * said that someone answered), and their last line can no longer be paired with an answer.
     */
    public static void forget(java.util.Collection<PlayerBehaviorProfile> everyone, UUID who) {
        Said l = last;
        if (l != null && l.who().equals(who)) {
            last = null;
        }
        String id = who.toString();
        for (PlayerBehaviorProfile prof : everyone) {
            prof.replyPairs.removeIf(p -> p.length < 3 || id.equals(p[2]));
        }
    }

    /** "hey", "yooo", "wassup guys", "hi Alex": short, and starting with a greeting. */
    public static boolean isGreeting(String text) {
        List<String> words = words(text);
        if (words.isEmpty() || words.size() > 4) {
            return false;
        }
        String first = words.get(0).replaceAll("(.)\\1+$", "$1"); // "heyyy" -> "hey", "yooo" -> "yo"
        return GREETING_WORDS.contains(first) || GREETING_WORDS.contains(words.get(0))
                || words.size() >= 2 && (words.get(0) + words.get(1)).matches("whats?up|wassup");
    }

    /** One of their own greetings, or null if none is known. */
    @Nullable
    public static String greeting(@Nullable PlayerBehaviorProfile prof, RandomSource random) {
        if (prof == null || prof.chatLearningOff || prof.greetings.isEmpty()) {
            return null;
        }
        List<String> all = new ArrayList<>(prof.greetings);
        return all.get(random.nextInt(all.size()));
    }

    /** What they answered to the thing most like {@code heard}, or null if nothing they answered is close enough. */
    @Nullable
    public static String answer(@Nullable PlayerBehaviorProfile prof, @Nullable String heard) {
        if (prof == null || prof.chatLearningOff || heard == null || prof.replyPairs.isEmpty()) {
            return null;
        }
        Set<String> want = new HashSet<>(words(heard));
        if (want.isEmpty()) {
            return null;
        }
        String best = null;
        double bestScore = 0;
        for (String[] pair : prof.replyPairs) {
            Set<String> got = new HashSet<>(words(pair[0])); // (words() already drops {t})
            if (got.isEmpty()) {
                continue;
            }
            Set<String> both = new HashSet<>(want);
            both.retainAll(got);
            Set<String> any = new HashSet<>(want);
            any.addAll(got);
            double score = both.size() / (double) any.size();
            if (score >= bestScore) { // (on a tie, the newer answer)
                bestScore = score;
                best = pair[1];
            }
        }
        return bestScore >= MATCH ? best : null;
    }

    /** Words, lowercase, shorthand read as the long form ("where r u" and "where are you" are the same). */
    public static List<String> words(String text) {
        String s = NOT_WORD.matcher(text.toLowerCase(Locale.ROOT).replace("{t}", " ")).replaceAll(" ");
        List<String> out = new ArrayList<>();
        for (String w : s.trim().split(" +")) {
            if (w.isEmpty()) {
                continue;
            }
            String long_ = w;
            for (String[] same : SAME) {
                if (w.equals(same[0])) {
                    long_ = same[1];
                    break;
                }
            }
            for (String part : long_.split(" ")) {
                out.add(part.replace("'", ""));
            }
        }
        return out;
    }

    /** Any online player's name becomes {t} (whoever is being talked to now). */
    static String names(MinecraftServer server, String text) {
        String out = text;
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            String name = o.getGameProfile().getName();
            if (name.length() >= 2) {
                out = out.replaceAll("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])", "{t}");
            }
        }
        return out;
    }

    /** Server stopped: nothing carries over to the next world. */
    public static void reset() {
        last = null;
    }
}
