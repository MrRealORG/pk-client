package gg.pk.client;

import gg.pk.client.util.BoundedCache;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoundedCacheTest {
    @Test
    void boundedAndClearsWhenFull() {
        BoundedCache<String, Integer> c = new BoundedCache<>(2);
        c.put("a", 1); c.put("b", 2);
        assertEquals(1, c.get("a"));
        c.put("b", 3);                 // update does not clear
        assertEquals(2, c.size());
        c.put("c", 4);                 // full: clears, then adds
        assertEquals(1, c.size());
        assertNull(c.get("a"));
        assertEquals(4, c.get("c"));
    }
}
