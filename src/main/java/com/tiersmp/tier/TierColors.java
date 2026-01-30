package com.tiersmp.tier;

/**
 * Color gradient for tiers 1–10: green → blue → yellow → orange → red.
 * Uses Minecraft legacy color codes (&amp;a, &amp;b, etc.).
 */
public final class TierColors {

    private TierColors() {}

    /** Legacy color code character used in config/placeholders (TAB, etc.). */
    private static final char AMPERSAND = '&';
    /** Legacy color code used in Adventure serialization. */
    private static final char SECTION = '§';

    /**
     * Returns the color code for a tier (e.g. "&amp;a" for green).
     * Gradient: 1–2 green, 3–4 blue/aqua, 5–6 yellow, 7–8 orange/gold, 9–10 red.
     */
    public static String getTierColorCode(int tier) {
        int t = Math.max(1, Math.min(10, tier));
        switch (t) {
            case 1: return AMPERSAND + "a"; // green
            case 2: return AMPERSAND + "2"; // dark green
            case 3: return AMPERSAND + "b"; // aqua / light blue
            case 4: return AMPERSAND + "3"; // dark aqua
            case 5: return AMPERSAND + "e"; // yellow
            case 6: return AMPERSAND + "e"; // yellow
            case 7: return AMPERSAND + "6"; // gold / orange
            case 8: return AMPERSAND + "6"; // gold / orange
            case 9: return AMPERSAND + "c"; // red
            case 10: return AMPERSAND + "4"; // dark red
            default: return AMPERSAND + "7"; // gray fallback
        }
    }

    /**
     * Same as getTierColorCode but with § (section sign) for use in legacy/Adventure strings.
     */
    public static String getTierColorCodeLegacy(int tier) {
        return getTierColorCode(tier).replace(AMPERSAND, SECTION);
    }

    /**
     * Returns color code + tier number (e.g. "&amp;a1" or "&amp;c9") for use in TAB/placeholders.
     */
    public static String getTierColoredNumber(int tier) {
        return getTierColorCode(tier) + tier;
    }
}
