package gg.pk.client.pk;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.*;

class SkinCheckTest {
    private static byte[] png(int w, int h, int size) {
        ByteBuffer b = ByteBuffer.allocate(Math.max(size, 33));
        b.put(new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R'});
        b.putInt(w).putInt(h).put(new byte[]{8, 6, 0, 0, 0});
        return b.array();
    }

    @Test
    void onlyHttpsOnPublicHosts() {
        assertTrue(SkinCheck.isAllowedUrl("https://pk-api.pklauncher.workers.dev/v1/u/MRReal/skin"));
        assertTrue(SkinCheck.isAllowedUrl("https://textures.minecraft.net/texture/abc"));
        assertTrue(SkinCheck.isAllowedUrl("https://cdn.example.com:443/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("http://pk-api.pklauncher.workers.dev/skin"), "http is refused");
        assertFalse(SkinCheck.isAllowedUrl("https://localhost/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("https://127.0.0.1/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("https://192.168.1.4/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("https://[::1]/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("https://router.local/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("https://user:pw@example.com/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("https://example.com:8443/s.png"));
        assertFalse(SkinCheck.isAllowedUrl("file:///etc/passwd"));
        assertFalse(SkinCheck.isAllowedUrl("not a url"));
        assertFalse(SkinCheck.isAllowedUrl(null));
        assertFalse(SkinCheck.isAllowedUrl("https://e.com/" + "a".repeat(600)));
    }

    @Test
    void pngChecks() {
        assertNull(SkinCheck.checkPng(png(64, 64, 100), SkinCheck.MAX_DOWNLOAD_BYTES));
        assertNull(SkinCheck.checkPng(png(64, 32, 100), SkinCheck.MAX_DOWNLOAD_BYTES));
        assertEquals("bad_size", SkinCheck.checkPng(png(128, 128, 100), SkinCheck.MAX_DOWNLOAD_BYTES));
        assertEquals("bad_size", SkinCheck.checkPng(png(64, 48, 100), SkinCheck.MAX_DOWNLOAD_BYTES));
        assertEquals("too_big", SkinCheck.checkPng(png(64, 64, 16 * 1024 + 1), SkinCheck.MAX_DOWNLOAD_BYTES));
        assertNull(SkinCheck.checkPng(png(64, 64, 16 * 1024), SkinCheck.MAX_DOWNLOAD_BYTES), "exactly 16 KB is fine");
        byte[] gif = png(64, 64, 100);
        gif[1] = 'G';
        assertEquals("not_png", SkinCheck.checkPng(gif, SkinCheck.MAX_DOWNLOAD_BYTES));
        assertEquals("not_png", SkinCheck.checkPng(new byte[10], SkinCheck.MAX_DOWNLOAD_BYTES));
        assertEquals("not_png", SkinCheck.checkPng(null, SkinCheck.MAX_DOWNLOAD_BYTES));
        assertEquals(32, SkinCheck.height(png(64, 32, 40)));
    }

    @Test
    void legacySkinGetsMirroredLeftLimbs() {
        int[] old = new int[64 * 32];
        // mark the right leg's front face top-left pixel (4,20) and outer side (0,20); right arm front (44,20)
        old[20 * 64 + 4] = 0xFF112233;
        old[20 * 64 + 0] = 0xFF445566;
        old[20 * 64 + 44] = 0xFF778899;
        int[] out = SkinCheck.normalize(old, 32);
        assertEquals(64 * 64, out.length);
        // left leg front lives at (20,52): mirrored, so the top-left pixel lands top-right (23,52)
        assertEquals(0xFF112233, out[52 * 64 + 23]);
        // the right leg's outer side becomes the left leg's inner side at (24,52), mirrored -> (27,52)
        assertEquals(0xFF445566, out[52 * 64 + 27]);
        // left arm front at (36,52), mirrored -> (39,52)
        assertEquals(0xFF778899, out[52 * 64 + 39]);
    }

    @Test
    void baseLayerIsOpaqueHatStaysTransparent() {
        int[] px = new int[64 * 64];
        int[] out = SkinCheck.normalize(px, 64);
        assertEquals(0xFF000000, out[8 * 64 + 8], "head base can't be invisible");
        assertEquals(0xFF000000, out[20 * 64 + 20], "body base can't be invisible");
        assertEquals(0xFF000000, out[52 * 64 + 20], "left leg base can't be invisible");
        assertEquals(0, out[8 * 64 + 40], "hat layer keeps its transparency");
        assertEquals(0, out[36 * 64 + 20], "jacket layer keeps its transparency");
        assertThrows(IllegalArgumentException.class, () -> SkinCheck.normalize(new int[10], 64));
    }
}
