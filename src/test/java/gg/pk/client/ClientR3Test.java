package gg.pk.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.pk.client.hud.SessionClock;
import gg.pk.client.mods.CoordFormat;
import gg.pk.client.mods.DurabilityMath;
import gg.pk.client.net.ReconnectPlan;
import gg.pk.client.perf.CullRules;
import gg.pk.client.perf.FpsRules;
import gg.pk.client.presets.Presets;
import gg.pk.client.share.ShareRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Client r3: dynamic FPS, entity culling, durability alert, coordinate share, reconnect, screenshot share, session. */
class ClientR3Test {

    // ---- Dynamic FPS
    @Test
    void dynamicFpsOnlyEverLowersTheCap() {
        // focused, active: untouched
        assertEquals(144, FpsRules.limit(144, true, true, false, 0, true, 30, 1, true, 3, 15));
        // background
        assertEquals(30, FpsRules.limit(144, true, false, false, 0, true, 30, 1, true, 3, 15));
        // never raises a lower player cap
        assertEquals(20, FpsRules.limit(20, true, false, false, 0, true, 30, 1, true, 3, 15));
        // minimised wins
        assertEquals(1, FpsRules.limit(144, true, false, true, 0, true, 30, 1, true, 3, 15));
        // idle in a world after 3 minutes
        assertEquals(15, FpsRules.limit(144, true, true, false, 3 * 60_000L, true, 30, 1, true, 3, 15));
        assertEquals(144, FpsRules.limit(144, true, true, false, 3 * 60_000L - 1, true, 30, 1, true, 3, 15));
        // idle rule only in a world
        assertEquals(144, FpsRules.limit(144, true, true, false, 10 * 60_000L, false, 30, 1, true, 3, 15));
        // off: vanilla value as is
        assertEquals(144, FpsRules.limit(144, false, false, true, 999_999, true, 30, 1, true, 3, 15));
        // "unlimited"/0 from vanilla is treated as unlimited, then capped
        assertEquals(30, FpsRules.limit(0, true, false, false, 0, true, 30, 1, true, 3, 15));
        // silly values are clamped to sane floors
        assertEquals(5, FpsRules.limit(144, true, false, false, 0, true, 0, 0, true, 3, 15));
    }

    @Test
    void backgroundVolume() {
        assertEquals(1f, FpsRules.volume(true, true, 0));
        assertEquals(0.5f, FpsRules.volume(true, false, 50));
        assertEquals(0f, FpsRules.volume(true, false, -5));
        assertEquals(1f, FpsRules.volume(false, false, 0));
        assertEquals("Minimised: 1 FPS", FpsRules.describe(false, true, 0, 1));
    }

    // ---- Entity culling
    @Test
    void cullingNeverHidesPlayersAndRespectsDistances() {
        double far = 200 * 200;
        assertFalse(CullRules.cull(true, CullRules.Kind.PLAYER, far, 8, 8, 8, 8, 8));
        assertFalse(CullRules.cull(true, CullRules.Kind.NEVER, far, 8, 8, 8, 8, 8));
        assertFalse(CullRules.cull(false, CullRules.Kind.ITEM, far, 8, 8, 8, 8, 8));
        assertTrue(CullRules.cull(true, CullRules.Kind.ITEM, 33 * 33, 32, 48, 48, 96, 48));
        assertFalse(CullRules.cull(true, CullRules.Kind.ITEM, 32 * 32, 32, 48, 48, 96, 48));
        assertTrue(CullRules.cull(true, CullRules.Kind.ARMOR_STAND, 49 * 49, 32, 48, 48, 96, 48));
        assertTrue(CullRules.cull(true, CullRules.Kind.MOB, 97 * 97, 32, 48, 48, 96, 48));
        assertFalse(CullRules.cull(true, CullRules.Kind.MOB, 97 * 97, 32, 48, 48, CullRules.OFF, 48));   // 128 = never
        assertTrue(CullRules.cull(true, CullRules.Kind.OTHER, 9 * 9, 32, 48, 48, 96, 1));                // floor of 8 blocks
        assertFalse(CullRules.cull(true, null, far, 8, 8, 8, 8, 8));
    }

    // ---- Durability alert
    @Test
    void durabilityAlertFiresOnceWhenCrossing() {
        assertEquals(-1, DurabilityMath.percentLeft(0, 0));
        assertEquals(100, DurabilityMath.percentLeft(250, 0));
        assertEquals(10, DurabilityMath.percentLeft(250, 225));
        assertEquals(0, DurabilityMath.percentLeft(250, 999));
        assertTrue(DurabilityMath.crossed(11, 10, 10));
        assertFalse(DurabilityMath.crossed(10, 9, 10));      // already warned
        assertFalse(DurabilityMath.crossed(50, 40, 10));
        assertTrue(DurabilityMath.crossed(-2, 5, 10));       // picked up an item that is already low
        assertFalse(DurabilityMath.crossed(-2, -1, 10));     // no durability
        assertEquals("Diamond Pickaxe is at 7% durability", DurabilityMath.label("Diamond Pickaxe", 7));
    }

    // ---- Coordinate share
    @Test
    void coordinatesLikeF3() {
        assertEquals("X 120 / Y 64 / Z -341 (Overworld)", CoordFormat.format(120.7, 64.0, -340.2, "minecraft:overworld"));
        assertEquals("Nether", CoordFormat.dimension("minecraft:the_nether"));
        assertEquals("End", CoordFormat.dimension("minecraft:the_end"));
        assertEquals("Mining world", CoordFormat.dimension("myserver:mining_world"));
        assertEquals("Unknown", CoordFormat.dimension(null));
        assertEquals("ab", CoordFormat.forChat("a\nb"));
        assertEquals(256, CoordFormat.forChat("x".repeat(400)).length());
    }

    // ---- Reconnect
    @Test
    void reconnectBacksOffAndStopsAfterBans() {
        assertEquals(5, ReconnectPlan.delaySeconds(5, 0));
        assertEquals(10, ReconnectPlan.delaySeconds(5, 1));
        assertEquals(15, ReconnectPlan.delaySeconds(5, 2));
        assertEquals(-1, ReconnectPlan.delaySeconds(5, 3));
        assertEquals(3, ReconnectPlan.delaySeconds(1, 0));
        assertTrue(ReconnectPlan.allowedFor(null));
        assertTrue(ReconnectPlan.allowedFor("Server closed"));
        assertTrue(ReconnectPlan.allowedFor("Timed out"));
        assertFalse(ReconnectPlan.allowedFor("You are banned from this server"));
        assertFalse(ReconnectPlan.allowedFor("You are not whitelisted on this server!"));
        assertFalse(ReconnectPlan.allowedFor("You logged in from another location"));
        assertFalse(ReconnectPlan.allowedFor("Kicked by an operator"));
    }

    // ---- Screenshot share (bridge §11)
    @Test
    void screenshotShareMessage() {
        JsonObject o = ShareRequest.build("pkc-shot-1", "/home/a/.minecraft/screenshots/2026-12-20_12.00.00.png",
                "2026-12-20_12.00.00.png", 123456, 1920, 1080, "1.21.4", null);
        assertEquals("screenshot.share", o.get("type").getAsString());
        assertEquals("pkc-shot-1", o.get("id").getAsString());
        assertEquals(1920, o.get("width").getAsInt());
        assertFalse(o.has("server"));
        assertNull(ShareRequest.check("a.png", 10));
        assertNotNull(ShareRequest.check("a.jpg", 10));
        assertNotNull(ShareRequest.check("../a.png", 10));
        assertNotNull(ShareRequest.check("a.png", 0));
        assertNotNull(ShareRequest.check("a.png", ShareRequest.MAX_BYTES + 1));
        ShareRequest.Result r = ShareRequest.parse(JsonParser.parseString(
                "{\"type\":\"screenshot.share.result\",\"id\":\"pkc-shot-1\",\"ok\":true,\"url\":\"http://evil\"}").getAsJsonObject());
        assertTrue(r.ok());
        assertEquals("Sent to PK Launcher.", r.message());
        assertNull(r.url());   // only https links are kept
        ShareRequest.Result bad = ShareRequest.parse(JsonParser.parseString("{\"ok\":false,\"message\":\"Gallery full\"}").getAsJsonObject());
        assertFalse(bad.ok());
        assertEquals("Gallery full", bad.message());
    }

    // ---- Session HUD
    @Test
    void sessionClock() {
        SessionClock.tick(null, 0);
        assertEquals(-1, SessionClock.sinceMs(10));
        SessionClock.tick("mp:play.example.net", 1_000);
        SessionClock.tick("mp:play.example.net", 50_000);
        assertEquals(64_000, SessionClock.sinceMs(65_000));
        SessionClock.tick("sp:World", 70_000);   // another world restarts the timer
        assertEquals(0, SessionClock.sinceMs(70_000));
        assertEquals("0:42", SessionClock.format(42_000));
        assertEquals("12:05", SessionClock.format(725_000));
        assertEquals("1:02:33", SessionClock.format(3_753_000));
        assertEquals("-", SessionClock.format(-1));
        SessionClock.tick(null, 0);
    }

    // ---- Presets never flip the player's own performance / safety switches
    @Test
    void presetsLeaveR3SwitchesAlone() {
        for (String id : new String[]{"dynamicfps", "entitycull", "reconnect", "screenshotshare", "coordshare", "menustyle"})
            assertFalse(Presets.managed(id, false), id);
        assertTrue(Presets.managed("durability", false));
        assertTrue(Presets.PVP.on().contains("durability"));
        assertTrue(Presets.SURVIVAL.on().contains("session"));
    }
}
