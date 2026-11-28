package gg.pk.client.hud;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HudSnapTest {
    @Test
    void snapsToEdgesAndCentre() {
        var r = HudSnap.snap(6, 100, 40, 10, 400, 300, List.of(), 0, 4, 4, 2);
        assertEquals(4, r.x(), 1e-4);            // left margin
        assertEquals(4, r.guideX(), 1e-4);
        var c = HudSnap.snap(181, 50, 40, 10, 400, 300, List.of(), 0, 4, 4, 2);
        assertEquals(180, c.x(), 1e-4);          // centred: (400-40)/2
        assertEquals(200, c.guideX(), 1e-4);
        var e = HudSnap.snap(355, 50, 40, 10, 400, 300, List.of(), 0, 4, 4, 2);
        assertEquals(356, e.x(), 1e-4);          // right margin
    }

    @Test
    void snapsToOtherBoxes() {
        List<float[]> others = List.of(HudSnap.box(100, 100, 50, 20));
        var r = HudSnap.snap(153, 101, 30, 10, 400, 300, others, 0, 4, 4, 2);
        assertEquals(152, r.x(), 1e-4);          // right after the other box + gap
        assertEquals(100, r.y(), 1e-4);          // tops line up
    }

    @Test
    void gridWhenNothingClose() {
        var r = HudSnap.snap(61, 77, 20, 10, 400, 300, List.of(), 8, 4, 4, 2);
        assertEquals(64, r.x(), 1e-4);
        assertEquals(80, r.y(), 1e-4);
        assertTrue(Float.isNaN(r.guideX()));
    }

    @Test
    void staysOnScreen() {
        var r = HudSnap.snap(-50, 900, 20, 10, 400, 300, List.of(), 0, 4, 4, 2);
        assertEquals(0, r.x(), 1e-4);
        assertEquals(290, r.y(), 1e-4);
    }

    @Test
    void scaleSteps() {
        assertEquals(1.1f, HudSnap.stepScale(1f, 1, 0.5f, 2f), 1e-4);
        assertEquals(0.5f, HudSnap.stepScale(0.5f, -1, 0.5f, 2f), 1e-4);
        assertEquals(2f, HudSnap.stepScale(1.98f, 1, 0.5f, 2f), 1e-4);
    }
}
