package gg.pk.client.store;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Keeps unofficial and cheat content out of the in-game content store. Modrinth has no cheat category, so results
 * are checked by slug, title, description and categories against a list of cheat words. Pure Java (unit-tested).
 * Strict on purpose: a false "blocked" only hides one result, a false "allowed" would ship a cheat in PK.
 */
public final class ContentFilter {
    private ContentFilter() {}

    private static final List<String> WORDS = List.of(
            "xray", "x-ray", "x ray", "killaura", "kill aura", "autoclicker", "auto clicker", "auto-clicker", "aimbot",
            "aim bot", "aim assist", "aimassist", "triggerbot", "trigger bot", "reach hack", "esp", "wallhack", "wall hack",
            "hacked client", "hack client", "hacks", "hack", "cheat", "cheats", "cheating", "auto totem", "autototem",
            "auto-totem", "baritone", "meteor client", "meteor-client", "wurst", "aristois", "impact client", "liquidbounce",
            "freecam", "free cam", "player radar", "entity radar", "mob radar", "ore finder", "orefinder", "ore highlighter",
            "anti knockback", "antiknockback", "anti-knockback", "velocity hack", "nofall", "no fall", "fly hack", "flyhack",
            "scaffold", "crystal aura", "crystalaura", "auto crystal", "autocrystal", "auto anchor", "auto clicker",
            "fast place", "fastplace", "no slow", "noslow", "seed cracker", "seedcracker", "duplication", "dupe");
    private static final Pattern WORD_RE;

    static {
        StringBuilder sb = new StringBuilder("(?<![a-z0-9])(?:");
        for (int i = 0; i < WORDS.size(); i++) {
            if (i > 0) sb.append('|');
            sb.append(Pattern.quote(WORDS.get(i)));
        }
        WORD_RE = Pattern.compile(sb.append(")(?![a-z0-9])").toString());
    }

    /** Categories that are fine on Modrinth but not in an in-game store for a fair client. */
    private static final List<String> BLOCKED_CATEGORIES = List.of("cheats", "hacks");

    public static boolean allowed(String slug, String title, String description, List<String> categories) {
        String hay = (n(slug).replace('-', ' ') + " " + n(slug) + " " + n(title) + " " + n(description)).toLowerCase(Locale.ROOT);
        if (WORD_RE.matcher(hay).find()) return false;
        if (categories != null) for (String c : categories) if (c != null && BLOCKED_CATEGORIES.contains(c.toLowerCase(Locale.ROOT))) return false;
        return true;
    }

    private static String n(String s) { return s == null ? "" : s; }
}
