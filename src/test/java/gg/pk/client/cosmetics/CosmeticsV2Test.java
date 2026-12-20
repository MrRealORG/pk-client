package gg.pk.client.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.pk.client.config.PkConfig;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Cosmetics v2 (round 2): shared catalogue, engine parity with the launcher, LOD/particle budgets, unlock rules. */
class CosmeticsV2Test {
    private static final List<String> SLOTS = List.of("head", "above", "neck", "back", "aura", "trail", "pet", "effect");

    private static CosmeticEngine.Ctx ctx(float t, float walk, float eff, boolean far) {
        CosmeticEngine.Ctx c = new CosmeticEngine.Ctx();
        c.t = t; c.walk = walk; c.effAge = eff; c.far = far; c.particles = true; c.budget = CosmeticEngine.PARTICLE_BUDGET;
        c.pal[0] = 0xE0303B; c.pal[1] = 0xF2EFE8; c.pal[2] = 0x1D1B22;
        return c;
    }

    @Test
    void catalogueLoadsWithKnownSlotsRaritiesAndNoCapes() {
        CosmeticEngine.Catalog cat = CosmeticEngine.catalog();
        assertEquals(32, cat.items.size());
        assertEquals(SLOTS, cat.slots);
        Set<String> ids = new HashSet<>();
        int animated = 0;
        for (CosmeticEngine.Item it : cat.items) {
            assertTrue(it.id.matches("[a-z0-9_]{2,40}"), it.id);
            assertTrue(ids.add(it.id), "duplicate " + it.id);
            assertTrue(SLOTS.contains(it.slot), it.id);
            assertTrue(List.of("common", "rare", "epic", "legendary").contains(it.rarity), it.id);
            assertTrue(List.of("head", "body", "root").contains(it.anchor), it.id);
            assertFalse(it.id.contains("cape"), "no capes");
            assertTrue(it.price >= 0 && it.price <= 5000, it.id);
            if (it.starter) assertTrue(it.isFree(), "the original ten stay free: " + it.id);
            if (it.animated) animated++;
            assertNotNull(Cosmetics.get(it.id));
        }
        assertEquals(10, Cosmetics.starters().size());
        assertTrue(animated >= 20);
    }

    @Test
    void everyItemDrawsAndFarLodDrawsLess() {
        for (CosmeticEngine.Item it : CosmeticEngine.catalog().items) {
            int near = CosmeticEngine.quadCount(it, ctx(37.5f, 0.6f, 20f, false));
            int far = CosmeticEngine.quadCount(it, ctx(37.5f, 0.6f, 20f, true));
            assertTrue(near > 0, it.id + " draws");
            assertTrue(far <= near, it.id + " far LOD never draws more");
            assertTrue(near <= 6 * 420, it.id + " stays cheap: " + near);
        }
    }

    @Test
    void effectsOnlyDrawWhileAnEmotePlays() {
        CosmeticEngine.Item it = CosmeticEngine.catalog().get("thunder_clap");
        assertEquals(0, CosmeticEngine.quadCount(it, ctx(10, 0, -1, false)));
        assertEquals(0, CosmeticEngine.quadCount(it, ctx(10, 0, CosmeticEngine.EFFECT_TICKS + 1, false)));
        assertTrue(CosmeticEngine.quadCount(it, ctx(10, 0, 12, false)) > 0);
        assertEquals(0f, CosmeticEngine.envelope(-1));
        assertEquals(1f, CosmeticEngine.envelope(20));
    }

    @Test
    void particlesRespectBudgetAndReduceSetting() {
        CosmeticEngine.Item aura = CosmeticEngine.catalog().get("ember_aura");
        CosmeticEngine.Ctx c = ctx(33, 0.5f, -1, false);
        c.budget = 3;
        int used = CosmeticEngine.render(aura, c, (v, nx, ny, nz, rgb, m, g) -> { });
        assertTrue(used <= 3);
        CosmeticEngine.Ctx off = ctx(33, 0.5f, -1, false);
        off.particles = false;
        assertEquals(0, CosmeticEngine.render(aura, off, (v, nx, ny, nz, rgb, m, g) -> { }));
        // a trail with particles off draws nothing at all
        CosmeticEngine.Ctx trailOff = ctx(33, 1, -1, false);
        trailOff.particles = false;
        assertEquals(0, CosmeticEngine.quadCount(CosmeticEngine.catalog().get("flame_trail"), trailOff));
    }

    @Test
    void engineMatchesTheLauncherEngine() throws Exception {
        JsonObject fx;
        try (var in = getClass().getResourceAsStream("/cosmetics-engine-fixture.json")) {
            assertNotNull(in, "fixture from tools/cosmetics (JS engine)");
            fx = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        List<String> bad = new ArrayList<>();
        for (CosmeticEngine.Item it : CosmeticEngine.catalog().items) {
            for (String mode : List.of("near", "far", "alt")) {
                JsonObject want = fx.getAsJsonObject(it.id + ":" + mode);
                assertNotNull(want, it.id + ":" + mode);
                CosmeticEngine.Ctx c = "near".equals(mode) ? ctx(37.5f, 0.6f, 20f, false) : "far".equals(mode) ? ctx(81.25f, 0f, 44f, true) : ctx(70.3f, 0.3f, 30f, false);
                final int[] q = {0};
                final long[] ms = {0};
                final double[] sum = {0};
                CosmeticEngine.render(it, c, (v, nx, ny, nz, rgb, m, g) -> { q[0]++; ms[0] += m; for (int i = 0; i < 12; i++) sum[0] += v[i] * ((i % 3) + 1); });
                double ws = want.get("sum").getAsDouble();
                if (q[0] != want.get("quads").getAsInt() || Math.abs(sum[0] - ws) > Math.max(1.0, Math.abs(ws) * 0.002))
                    bad.add(it.id + ":" + mode + " quads " + q[0] + "/" + want.get("quads") + " sum " + sum[0] + "/" + ws);
                if (want.has("ms") && ms[0] != want.get("ms").getAsLong())
                    bad.add(it.id + ":" + mode + " materials " + ms[0] + "/" + want.get("ms"));
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void animationFramesFlipbookAndAnimatedTextures() {
        assertEquals(0, CosmeticEngine.frameAt(-5, 4, 3));
        assertEquals(1, CosmeticEngine.frameAt(3, 4, 3));
        assertEquals(0, CosmeticEngine.frameAt(12, 4, 3));
        assertEquals(0, CosmeticEngine.frameAt(7, 0, 3));
        // animated materials step through their own 4-cell strip and never leave it
        assertEquals(7, CosmeticEngine.animMaterial(7, 99));
        assertEquals(8, CosmeticEngine.animMaterial(8, 0));
        assertEquals(9, CosmeticEngine.animMaterial(8, 3));
        assertEquals(12, CosmeticEngine.animMaterial(15, 3));
        for (int t = 0; t < 40; t++) { int m = CosmeticEngine.animMaterial(13, t); assertTrue(m >= 12 && m <= 15); }
        // the War Banner flag ripples frame by frame (2 ticks a frame): the drawn flag changes, its size does not
        CosmeticEngine.Item banner = CosmeticEngine.catalog().get("war_banner");
        CosmeticEngine.Ctx a = ctx(0f, 0f, -1, true), b = ctx(2f, 0f, -1, true);
        assertEquals(CosmeticEngine.quadCount(banner, a), CosmeticEngine.quadCount(banner, b));
        assertNotEquals(sum(banner, a), sum(banner, b), 1e-3);
        // the Spirit Fox blinks: eyes open for 23 frames, shut on the 24th (3 ticks a frame)
        CosmeticEngine.Item fox = CosmeticEngine.catalog().get("spirit_fox");
        assertTrue(glowQuads(fox, ctx(0f, 0f, -1, true)) > glowQuads(fox, ctx(23 * 3f, 0f, -1, true)));
        // its tails use the shimmer strip: the drawn cell moves every 3 ticks
        assertNotEquals(materials(fox, ctx(0f, 0f, -1, true)), materials(fox, ctx(3f, 0f, -1, true)));
        // the Glitch Field's blocks jump between frames
        CosmeticEngine.Item glitch = CosmeticEngine.catalog().get("glitch_field");
        assertNotEquals(sum(glitch, ctx(0f, 0f, -1, true)), sum(glitch, ctx(6f, 0f, -1, true)), 1e-3);
    }

    private static double sum(CosmeticEngine.Item it, CosmeticEngine.Ctx c) {
        final double[] s = {0};
        CosmeticEngine.render(it, c, (v, nx, ny, nz, rgb, m, g) -> { for (int i = 0; i < 12; i++) s[0] += v[i] * ((i % 3) + 1); });
        return s[0];
    }
    private static long materials(CosmeticEngine.Item it, CosmeticEngine.Ctx c) {
        final long[] s = {0};
        CosmeticEngine.render(it, c, (v, nx, ny, nz, rgb, m, g) -> s[0] += m * 31L + 7);
        return s[0];
    }
    private static int glowQuads(CosmeticEngine.Item it, CosmeticEngine.Ctx c) {
        final int[] s = {0};
        CosmeticEngine.render(it, c, (v, nx, ny, nz, rgb, m, g) -> { if (g) s[0]++; });
        return s[0];
    }

    @Test
    void tintRolesAndPerSlotColour() {
        CosmeticEngine.Item hat = CosmeticEngine.catalog().get("top_hat");
        int[] pal = new int[3];
        CosmeticEngine.palette(hat, null, pal);
        assertArrayEquals(hat.tint, pal);
        CosmeticEngine.palette(hat, 0xFF123456, pal);
        assertEquals(0x123456, pal[0]);
        assertEquals(hat.tint[1], pal[1]);
        CosmeticState.Worn w = new CosmeticState.Worn(Map.of("head", "top_hat"), null, Map.of("head", 0x00FF00));
        assertEquals(0x00FF00, w.tint("head"));
        assertNull(new CosmeticState.Worn(Map.of("head", "top_hat"), null, Map.of()).tint("head"));
    }

    @Test
    void pricedItemsNeedAnUnlock() {
        assertTrue(Cosmetics.canWear("top_hat", List.of()));
        assertFalse(Cosmetics.canWear("mini_dragon", List.of()));
        assertTrue(Cosmetics.canWear("mini_dragon", List.of("mini_dragon")));
        assertFalse(Cosmetics.canWear("nope", List.of("nope")));
        assertTrue(Cosmetics.validEquip("trail", "flame_trail"));
        assertTrue(Cosmetics.validEquip("effect", "gg_burst"));
        assertFalse(Cosmetics.canWear("war_banner", List.of()));
        assertTrue(Cosmetics.canWear("spirit_fox", List.of("spirit_fox")));
        assertTrue(Cosmetics.validEquip("back", "war_banner"));
        assertTrue(Cosmetics.validEquip("pet", "spirit_fox"));
        assertTrue(Cosmetics.validEquip("aura", "glitch_field"));
        assertFalse(Cosmetics.validEquip("back", "glitch_field"));
        assertFalse(Cosmetics.validEquip("head", "flame_trail"));
    }

    @Test
    void configMigratesTheOldIndigoDefaultAndCleansNewFields() {
        PkConfig c = new PkConfig();
        c.cosmeticColor = "#7C83F7";               // v1 default
        c.cosmeticColors = new HashMap<>(Map.of("back", "#ff0000", "wings", "#00ff00", "head", "nope"));
        c.cosmeticOwned = new ArrayList<>(List.of("mini_dragon", "dragon_9000", "mini_dragon"));
        c.sanitize();
        assertEquals("", c.cosmeticColor);          // items keep their own colours now
        assertTrue(c.cosmeticsV2);
        assertEquals(Map.of("back", "#ff0000"), c.cosmeticColors);
        assertEquals(List.of("mini_dragon"), c.cosmeticOwned);
        c.cosmeticColor = "#7C83F7";               // chosen after the migration: kept
        c.sanitize();
        assertEquals("#7C83F7", c.cosmeticColor);
    }

    @Test
    void launcherSettingsApplyOwnedColoursAndDropLockedItems() {
        PkConfig c = PkConfig.get();
        Map<String, String> before = new HashMap<>(c.cosmeticSlots);
        try {
            JsonObject s = JsonParser.parseString("{\"modules\":{\"cosmetics\":{\"enabled\":true,\"settings\":{"
                    + "\"equipped\":{\"pet\":\"mini_dragon\",\"head\":\"top_hat\",\"back\":\"jet_pack\"},"
                    + "\"owned\":[\"mini_dragon\",\"bogus\"],\"colors\":{\"head\":\"#112233\",\"x\":\"#000000\"},\"reduced\":true,\"color\":\"\"}}}}").getAsJsonObject();
            CosmeticState.applyRemote(s);
            assertEquals("mini_dragon", c.cosmeticSlots.get("pet"));
            assertEquals("top_hat", c.cosmeticSlots.get("head"));
            assertNull(c.cosmeticSlots.get("back"), "jet_pack is not owned");
            assertEquals(List.of("mini_dragon"), c.cosmeticOwned);
            assertEquals(Map.of("head", "#112233"), c.cosmeticColors);
            assertTrue(c.cosmeticsReduced);
            assertEquals("", c.cosmeticColor);
        } finally {
            c.cosmeticSlots = new HashMap<>(before);
            c.cosmeticOwned = new ArrayList<>();
            c.cosmeticColors = new HashMap<>();
            c.cosmeticsReduced = false;
        }
    }
}
