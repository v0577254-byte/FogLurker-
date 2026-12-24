package com.foglurker.util;

import java.util.Locale;

/**
 * Whether the seasonal title screen shows (Christmas feature 23). Pure, so the game tests can check it. The setting
 * {@code seasonalMenu}: "on" (always), "off" (never), "december" (only in December, by this computer's own calendar,
 * which is read here and nowhere else, and never sent anywhere).
 */
public final class SeasonalMenuRule {
    public static final String ON = "on";
    public static final String OFF = "off";
    public static final String DECEMBER = "december";

    private SeasonalMenuRule() {
    }

    public static boolean valid(Object o) {
        return o instanceof String s && (ON.equals(norm(s)) || OFF.equals(norm(s)) || DECEMBER.equals(norm(s)));
    }

    /** @param month 1-12 (only read for "december") */
    public static boolean shows(String mode, int month) {
        return switch (norm(mode)) {
            case OFF -> false;
            case DECEMBER -> month == 12;
            default -> true; // ("on", and anything unreadable: the default)
        };
    }

    /** The toggle on the title screen: off when it shows, on when it does not. */
    public static String toggled(String mode, int month) {
        return shows(mode, month) ? OFF : ON;
    }

    private static String norm(String s) {
        return s == null ? ON : s.trim().toLowerCase(Locale.ROOT);
    }
}
