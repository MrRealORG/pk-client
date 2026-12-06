package gg.pk.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.pk.client.chat.ChatSearch;
import gg.pk.client.clip.ClipRequest;
import gg.pk.client.config.PkConfig;
import gg.pk.client.emotes.EmoteSync;
import gg.pk.client.emotes.Emotes;
import gg.pk.client.hud.HungerMath;
import gg.pk.client.minimap.MinimapGuard;
import gg.pk.client.minimap.MinimapMath;
import gg.pk.client.mods.DamageTweaks;
import gg.pk.client.presets.Presets;
import gg.pk.client.store.ContentFilter;
import gg.pk.client.store.StoreBridge;
import gg.pk.client.streamer.Streamer;
import gg.pk.client.tablist.TabTweaks;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Client v4: presets, store filter, emotes, hunger maths, streamer mode, tab list, chat search, mini-map, clips. */
class ClientV4Test {

    /** Module ids registered in PkModules (read from the source, the registry itself needs a running game). */
    static Set<String> moduleIds() throws Exception {
        String src = Files.readString(Path.of("src/main/java/gg/pk/client/menu/PkModules.java"));
        Set<String> ids = new HashSet<>();
        Matcher m = Pattern.compile("r\\.add\\((?:m|new Module)\\(\"([a-z0-9_]+)\"").matcher(src);
        while (m.find()) ids.add(m.group(1));
        return ids;
    }

    // ---------------------------------------------------------------- 1 presets

    @Test
    void builtInPresetsOnlyNameRealModules() throws Exception {
        Set<String> ids = moduleIds();
        assertTrue(ids.containsAll(Set.of("presets", "store", "emotes", "oldanim", "hunger", "arrows", "packs", "helditem",
                "hotbar", "tablist", "damage", "streamer", "chatsearch", "minimap", "clip")), "v4 modules registered");
        assertEquals(5, Presets.BUILT_IN.size());
        for (Presets.Preset p : Presets.BUILT_IN) {
            for (String id : p.on()) {
                assertTrue(ids.contains(id), p.id() + " names unknown module " + id);
                assertTrue(Presets.managed(id, false), p.id() + " switches a module presets must not touch: " + id);
            }
        }
        assertEquals(List.of("pvp", "survival", "building", "minimal", "recording"), Presets.BUILT_IN.stream().map(Presets.Preset::id).toList());
    }

    @Test
    void presetsNeverTouchCosmeticsMinimapOrChatSenders() {
        assertFalse(Presets.managed("minimap", false));
        assertFalse(Presets.managed("autogg", false));
        assertFalse(Presets.managed("cos_top_hat", false));
        assertFalse(Presets.managed("anything", true));
        assertFalse(Presets.managed("togglesprint", false));
        assertTrue(Presets.managed("fps", false));
        for (Presets.Preset p : Presets.BUILT_IN) assertFalse(p.on().contains("minimap"), "mini-map stays the player's choice");
    }

    @Test
    void presetPlanCaptureAndChanges() {
        List<String> managed = List.of("fps", "cps", "coords");
        Map<String, Boolean> plan = Presets.plan(List.of("fps", "ghost"), managed);
        assertEquals(Map.of("fps", true, "cps", false, "coords", false), plan);
        Map<String, Boolean> now = Map.of("fps", true, "cps", true, "coords", false);
        assertEquals(1, Presets.changes(plan, now));
        assertEquals(List.of("fps"), Presets.capture(plan));
        // streamer mode: Recording turns it on, other presets leave it alone
        assertFalse(Presets.plan(List.of("fps"), List.of("fps", "streamer")).containsKey("streamer"));
        assertEquals(Boolean.TRUE, Presets.plan(Presets.RECORDING.on(), List.of("fps", "streamer")).get("streamer"));
    }

    @Test
    void presetNamesAreCleaned() {
        assertEquals("My PvP", Presets.cleanName("  My\u00a7c   PvP \n"));
        assertNull(Presets.cleanName("   "));
        assertEquals(24, Presets.cleanName("x".repeat(60)).length());
        assertEquals("My preset 2", Presets.nextName(Set.of("My preset 1")));
    }

    @Test
    void configSanitisesV4Values() {
        PkConfig c = new PkConfig();
        assertFalse(c.minimap, "mini-map is OFF by default");
        assertFalse(c.oldAnimations);
        assertFalse(c.streamerMode);
        c.minimapSize = 9999; c.minimapZoom = 0; c.clipSeconds = 1; c.hurtCam = 400; c.critParticles = -3;
        c.tabSort = "random"; c.storeTab = "cheats"; c.streamerAlias = " \u0007 "; c.heldItemFadeSeconds = 99;
        for (int i = 0; i < 20; i++) c.customPresets.put("P" + i, new ArrayList<>(List.of("fps", "BAD ID", "fps")));
        c.customPresets.put("   ", List.of("fps"));
        c.sanitize();
        assertEquals(160, c.minimapSize);
        assertEquals(1, c.minimapZoom);
        assertEquals(10, c.clipSeconds);
        assertEquals(100, c.hurtCam);
        assertEquals(0, c.critParticles);
        assertEquals("vanilla", c.tabSort);
        assertEquals("mod", c.storeTab);
        assertEquals("You", c.streamerAlias);
        assertEquals(10, c.heldItemFadeSeconds);
        assertEquals(Presets.MAX_CUSTOM, c.customPresets.size());
        assertEquals(List.of("fps"), c.customPresets.get("P0"));
    }

    // ---------------------------------------------------------------- 2 content store

    @Test
    void storeHidesCheats() {
        assertFalse(ContentFilter.allowed("xray-ultimate", "XRay Ultimate", "See ores", null));
        assertFalse(ContentFilter.allowed("some-pack", "Ore Pack", "An x-ray resource pack", null));
        assertFalse(ContentFilter.allowed("meteor-client", "Meteor Client", "Utility mod", null));
        assertFalse(ContentFilter.allowed("auto-clicker", "Clicker", "", null));
        assertFalse(ContentFilter.allowed("totem-helper", "Totem Helper", "Auto totem for PvP", null));
        assertFalse(ContentFilter.allowed("box", "Box ESP", "", null));
        assertFalse(ContentFilter.allowed("ok", "Fine", "", List.of("cheats")));
        assertTrue(ContentFilter.allowed("sodium", "Sodium", "The fastest rendering optimization mod", List.of("optimization")));
        assertTrue(ContentFilter.allowed("faithful-32x", "Faithful 32x", "Especially esports friendly", null), "'esp' inside a word is fine");
        assertTrue(ContentFilter.allowed("complementary-reimagined", "Complementary Shaders", "Shaders for Iris", null));
    }

    @Test
    void storeBridgeMessages() {
        JsonObject m = StoreBridge.install("r1", "AANobbMI", "mod", "1.21.4");
        assertEquals("content.install", m.get("type").getAsString());
        assertEquals("fabric", m.get("loader").getAsString());
        assertFalse(StoreBridge.install("r2", "x", "shader", "1.21.4").has("loader"));
        StoreBridge.Result r = StoreBridge.parse(JsonParser.parseString("{\"type\":\"content.install.result\",\"id\":\"r1\",\"ok\":true,\"restartRequired\":true}").getAsJsonObject());
        assertTrue(r.ok());
        assertTrue(r.restartRequired());
        assertEquals("Installed, restart to use", r.message());
        assertFalse(StoreBridge.parse(JsonParser.parseString("{\"id\":\"r9\"}").getAsJsonObject()).ok());
    }

    // ---------------------------------------------------------------- 3 emotes

    @Test
    void eightEmotesWithPoses() {
        assertEquals(List.of("wave", "dance", "clap", "point", "facepalm", "sit", "shrug", "salute"), Emotes.ALL.stream().map(Emotes.Emote::id).toList());
        for (Emotes.Emote e : Emotes.ALL) {
            for (float t = 0; t < Math.min(6f, e.seconds()); t += 0.1f) {
                Emotes.Pose p = Emotes.pose(e.id(), t);
                assertNotNull(p, e.id());
                for (float[] a : new float[][]{p.head(), p.body(), p.rightArm(), p.leftArm(), p.rightLeg(), p.leftLeg()}) {
                    if (a == null) continue;
                    assertEquals(3, a.length);
                    for (float v : a) assertTrue(Float.isFinite(v) && Math.abs(v) <= Math.PI + 0.01, e.id() + " angle " + v);
                }
            }
        }
        assertNull(Emotes.pose("griddy", 0));
        assertTrue(Emotes.pose("sit", 1).drop() > 0, "sit lowers the body");
    }

    @Test
    void emoteTimingAndBlend() {
        Emotes.Emote wave = Emotes.get("wave");
        assertTrue(Emotes.playing(wave, 0.5f));
        assertFalse(Emotes.playing(wave, wave.seconds() + 0.01f));
        assertEquals(0f, Emotes.weight(wave, 0f), 1e-6);
        assertEquals(1f, Emotes.weight(wave, 1f), 1e-6);
        assertTrue(Emotes.weight(wave, wave.seconds() - 0.05f) < 1f, "eases out");
        Emotes.Emote sit = Emotes.get("sit");
        assertTrue(Emotes.playing(sit, 20f), "loops");
        assertFalse(Emotes.playing(sit, Emotes.LOOP_LIMIT + 1));
        assertEquals(5f, Emotes.mix(0f, 10f, 0.5f), 1e-6);
    }

    @Test
    void emoteWheelSlices() {
        assertEquals(-1, Emotes.slice(1, 1, 8, 20));          // centre
        assertEquals(0, Emotes.slice(0, -100, 8, 20));        // up
        assertEquals(2, Emotes.slice(100, 0, 8, 20));         // right
        assertEquals(4, Emotes.slice(0, 100, 8, 20));         // down
        assertEquals(6, Emotes.slice(-100, 0, 8, 20));        // left
        assertEquals(1, Emotes.slice(70, -70, 8, 20));        // up-right
    }

    @Test
    void emoteSyncNeverTrustsTheWire() {
        JsonObject play = EmoteSync.play("wave", "mc.example.net");
        assertEquals("emote.play", play.get("type").getAsString());
        assertEquals("wave", play.get("emote").getAsString());
        EmoteSync.Played p = EmoteSync.parse(JsonParser.parseString("{\"type\":\"emote.played\",\"uuid\":\"069a79f4-44e9-4726-a5be-fca90e38aaf5\",\"emote\":\"dance\"}").getAsJsonObject());
        assertNotNull(p);
        assertEquals("dance", p.emote());
        assertNull(EmoteSync.parse(JsonParser.parseString("{\"uuid\":\"069a79f4-44e9-4726-a5be-fca90e38aaf5\",\"emote\":\"crash_the_game\"}").getAsJsonObject()));
        assertNull(EmoteSync.parse(JsonParser.parseString("{\"uuid\":\"nope\",\"emote\":\"wave\"}").getAsJsonObject()));
    }

    // ---------------------------------------------------------------- 5 hunger, durability

    @Test
    void saturationShanks() {
        assertArrayEquals(new int[]{2, 2, 1, 0, 0, 0, 0, 0, 0, 0}, HungerMath.saturation(5f));
        assertArrayEquals(new int[10], HungerMath.saturation(0f));
        assertArrayEquals(new int[]{2, 2, 2, 2, 2, 2, 2, 2, 2, 2}, HungerMath.saturation(25f));
        assertArrayEquals(new int[]{2, 2, 2, 2, 2, 2, 2, 1, 0, 0}, HungerMath.afterEating(9, 6));
        assertFalse(HungerMath.changes(9, 6, 0));     // already full
        assertTrue(HungerMath.changes(9, 6, 4));      // half -> full
        assertTrue(HungerMath.changes(9, 6, 7));
        assertFalse(HungerMath.changes(9, 6, 8));
        assertEquals(20f, HungerMath.saturationAfter(18, 19f, 8, 12.8f), 1e-6);
        assertEquals(50, HungerMath.durabilityPercent(100, 50));
        assertEquals(-1, HungerMath.durabilityPercent(0, 0));
        float a = HungerMath.pulse(1234);
        assertTrue(a >= 0.34f && a <= 0.86f);
    }

    // ---------------------------------------------------------------- 7 streamer mode

    @Test
    void streamerReplacesWholeNamesOnly() {
        assertEquals("<You> hi, You!", Streamer.replaceName("<Steve> hi, steve!", "Steve", "You"));
        assertEquals("Steven joined", Streamer.replaceName("Steven joined", "Steve", "You"));
        assertEquals("You killed Alex", Streamer.replaceName("Steve killed Alex", "Steve", "You"));
        assertTrue(Streamer.containsName("gg Steve", "Steve"));
        assertFalse(Streamer.containsName("gg Steven", "Steve"));
        assertEquals("Streamer", Streamer.cleanAlias("Streamer"));
        assertEquals("You", Streamer.cleanAlias(""));
        assertTrue(Streamer.isPositionLine("XYZ: 1.000 / 64.00000 / 2.000"));
        assertTrue(Streamer.isPositionLine("Block: 1 64 2 [1 0 2]"));
        assertFalse(Streamer.isPositionLine("Minecraft 1.21.4 (fabric)"));
    }

    // ---------------------------------------------------------------- 8 tab list

    @Test
    void tabPingAndSort() {
        assertEquals("?", TabTweaks.pingText(0));
        assertEquals("42", TabTweaks.pingText(42));
        assertNotEquals(TabTweaks.pingColor(30), TabTweaks.pingColor(400));
        record P(String name, int ping) {}
        List<P> l = new ArrayList<>(List.of(new P("zed", 20), new P("Amy", 0), new P("bob", 90)));
        TabTweaks.sort(l, "name", P::name, P::ping);
        assertEquals(List.of("Amy", "bob", "zed"), l.stream().map(P::name).toList());
        TabTweaks.sort(l, "ping", P::name, P::ping);
        assertEquals(List.of("zed", "bob", "Amy"), l.stream().map(P::name).toList(), "unknown ping last");
    }

    // ---------------------------------------------------------------- 10 damage

    @Test
    void particleMultiplier() {
        assertEquals(0, DamageTweaks.emitters(0, 0.0));
        assertEquals(1, DamageTweaks.emitters(100, 0.99));
        assertEquals(3, DamageTweaks.emitters(250, 0.1));
        assertEquals(2, DamageTweaks.emitters(250, 0.9));
        assertEquals(5, DamageTweaks.emitters(9999, 0.0));
        assertEquals(0.5, DamageTweaks.tilt(50), 1e-9);
    }

    // ---------------------------------------------------------------- 11 chat search

    @Test
    void chatSearchMatchesAllWords() {
        List<String> lines = List.of("[12:00] <Amy> meet at spawn", "<Bob> spawn is busy", "Amy joined the game");
        assertEquals(List.of(0, 1), ChatSearch.filter(lines, "SPAWN"));
        assertEquals(List.of(0), ChatSearch.filter(lines, "amy spawn"));
        assertEquals(List.of(0, 1, 2), ChatSearch.filter(lines, "  "));
        assertEquals(14, ChatSearch.firstHit(lines.get(0), "meet"));
    }

    // ---------------------------------------------------------------- 12 mini-map

    @Test
    void minimapHonoursServerSignals() {
        assertTrue(MinimapGuard.isDisableSignal("Welcome! \u00a7n\u00a7o\u00a7m\u00a7i\u00a7n\u00a7i\u00a7m\u00a7a\u00a7p"));
        assertTrue(MinimapGuard.isDisableSignal("\u00a7f\u00a7a\u00a7i\u00a7r\u00a7x\u00a7a\u00a7e\u00a7r\u00a7o"));
        assertTrue(MinimapGuard.isDisableSignal("\u00a73 \u00a76 \u00a73 \u00a76 \u00a73 \u00a76 \u00a7e"));
        assertFalse(MinimapGuard.isDisableSignal("nominimap"));
        assertFalse(MinimapGuard.isDisableSignal("\u00a7aHello"));
        assertFalse(MinimapGuard.isDisableSignal(null));
    }

    @Test
    void minimapMaths() {
        assertTrue(MinimapMath.shade(0x808080, 1) > 0x808080);
        assertTrue(MinimapMath.shade(0x808080, -1) < 0x808080);
        assertEquals(0x808080, MinimapMath.shade(0x808080, 0));
        assertEquals(0xFF332211, MinimapMath.abgr(0x112233));
        assertArrayEquals(new int[]{0, 32}, MinimapMath.rowsForTick(0, 128, 4));
        assertArrayEquals(new int[]{96, 128}, MinimapMath.rowsForTick(3, 128, 4));
        assertArrayEquals(new int[]{0, 32}, MinimapMath.rowsForTick(4, 128, 4));
        assertTrue((MinimapMath.waterDepth(0x4040FF, 10) & 0xFF) < 0xFF);
    }

    @Test
    void minimapCodeHasNoRadarOrCaves() throws Exception {
        String src = Files.readString(Path.of("src/main/java/gg/pk/client/minimap/Minimap.java"));
        assertFalse(src.contains("getEntities") || src.contains("getPlayers") || src.contains("EntityType"), "no entity radar");
        assertTrue(src.contains("Heightmap.Type.WORLD_SURFACE"), "surface only");
    }

    // ---------------------------------------------------------------- 13 quick clip

    @Test
    void clipMessages() {
        JsonObject m = ClipRequest.build("c1", 500, null);
        assertEquals("studio.clip", m.get("type").getAsString());
        assertEquals(120, m.get("seconds").getAsInt());
        assertFalse(m.has("server"));
        ClipRequest.Result r = ClipRequest.parse(JsonParser.parseString("{\"id\":\"c1\",\"ok\":true,\"file\":\"clip.mp4\"}").getAsJsonObject());
        assertTrue(r.ok());
        assertEquals("Clip saved in PK Studio.", r.message());
        assertFalse(ClipRequest.parse(null).ok());
    }

    // ---------------------------------------------------------------- no cheats

    @Test
    void noCheatModulesExist() throws Exception {
        Set<String> ids = moduleIds();
        for (String bad : List.of("xray", "autototem", "autoclicker", "reachhack", "esp", "radar", "killaura", "cavemap"))
            assertFalse(ids.contains(bad), "cheat module " + bad);
    }
}
