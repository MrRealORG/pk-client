package gg.pk.client.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Chat search: every word of the query must appear in the line (any order, any case). Pure Java. */
public final class ChatSearch {
    private ChatSearch() {}

    /** Indexes of matching lines, newest first (lines are given newest first, like the chat keeps them). */
    public static List<Integer> filter(List<String> lines, String query) {
        List<Integer> out = new ArrayList<>();
        String[] words = words(query);
        for (int i = 0; i < lines.size(); i++) if (matches(lines.get(i), words)) out.add(i);
        return out;
    }

    public static boolean matches(String line, String[] words) {
        if (line == null) return false;
        if (words.length == 0) return true;
        String l = line.toLowerCase(Locale.ROOT);
        for (String w : words) if (!l.contains(w)) return false;
        return true;
    }

    public static String[] words(String query) {
        if (query == null || query.isBlank()) return new String[0];
        return query.toLowerCase(Locale.ROOT).trim().split("\\s+");
    }

    /** Start index of the first query word in the line, for highlighting (-1 when none). */
    public static int firstHit(String line, String query) {
        String[] w = words(query);
        if (line == null || w.length == 0) return -1;
        return line.toLowerCase(Locale.ROOT).indexOf(w[0]);
    }
}
