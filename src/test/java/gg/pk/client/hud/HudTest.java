package gg.pk.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudTest {
    @Test
    void timeLeft() {
        assertEquals("0:00", PkHud.timeLeft(0));
        assertEquals("1:30", PkHud.timeLeft(90 * 20));
        assertEquals("1:00:05", PkHud.timeLeft(3605 * 20));
    }

    @Test
    void cps() {
        Cps.clear();
        Cps.click(0); Cps.click(0); Cps.click(1);
        assertEquals(2, Cps.left());
        assertEquals(1, Cps.right());
    }
}
