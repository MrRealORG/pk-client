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

    @Test
    void comboAndReach() {
        Combat.clear();
        Combat.onHit(1000, 2.5);
        Combat.onHit(1500, 3.0);
        assertEquals(2, Combat.combo(1600));
        assertEquals(3.0, Combat.reach(1600), 1e-9);
        assertEquals(0, Combat.combo(1500 + Combat.TIMEOUT_MS + 1));
        Combat.onHit(2000, 1.0);
        Combat.tickHurt(10);
        assertEquals(0, Combat.combo(2100));
        assertEquals(-1, Combat.reach(2000 + 10_001), 1e-9);
    }

    @Test
    void heading() {
        assertEquals(180f, Combat.heading(0f), 1e-4);    // yaw 0 faces south
        assertEquals(0f, Combat.heading(180f), 1e-4);    // north
        assertEquals(90f, Combat.heading(-90f), 1e-4);   // east
        assertEquals("W", Combat.point(Combat.heading(90f)));
        assertEquals("NE", Combat.point(44f));
    }
}
