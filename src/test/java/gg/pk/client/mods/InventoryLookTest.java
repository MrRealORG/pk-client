package gg.pk.client.mods;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InventoryLookTest {
    @Test
    void opensFromSmallToFullAndClosesSmaller() {
        assertEquals(0.88f, InventoryLook.scaleAt(1000, 0, 1000), 0.001f);
        assertEquals(1f, InventoryLook.scaleAt(1000, 0, 1000 + InventoryLook.OPEN_MS), 0.001f);
        float mid = InventoryLook.scaleAt(1000, 0, 1000 + InventoryLook.OPEN_MS / 2);
        assertTrue(mid > 0.94f && mid < 1f, "ease-out: past halfway at half time");
        assertEquals(1f, InventoryLook.scaleAt(1000, 5000, 5000), 0.001f);
        assertEquals(0.9f, InventoryLook.scaleAt(1000, 5000, 5000 + InventoryLook.CLOSE_MS), 0.001f);
        assertTrue(InventoryLook.closeDone(5000, 5000 + InventoryLook.CLOSE_MS));
        assertFalse(InventoryLook.closeDone(5000, 5050));
    }
}
