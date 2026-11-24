package gg.pk.client;

import gg.pk.client.screen.PkPauseScreen;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PauseTest {
    @Test void columnFits() {
        assertEquals(180, PkPauseScreen.columnWidth(1000));
        assertEquals(120, PkPauseScreen.columnWidth(100));
        assertEquals(160, PkPauseScreen.columnWidth(200));
    }
}
