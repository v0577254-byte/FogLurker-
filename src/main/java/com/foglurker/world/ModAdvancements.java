package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;

/**
 * The Fog Lurker's advancements that its own triggers cannot see (data/foglurker/advancements, written by
 * tools/advancements.py): seeing it as itself, getting away from it, sleep paralysis, the red words, a bell or a scare
 * burst driving it off. Each of those has one "impossible" criterion, granted from here.
 */
public final class ModAdvancements {
    public static final String FIRST_SIGHTING = "first_sighting";
    public static final String STILL_BREATHING = "still_breathing";
    public static final String SLEEP_PARALYSIS = "hmm_did_i_do_that";
    public static final String WORDS = "can_you_see_me";
    public static final String BELL = "for_whom_the_bell_tolls";
    public static final String BEGONE = "begone";
    // The Christmas update's secret ones (hidden until earned).
    public static final String DIVINE_INTERVENTION = "divine_intervention";
    public static final String MIRACLE = "a_christmas_miracle";
    public static final String ABANDONED = "god_has_abandoned_us";
    public static final String AGAINST_ALL_ODDS = "against_all_odds";
    public static final String SILENT_NIGHT = "silent_night";
    public static final String HE_WAS_WATCHING = "he_was_watching";

    private ModAdvancements() {
    }

    /** Grants it (if it is not done yet). Never throws: an advancement missing from a data pack is just skipped. */
    public static void award(ServerPlayer p, String name) {
        if (p == null || p instanceof FakePlayer || p.server == null) {
            return;
        }
        Advancement adv = p.server.getAdvancements().getAdvancement(FogLurkerMod.id(name));
        if (adv == null) {
            return;
        }
        AdvancementProgress progress = p.getAdvancements().getOrStartProgress(adv);
        if (progress.isDone()) {
            return;
        }
        for (String criterion : progress.getRemainingCriteria()) {
            p.getAdvancements().award(adv, criterion);
        }
    }

    /** Whether it is loaded and hidden until earned (game tests). @return null if it is not loaded */
    public static Boolean hidden(net.minecraft.server.MinecraftServer server, String name) {
        Advancement adv = server.getAdvancements().getAdvancement(FogLurkerMod.id(name));
        return adv == null || adv.getDisplay() == null ? null : adv.getDisplay().isHidden();
    }

    /** Whether they have it (game tests, debug). */
    public static boolean has(ServerPlayer p, String name) {
        Advancement adv = p.server.getAdvancements().getAdvancement(FogLurkerMod.id(name));
        return adv != null && p.getAdvancements().getOrStartProgress(adv).isDone();
    }
}
