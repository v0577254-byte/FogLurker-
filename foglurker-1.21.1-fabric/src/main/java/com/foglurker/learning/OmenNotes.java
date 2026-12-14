package com.foglurker.learning;

import com.foglurker.util.Ver;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayDeque;

/**
 * What the quieter hauntings remember about one player (saved with their profile): the journal's notes, whether the
 * journal was left for them, the things it took from their chests, and when it last faked a save screen.
 */
public final class OmenNotes {
    /** The journal keeps the newest notes (a written book holds 100 pages; the cover takes one). */
    public static final int MAX_NOTES = 60;
    /** It never holds more than this many of their things at once. */
    public static final int MAX_TAKEN = 3;

    /** The journal's notes, oldest first. */
    public final ArrayDeque<String> notes = new ArrayDeque<>();
    /** Goes up with every new note: a journal written at an older one gets its pages written again. */
    public int rev;
    /** Game time of the last note about where they were (not deaths, sleep or things it took). */
    public long lastNoteAt = Long.MIN_VALUE / 2;
    /** Where that note was made, and what kind of place it was ("HOME", "SURFACE", ...). */
    public boolean hasLast;
    public int lastX;
    public int lastZ;
    public String lastPlace = "";

    /** The journal was left for them (game time), and when it was last seen in their inventory or ender chest. */
    public boolean journalGiven;
    public long journalGivenAt;
    public long journalSeenAt;

    /** Item ids of the things it took from their chests, oldest first, and when it last took one (game time). */
    public final ArrayDeque<String> taken = new ArrayDeque<>();
    public long takenAt = Long.MIN_VALUE / 2;

    /** The guide book "The Fog Lurker" was given to them (once, the first time they play here). */
    public boolean guideGiven;

    /** Game time of the last fake "Saving world..." screen. */
    public long lastFakeSaveAt = Long.MIN_VALUE / 2;

    /** Signs and paranoia (brain/SignsOmens): when each one last happened to them (game time), by name. */
    public final java.util.Map<String, Long> signsAt = new java.util.HashMap<>();
    /** At most this many of its presents for them lie unopened at once. */
    public static final int MAX_PRESENTS = 2;
    /** Where its presents for them lie, and when each was left. */
    public final java.util.List<Present> presents = new java.util.ArrayList<>();
    /** At most this many prophecies wait to come true at once. */
    public static final int MAX_PROPHECIES = 4;
    /** What their Books of Prophecies foretold (a haunting kind), and until when (game time). */
    public final java.util.Map<String, Long> prophecies = new java.util.HashMap<>();

    public record Present(String dim, long pos, long placedAt) {
    }

    /** Santa's list (brain/NaughtyOrNice). */
    public final NiceList nice = new NiceList();

    public void note(String text) {
        notes.addLast(text);
        while (notes.size() > MAX_NOTES) {
            notes.removeFirst();
        }
        rev++;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.put("notes", Ver.stringList(notes));
        t.putInt("rev", rev);
        t.putLong("lastNote", lastNoteAt);
        if (hasLast) {
            t.putInt("lastX", lastX);
            t.putInt("lastZ", lastZ);
            t.putString("lastPlace", lastPlace);
        }
        t.putBoolean("journal", journalGiven);
        t.putLong("journalAt", journalGivenAt);
        t.putLong("journalSeen", journalSeenAt);
        t.put("taken", Ver.stringList(taken));
        t.putLong("takenAt", takenAt);
        t.putLong("fakeSave", lastFakeSaveAt);
        t.putBoolean("guide", guideGiven);
        CompoundTag signs = new CompoundTag();
        signsAt.forEach(signs::putLong);
        t.put("signs", signs);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (Present pr : presents) {
            CompoundTag e = new CompoundTag();
            e.putString("dim", pr.dim());
            e.putLong("pos", pr.pos());
            e.putLong("at", pr.placedAt());
            list.add(e);
        }
        t.put("presents", list);
        CompoundTag foretold = new CompoundTag();
        prophecies.forEach(foretold::putLong);
        t.put("prophecies", foretold);
        t.put("nice", nice.save());
        return t;
    }

    public void load(CompoundTag t) {
        notes.clear();
        for (String s : Ver.strings(t, "notes")) {
            if (!s.isBlank() && s.length() <= 400) {
                notes.addLast(s);
            }
        }
        while (notes.size() > MAX_NOTES) {
            notes.removeFirst();
        }
        rev = Ver.getInt(t, "rev", 0);
        lastNoteAt = Ver.getLong(t, "lastNote", Long.MIN_VALUE / 2);
        lastPlace = Ver.string(t, "lastPlace");
        hasLast = !lastPlace.isEmpty();
        lastX = Ver.getInt(t, "lastX", 0);
        lastZ = Ver.getInt(t, "lastZ", 0);
        journalGiven = Ver.getBool(t, "journal");
        journalGivenAt = Ver.getLong(t, "journalAt", 0L);
        journalSeenAt = Ver.getLong(t, "journalSeen", 0L);
        taken.clear();
        for (String s : Ver.strings(t, "taken")) {
            if (taken.size() < MAX_TAKEN && !s.isBlank()) {
                taken.addLast(s);
            }
        }
        takenAt = Ver.getLong(t, "takenAt", Long.MIN_VALUE / 2);
        lastFakeSaveAt = Ver.getLong(t, "fakeSave", Long.MIN_VALUE / 2);
        guideGiven = Ver.getBool(t, "guide");
        // (Older saves have none of these: they start empty.)
        signsAt.clear();
        CompoundTag signs = Ver.compound(t, "signs");
        for (String k : signs.getAllKeys()) {
            if (signsAt.size() < 16) {
                signsAt.put(k, Ver.getLong(signs, k, 0L));
            }
        }
        presents.clear();
        for (net.minecraft.nbt.Tag e : t.getList("presents", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            if (presents.size() < MAX_PRESENTS && e instanceof CompoundTag c && !Ver.string(c, "dim").isEmpty()) {
                presents.add(new Present(Ver.string(c, "dim"), Ver.getLong(c, "pos", 0L), Ver.getLong(c, "at", 0L)));
            }
        }
        nice.load(Ver.compound(t, "nice"));
        prophecies.clear();
        CompoundTag foretold = Ver.compound(t, "prophecies");
        for (String k : foretold.getAllKeys()) {
            if (prophecies.size() < MAX_PROPHECIES) {
                prophecies.put(k, Ver.getLong(foretold, k, 0L));
            }
        }
    }
}
