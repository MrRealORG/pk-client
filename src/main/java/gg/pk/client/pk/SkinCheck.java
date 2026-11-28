package gg.pk.client.pk;

import java.net.URI;
import java.util.Locale;

/**
 * Checks for PK skins before anything touches them: https URL only (no LAN / loopback / IP hosts, no credentials),
 * ≤ 16 KB download, PNG signature + IHDR, 64×64 or 64×32. Also turns old 64×32 skins into 64×64 and makes the base
 * layer opaque (an invisible body is not a skin). Pure Java, unit-tested.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class SkinCheck {
    private SkinCheck() {}

    /** Biggest PK skin download accepted. */
    public static final int MAX_DOWNLOAD_BYTES = 16 * 1024;

    /** True for an https URL on a public host name. */
    public static boolean isAllowedUrl(String url) {
        if (url == null || url.length() > 512) return false;
        URI u;
        try {
            u = URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!"https".equalsIgnoreCase(u.getScheme()) || u.getRawUserInfo() != null) return false;
        String host = u.getHost();
        if (host == null || host.isBlank()) return false;
        String h = host.toLowerCase(Locale.ROOT);
        if (h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".internal")) return false;
        if (h.startsWith("[") || h.matches("[0-9.]+") || h.contains(":")) return false; // IP literals
        int port = u.getPort();
        return port == -1 || port == 443;
    }

    /** Null when the bytes are a PNG skin (64×64 / 64×32) of at most {@code maxBytes}; else why not. */
    public static String checkPng(byte[] png, int maxBytes) {
        if (png == null || png.length < 33) return "not_png";
        if (png.length > maxBytes) return "too_big";
        int[] magic = {0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        for (int i = 0; i < 8; i++) if ((png[i] & 0xFF) != magic[i]) return "not_png";
        if (png[12] != 'I' || png[13] != 'H' || png[14] != 'D' || png[15] != 'R') return "not_png";
        int w = readInt(png, 16), h = readInt(png, 20);
        if (w != 64 || (h != 64 && h != 32)) return "bad_size";
        return null;
    }

    /** Height from the IHDR (call after {@link #checkPng}). */
    public static int height(byte[] png) { return readInt(png, 20); }

    /**
     * Turns a skin's ARGB pixels (64 wide, 32 or 64 high, row-major) into a 64×64 modern skin with an opaque base
     * layer. A 64×32 skin gets its left arm and leg as mirrors of the right ones, the way the game shows old skins.
     */
    public static int[] normalize(int[] argb, int height) {
        if (argb == null || (height != 32 && height != 64) || argb.length != 64 * height) throw new IllegalArgumentException("not a skin");
        int[] out = new int[64 * 64];
        System.arraycopy(argb, 0, out, 0, argb.length);
        if (height == 32) {
            mirrorLimb(out, 0, 16, 16, 48);   // right leg  -> left leg
            mirrorLimb(out, 40, 16, 32, 48);  // right arm  -> left arm
        }
        opaque(out, 0, 0, 32, 16);   // head base
        opaque(out, 0, 16, 64, 32);  // body, right arm, right leg base
        opaque(out, 16, 48, 48, 64); // left leg, left arm base
        return out;
    }

    /**
     * Copies a 4×4×12 limb laid out at (sx,sy) to (dx,dy) as its mirror image: each face is flipped left-right and
     * the two side faces swap places.
     */
    private static void mirrorLimb(int[] px, int sx, int sy, int dx, int dy) {
        face(px, sx + 4, sy, dx + 4, dy, 4, 4);          // top
        face(px, sx + 8, sy, dx + 8, dy, 4, 4);          // bottom
        face(px, sx, sy + 4, dx + 8, dy + 4, 4, 12);     // outer side -> inner side
        face(px, sx + 4, sy + 4, dx + 4, dy + 4, 4, 12); // front
        face(px, sx + 8, sy + 4, dx, dy + 4, 4, 12);     // inner side -> outer side
        face(px, sx + 12, sy + 4, dx + 12, dy + 4, 4, 12); // back
    }

    private static void face(int[] px, int sx, int sy, int dx, int dy, int w, int h) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            px[(dy + y) * 64 + dx + (w - 1 - x)] = px[(sy + y) * 64 + sx + x];
        }
    }

    private static void opaque(int[] px, int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) px[y * 64 + x] |= 0xFF000000;
    }

    private static int readInt(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16) | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

}
