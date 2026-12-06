package gg.pk.client.tablist;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Tab list tweaks: numeric ping text and colour, sorting. Pure Java (unit-tested). */
public final class TabTweaks {
    private TabTweaks() {}

    /** "42" for a known ping, "?" while the server has not told us yet (0 or less). */
    public static String pingText(int ms) {
        if (ms <= 0) return "?";
        return ms > 9999 ? "9999+" : Integer.toString(ms);
    }

    /** Green under 80 ms, yellow under 150, orange under 300, red above; grey when unknown. */
    public static int pingColor(int ms) {
        if (ms <= 0) return 0xFF9A9BA4;
        if (ms < 80) return 0xFF51CF66;
        if (ms < 150) return 0xFFE8D14A;
        if (ms < 300) return 0xFFFF8A2A;
        return 0xFFF2333F;
    }

    /** Sorts in place: "name" (A-Z, case-insensitive), "ping" (lowest first, unknown last), else unchanged. */
    public static <T> void sort(List<T> list, String mode, Function<T, String> name, ToIntFunction<T> ping) {
        if ("name".equals(mode)) {
            list.sort(Comparator.comparing(t -> safe(name.apply(t))));
        } else if ("ping".equals(mode)) {
            list.sort(Comparator.<T>comparingInt(t -> { int p = ping.applyAsInt(t); return p <= 0 ? Integer.MAX_VALUE : p; })
                    .thenComparing(t -> safe(name.apply(t))));
        }
    }

    private static String safe(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT); }
}
