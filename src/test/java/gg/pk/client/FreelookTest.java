package gg.pk.client;

import gg.pk.client.mods.Freelook;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FreelookTest {
    @Test void rules() {
        assertTrue(Freelook.allowed(true, false, false));
        assertFalse(Freelook.allowed(false, false, true));
        assertFalse(Freelook.allowed(true, true, false));
        assertTrue(Freelook.allowed(true, true, true));
    }
}
