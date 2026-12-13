package com.foglurker.voice;

import com.foglurker.FogLurkerMod;
import com.foglurker.chat.GeminiClient;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.security.ApiKeyStore;
import com.foglurker.security.SecureStorage;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import org.jetbrains.annotations.Nullable;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Voice cloning (Gemini voice replication): with the player's own spoken consent, a synthetic copy of their voice is
 * made, so a copy of them can say new things out loud, not only replay what they once said.
 *
 * <ul>
 *   <li>Its own opt-in, on top of voice snippets. The player reads Google's consent sentence aloud in voice chat, then
 *       talks normally for a few seconds; both recordings go to Google (with the server's Gemini key, a paid tier) and
 *       Google checks the consent itself. Nothing is sent before that, and the recordings are not kept here.</li>
 *   <li>What is kept: the id of the voice Google made, encrypted (foglurker_secure/voice_clones.json).</li>
 *   <li>Turning it off (or opting out of voice snippets) deletes the voice at Google and here. A delete that cannot
 *       reach Google right now is retried until it does.</li>
 *   <li>The key goes only in the x-goog-api-key header and is never logged.</li>
 * </ul>
 */
public final class VoiceClone {
    /** Google's consent statement, word for word (English). */
    public static final String CONSENT = "I am the owner of this voice and I consent to Google using this voice to create a synthetic voice model.";
    public static final String TERMS = "Voice cloning sends two recordings of your voice to Google (with this server's Gemini key) to make a "
            + "synthetic copy of your voice, so the Fog Lurker can say NEW things in it when it copies you. Only agree if you are "
            + "18 or older (nobody checks this: you confirm it yourself) and it is your own voice. Turn it off any time with /fglurk ADVANCED disable: the copy is deleted "
            + "from Google and from this server.";
    private static final int RATE = SnippetStore.SAMPLE_RATE;
    /** Google wants 24 kHz mono 16-bit WAV. */
    private static final int GOOGLE_RATE = 24000;
    private static final int CONSENT_MIN = RATE * 4;
    private static final int CONSENT_MAX = RATE * 20;
    private static final int REFERENCE_MIN = RATE * 10;
    private static final int REFERENCE_WANT = RATE * 15;
    private static final int REFERENCE_MAX = RATE * 28;
    /** Silence after the consent sentence that ends it (ms). */
    private static final long CONSENT_DONE_GAP = 1500;
    private static final long CONSENT_TIMEOUT = 60_000;
    private static final long REFERENCE_TIMEOUT = 120_000;
    /** Lines it has already said in someone's voice, kept a while so it does not pay twice for the same words. */
    private static final int CACHE = 16;
    /** New voice copies one player may have made in a day (each one is paid for with the server's key). */
    public static final int COPIES_PER_DAY = 3;
    private static final long DAY = 24 * 60 * 60_000L;
    /** The most audio taken from one answer of Google's (about a minute at the highest rate it is read at). */
    private static final int MAX_AUDIO_BYTES = 96_000 * 2 * 60;
    /** Far more than Google's answer to making a voice (an id and a few names). */
    private static final int CREATE_REPLY_BYTES = 256 * 1024;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    private enum Phase { CONSENT, REFERENCE, SENDING }

    private static final class Capture {
        final UUID owner;
        final MinecraftServer server;
        final int generation;
        Phase phase = Phase.CONSENT;
        short[] consent = new short[RATE * 4];
        int consentSize;
        short[] reference = new short[RATE * 8];
        int referenceSize;
        long phaseStarted = System.currentTimeMillis();
        long lastPacket;
        /** Stopped (turned off, opted out, left): a voice Google makes for it after all is deleted at once. */
        volatile boolean cancelled;

        Capture(UUID owner, MinecraftServer server, int generation) {
            this.owner = owner;
            this.server = server;
            this.generation = generation;
        }

        void wipe() {
            Arrays.fill(consent, (short) 0);
            Arrays.fill(reference, (short) 0);
            consentSize = 0;
            referenceSize = 0;
        }
    }

    private static final Map<UUID, Capture> CAPTURES = new ConcurrentHashMap<>();
    /** player -> the id of their voice at Google. */
    private static final Map<UUID, String> VOICES = new ConcurrentHashMap<>();
    static {
        com.foglurker.world.ServerStateReset.register("VoiceClone", VoiceClone::onServerStopped);
    }

    /** Voices to delete at Google that could not be deleted yet. */
    private static final Set<String> PENDING_DELETE = ConcurrentHashMap.newKeySet();
    /** Players who accepted the terms (/fglurk ADVANCED accept-terms); withdrawn by disable or an opt-out. */
    private static final Set<UUID> ACCEPTED = ConcurrentHashMap.newKeySet();
    /** Players who turned it off while the list could not be read: their voice is deleted once it can be. */
    private static final Set<UUID> PENDING_FORGET = ConcurrentHashMap.newKeySet();
    /** Everything was wiped while the list could not be read: wiped as soon as it can be. */
    private static volatile boolean pendingWipe;
    /** voice id -> which key made it (a short SHA-256 of the key, never the key): only that key can delete it. */
    private static final Map<String, String> MADE_WITH = new ConcurrentHashMap<>();
    /** player -> when they sent recordings for a copy, the last day only (for {@link #COPIES_PER_DAY}). */
    private static final Map<UUID, List<Long>> MADE = new ConcurrentHashMap<>();
    /** Deletes already warned about (a failing retry is not logged again every 5 minutes). */
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final Map<String, short[]> SPOKEN = java.util.Collections.synchronizedMap(new LinkedHashMap<>(CACHE, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, short[]> e) {
            return size() > CACHE;
        }
    });
    /** Players whose line is being made right now (one at a time each). */
    private static final Set<UUID> SPEAKING = ConcurrentHashMap.newKeySet();
    private static volatile boolean loaded;
    private static volatile long nextDeleteRetry;

    private VoiceClone() {
    }

    // ------------------------------------------------------------------ state

    private static Path file() {
        return SecureStorage.root().resolve("voice_clones.json");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        try {
            if (Files.exists(file())) {
                JsonObject root = JsonParser.parseString(new String(SecureStorage.readEncrypted(file()), StandardCharsets.UTF_8)).getAsJsonObject();
                if (root.has("voices")) {
                    for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("voices").entrySet()) {
                        String id = e.getValue().getAsString();
                        if (isVoiceId(id)) {
                            VOICES.put(UUID.fromString(e.getKey()), id);
                        }
                    }
                }
                if (root.has("delete")) {
                    root.getAsJsonArray("delete").forEach(x -> {
                        if (isVoiceId(x.getAsString())) {
                            PENDING_DELETE.add(x.getAsString());
                        }
                    });
                }
                if (root.has("keys")) {
                    for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("keys").entrySet()) {
                        if (isVoiceId(e.getKey()) && e.getValue().isJsonPrimitive()) {
                            MADE_WITH.put(e.getKey(), e.getValue().getAsString());
                        }
                    }
                }
                if (root.has("made")) {
                    for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("made").entrySet()) {
                        try {
                            List<Long> times = java.util.Collections.synchronizedList(new ArrayList<>());
                            e.getValue().getAsJsonArray().forEach(t -> times.add(t.getAsLong()));
                            MADE.put(UUID.fromString(e.getKey()), times);
                        } catch (RuntimeException bad) {
                            // one bad entry: skipped
                        }
                    }
                }
                if (root.has("accepted")) {
                    root.getAsJsonArray("accepted").forEach(x -> {
                        try {
                            ACCEPTED.add(UUID.fromString(x.getAsString()));
                        } catch (RuntimeException bad) {
                            // one bad entry: skipped, the rest (and the deletes above) are kept
                        }
                    });
                }
            }
            loaded = true;
            if (pendingWipe) {
                PENDING_FORGET.addAll(VOICES.keySet());
                ACCEPTED.clear();
                pendingWipe = false;
            }
            if (!PENDING_FORGET.isEmpty()) {
                for (UUID p : Set.copyOf(PENDING_FORGET)) {
                    ACCEPTED.remove(p);
                    String id = VOICES.remove(p);
                    if (id != null) {
                        PENDING_DELETE.add(id);
                    }
                }
                PENDING_FORGET.clear();
            }
            save();
        } catch (SecureStorage.Unavailable e) {
            FogLurkerMod.LOGGER.warn("The voice clone list cannot be opened right now ({}); trying again later", e.getMessage());
        } catch (IOException | RuntimeException e) {
            // Moved aside, never overwritten: it may name voice copies still at Google that need deleting.
            String kept = Files.exists(file()) ? VoiceConsent.setAside(file()) : "nothing to keep";
            FogLurkerMod.LOGGER.error("The voice clone list is damaged ({}); starting a new one. Voice copies it named may still "
                    + "exist at Google until deleted there.", kept, e);
            loaded = true;
        }
    }

    private static synchronized void save() {
        JsonObject root = new JsonObject();
        JsonObject voices = new JsonObject();
        VOICES.forEach((p, id) -> voices.addProperty(p.toString(), id));
        root.add("voices", voices);
        JsonArray delete = new JsonArray();
        PENDING_DELETE.forEach(delete::add);
        root.add("delete", delete);
        JsonArray accepted = new JsonArray();
        ACCEPTED.forEach(a -> accepted.add(a.toString()));
        root.add("accepted", accepted);
        JsonObject keys = new JsonObject();
        MADE_WITH.forEach((id, fp) -> {
            if (VOICES.containsValue(id) || PENDING_DELETE.contains(id)) {
                keys.addProperty(id, fp);
            }
        });
        root.add("keys", keys);
        JsonObject made = new JsonObject();
        long now = System.currentTimeMillis();
        MADE.forEach((p, times) -> {
            JsonArray t = new JsonArray();
            synchronized (times) {
                times.stream().filter(x -> now - x < DAY).forEach(t::add);
            }
            if (t.size() > 0) {
                made.add(p.toString(), t);
            }
        });
        root.add("made", made);
        try {
            SecureStorage.writeEncrypted(file(), root.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            FogLurkerMod.LOGGER.error("Could not save the voice clone list", e);
        }
    }

    /** "voice_" and letters, digits, - and _ only: nothing that could change the URL it is put in. */
    static boolean isVoiceId(@Nullable String id) {
        return id != null && id.matches("voice_[A-Za-z0-9_-]{1,120}");
    }

    public static boolean enabled() {
        return FogLurkerConfig.COMMON.voiceCloning.get();
    }

    /** A short SHA-256 of the key: tells keys apart without keeping the key. */
    static String fingerprint(String key) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", h[i]));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** How many copies they sent recordings for in the last day. */
    public static int copiesMadeToday(UUID player) {
        ensureLoaded();
        List<Long> times = MADE.get(player);
        if (times == null) {
            return 0;
        }
        long now = System.currentTimeMillis();
        synchronized (times) {
            times.removeIf(t -> now - t >= DAY || t > now + DAY);
            return times.size();
        }
    }

    /** Hours (rounded up) until they may make another copy. */
    private static long hoursUntilNextCopy(UUID player) {
        List<Long> times = MADE.get(player);
        if (times == null) {
            return 0;
        }
        long now = System.currentTimeMillis();
        synchronized (times) {
            long oldest = times.stream().mapToLong(Long::longValue).min().orElse(now - DAY);
            return Math.max(1, (oldest + DAY - now + 3_599_999L) / 3_600_000L);
        }
    }

    /** This player has a voice copy that may be used now. */
    public static boolean has(UUID player) {
        ensureLoaded();
        return enabled() && VOICES.containsKey(player) && VoiceConsent.isOptedIn(player);
    }

    /** They accepted the terms (/fglurk ADVANCED accept-terms). @return false if the list cannot be read right now */
    public static boolean accept(UUID player) {
        ensureLoaded();
        if (!loaded) {
            return false; // saving now would write an empty list over the real one
        }
        if (ACCEPTED.add(player)) {
            save();
        }
        return true;
    }

    public static boolean hasAccepted(UUID player) {
        ensureLoaded();
        return ACCEPTED.contains(player);
    }

    public static boolean isRecording(UUID player) {
        return CAPTURES.containsKey(player);
    }

    /** For /fglurk ADVANCED status: where their voice copy is, in a few words. */
    public static String stateOf(UUID player) {
        ensureLoaded();
        Capture c = CAPTURES.get(player);
        if (c != null) {
            return switch (c.phase) {
                case CONSENT -> "recording: read the consent sentence in voice chat";
                case REFERENCE -> "recording: now talk normally in voice chat";
                case SENDING -> "recordings sent, waiting for Google";
            };
        }
        if (!loaded) {
            return "unknown: the voice copy list cannot be read right now";
        }
        if (!VOICES.containsKey(player)) {
            return "none";
        }
        if (has(player)) {
            return "made and in use";
        }
        return enabled()
                ? "made, but not in use while you are opted out of voice snippets"
                : "made, but not in use while voice cloning is switched off on this server (/fglurk ADVANCED disable deletes it)";
    }

    /** Both recordings were sent and Google has not answered yet. */
    public static boolean isSending(UUID player) {
        Capture c = CAPTURES.get(player);
        return c != null && c.phase == Phase.SENDING;
    }

    // ------------------------------------------------------------------ recording the consent and the voice

    /** Starts listening for their consent sentence. @return null if it started, otherwise why not */
    @Nullable
    public static String start(ServerPlayer p) {
        ensureLoaded();
        if (!enabled()) {
            return "Voice cloning is switched off on this server (config voiceCloning).";
        }
        if (!VoiceConsent.isOptedIn(p.getUUID())) {
            return "Opt in to voice snippets first (/fglurk optin): voice cloning is on top of them.";
        }
        if (!VoiceBridge.isActive() || !VoiceBridge.hasVoiceClient(p.getUUID())) {
            return "Your game needs to be connected to Simple Voice Chat for this.";
        }
        if (ApiKeyStore.get() == null) {
            return "This server has no Gemini API key (/foglurker setgeminiapikey), so no voice can be made.";
        }
        if (!ACCEPTED.contains(p.getUUID())) {
            return "Accept the terms first: /fglurk ADVANCED terms";
        }
        if (VOICES.containsKey(p.getUUID())) {
            return "You already have a voice copy. Disable it first (/fglurk ADVANCED disable) to make a new one.";
        }
        if (copiesMadeToday(p.getUUID()) >= COPIES_PER_DAY) {
            return "You have made " + COPIES_PER_DAY + " voice copies in the last day. Try again in about "
                    + hoursUntilNextCopy(p.getUUID()) + " hour(s).";
        }
        Capture sending = CAPTURES.get(p.getUUID());
        if (sending != null && sending.phase == Phase.SENDING) {
            return "Your recordings are being sent to Google. Wait for the answer first.";
        }
        Capture old = CAPTURES.put(p.getUUID(), new Capture(p.getUUID(), p.level().getServer(), VoiceConsent.playerGeneration(p.getUUID())));
        if (old != null) {
            old.cancelled = true; // (a voice Google makes for it after all is deleted at once)
            synchronized (old) {
                old.wipe();
            }
        }
        return null;
    }

    /** Stops a recording and throws it away. */
    public static boolean cancel(UUID player) {
        Capture c = CAPTURES.remove(player);
        if (c != null) {
            c.cancelled = true;
            synchronized (c) {
                c.wipe();
            }
        }
        return c != null;
    }

    /** Some of their speech, 48 kHz, from the voice chat thread. Only while they are recording for a voice copy. */
    public static void feed(UUID player, short[] pcm) {
        Capture c = CAPTURES.get(player);
        if (c == null || pcm == null) {
            return;
        }
        synchronized (c) {
            if (!VoiceConsent.isOptedIn(player) || VoiceConsent.playerGeneration(player) != c.generation) {
                cancel(player);
                return;
            }
            c.lastPacket = System.currentTimeMillis();
            if (c.phase == Phase.CONSENT) {
                if (c.consentSize + pcm.length > CONSENT_MAX) {
                    return; // (more than any reading of the sentence: the rest is not needed)
                }
                c.consent = grow(c.consent, c.consentSize + pcm.length);
                System.arraycopy(pcm, 0, c.consent, c.consentSize, pcm.length);
                c.consentSize += pcm.length;
            } else if (c.phase == Phase.REFERENCE) {
                int n = Math.min(pcm.length, REFERENCE_MAX - c.referenceSize);
                if (n <= 0) {
                    return;
                }
                c.reference = grow(c.reference, c.referenceSize + n);
                System.arraycopy(pcm, 0, c.reference, c.referenceSize, n);
                c.referenceSize += n;
            }
        }
    }

    private static short[] grow(short[] a, int need) {
        if (need <= a.length) {
            return a;
        }
        short[] b = Arrays.copyOf(a, Math.max(a.length * 2, need));
        Arrays.fill(a, (short) 0);
        return b;
    }

    /**
     * Anyone not opted in to voice snippets (any more) has no voice copy and no accepted terms: this catches opt-outs
     * that happened while the list could not be read, even across a restart, and a damaged consent list.
     */
    private static void sweep() {
        if (!loaded || !VoiceConsent.isReadable()) {
            return; // (not knowing who opted in is not the same as nobody having opted in)
        }
        for (UUID p : Set.copyOf(VOICES.keySet())) {
            if (!VoiceConsent.isOptedIn(p)) {
                forget(p);
            }
        }
        if (ACCEPTED.removeIf(p -> !VoiceConsent.isOptedIn(p))) {
            save();
        }
    }

    /** Every server tick: moves recordings along, and now and then retries deleting voices at Google. */
    public static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        for (Capture c : CAPTURES.values()) {
            synchronized (c) {
                step(c, now);
            }
        }
        if (now >= nextDeleteRetry) {
            nextDeleteRetry = now + 5 * 60_000L;
            ensureLoaded(); // (after a restart, deletes still waiting are retried without anyone having to use it first)
            sweep();
            for (String id : Set.copyOf(PENDING_DELETE)) {
                deleteAtGoogle(id);
            }
        }
    }

    private static void step(Capture c, long now) {
        if (!enabled() && c.phase != Phase.SENDING) {
            cancel(c.owner); // voice cloning was switched off on the server: nothing is sent
            return;
        }
        ServerPlayer p = c.server.getPlayerList().getPlayer(c.owner);
        if (p == null) {
            if (c.phase != Phase.SENDING) {
                cancel(c.owner); // left: nothing half-recorded is kept (once sent, the answer is still awaited)
            }
            return;
        }
        switch (c.phase) {
            case CONSENT -> {
                if (c.consentSize >= CONSENT_MIN && now - c.lastPacket > CONSENT_DONE_GAP) {
                    c.phase = Phase.REFERENCE;
                    c.phaseStarted = now;
                    tell(p, Component.literal("Got it. Now just talk normally in voice chat for about 15 seconds, about anything.")
                            .withStyle(ChatFormatting.GREEN));
                } else if (now - c.phaseStarted > CONSENT_TIMEOUT) {
                    cancel(c.owner);
                    tell(p, Component.literal("Nothing was heard, so nothing was sent. Try again with /fglurk ADVANCED record.")
                            .withStyle(ChatFormatting.GRAY));
                }
            }
            case REFERENCE -> {
                boolean enough = c.referenceSize >= REFERENCE_WANT && now - c.lastPacket > 700;
                boolean timedOut = now - c.phaseStarted > REFERENCE_TIMEOUT;
                if (enough || c.referenceSize >= REFERENCE_MAX || (timedOut && c.referenceSize >= REFERENCE_MIN)) {
                    c.phase = Phase.SENDING;
                    send(c, p);
                } else if (timedOut) {
                    cancel(c.owner);
                    tell(p, Component.literal("Not enough was heard, so nothing was sent. Try again with /fglurk ADVANCED record.")
                            .withStyle(ChatFormatting.GRAY));
                }
            }
            case SENDING -> {
            }
        }
    }

    private static void tell(ServerPlayer p, Component c) {
        p.sendSystemMessage(Component.literal("[Fog Lurker] ").withStyle(ChatFormatting.DARK_GRAY).append(c));
    }

    private static void send(Capture c, ServerPlayer p) {
        String key = ApiKeyStore.get();
        if (key == null || !ApiKeyStore.isPlausible(key)) {
            cancel(c.owner);
            tell(p, Component.literal("This server's Gemini key is not set, so nothing was sent.").withStyle(ChatFormatting.GOLD));
            return;
        }
        tell(p, Component.literal("Sending your recordings to Google...").withStyle(ChatFormatting.GRAY));
        List<Long> times = MADE.computeIfAbsent(c.owner, u -> java.util.Collections.synchronizedList(new ArrayList<>()));
        times.add(System.currentTimeMillis());
        save();
        String madeWith = fingerprint(key);
        byte[] consentWav = wav(AudioFx.trimSilence(Arrays.copyOf(c.consent, c.consentSize), 300));
        byte[] referenceWav = wav(AudioFx.trimSilence(Arrays.copyOf(c.reference, c.referenceSize), 300));
        c.wipe();
        UUID owner = c.owner;
        int generation = c.generation;
        create(key, consentWav, referenceWav).whenComplete((result, err) -> c.server.execute(() -> {
            Arrays.fill(consentWav, (byte) 0);
            Arrays.fill(referenceWav, (byte) 0);
            CAPTURES.remove(owner, c);
            ServerPlayer now = c.server.getPlayerList().getPlayer(owner);
            String id = err == null ? result.id : null;
            if (id != null) {
                MADE_WITH.put(id, madeWith);
            }
            if (id != null && (c.cancelled || !VoiceConsent.isOptedIn(owner) || VoiceConsent.playerGeneration(owner) != generation
                    || !ACCEPTED.contains(owner) || !enabled())) {
                // Turned off (or opted out) while it was being made: it is deleted straight away.
                PENDING_DELETE.add(id);
                save();
                deleteAtGoogle(id);
                if (now != null) {
                    tell(now, Component.literal("Your voice copy was not kept: it was turned off or withdrawn while Google made it, so it is being deleted there."));
                }
                return;
            }
            if (id != null) {
                String before = VOICES.put(owner, id);
                if (before != null && !before.equals(id)) {
                    PENDING_DELETE.add(before); // (kept on the list even if it cannot be deleted right now)
                    deleteAtGoogle(before);
                }
                save();
                if (now != null) {
                    tell(now, Component.literal("Done. It can speak in your voice now. Turn it off any time with /fglurk ADVANCED disable.")
                            .withStyle(ChatFormatting.GREEN));
                }
            } else if (now != null) {
                String why = err != null ? "could not reach Google" : result.error;
                tell(now, Component.literal("Google did not make a voice copy: " + why
                        + ". Nothing was kept. (It needs a paid Gemini key, a quiet room, and the sentence read exactly.)")
                        .withStyle(ChatFormatting.GOLD));
            }
        }));
    }

    // ------------------------------------------------------------------ turning it off

    /** Deletes their voice copy here and at Google. @return whether they had one (or one was being made) */
    public static boolean forget(UUID player) {
        ensureLoaded();
        boolean had = cancel(player);
        SPOKEN.keySet().removeIf(k -> k.startsWith(player + "|"));
        if (!loaded) {
            ACCEPTED.remove(player);
            PENDING_FORGET.add(player); // the list cannot be read right now: deleted (and the terms withdrawn) as soon as it can be
            return true;
        }
        boolean withdrew = ACCEPTED.remove(player);
        String id = VOICES.remove(player);
        if (id != null || withdrew) {
            if (id != null) {
                PENDING_DELETE.add(id);
            }
            save();
        }
        if (id != null) {
            deleteAtGoogle(id);
            return true;
        }
        return had;
    }

    /** Every voice copy goes, here and at Google. */
    public static void forgetEveryone() {
        ensureLoaded();
        Set.copyOf(CAPTURES.keySet()).forEach(VoiceClone::cancel);
        SPOKEN.clear();
        if (!loaded) {
            ACCEPTED.clear();
            MADE.clear();
            pendingWipe = true; // done as soon as the list can be read
            return;
        }
        Set.copyOf(VOICES.keySet()).forEach(VoiceClone::forget);
        ACCEPTED.clear();
        MADE.clear();
        save();
    }

    private static void deleteAtGoogle(String id) {
        String key = ApiKeyStore.get();
        if (key == null || !isVoiceId(id)) {
            return; // retried once a key is set
        }
        PENDING_DELETE.add(id);
        String madeWith = MADE_WITH.get(id);
        if (madeWith != null && !madeWith.equals(fingerprint(key))) {
            // Another key (another Google project) would only answer "not found", and the copy would stay at Google.
            if (WARNED.add(id)) {
                FogLurkerMod.LOGGER.warn("A voice copy waiting to be deleted at Google was made with a different Gemini key than the one "
                        + "set now. Set that key again (/foglurker setgeminiapikey) so it can be deleted; it stays on the list until then.");
            }
            return;
        }
        HttpRequest req;
        try {
            req = HttpRequest.newBuilder(URI.create(apiRoot() + "voices/" + URLEncoder.encode(id, StandardCharsets.UTF_8)))
                    .timeout(Duration.ofSeconds(20))
                    .header("x-goog-api-key", key)
                    .DELETE()
                    .build();
        } catch (IllegalArgumentException e) {
            return;
        }
        HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding()).orTimeout(40, TimeUnit.SECONDS).whenComplete((r, err) -> {
            if (err == null && (r.statusCode() / 100 == 2 || r.statusCode() == 404)) {
                PENDING_DELETE.remove(id);
                MADE_WITH.remove(id);
                WARNED.remove(id);
                save();
            } else if (WARNED.add(id)) {
                FogLurkerMod.LOGGER.warn("Could not delete a voice copy at Google yet ({}); it is retried every 5 minutes",
                        err != null ? err.getClass().getSimpleName() : "HTTP " + r.statusCode());
            }
        });
    }

    /** For the game tests: voices still waiting to be deleted at Google. */
    public static Set<String> pendingDeletes() {
        return Set.copyOf(PENDING_DELETE);
    }

    // ------------------------------------------------------------------ speaking

    /**
     * Says {@code text} out loud from {@code source}, in {@code owner}'s copied voice. Made off the server thread;
     * nothing happens if it cannot be made. @return whether it is on its way
     */
    public static boolean say(Entity source, UUID owner, String text, AudioFx.Style style) {
        String key = ApiKeyStore.get();
        String line = text == null ? "" : text.strip();
        if (!has(owner) || key == null || line.isEmpty() || line.length() > 300) {
            return false;
        }
        String id = VOICES.get(owner); // (read after has(), which loads the list)
        if (id == null || !SPEAKING.add(owner)) {
            return false;
        }
        String cacheKey = owner + "|" + line;
        short[] cached = SPOKEN.get(cacheKey);
        CompletableFuture<short[]> made = cached != null ? CompletableFuture.completedFuture(cached) : synthesize(key, id, line);
        made.whenComplete((pcm, err) -> {
            SPEAKING.remove(owner);
            if (err != null || pcm == null || pcm.length == 0 || !has(owner) || !id.equals(VOICES.get(owner))) {
                return;
            }
            SPOKEN.put(cacheKey, pcm);
            source.level().getServer().execute(() -> {
                // (Checked again here: cloning may have been turned off while the line was on its way.)
                if (!source.isRemoved() && has(owner) && id.equals(VOICES.get(owner))) {
                    VoiceBridge.speakPcm(source, owner, Arrays.copyOf(pcm, pcm.length), style);
                }
            });
        });
        return true;
    }

    // ------------------------------------------------------------------ Google

    record Created(@Nullable String id, @Nullable String error) {
    }

    /** https://generativelanguage.googleapis.com/v1beta/ (or the test server's root). */
    static String apiRoot() {
        String base = GeminiClient.baseUrl();
        return base.endsWith("models/") ? base.substring(0, base.length() - "models/".length()) : base;
    }

    static CompletableFuture<Created> create(String key, byte[] consentWav, byte[] referenceWav) {
        JsonObject audio = new JsonObject();
        JsonObject source = new JsonObject();
        source.addProperty("mime_type", "audio/wav");
        source.addProperty("data", Base64.getEncoder().encodeToString(referenceWav));
        JsonObject consent = new JsonObject();
        consent.addProperty("mime_type", "audio/wav");
        consent.addProperty("data", Base64.getEncoder().encodeToString(consentWav));
        audio.add("source_audio", source);
        audio.add("consent_audio", consent);
        JsonObject voice = new JsonObject();
        voice.addProperty("model", model());
        voice.addProperty("type", "replicated");
        voice.addProperty("display_name", "Fog Lurker voice"); // (no player name or id goes to Google)
        voice.add("replicated", audio);
        JsonObject body = new JsonObject();
        body.addProperty("store", true);
        body.add("voice", voice);
        HttpRequest req = HttpRequest.newBuilder(URI.create(apiRoot() + "voices"))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", key)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        // (The request timeout stops at the headers: the whole answer, body included, gets a bound of its own.)
        return HTTP.sendAsync(req, com.foglurker.chat.GeminiClient.cappedBody(CREATE_REPLY_BYTES))
                .orTimeout(150, TimeUnit.SECONDS).handle((r, err) -> {
            if (err != null) {
                return new Created(null, "could not reach Google");
            }
            try {
                JsonObject root = JsonParser.parseString(r.body()).getAsJsonObject();
                if (r.statusCode() / 100 == 2) {
                    String id = root.has("id") ? root.get("id").getAsString() : null;
                    if (id == null && root.has("name")) {
                        id = root.get("name").getAsString().replaceFirst("^voices/", "");
                    }
                    return isVoiceId(id) ? new Created(id, null) : new Created(null, "Google's answer had no voice in it");
                }
                return new Created(null, googleError(root, r.statusCode(), key));
            } catch (RuntimeException e) {
                return new Created(null, "HTTP " + r.statusCode());
            }
        });
    }

    private static String googleError(JsonObject root, int status, String key) {
        String msg = "HTTP " + status;
        if (root.has("error") && root.get("error").isJsonObject() && root.getAsJsonObject("error").has("message")) {
            msg = root.getAsJsonObject("error").get("message").getAsString();
        }
        msg = msg.replace(key, "***").replaceAll("[\\r\\n]+", " ");
        return msg.length() > 200 ? msg.substring(0, 200) + "..." : msg;
    }

    private static String model() {
        String m = FogLurkerConfig.COMMON.voiceCloneModel.get().trim();
        return m.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,99}") ? m : "gemini-3.8-flash-tts";
    }

    /** The line in their voice, 48 kHz mono (null if it could not be made). */
    public static CompletableFuture<short[]> synthesize(String key, String voiceId, String text) {
        JsonObject annotation = new JsonObject();
        annotation.addProperty("type", "speech_metadata");
        annotation.addProperty("style", "casual, natural, like talking to a friend in a game");
        JsonArray annotations = new JsonArray();
        annotations.add(annotation);
        JsonObject content = new JsonObject();
        content.addProperty("type", "text");
        content.addProperty("text", text);
        content.add("annotations", annotations);
        JsonArray contents = new JsonArray();
        contents.add(content);
        JsonObject turn = new JsonObject();
        turn.addProperty("type", "user_input");
        turn.add("content", contents);
        JsonArray input = new JsonArray();
        input.add(turn);
        JsonObject format = new JsonObject();
        format.addProperty("type", "audio");
        format.addProperty("mime_type", "audio/l16");
        format.addProperty("sample_rate", GOOGLE_RATE);
        JsonObject speaker = new JsonObject();
        speaker.addProperty("voice", voiceId);
        JsonArray speech = new JsonArray();
        speech.add(speaker);
        JsonObject gen = new JsonObject();
        gen.add("speech_config", speech);
        JsonObject body = new JsonObject();
        body.addProperty("model", model());
        body.add("input", input);
        body.add("response_format", format);
        body.add("generation_config", gen);
        HttpRequest req;
        try {
            req = HttpRequest.newBuilder(URI.create(apiRoot() + "interactions"))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", key)
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
        } catch (IllegalArgumentException e) {
            return CompletableFuture.completedFuture(null); // never rethrown: its message can quote the header value (the key)
        }
        return HTTP.sendAsync(req, com.foglurker.chat.GeminiClient.cappedBody(MAX_AUDIO_BYTES * 2))
                .orTimeout(60, TimeUnit.SECONDS).handle((r, err) -> {
            if (err != null || r.statusCode() / 100 != 2) {
                if (err == null) {
                    FogLurkerMod.LOGGER.debug("Voice copy line failed: HTTP {}", r.statusCode());
                }
                return null;
            }
            if (r.body() == null || r.body().length() > MAX_AUDIO_BYTES * 2) {
                return null; // (far more than any spoken line)
            }
            try {
                return parseAudio(r.body());
            } catch (RuntimeException e) {
                return null;
            }
        });
    }

    /** The audio in Google's answer (raw 24 kHz PCM, or a WAV), as 48 kHz samples; null if it is not usable audio. */
    @Nullable
    public static short[] parseAudio(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        String data = null;
        if (root.has("output_audio") && root.getAsJsonObject("output_audio").has("data")) {
            data = root.getAsJsonObject("output_audio").get("data").getAsString();
        }
        if (data == null && root.has("steps")) {
            for (JsonElement step : root.getAsJsonArray("steps")) {
                JsonObject s = step.getAsJsonObject();
                if (!s.has("content") || (s.has("type") && !"model_output".equals(s.get("type").getAsString()))) {
                    continue;
                }
                for (JsonElement c : s.getAsJsonArray("content")) {
                    JsonObject o = c.getAsJsonObject();
                    if (o.has("data") && (!o.has("type") || "audio".equals(o.get("type").getAsString()))) {
                        data = o.get("data").getAsString(); // (the last one)
                    }
                }
            }
        }
        if (data == null) {
            return null;
        }
        if (data.length() > MAX_AUDIO_BYTES / 3 * 4 + 4) {
            return null;
        }
        byte[] bytes = Base64.getDecoder().decode(data);
        int from = 0;
        int rate = GOOGLE_RATE;
        if (bytes.length > 44 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F') {
            ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            int at = 12;
            boolean found = false;
            while (at + 8 <= bytes.length) {
                String id = new String(bytes, at, 4, StandardCharsets.US_ASCII);
                if (id.equals("data")) {
                    from = at + 8; // (its size is not trusted: the rest of the file is the sound)
                    found = true;
                    break;
                }
                long size = b.getInt(at + 4) & 0xFFFFFFFFL;
                if (size > bytes.length - at - 8L) {
                    return null; // a chunk longer than the file: broken
                }
                if (id.equals("fmt ")) {
                    if (size < 16) {
                        return null;
                    }
                    rate = b.getInt(at + 12);
                }
                at += 8 + (int) size + (int) (size & 1); // always moves forward
            }
            if (!found) {
                return null;
            }
        }
        if (rate < 8000 || rate > 96_000) {
            return null;
        }
        int n = (bytes.length - from) / 2;
        short[] pcm = new short[n];
        ByteBuffer.wrap(bytes, from, n * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm);
        return resample(pcm, rate, RATE);
    }

    static short[] resample(short[] in, int from, int to) {
        if (from == to || in.length == 0) {
            return in;
        }
        int n = (int) ((long) in.length * to / from);
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            double pos = (double) i * from / to;
            int a = (int) pos;
            int b = Math.min(a + 1, in.length - 1);
            double f = pos - a;
            out[i] = (short) Math.round(in[a] * (1 - f) + in[b] * f);
        }
        return out;
    }

    /** 48 kHz samples as a 24 kHz mono 16-bit WAV file. */
    static byte[] wav(short[] pcm48) {
        short[] pcm = resample(pcm48, RATE, GOOGLE_RATE);
        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + pcm.length * 2);
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + pcm.length * 2).put("WAVE".getBytes(StandardCharsets.US_ASCII));
        h.put("fmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(GOOGLE_RATE).putInt(GOOGLE_RATE * 2).putShort((short) 2).putShort((short) 16);
        h.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(pcm.length * 2);
        out.writeBytes(h.array());
        ByteBuffer d = ByteBuffer.allocate(pcm.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        d.asShortBuffer().put(pcm);
        out.writeBytes(d.array());
        Arrays.fill(pcm, (short) 0);
        Arrays.fill(d.array(), (byte) 0);
        return out.toByteArray();
    }

    /** Server stopped: recordings in progress are thrown away. */
    public static void onServerStopped() {
        Set.copyOf(CAPTURES.keySet()).forEach(VoiceClone::cancel);
        SPOKEN.clear();
        SPEAKING.clear();
    }

    /** For the game tests: pretends a voice copy was made. */
    public static void setForTests(UUID player, @Nullable String id) {
        ensureLoaded();
        if (id == null) {
            VOICES.remove(player);
        } else {
            VOICES.put(player, id);
        }
    }

    /** For the game tests: says which key made a voice copy. */
    public static void madeWithForTests(String id, String key) {
        MADE_WITH.put(id, fingerprint(key));
    }

    /** For the game tests: takes a voice off the delete list without deleting it. */
    public static void dropPendingForTests(String id) {
        PENDING_DELETE.remove(id);
        MADE_WITH.remove(id);
        WARNED.remove(id);
        save();
    }

    /** For the game tests: one recording step at the given time, as the tick would. */
    public static void stepForTests(UUID player, long nowMillis) {
        Capture c = CAPTURES.get(player);
        if (c != null) {
            synchronized (c) {
                step(c, nowMillis);
            }
        }
    }

    /** For the game tests: starts a recording without voice chat (the samples come from {@link #feed}). */
    public static void startForTests(ServerPlayer p) {
        CAPTURES.put(p.getUUID(), new Capture(p.getUUID(), p.level().getServer(), VoiceConsent.playerGeneration(p.getUUID())));
    }

    /** For the game tests: which step a recording is on (null if none). */
    @Nullable
    public static String phaseForTests(UUID player) {
        Capture c = CAPTURES.get(player);
        return c == null ? null : c.phase.name();
    }
}
