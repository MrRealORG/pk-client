package gg.pk.legacy.mods;

import java.util.Locale;

/**
 * Auto GG rules (pure, unit-tested): when a server announces the end of a game, say one normal chat line, at most
 * once every 15 s, never a command. Same behaviour as the 1.21 client.
 */
public final class AutoGG {
    public static final long COOLDOWN_MS = 15000;
    private static final String[] TRIGGERS = {
            "winner:", "1st killer", "won the game", "you won", "victory!", "game over!", "#1 victory royale",
            "1st place", "the game has ended", "match complete", "you died! want to play again"
    };
    private static long last;

    private AutoGG() {}

    public static boolean isGameEnd(String line) {
        if (line == null) return false;
        String l = line.toLowerCase(Locale.ROOT);
        for (String t : TRIGGERS) if (l.contains(t)) return true;
        return false;
    }

    public static boolean ready(long now, long lastSent) { return now - lastSent >= COOLDOWN_MS; }

    /** The chat line to send, or null when nothing should be sent now. */
    public static String check(String line, String text, long now) {
        if (!isGameEnd(line) || !ready(now, last)) return null;
        last = now;
        return message(text);
    }

    /** Sanitised message: never a command, never empty, ≤ 100 chars. */
    public static String message(String text) {
        if (text == null || text.trim().isEmpty() || text.trim().startsWith("/")) return "gg";
        String t = text.trim();
        return t.length() > 100 ? t.substring(0, 100) : t;
    }
}
