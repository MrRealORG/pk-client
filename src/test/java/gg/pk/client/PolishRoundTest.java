package gg.pk.client;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.Totems;
import gg.pk.client.util.Hsv;
import gg.pk.client.visual.MotionBlur;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Client polish round (2026-12-05): motion blur maths, totem readouts, colour picker maths, new settings. */
class PolishRoundTest {
    @Test
    void motionBlurWeightIsFrameRateIndependent() {
        float at60 = MotionBlur.weight(50, 1000.0 / 60);
        assertEquals(0.5f, at60, 0.001f);
        // two 120 FPS frames keep as much history as one 60 FPS frame
        float at120 = MotionBlur.weight(50, 1000.0 / 120);
        assertEquals(at60, at120 * at120, 0.001f);
        // clamped: never fully frozen, never negative
        assertTrue(MotionBlur.weight(90, 1) <= 0.95f);
        assertTrue(MotionBlur.weight(10, 100) >= 0f);
    }

    @Test
    void popCounterCountsPerPlayerAndResets() {
        Totems.Counter c = new Totems.Counter(3);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertEquals(1, c.pop(a, "A", 1));
        assertEquals(2, c.pop(a, "A", 2));
        assertEquals(1, c.pop(b, "B", 3));
        assertEquals("B", c.recent(5).get(0).name());   // most recent first
        c.clear(a);                                      // died
        assertEquals(0, c.get(a));
        for (int i = 0; i < 5; i++) c.pop(UUID.randomUUID(), "X" + i, 10 + i);
        assertEquals(3, c.recent(10).size());            // bounded
    }

    @Test
    void lowTotemWarnsOnceWhenDroppingToTheLimit() {
        Totems.LowWatch w = new Totems.LowWatch();
        assertFalse(w.update(3, 1));      // first reading never warns
        assertFalse(w.update(2, 1));
        assertTrue(w.update(1, 1));       // dropped to the limit
        assertFalse(w.update(1, 1));      // no repeat
        assertTrue(w.update(0, 1));       // last one used
        assertFalse(w.update(0, 1));
        assertFalse(w.update(4, 1));      // picking totems up never warns
        Totems.LowWatch none = new Totems.LowWatch();
        assertFalse(none.update(0, 1));   // never had any: silent
        assertFalse(none.update(0, 1));
    }

    @Test
    void hsvRoundTrip() {
        int[] cols = {0xFFF2333F, 0xFF2F9BFF, 0xFF16B77A, 0xFFFFFFFF, 0xFF000000, 0xFF7B5CFF};
        for (int c : cols) {
            float[] hsv = Hsv.fromRgb(c);
            int back = Hsv.toRgb(hsv[0], hsv[1], hsv[2]);
            for (int sh = 0; sh <= 16; sh += 8) assertEquals((c >> sh) & 255, (back >> sh) & 255, 1, Integer.toHexString(c));
        }
        assertEquals(0xFFFF0000, Hsv.toRgb(0, 1, 1));
        assertEquals(0xFF00FF00, Hsv.toRgb(120, 1, 1));
    }

    @Test
    void newSettingsAreClampedAndOffByDefault() {
        PkConfig c = new PkConfig();
        assertFalse(c.motionBlur, "motion blur must be off by default");
        assertFalse(c.totemPops);
        assertFalse(c.lowTotemWarning);
        assertFalse(c.particleLimit);
        assertFalse(c.lightMode);
        c.motionBlurStrength = 500; c.zoomLevel = 99; c.particleDistance = 1; c.lowTotemAt = -3; c.inventoryTintStrength = 99;
        c.inventoryColor = "nope";
        c.sanitize();
        assertEquals(90, c.motionBlurStrength);
        assertEquals(10, c.zoomLevel);
        assertEquals(4, c.particleDistance);
        assertEquals(0, c.lowTotemAt);
        assertEquals(60, c.inventoryTintStrength);
        assertEquals("", c.inventoryColor);
    }
}
