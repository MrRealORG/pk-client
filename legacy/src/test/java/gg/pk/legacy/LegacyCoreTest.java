package gg.pk.legacy;

import com.google.gson.JsonObject;
import gg.pk.legacy.bridge.Protocol;
import gg.pk.legacy.bridge.SettingsSync;
import gg.pk.legacy.bridge.WsClient;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.cosmetics.Cosmetics;
import gg.pk.legacy.module.Modules;
import gg.pk.legacy.mods.AutoGG;
import gg.pk.legacy.mods.ClickCounter;
import gg.pk.legacy.mods.Compass;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LegacyCoreTest {
    @Test
    void helloMatchesBridgeDoc() {
        JsonObject h = Protocol.hello("tok", "0.5.1-legacy");
        assertEquals("hello", h.get("type").getAsString());
        assertEquals("pk-client", h.get("client").getAsString());
        assertEquals("1.8.9", h.get("minecraft").getAsString());
        assertEquals(2, h.get("protocol").getAsInt());
        assertEquals("tok", h.get("token").getAsString());
    }

    @Test
    void parseRejectsJunk() {
        assertNull(Protocol.parse("nope"));
        assertNull(Protocol.parse("[1,2]"));
        assertNull(Protocol.parse("{\"type\":5}"));
        assertNotNull(Protocol.parse("{\"type\":\"hello.ok\",\"features\":[\"skin.apply\"]}"));
        assertTrue(Protocol.features(Protocol.parse("{\"type\":\"hello.ok\",\"features\":[\"skin.apply\",\"pk.players\"]}")).contains("pk.players"));
    }

    @Test
    void lookupDedupesAndLimits() {
        List<String> ids = new ArrayList<String>();
        ids.add("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        ids.add("069A79F444E94726A5BEFCA90E38AAF5");
        ids.add("bad");
        JsonObject o = Protocol.playersLookup("r1", ids);
        assertEquals(1, o.getAsJsonArray("uuids").size());
        assertEquals("069a79f444e94726a5befca90e38aaf5", o.getAsJsonArray("uuids").get(0).getAsString());
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 101; i++) many.add(String.format("%032x", i));
        assertNull(Protocol.playersLookup("r2", many));
        assertNull(Protocol.playersLookup("r3", Arrays.asList("x")));
    }

    @Test
    void skinPngChecks() {
        byte[] png = new byte[33];
        png[0] = (byte) 0x89; png[1] = 'P'; png[2] = 'N'; png[3] = 'G';
        png[19] = 64; png[23] = 64;
        assertNull(Protocol.checkSkinPng(png));
        png[23] = 32;
        assertNull(Protocol.checkSkinPng(png));
        png[23] = 48;
        assertEquals("bad_size", Protocol.checkSkinPng(png));
        assertEquals("not_png", Protocol.checkSkinPng(new byte[40]));
        assertEquals("missing_png", Protocol.checkSkinPng(null));
        assertEquals("too_big", Protocol.checkSkinPng(new byte[Protocol.MAX_SKIN_PNG_BYTES + 1]));
    }

    @Test
    void pkProfileAndAccounts() {
        Protocol.PkProfile p = Protocol.pkProfile(Protocol.parse("{\"type\":\"pk.profile\",\"signedIn\":true,\"pkUsername\":\"MRReal\",\"role\":\"OWNER\",\"level\":7}"));
        assertTrue(p.signedIn);
        assertEquals("owner", p.role);
        assertEquals(Integer.valueOf(7), p.level);
        assertFalse(Protocol.pkProfile(Protocol.parse("{\"type\":\"pk.profile\",\"signedIn\":false}")).signedIn);
        List<Protocol.Account> a = Protocol.accounts(Protocol.parse("{\"type\":\"account.list\",\"accounts\":[{\"uuid\":\"069a79f444e94726a5befca90e38aaf5\",\"name\":\"Notch\",\"active\":true},{\"uuid\":\"x\",\"name\":\"bad\"}]}"));
        assertEquals(1, a.size());
        assertTrue(a.get(0).active);
    }

    @Test
    void settingsTooBigRefused() {
        JsonObject s = new JsonObject();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 70000; i++) sb.append('a');
        s.addProperty("big", sb.toString());
        assertNull(Protocol.clientSettingsSet(s));
    }

    @Test
    void settingsSyncDebouncesAndNeverEchoes() {
        final List<String> sent = new ArrayList<String>();
        SettingsSync sync = new SettingsSync(new SettingsSync.Sender() {
            public boolean send(JsonObject s) { sent.add(s.toString()); return true; }
        });
        final int[] applied = {0};
        sync.setApplier(new SettingsSync.Applier() { public void apply(JsonObject s) { applied[0]++; } });
        JsonObject remote = Protocol.parse("{\"type\":\"x\",\"version\":1}");
        sync.onRemote(remote);
        assertEquals(1, applied[0]);
        assertFalse(sync.tick(10_000));
        assertTrue(sent.isEmpty());
        sync.moduleChanged("zoom", true, 1000);
        assertFalse(sync.tick(1100));
        assertTrue(sync.tick(1300));
        assertEquals(1, sent.size());
        assertTrue(sent.get(0).contains("\"zoom\""));
        // same object again → nothing to send
        sync.moduleChanged("zoom", true, 2000);
        assertFalse(sync.tick(3000));
    }

    @Test
    void websocketFrameAndAccept() {
        // RFC 6455 §1.3 example
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", WsClient.acceptFor("dGhlIHNhbXBsZSBub25jZQ=="));
        byte[] f = WsClient.frame(0x1, "Hi".getBytes(), new byte[]{1, 2, 3, 4});
        assertEquals((byte) 0x81, f[0]);
        assertEquals((byte) 0x82, f[1]);
        assertEquals('H' ^ 1, f[6]);
        byte[] big = WsClient.frame(0x1, new byte[300], new byte[4]);
        assertEquals((byte) (0x80 | 126), big[1]);
        assertEquals(300, ((big[2] & 0xFF) << 8) | (big[3] & 0xFF));
    }

    @Test
    void modulesSearchAndFavourites() {
        Modules r = new Modules();
        Modules.Bool t = new Modules.Bool() { public boolean get() { return true; } };
        Modules.SetBool s = new Modules.SetBool() { public void set(boolean v) { } };
        r.add(new Modules.Module("zoom", "Zoom", "Hold C to zoom", Modules.Category.VISUAL, "zoom", "spyglass", t, s, null, null));
        r.add(new Modules.Module("fps", "FPS", "Frames", Modules.Category.HUD, "fps", "", t, s, null, null));
        assertEquals(1, r.search(Modules.Category.ALL, "spy").size());
        assertEquals(2, r.search(Modules.Category.ALL, "").size());
        assertEquals(0, r.search(Modules.Category.HUD, "zoom").size());
        assertThrows(IllegalArgumentException.class, new org.junit.jupiter.api.function.Executable() {
            public void execute() { r.add(new Modules.Module("zoom", "Z", "", Modules.Category.VISUAL, "", "", t, s, null, null)); }
        });
        List<String> favs = new ArrayList<String>();
        assertTrue(Modules.toggleFavourite(favs, "fps"));
        assertEquals("fps", Modules.favouritesFirst(r.in(Modules.Category.ALL), favs).get(0).id);
        assertFalse(Modules.toggleFavourite(favs, "fps"));
        Modules.Slider sl = new Modules.Slider("s", 0, 100, 5, "", null, null);
        assertEquals(10, sl.clamp(12));
        assertEquals(100, sl.clamp(400));
    }

    @Test
    void cosmeticsRules() {
        assertEquals(32, Cosmetics.all().size());           // cosmetics v2: shared catalogue, original ten kept
        for (String id : new String[] {"top_hat", "frost_crown", "cat_ears", "headphones", "halo", "scarf", "backpack", "voxel_wings", "orbit", "cube_buddy"})
            assertTrue(Cosmetics.get(id) != null && Cosmetics.get(id).free(), id);
        assertFalse(Cosmetics.canWear("mini_dragon", new java.util.ArrayList<String>()));
        assertTrue(Cosmetics.canWear("mini_dragon", java.util.Arrays.asList("mini_dragon")));
        assertFalse(Cosmetics.canWear("war_banner", new java.util.ArrayList<String>()));   // round 3 items are priced
        assertEquals(1, gg.pk.legacy.cosmetics.CosmeticEngine.frameAt(3, 4, 3));
        assertEquals(9, gg.pk.legacy.cosmetics.CosmeticEngine.animMaterial(8, 3));
        for (gg.pk.legacy.cosmetics.CosmeticEngine.Item it : gg.pk.legacy.cosmetics.CosmeticEngine.catalog().items) {
            gg.pk.legacy.cosmetics.CosmeticEngine.Ctx x = new gg.pk.legacy.cosmetics.CosmeticEngine.Ctx();
            x.t = 37.5f; x.walk = 0.6f; x.effAge = 20f;
            assertTrue(gg.pk.legacy.cosmetics.CosmeticEngine.quadCount(it, x) > 0, it.id);
        }
        Map<String, String> slots = new LinkedHashMap<String, String>();
        assertTrue(Cosmetics.equip(slots, "top_hat"));
        assertTrue(Cosmetics.equip(slots, "cat_ears"));    // same slot replaces
        assertEquals(1, slots.size());
        assertTrue(Cosmetics.worn(slots, "cat_ears"));
        assertFalse(Cosmetics.unequip(slots, "top_hat"));
        assertTrue(Cosmetics.unequip(slots, "cat_ears"));
        Map<String, String> raw = new LinkedHashMap<String, String>();
        raw.put("head", "builtin:frost_crown");
        raw.put("back", "top_hat");                         // wrong slot
        raw.put("cape", "anything");                        // no capes
        Map<String, String> clean = Cosmetics.sanitize(raw);
        assertEquals(1, clean.size());
        assertEquals("frost_crown", clean.get("head"));
        for (Cosmetics.Cosmetic c : Cosmetics.all()) assertFalse(c.id.contains("cape"));
    }

    @Test
    void autoGgRules() {
        assertTrue(AutoGG.isGameEnd("Winner: Steve"));
        assertFalse(AutoGG.isGameEnd("hello"));
        assertEquals("gg", AutoGG.message("/kill"));
        assertEquals("gg", AutoGG.message("  "));
        assertEquals("gg wp", AutoGG.message("gg wp"));
        assertTrue(AutoGG.ready(20000, 0));
        assertFalse(AutoGG.ready(10000, 0));
    }

    @Test
    void cpsAndCompass() {
        ClickCounter c = new ClickCounter();
        c.click(0); c.click(100); c.click(900);
        assertEquals(3, c.cps(950));
        assertEquals(1, c.cps(1500));
        assertEquals("S", Compass.cardinal(0));
        assertEquals("W", Compass.cardinal(90));
        assertEquals("N", Compass.cardinal(-180));
        assertEquals("E", Compass.cardinal(270));
        assertEquals("-Z", Compass.axis(180));
    }

    @Test
    void configRoundTripKeepsDefaults() {
        PkConfig c = PkConfig.fromJson("{\"zoomFactor\":6,\"hud\":{\"fps\":{\"enabled\":false,\"x\":0.5,\"y\":0.5,\"scale\":2}}}");
        assertEquals(6, c.zoomFactor);
        assertFalse(c.widget("fps").enabled);
        assertTrue(c.widget("keystrokes").enabled);         // default filled in
        assertFalse(c.motionBlur);                          // motion blur off by default
        assertEquals("#7C83F7", c.accent);                  // indigo
        PkConfig back = PkConfig.fromJson(PkConfig.toJson(c));
        assertEquals(2f, back.widget("fps").scale, 0.001);
    }
}
