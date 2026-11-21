package gg.pk.client.util;

import java.util.Locale;

/** Simple, forgiving matching for the PK Menu search box. */
public final class Search {
    private Search() {}

    /** True when every word of the query appears in the text (case-insensitive) or as a prefix of a word. */
    public static boolean matches(String query, String... haystack) {
        if (query == null) return true;
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return true;
        StringBuilder sb = new StringBuilder();
        for (String h : haystack) if (h != null) sb.append(' ').append(h.toLowerCase(Locale.ROOT));
        String text = sb.toString();
        for (String word : q.split("\\s+")) {
            if (!text.contains(word)) return false;
        }
        return true;
    }
}
