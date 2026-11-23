package gg.pk.client.mods;

import java.time.LocalTime;
import java.util.Locale;

/** Pure rules for the chat tweaks (timestamps, stacked repeats, name highlight, copy). Wiring is in ChatHudMixin. */
public final class ChatTweaks {
    private ChatTweaks() {}

    /** "[14:32] " in 24-hour time, or "[2:32 PM] ". */
    public static String stamp(LocalTime t, boolean hour24) {
        if (hour24) return String.format(Locale.ROOT, "[%02d:%02d] ", t.getHour(), t.getMinute());
        int h = t.getHour() % 12 == 0 ? 12 : t.getHour() % 12;
        return String.format(Locale.ROOT, "[%d:%02d %s] ", h, t.getMinute(), t.getHour() < 12 ? "AM" : "PM");
    }

    /** " (x3)" for the third time the same line arrives, empty for the first. */
    public static String repeatSuffix(int count) { return count <= 1 ? "" : " (x" + count + ")"; }

    /** True when the line mentions your name as a word of its own (not inside another word). */
    public static boolean mentions(String line, String name) {
        if (line == null || name == null || name.isEmpty()) return false;
        String l = line.toLowerCase(Locale.ROOT), n = name.toLowerCase(Locale.ROOT);
        int from = 0;
        while (true) {
            int i = l.indexOf(n, from);
            if (i < 0) return false;
            boolean before = i == 0 || !isNameChar(l.charAt(i - 1));
            int e = i + n.length();
            boolean after = e >= l.length() || !isNameChar(l.charAt(e));
            if (before && after) return true;
            from = i + 1;
        }
    }

    private static boolean isNameChar(char c) { return Character.isLetterOrDigit(c) || c == '_'; }

    /** What gets copied: the line without its timestamp and without a repeat counter. */
    public static String forCopy(String line) {
        if (line == null) return "";
        String s = line.strip();
        s = s.replaceFirst("^\\[(\\d{1,2}:\\d{2}( [AP]M)?)] ", "");
        s = s.replaceFirst(" \\(x\\d+\\)$", "");
        return s;
    }
}
