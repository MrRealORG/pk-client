package gg.pk.client.screen;

import org.junit.jupiter.api.Test;
import java.io.File;
import java.nio.file.Files;
import static org.junit.jupiter.api.Assertions.*;

class ScreenshotsListTest {
    @Test
    void newestFirstAndOnlyPng() throws Exception {
        File d = Files.createTempDirectory("shots").toFile();
        File a = new File(d, "a.png"), b = new File(d, "b.PNG"), c = new File(d, "c.txt");
        a.createNewFile(); b.createNewFile(); c.createNewFile();
        a.setLastModified(1000); b.setLastModified(5000);
        var l = ScreenshotsScreen.list(d);
        assertEquals(2, l.size());
        assertEquals("b.PNG", l.get(0).getName());
        assertTrue(ScreenshotsScreen.list(new File(d, "none")).isEmpty());
    }
}
