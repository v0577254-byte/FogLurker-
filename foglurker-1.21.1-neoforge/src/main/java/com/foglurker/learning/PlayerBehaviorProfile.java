package com.foglurker.learning;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything the creature has learned about how one player behaves. Values are exponential moving
 * averages so the profile slowly follows the player's habits as they change.
 */
public final class PlayerBehaviorProfile {
    public static final int MAX_CHAT_SAMPLES = 40;
    private static final int MAX_ITEMS = 12;

    public String lastKnownName = "";

    /** Fraction of moving time spent sprinting. */
    public float sprintRatio = 0.45F;
    /** Jumps per second while moving (bunny hoppers score high). */
    public float jumpRate = 0.15F;
    /** Crouch toggles per second while standing near another player ("crouch spam" greeting). */
    public float crouchSpamRate = 0.2F;
    /** Average head-turn speed (degrees per tick) while standing still. */
    public float lookJitter = 3.0F;
    /** Arm swings per second while not doing anything in particular. */
    public float idleSwingRate = 0.05F;
    /** Distance this player usually keeps from friends when hanging out. */
    public float friendDistance = 3.5F;
    /** Total samples folded in, used to judge how much we really know. */
    public int windows;

    /** Held item id -> decayed score. */
    public final Map<String, Float> heldItems = new HashMap<>();
    public final Deque<String> chatSamples = new ArrayDeque<>();
    /** How they greet people, in their own words ("yooo", "wassup {t}"): {t} is whoever they greeted. */
    public final Deque<String> greetings = new ArrayDeque<>();
    /** How they answered things: what someone said to them, and what they said back (names as {t}). */
    public final Deque<String[]> replyPairs = new ArrayDeque<>();
    public static final int MAX_GREETINGS = 12;
    public static final int MAX_REPLY_PAIRS = 40;

    /** The player's dog (tamed wolf) as last seen. */
    public UUID dogUuid;
    public String dogName;
    public int dogCollar = -1;
    public float dogSitRatio = 0.3F;

    /** Where this player lives: their bed, or wherever they open chests the most. */
    public boolean homeKnown;
    public int homeX;
    public int homeY;
    public int homeZ;
    public String homeDim = "";
    /** The home is where they really sleep (false: worked out from the chests they open). */
    public boolean homeFromBed;

    /** Times this player got away from an attack (water, soul fire, a bell) since it last landed a hit. */
    public int escapes;
    /** The player asked it not to learn from their chat (/fglurk chatlearning off). */
    public boolean chatLearningOff;
    private int homeHits;
    private int awayHits;
    /** Game time of the last book it left for them (saved, so the 4-minute limit survives a restart). */
    public long lastBookAt = Long.MIN_VALUE / 2;
    /** Game time the remembered dog was last seen with them (a dog unseen for a whole day may be gone). */
    public long dogSeenAt;
    /** When they were last seen playing (System.currentTimeMillis), 0 if not known (older saves). */
    public long lastSeenMillis;
    /** Has had sleep paralysis: from then on a faint picture of the creature shows whenever they sleep. */
    public boolean sleepParalysisSeen;
    /** /foglurker force sleep-paralysis: the next time they sleep it happens for sure. */
    public boolean sleepParalysisForced;
    /** Has looked straight at the creature in its own pale shape (not one of its disguises). */
    public boolean sawRealShape;
    /** World time (day time) they are counted from for "days passed", Long.MIN_VALUE until first needed. */
    public long firstDayTime = Long.MIN_VALUE;
    /** Storage blocks they opened themselves (newest last, at most 16): the only places a book is left. */
    public final java.util.ArrayDeque<Long> openedContainers = new java.util.ArrayDeque<>();

    /** The kinds of haunting it used on them lately (newest last, at most {@link #SCARE_HISTORY}): no names, no places. */
    public final java.util.ArrayDeque<String> recentScares = new java.util.ArrayDeque<>();
    public static final int SCARE_HISTORY = 6;

    public void noteScare(String kind) {
        recentScares.addLast(kind);
        while (recentScares.size() > SCARE_HISTORY) {
            recentScares.removeFirst();
        }
    }

    /** 0 if not used lately, 1 if among the last two, 2 if earlier in the history. */
    public int scareRecency(String kind) {
        int i = 0;
        int last = -1; // (the newest match decides)
        for (String k : recentScares) {
            if (k.equals(kind)) {
                last = i;
            }
            i++;
        }
        return last < 0 ? 0 : recentScares.size() - last <= 2 ? 1 : 2;
    }

    /** The journal, the things it took, the fake save screen (2.3.0). */
    public final OmenNotes omens = new OmenNotes();

    public void openedContainer(net.minecraft.core.BlockPos pos) {
        long key = pos.asLong();
        openedContainers.remove(key);
        openedContainers.addLast(key);
        while (openedContainers.size() > 16) {
            openedContainers.removeFirst();
        }
    }

    /** Seen in the last 30 days: someone a fake "friend" line can name. (Not known, from an old save: not until they are back.) */
    public boolean recentlySeen(long nowMillis) {
        return lastSeenMillis != 0 && nowMillis - lastSeenMillis < 30L * 24 * 60 * 60 * 1000;
    }

    public net.minecraft.core.BlockPos home() {
        return new net.minecraft.core.BlockPos(homeX, homeY, homeZ);
    }

    public boolean isNearHome(String dimension, net.minecraft.core.BlockPos pos, int range) {
        return homeKnown && homeDim.equals(dimension) && home().closerThan(pos, range);
    }

    /** A bed is a strong signal: this is home. */
    public void sleptAt(String dimension, net.minecraft.core.BlockPos pos) {
        setHome(dimension, pos);
        homeFromBed = true;
        homeHits += 10;
        awayHits = 0;
    }

    /** Opening containers is a weaker signal; home moves when most of it happens somewhere else. */
    public void usedContainerAt(String dimension, net.minecraft.core.BlockPos pos) {
        if (!homeKnown) {
            setHome(dimension, pos);
            homeFromBed = false;
            homeHits = 1;
        } else if (isNearHome(dimension, pos, 32)) {
            homeHits++;
        } else if (++awayHits > homeHits) {
            setHome(dimension, pos);
            homeFromBed = false;
            homeHits = 1;
            awayHits = 0;
        }
    }

    private void setHome(String dimension, net.minecraft.core.BlockPos pos) {
        homeKnown = true;
        homeDim = dimension;
        homeX = pos.getX();
        homeY = pos.getY();
        homeZ = pos.getZ();
    }

    public void addChat(String msg) {
        if (msg == null || chatLearningOff) {
            return;
        }
        String m = msg.strip();
        if (m.isEmpty() || m.length() > 200) {
            return;
        }
        chatSamples.addLast(m);
        while (chatSamples.size() > MAX_CHAT_SAMPLES) {
            chatSamples.removeFirst();
        }
    }

    public void addGreeting(String greeting) {
        if (chatLearningOff || greeting == null || greeting.isBlank() || greeting.length() > 60) {
            return;
        }
        greetings.remove(greeting); // (most recent last, no repeats)
        greetings.addLast(greeting);
        while (greetings.size() > MAX_GREETINGS) {
            greetings.removeFirst();
        }
    }

    /** @param saidBy who said {@code said} (their UUID): it is forgotten when they opt out of chat learning */
    public void addReplyPair(String said, String answer, String saidBy) {
        if (chatLearningOff || said == null || answer == null || saidBy == null || said.isBlank() || answer.isBlank()
                || saidBy.isBlank() || said.length() > 120 || answer.length() > 100) {
            return;
        }
        replyPairs.removeIf(p -> p[0].equalsIgnoreCase(said)); // a newer answer to the same thing replaces the old
        replyPairs.addLast(new String[]{said, answer, saidBy});
        while (replyPairs.size() > MAX_REPLY_PAIRS) {
            replyPairs.removeFirst();
        }
    }

    /** Everything learned from what they typed (opting out, or the server not keeping chat). */
    public void forgetChat() {
        chatSamples.clear();
        greetings.clear();
        replyPairs.clear();
        replyDelayTicks = -1; // (how fast they answer is learned from their chat too)
    }

    // ------------------------------------------------------------------ adaptive personality (see brain/Adaptation)

    /** How long they usually take to answer someone in chat, in ticks (-1: not known). Only learned from chat it may learn. */
    public float replyDelayTicks = -1;

    public void noteReplyDelay(long ticks) {
        float d = Math.max(0, Math.min(1200, ticks));
        replyDelayTicks = replyDelayTicks < 0 ? d : replyDelayTicks * 0.8F + d * 0.2F;
    }

    /** How they got away, by kind ("WATER", "WARD", "BELL"): how many times. */
    public final Map<String, Integer> escapeKinds = new HashMap<>();
    /** Where they got away (or hid) more than once: {x, y, z, times}, at most {@link #MAX_HIDEOUTS}. */
    public final java.util.List<int[]> hideouts = new java.util.ArrayList<>();
    public String hideoutDim = "";
    public static final int MAX_HIDEOUTS = 6;
    /** At night, how often they were seen out (away from home, under the sky) in each sixth of the night. */
    public final int[] nightOut = new int[6];

    public void noteEscapeKind(String kind) {
        escapeKinds.merge(kind, 1, (a, b) -> Math.min(50, a + b));
    }

    public int escapeCount(String kind) {
        return escapeKinds.getOrDefault(kind, 0);
    }

    /** A place they got away: counted with any hideout within 6 blocks, or remembered as a new one. */
    public void noteHideout(String dimension, net.minecraft.core.BlockPos pos) {
        if (!dimension.equals(hideoutDim)) {
            hideouts.clear(); // (one dimension's hiding places at a time: the newest)
            hideoutDim = dimension;
        }
        for (int[] h : hideouts) {
            if (pos.distSqr(new net.minecraft.core.BlockPos(h[0], h[1], h[2])) <= 36) {
                h[3] = Math.min(100, h[3] + 1);
                return;
            }
        }
        if (hideouts.size() >= MAX_HIDEOUTS) {
            hideouts.sort((a, b) -> Integer.compare(a[3], b[3]));
            hideouts.remove(0); // the least used goes
        }
        hideouts.add(new int[]{pos.getX(), pos.getY(), pos.getZ(), 1});
    }

    /** How many times they got away within {@code range} blocks of {@code pos} (0: not a known hideout). */
    public int hideoutUses(String dimension, net.minecraft.core.BlockPos pos, int range) {
        if (!dimension.equals(hideoutDim)) {
            return 0;
        }
        int best = 0;
        for (int[] h : hideouts) {
            if (pos.distSqr(new net.minecraft.core.BlockPos(h[0], h[1], h[2])) <= (double) range * range) {
                best = Math.max(best, h[3]);
            }
        }
        return best;
    }

    public void noteNightOut(int sixth) {
        if (sixth >= 0 && sixth < nightOut.length) {
            nightOut[sixth] = Math.min(10000, nightOut[sixth] + 1);
        }
    }

    public void bumpHeldItem(String itemId, float weight) {
        heldItems.replaceAll((k, v) -> v * 0.995F);
        heldItems.merge(itemId, weight, Float::sum);
        if (heldItems.size() > MAX_ITEMS) {
            String weakest = null;
            float min = Float.MAX_VALUE;
            for (Map.Entry<String, Float> e : heldItems.entrySet()) {
                if (!e.getKey().equals(itemId) && e.getValue() < min) { // never the one just used
                    min = e.getValue();
                    weakest = e.getKey();
                }
            }
            heldItems.remove(weakest);
        }
    }

    public String favoriteItem() {
        String best = null;
        float max = 0;
        for (Map.Entry<String, Float> e : heldItems.entrySet()) {
            if (e.getValue() > max) {
                max = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    public List<String> recentChat(int max) {
        List<String> all = new ArrayList<>(chatSamples);
        return all.subList(Math.max(0, all.size() - max), all.size());
    }

    public boolean likesCrouchSpam() {
        return crouchSpamRate > 0.35F;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("name", lastKnownName);
        t.putFloat("sprint", sprintRatio);
        t.putFloat("jump", jumpRate);
        t.putFloat("crouchSpam", crouchSpamRate);
        t.putFloat("look", lookJitter);
        t.putFloat("swing", idleSwingRate);
        t.putFloat("friendDist", friendDistance);
        t.putInt("windows", windows);
        CompoundTag items = new CompoundTag();
        heldItems.forEach(items::putFloat);
        t.put("items", items);
        ListTag chat = new ListTag();
        for (String s : chatSamples) {
            chat.add(StringTag.valueOf(s));
        }
        t.put("chat", chat);
        ListTag greet = new ListTag();
        greetings.forEach(g -> greet.add(StringTag.valueOf(g)));
        t.put("greet", greet);
        ListTag pairs = new ListTag();
        for (String[] p : replyPairs) {
            CompoundTag pair = new CompoundTag();
            pair.putString("said", p[0]);
            pair.putString("answer", p[1]);
            pair.putString("by", p[2]);
            pairs.add(pair);
        }
        t.put("pairs", pairs);
        if (dogUuid != null) {
            t.putUUID("dog", dogUuid);
        }
        if (dogName != null) {
            t.putString("dogName", dogName);
        }
        t.putInt("dogCollar", dogCollar);
        t.putFloat("dogSit", dogSitRatio);
        t.putLong("dogSeen", dogSeenAt);
        t.putInt("escapes", escapes);
        t.putLong("lastBook", lastBookAt);
        t.putLong("lastSeen", lastSeenMillis);
        t.putBoolean("spSeen", sleepParalysisSeen);
        t.putBoolean("spForced", sleepParalysisForced);
        t.putBoolean("sawReal", sawRealShape);
        t.putLong("firstDay", firstDayTime);
        t.putLongArray("opened", openedContainers.stream().mapToLong(Long::longValue).toArray());
        t.putString("recentScares", String.join(",", recentScares));
        t.putBoolean("noChatLearn", chatLearningOff);
        t.putFloat("replyDelay", replyDelayTicks);
        CompoundTag kinds = new CompoundTag();
        escapeKinds.forEach(kinds::putInt);
        t.put("escapeKinds", kinds);
        net.minecraft.nbt.ListTag hides = new net.minecraft.nbt.ListTag();
        for (int[] h : hideouts) {
            hides.add(new net.minecraft.nbt.IntArrayTag(h.clone()));
        }
        t.put("hideouts", hides);
        t.putString("hideoutDim", hideoutDim);
        t.putIntArray("nightOut", nightOut.clone());
        t.put("omens", omens.save());
        if (homeKnown) {
            t.putIntArray("home", new int[]{homeX, homeY, homeZ, homeHits, awayHits});
            t.putString("homeDim", homeDim);
            t.putBoolean("homeBed", homeFromBed);
        }
        return t;
    }

    /** A damaged value (NaN, infinite) would stick forever through the averaging: back to the default instead. */
    private void sanitize() {
        PlayerBehaviorProfile d = new PlayerBehaviorProfile();
        sprintRatio = Float.isFinite(sprintRatio) ? sprintRatio : d.sprintRatio;
        jumpRate = Float.isFinite(jumpRate) ? jumpRate : d.jumpRate;
        crouchSpamRate = Float.isFinite(crouchSpamRate) ? crouchSpamRate : d.crouchSpamRate;
        lookJitter = Float.isFinite(lookJitter) ? lookJitter : d.lookJitter;
        idleSwingRate = Float.isFinite(idleSwingRate) ? idleSwingRate : d.idleSwingRate;
        friendDistance = Float.isFinite(friendDistance) ? friendDistance : d.friendDistance;
        dogSitRatio = Float.isFinite(dogSitRatio) ? dogSitRatio : d.dogSitRatio;
    }

    public static PlayerBehaviorProfile load(CompoundTag t) {
        PlayerBehaviorProfile p = new PlayerBehaviorProfile();
        p.lastKnownName = com.foglurker.util.Nbt.getStringOr(t, "name", "");
        p.sprintRatio = t.contains("sprint") ? com.foglurker.util.Nbt.getFloatOr(t, "sprint", 0F) : p.sprintRatio;
        p.jumpRate = t.contains("jump") ? com.foglurker.util.Nbt.getFloatOr(t, "jump", 0F) : p.jumpRate;
        p.crouchSpamRate = t.contains("crouchSpam") ? com.foglurker.util.Nbt.getFloatOr(t, "crouchSpam", 0F) : p.crouchSpamRate;
        p.lookJitter = t.contains("look") ? com.foglurker.util.Nbt.getFloatOr(t, "look", 0F) : p.lookJitter;
        p.idleSwingRate = t.contains("swing") ? com.foglurker.util.Nbt.getFloatOr(t, "swing", 0F) : p.idleSwingRate;
        p.friendDistance = t.contains("friendDist") ? com.foglurker.util.Nbt.getFloatOr(t, "friendDist", 0F) : 3.5F;
        p.windows = com.foglurker.util.Nbt.getIntOr(t, "windows", 0);
        CompoundTag items = com.foglurker.util.Nbt.getCompoundOrEmpty(t, "items");
        for (String k : items.getAllKeys()) {
            p.heldItems.put(k, com.foglurker.util.Nbt.getFloatOr(items, k, 0F));
        }
        ListTag chat = com.foglurker.util.Nbt.getListOrEmpty(t, "chat");
        for (int i = 0; i < chat.size(); i++) {
            String line = com.foglurker.util.Nbt.getStringOr(chat, i, "").strip();
            if (!line.isEmpty() && line.length() <= 200) { // the same rules as addChat, for a hand-edited file
                p.chatSamples.addLast(line);
            }
        }
        while (p.chatSamples.size() > MAX_CHAT_SAMPLES) {
            p.chatSamples.removeFirst();
        }
        ListTag greet = t.getList("greet", Tag.TAG_STRING);
        for (int i = 0; i < greet.size(); i++) {
            p.addGreeting(greet.getString(i).strip());
        }
        ListTag pairs = t.getList("pairs", Tag.TAG_COMPOUND);
        for (int i = 0; i < pairs.size(); i++) {
            CompoundTag pair = pairs.getCompound(i);
            // (Older saves did not say who said it: those pairs are dropped, so an opt-out can always find them.)
            p.addReplyPair(pair.getString("said").strip(), pair.getString("answer").strip(), pair.getString("by").strip());
        }
        p.heldItems.values().removeIf(v -> !Float.isFinite(v));
        while (p.heldItems.size() > MAX_ITEMS) {
            p.heldItems.remove(p.heldItems.keySet().iterator().next());
        }
        p.lastSeenMillis = com.foglurker.util.Nbt.getLongOr(t, "lastSeen", 0L);
        p.sleepParalysisSeen = com.foglurker.util.Nbt.getBooleanOr(t, "spSeen", false);
        p.sleepParalysisForced = com.foglurker.util.Nbt.getBooleanOr(t, "spForced", false);
        p.sawRealShape = t.getBoolean("sawReal");
        p.firstDayTime = t.contains("firstDay") ? t.getLong("firstDay") : Long.MIN_VALUE;
        for (String k : t.getString("recentScares").split(",")) { // (older saves: none)
            if (!k.isBlank()) {
                p.noteScare(k.strip());
            }
        }
        long[] opened = t.getLongArray("opened");
        for (int i = Math.max(0, opened.length - 16); i < opened.length; i++) {
            p.openedContainers.addLast(opened[i]);
        }
        p.sanitize();
        if (t.hasUUID("dog")) {
            p.dogUuid = t.getUUID("dog");
        }
        if (t.contains("dogName")) {
            p.dogName = com.foglurker.util.Nbt.getStringOr(t, "dogName", "");
        }
        p.dogCollar = t.contains("dogCollar") ? com.foglurker.util.Nbt.getIntOr(t, "dogCollar", 0) : -1;
        p.dogSitRatio = t.contains("dogSit") ? com.foglurker.util.Nbt.getFloatOr(t, "dogSit", 0F) : 0.3F;
        p.dogSeenAt = com.foglurker.util.Nbt.getLongOr(t, "dogSeen", 0L);
        p.escapes = com.foglurker.util.Nbt.getIntOr(t, "escapes", 0);
        if (t.contains("lastBook")) {
            p.lastBookAt = com.foglurker.util.Nbt.getLongOr(t, "lastBook", 0L);
        }
        p.chatLearningOff = com.foglurker.util.Nbt.getBooleanOr(t, "noChatLearn", false);
        // (Older saves have none of these: nothing learned yet.)
        p.replyDelayTicks = t.contains("replyDelay") && Float.isFinite(t.getFloat("replyDelay")) ? t.getFloat("replyDelay") : -1;
        CompoundTag kinds = t.getCompound("escapeKinds");
        for (String k : kinds.getAllKeys()) {
            p.escapeKinds.put(k, Math.max(0, Math.min(50, kinds.getInt(k))));
        }
        for (net.minecraft.nbt.Tag h : t.getList("hideouts", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            int[] a = ((net.minecraft.nbt.IntArrayTag) h).getAsIntArray();
            if (a.length == 4 && p.hideouts.size() < MAX_HIDEOUTS) {
                p.hideouts.add(a.clone());
            }
        }
        p.hideoutDim = t.getString("hideoutDim");
        int[] night = t.getIntArray("nightOut");
        for (int i = 0; i < Math.min(night.length, p.nightOut.length); i++) {
            p.nightOut[i] = Math.max(0, night[i]);
        }
        p.omens.load(com.foglurker.util.Ver.compound(t, "omens"));
        int[] home = t.getIntArray("home");
        if (home.length == 5) {
            p.homeKnown = true;
            p.homeX = home[0];
            p.homeY = home[1];
            p.homeZ = home[2];
            p.homeHits = home[3];
            p.awayHits = home[4];
            p.homeDim = com.foglurker.util.Nbt.getStringOr(t, "homeDim", "");
            p.homeFromBed = com.foglurker.util.Nbt.getBooleanOr(t, "homeBed", false); // (older saves: not known, so it never claims a bed)
        }
        return p;
    }
}
