package gg.pk.client.pk;

/**
 * PK role badges: label, glyph and colours. Owner = gold crown on PK red, admin = orange, mod = cyan,
 * creator = green, member = grey. Pure Java.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public enum PkRoles {
    OWNER("owner", "OWNER", "\u265B", 0xFFF2333F, 0xFFFFD43B),
    ADMIN("admin", "ADMIN", "\u2726", 0xFFE8590C, 0xFFFFFFFF),
    MOD("mod", "MOD", "\u25C6", 0xFF22B8CF, 0xFFFFFFFF),
    CREATOR("creator", "CREATOR", "\u25B6", 0xFF2FA35A, 0xFFFFFFFF),
    MEMBER("member", "PK", "", 0xFF5C636A, 0xFFE9ECEF);

    /** PK red, used for the PK mark in the tab list. */
    public static final int PK_RED = 0xFFF2333F;

    public final String id;
    public final String label;
    public final String glyph;
    /** Badge background, ARGB. */
    public final int background;
    /** Badge text / glyph colour, ARGB. */
    public final int foreground;

    PkRoles(String id, String label, String glyph, int background, int foreground) {
        this.id = id; this.label = label; this.glyph = glyph; this.background = background; this.foreground = foreground;
    }

    /** Text on the badge, e.g. "♛ OWNER" or "PK". */
    public String badgeText() { return glyph.isEmpty() ? label : glyph + " " + label; }

    public static PkRoles of(String role) {
        if (role == null) return MEMBER;
        return switch (role) {
            case "owner" -> OWNER;
            case "admin" -> ADMIN;
            case "mod", "moderator" -> MOD;
            case "creator" -> CREATOR;
            default -> MEMBER;
        };
    }
}
