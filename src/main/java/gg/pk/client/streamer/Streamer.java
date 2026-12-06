package gg.pk.client.streamer;

import java.util.Locale;

/**
 * Streamer mode rules: hide your name, the server address and (optionally) coordinates on screen. Pure Java;
 * the game side replaces text in chat, the tab list, your nametag and the PK HUD. Only what is drawn changes:
 * nothing is sent to the server.
 */
public final class Streamer {
    private Streamer() {}

    public static final String HIDDEN_SERVER = "Hidden server";
    public static final String HIDDEN_COORDS = "hidden";

    /** Alias shown instead of your name: printable, 1..16 chars, "You" when empty. */
    public static String cleanAlias(String a) {
        if (a == null) return "You";
        String s = a.replaceAll("\u00a7.?", "").replaceAll("[\\p{Cntrl}]", "").trim();
        if (s.length() > 16) s = s.substring(0, 16).trim();
        return s.isEmpty() ? "You" : s;
    }

    /** Replaces every whole-word, case-insensitive {@code name} in {@code text} by {@code alias}. */
    public static String replaceName(String text, String name, String alias) {
        if (text == null || name == null || name.length() < 2 || alias == null) return text;
        String lower = text.toLowerCase(Locale.ROOT), n = name.toLowerCase(Locale.ROOT);
        int i = lower.indexOf(n);
        if (i < 0) return text;
        StringBuilder sb = new StringBuilder(text.length());
        int from = 0;
        while (i >= 0) {
            int e = i + n.length();
            boolean before = i == 0 || !nameChar(lower.charAt(i - 1));
            boolean after = e >= lower.length() || !nameChar(lower.charAt(e));
            if (before && after) {
                sb.append(text, from, i).append(alias);
                from = e;
                i = lower.indexOf(n, e);
            } else {
                i = lower.indexOf(n, i + 1);
            }
        }
        return sb.append(text.substring(from)).toString();
    }

    public static boolean containsName(String text, String name) {
        if (text == null || name == null || name.length() < 2) return false;
        return !replaceName(text, name, "\u0000").equals(text);
    }

    private static boolean nameChar(char c) { return Character.isLetterOrDigit(c) || c == '_'; }

    /** Debug screen (F3) lines that give your position away. */
    public static boolean isPositionLine(String line) {
        if (line == null) return false;
        String l = line.startsWith("\u00a7") && line.length() > 2 ? line.substring(2) : line;
        return l.startsWith("XYZ:") || l.startsWith("Block:") || l.startsWith("Chunk:") || l.startsWith("Chunk-relative:")
                || l.startsWith("Facing:") || l.startsWith("Targeted Block:") || l.startsWith("Targeted Fluid:")
                || l.startsWith("Looking at") || l.startsWith("Biome:") || l.startsWith("Server Light:")
                || l.startsWith("Client Light:") || l.startsWith("SH ") || l.startsWith("CH ") || l.startsWith("Multinoise");
    }
}
