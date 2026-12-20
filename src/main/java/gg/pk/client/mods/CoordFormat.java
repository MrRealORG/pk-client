package gg.pk.client.mods;

import java.util.Locale;

/** Text for the coordinate share hotkey (pure, unit-tested). */
public final class CoordFormat {
    private CoordFormat() {}

    /** "X 120 / Y 64 / Z -340 (Overworld)", block coordinates as the F3 screen shows them. */
    public static String format(double x, double y, double z, String dimensionId) {
        return String.format(Locale.ROOT, "X %d / Y %d / Z %d", (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z))
                + " (" + dimension(dimensionId) + ")";
    }

    /** Plain name for a dimension id such as minecraft:the_nether. */
    public static String dimension(String id) {
        if (id == null || id.isBlank()) return "Unknown";
        return switch (id) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "End";
            default -> {
                String p = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
                p = p.replace('_', ' ').replace('/', ' ').trim();
                yield p.isEmpty() ? "Unknown" : Character.toUpperCase(p.charAt(0)) + p.substring(1);
            }
        };
    }

    /** Chat text is capped at 256 characters by the game; ours is always far shorter, but stay safe. */
    public static String forChat(String s) {
        String t = s.replaceAll("\\p{Cntrl}", "");
        return t.length() > 256 ? t.substring(0, 256) : t;
    }
}
