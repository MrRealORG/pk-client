package gg.pk.legacy;

import gg.pk.legacy.r3.R3Rules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Client r3 on 1.8.9: same rules as the 1.21 client (ClientR3Test). */
class R3RulesTest {
    @Test
    void dynamicFps() {
        assertEquals(144, R3Rules.limit(144, true, true, false, 30, 1));
        assertEquals(30, R3Rules.limit(144, true, false, false, 30, 1));
        assertEquals(1, R3Rules.limit(144, true, false, true, 30, 1));
        assertEquals(20, R3Rules.limit(20, true, false, false, 30, 1));
        assertEquals(144, R3Rules.limit(144, false, false, true, 30, 1));
    }

    @Test
    void durabilityAndSession() {
        assertEquals(10, R3Rules.percentLeft(250, 225));
        assertTrue(R3Rules.crossed(11, 10, 10));
        assertFalse(R3Rules.crossed(10, 9, 10));
        assertTrue(R3Rules.crossed(-2, 3, 10));
        assertEquals("12:05", R3Rules.formatSession(725_000));
        R3Rules.sessionTick("mp:a", 1000);
        assertEquals(4000, R3Rules.sessionMs(5000));
        R3Rules.sessionTick(null, 0);
        assertEquals(-1, R3Rules.sessionMs(1));
    }
}
