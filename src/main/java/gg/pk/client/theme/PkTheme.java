package gg.pk.client.theme;

import gg.pk.client.config.PkConfig;
import gg.pk.client.util.Colors;

/**
 * Design tokens. Defaults are PK Launcher's: PK red accent on graphite. The launcher theme (over the bridge)
 * overrides them when sync is on, and the player's own custom colours win over both.
 */
public final class PkTheme {
    public static final int PK_RED = 0xFFF2333F;
    public static final int GRAPHITE = 0xFF141518;   // PK Launcher --bg
    public static final int WHITE = 0xFFF3F1EE;      // --ink
    public static final int MUTED = 0xFFA3A6AD;      // --mute

    /** Swatches offered in Settings for the accent colour. Solid colours only. */
    public static final int[] ACCENT_SWATCHES = {
            0xFFF2333F, 0xFFFF7A1A, 0xFFF5B700, 0xFF2F9BFF, 0xFF7B5CFF, 0xFFE94BA8, 0xFF16B7A6, 0xFFE6E6E6
    };
    public static final int[] BACKGROUND_SWATCHES = {
            0xFF141518, 0xFF1B1D21, 0xFF121316, 0xFF20232A, 0xFF1E1B22, 0xFF161B1E, 0xFF242424
    };

    private static Integer launcherAccent, launcherBackground, launcherPanel, launcherText, launcherMuted;

    private PkTheme() {}

    public static void applyLauncherTokens(Integer accent, Integer background, Integer panel, Integer text, Integer muted) {
        launcherAccent = accent;
        launcherBackground = background;
        launcherPanel = panel;
        launcherText = text;
        launcherMuted = muted;
    }

    public static void clearLauncherTokens() { applyLauncherTokens(null, null, null, null, null); }

    public static boolean hasLauncherTheme() { return launcherAccent != null || launcherBackground != null; }

    private static boolean sync() { return PkConfig.get().syncThemeWithLauncher; }

    /** The current pixel theme, when menus should take its colours (PK Red and World keep the launcher look). */
    private static ThemeBackground.Theme preview;

    /** The Theme Store shows a theme's colours while you look at it; null puts the saved theme back. */
    public static void setPreview(ThemeBackground.Theme t) { preview = t; }

    private static ThemeBackground.Theme themed() {
        if (!PkConfig.get().themeColours) return null;
        ThemeBackground.Theme t = preview != null ? preview : ThemeBackground.current();
        return t == ThemeBackground.Theme.PK_RED || t == ThemeBackground.Theme.WORLD ? null : t;
    }

    /** The accent without the pixel theme's colour: the PK Red band always paints in this. */
    public static int baseAccent() {
        Integer c = Colors.parseHex(PkConfig.get().customAccent);
        if (c != null) return c;
        if (sync() && launcherAccent != null) return launcherAccent;
        return PK_RED;
    }

    public static int accent() {
        Integer c = Colors.parseHex(PkConfig.get().customAccent);
        if (c != null) return c;
        ThemeBackground.Theme t = themed();
        if (t != null) return t.accent;
        if (sync() && launcherAccent != null) return launcherAccent;
        return PK_RED;
    }

    public static int background() {
        Integer c = Colors.parseHex(PkConfig.get().customBackground);
        if (c != null) return c;
        ThemeBackground.Theme t = themed();
        if (t != null) return t.background;
        if (sync() && launcherBackground != null) return launcherBackground;
        return GRAPHITE;
    }

    /** Panels: a step lighter than the background. */
    public static int panel() {
        if (Colors.parseHex(PkConfig.get().customBackground) == null && themed() == null && sync() && launcherPanel != null) return launcherPanel;
        if (background() == GRAPHITE) return 0xFF1C1E22;   // --bg2
        return Colors.lighten(background(), 10);
    }

    /** Raised panel / hovered row: two steps lighter. */
    public static int panelRaised() { return background() == GRAPHITE ? 0xFF25282D : Colors.lighten(background(), 20); }

    /** Soft 1px border. */
    public static int border() { return background() == GRAPHITE ? 0xFF2E3137 : Colors.lighten(background(), 30); }

    public static int text() { return sync() && launcherText != null ? launcherText : WHITE; }

    public static int muted() { return sync() && launcherMuted != null ? launcherMuted : MUTED; }

    public static int onAccent() { return Colors.readableTextOn(accent()); }
}
