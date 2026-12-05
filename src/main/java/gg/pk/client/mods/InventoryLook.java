package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;

/** Smooth inventory: open/close animation timing and the panel tint colour. Pure maths, unit-tested. */
public final class InventoryLook {
    public static final int OPEN_MS = 150, CLOSE_MS = 110;

    private InventoryLook() {}

    public static boolean animate() {
        PkConfig c = PkConfig.get();
        return c.inventoryAnim && !c.reduceMotion;
    }

    /** Panel scale for this moment: eases 0.88 -> 1 on open, 1 -> 0.9 on close. */
    public static float scale(long openedAt, long closingAt, long now) {
        if (!animate()) return 1f;
        return scaleAt(openedAt, closingAt, now);
    }

    static float scaleAt(long openedAt, long closingAt, long now) {
        if (closingAt != 0) {
            float t = Math.min(1f, Math.max(0f, (now - closingAt) / (float) CLOSE_MS));
            return 1f - 0.1f * (t * t);
        }
        if (openedAt == 0) return 1f;
        float t = Math.min(1f, Math.max(0f, (now - openedAt) / (float) OPEN_MS));
        float e = 1f - (1f - t) * (1f - t) * (1f - t);   // ease-out cubic
        return 0.88f + 0.12f * e;
    }

    public static boolean closeDone(long closingAt, long now) { return now - closingAt >= CLOSE_MS; }

    /** ARGB tint over the inventory panel, or 0 for none. */
    public static int tint() {
        PkConfig c = PkConfig.get();
        if (!c.inventoryTint || c.inventoryTintStrength <= 0) return 0;
        Integer col = Colors.parseHex(c.inventoryColor);
        int rgb = col != null ? col : PkTheme.accent();
        return Colors.withAlpha(rgb, c.inventoryTintStrength / 100f);
    }
}
