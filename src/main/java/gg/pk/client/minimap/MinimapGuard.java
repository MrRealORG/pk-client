package gg.pk.client.minimap;

import java.util.List;

/**
 * Server "please no mini-map" signals. Servers that dislike mini-maps send well-known hidden codes in a chat or
 * join message (made for Xaero's Minimap and JourneyMap); PK's mini-map turns itself off for the rest of that
 * server visit when it sees any of them. PK's map never has a cave mode or an entity radar anyway, so it is
 * stricter than needed: any recognised code disables the whole map. Pure Java (unit-tested).
 */
public final class MinimapGuard {
    private MinimapGuard() {}

    private static final List<String> CODES = List.of(
            "\u00a7n\u00a7o\u00a7m\u00a7i\u00a7n\u00a7i\u00a7m\u00a7a\u00a7p",          // Xaero: no minimap
            "\u00a7f\u00a7a\u00a7i\u00a7r\u00a7x\u00a7a\u00a7e\u00a7r\u00a7o",          // Xaero: fair-play
            "\u00a73 \u00a76 \u00a73 \u00a76 \u00a73 \u00a76 \u00a7e",                  // JourneyMap: no radar
            "\u00a73 \u00a76 \u00a73 \u00a76 \u00a73 \u00a76 \u00a7d",                  // JourneyMap: no caves
            "\u00a73\u00a76\u00a73\u00a76\u00a73\u00a76\u00a7e",
            "\u00a73\u00a76\u00a73\u00a76\u00a73\u00a76\u00a7d");

    /** True when a message carries a known disable code. */
    public static boolean isDisableSignal(String raw) {
        if (raw == null || raw.indexOf('\u00a7') < 0) return false;
        for (String c : CODES) if (raw.contains(c)) return true;
        return false;
    }

    /** Plain words for the menu and the toast. */
    public static final String NOTE = "Off on this server: it asked for no mini-maps.";
}
