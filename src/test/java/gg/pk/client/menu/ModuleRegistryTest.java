package gg.pk.client.menu;

import gg.pk.client.menu.ModuleRegistry.Category;
import gg.pk.client.menu.ModuleRegistry.Module;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ModuleRegistryTest {
    private static Module mod(String id, Category c, AtomicBoolean state, String keywords) {
        return new Module(id, id.toUpperCase(), "about " + id, c, "fps", keywords, state::get, state::set,
                List.of(new ModuleRegistry.Toggle("Smooth zoom", () -> true, v -> {})), null, null);
    }

    @Test
    void registersFiltersAndSearches() {
        ModuleRegistry r = new ModuleRegistry();
        AtomicBoolean a = new AtomicBoolean(), b = new AtomicBoolean(true);
        r.add(mod("fps", Category.HUD, a, "frames"));
        r.add(mod("zoom", Category.UTILITY, b, "spyglass"));
        assertEquals(2, r.size());
        assertEquals(2, r.count(Category.ALL));
        assertEquals(List.of(r.get("fps")), r.in(Category.HUD));
        assertEquals(List.of(r.get("zoom")), r.search(Category.ALL, "spyglass"));
        assertEquals(2, r.search(Category.ALL, "smooth").size());          // setting labels are searchable
        assertTrue(r.search(Category.HUD, "spyglass").isEmpty());          // search stays inside the category
        assertEquals(1, r.countOn());
        r.get("fps").toggle();
        assertTrue(a.get());
        assertEquals(2, r.countOn());
    }

    @Test
    void rejectsBadIds() {
        ModuleRegistry r = new ModuleRegistry();
        r.add(mod("fps", Category.HUD, new AtomicBoolean(), ""));
        assertThrows(IllegalArgumentException.class, () -> r.add(mod("fps", Category.HUD, new AtomicBoolean(), "")));
        assertThrows(IllegalArgumentException.class, () -> r.add(mod("Bad Id", Category.HUD, new AtomicBoolean(), "")));
        assertThrows(IllegalArgumentException.class, () -> r.add(mod("all", Category.ALL, new AtomicBoolean(), "")));
    }

    @Test
    void favourites() {
        ModuleRegistry r = new ModuleRegistry();
        r.add(mod("fps", Category.HUD, new AtomicBoolean(), ""));
        r.add(mod("zoom", Category.UTILITY, new AtomicBoolean(), ""));
        List<String> favs = new ArrayList<>(List.of("zoom", "gone", "fps", "zoom"));
        assertEquals(List.of(r.get("zoom"), r.get("fps")), r.favourites(favs));
        assertFalse(ModuleRegistry.toggleFavourite(favs, "fps"));
        assertTrue(ModuleRegistry.toggleFavourite(favs, "fps"));
    }

    @Test
    void choiceCycles() {
        String[] cur = {"a"};
        var ch = new ModuleRegistry.Choice("X", List.of("a", "b"), List.of("A", "B"), () -> cur[0], v -> cur[0] = v);
        assertEquals("b", ch.next());
        cur[0] = "b";
        assertEquals("a", ch.next());
        assertEquals("B", ch.currentLabel());
        var sl = new ModuleRegistry.Slider("S", 0, 10, 1, "", () -> 0, v -> {});
        assertEquals(10, sl.clamp(99));
    }
}
