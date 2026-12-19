package gg.pk.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.config.PkConfig;
import gg.pk.client.cosmetics.Cosmetics;
import gg.pk.client.menu.ModuleRegistry;
import gg.pk.client.mods.WorldLook;
import gg.pk.client.visual.MotionBlur;
import gg.pk.client.visual.PkBlur;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Client v3 (2026-12-06): blur maths, motion blur cuts, cosmetics catalogue and sync parsing, new settings. */
class ClientV3Test {
    @Test
    void blurScaleFollowsStrengthAndResolution() {
        assertEquals(0f, PkBlur.scale(0, 1080));
        assertEquals(1f, PkBlur.scale(8, 1080), 1e-4);                 // default look at 1080p
        assertEquals(2f, PkBlur.scale(8, 2160), 1e-4);                 // same look on a 4K framebuffer
        assertTrue(PkBlur.scale(20, 1080) > PkBlur.scale(8, 1080));
        assertTrue(PkBlur.scale(1, 200) >= 0.15f);                     // tiny windows still blur a little
        assertTrue(PkBlur.scale(20, 10_000) <= 4f);                    // huge ones stay cheap and artefact-free
    }

    @Test
    void motionBlurNeverFreezesAndRestartsOnCameraCuts() {
        assertTrue(MotionBlur.weight(90, 1) <= MotionBlur.MAX_WEIGHT);
        assertTrue(MotionBlur.isCut(null, new Vec3d(0, 0, 0)));
        assertFalse(MotionBlur.isCut(new Vec3d(0, 64, 0), new Vec3d(1.5, 64, 0.5)));   // walking/sprinting
        assertTrue(MotionBlur.isCut(new Vec3d(0, 64, 0), new Vec3d(100, 64, 0)));       // teleport / respawn
    }

    @Test
    void tenOriginalCosmeticsNoCapes() {
        // cosmetics v2 (round 2): the original ten keep their ids (rebuilt models) and are still free
        assertTrue(Cosmetics.all().size() >= 25, "catalogue loaded: " + Cosmetics.all().size());
        for (String id : new String[] {"top_hat", "frost_crown", "cat_ears", "headphones", "halo", "scarf", "backpack", "voxel_wings", "orbit", "cube_buddy"}) {
            assertNotNull(Cosmetics.get(id), id);
            assertTrue(Cosmetics.get(id).free(), id);
        }
        Set<String> ids = new HashSet<>();
        for (Cosmetics.Cosmetic c : Cosmetics.all()) {
            assertTrue(c.id().matches("[a-z0-9_]+"), c.id());
            assertTrue(ids.add(c.id()), "duplicate " + c.id());
            assertFalse(c.id().contains("cape") || c.name().toLowerCase().contains("cape ") , "no capes: " + c.id());
            assertNotNull(c.slot());
        }
    }

    @Test
    void oneCosmeticPerSlot() {
        Map<String, String> slots = new HashMap<>();
        assertTrue(Cosmetics.equip(slots, "top_hat"));
        assertTrue(Cosmetics.equip(slots, "cat_ears"));                // same slot: replaces the hat
        assertEquals("cat_ears", slots.get("head"));
        assertFalse(Cosmetics.worn(slots, "top_hat"));
        assertTrue(Cosmetics.equip(slots, "halo"));
        assertEquals(2, slots.size());
        assertTrue(Cosmetics.unequip(slots, "halo"));
        assertFalse(Cosmetics.unequip(slots, "halo"));
        assertFalse(Cosmetics.equip(slots, "not_a_cosmetic"));
    }

    @Test
    void remoteCosmeticsAreSanitised() {
        Map<String, String> raw = new HashMap<>();
        raw.put("head", "builtin:frost_crown");
        raw.put("back", "top_hat");          // wrong slot -> dropped
        raw.put("pet", "dragon_9000");       // unknown -> dropped
        Map<String, String> clean = Cosmetics.sanitize(raw);
        assertEquals(Map.of("head", "frost_crown"), clean);
        assertTrue(Cosmetics.sanitize(null).isEmpty());
    }

    @Test
    void pkPlayersCarryOptionalCosmetics() {
        JsonObject o = JsonParser.parseString("{\"type\":\"pk.players\",\"id\":\"r1\",\"players\":["
                + "{\"uuid\":\"069a79f444e94726a5befca90e38aaf5\",\"pkUsername\":\"A\",\"role\":\"member\",\"cosmetics\":{\"head\":\"halo\",\"above\":\"halo\",\"x\":5}},"
                + "{\"uuid\":\"169a79f444e94726a5befca90e38aaf5\",\"pkUsername\":\"B\"}]}").getAsJsonObject();
        BridgeMessages.PkPlayers p = BridgeMessages.pkPlayers(o);
        assertEquals(2, p.players().size());
        assertEquals("halo", p.players().get(0).cosmetics().get("above"));
        assertFalse(p.players().get(0).cosmetics().containsKey("x"));          // not a string
        assertEquals(Map.of("above", "halo"), Cosmetics.sanitize(p.players().get(0).cosmetics()));
        assertTrue(p.players().get(1).cosmetics().isEmpty());                  // older launchers: no field
    }

    @Test
    void newSettingsAreClamped() {
        PkConfig c = new PkConfig();
        assertEquals("premium", c.hudStyle);
        assertFalse(c.motionBlur);                                     // off by default
        c.menuBlur = 99; c.hudOpacity = -5; c.hudRadius = 50; c.timeOfDay = 99999; c.weather = "snowstorm";
        c.scoreboardScale = 5; c.chatHistory = 1_000_000; c.hudAccent = "nope"; c.hudStyle = "neon";
        c.cosmeticSlots.put("head", "halo");                           // halo isn't a head item
        c.cosmeticSlots.put("back", "voxel_wings");
        c.sanitize();
        assertEquals(20, c.menuBlur);
        assertEquals(0, c.hudOpacity);
        assertEquals(8, c.hudRadius);
        assertEquals(23999, c.timeOfDay);
        assertEquals("clear", c.weather);
        assertEquals(50, c.scoreboardScale);
        assertEquals(1000, c.chatHistory);
        assertEquals("#7C83F7", c.hudAccent);
        assertEquals("premium", c.hudStyle);
        assertEquals(Map.of("back", "voxel_wings"), c.cosmeticSlots);
    }

    @Test
    void timeChangerClock() {
        assertEquals("06:00", WorldLook.clock(0));
        assertEquals("12:00", WorldLook.clock(6000));
        assertEquals("18:00", WorldLook.clock(12000));
        assertEquals("00:00", WorldLook.clock(18000));
    }

    @Test
    void cosmeticsHaveTheirOwnMenuCategory() {
        assertEquals("Cosmetics", ModuleRegistry.Category.COSMETICS.title);
    }
}
