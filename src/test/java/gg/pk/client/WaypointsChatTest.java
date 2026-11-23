package gg.pk.client;

import gg.pk.client.mods.ChatTweaks;
import gg.pk.client.mods.Waypoints;
import gg.pk.client.mods.Waypoints.Waypoint;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WaypointsChatTest {
    @Test
    void distanceText() {
        assertEquals("0 m", Waypoints.distanceText(-5));
        assertEquals("42 m", Waypoints.distanceText(41.6));
        assertEquals("999 m", Waypoints.distanceText(999.2));
        assertEquals("1.3 km", Waypoints.distanceText(1340));
    }

    @Test
    void namesAndDimensions() {
        assertEquals("Waypoint", Waypoints.cleanName("   "));
        assertEquals("Base camp", Waypoints.cleanName("  Base   camp "));
        assertEquals(24, Waypoints.cleanName("x".repeat(60)).length());
        assertEquals("Nether", Waypoints.dimName("minecraft:the_nether"));
        assertEquals("mydim", Waypoints.dimName("mod:mydim"));
        List<Waypoint> l = new ArrayList<>();
        l.add(new Waypoint("Waypoint 1", 0, 0, 0, "minecraft:overworld", 0, false));
        assertEquals("Waypoint 2", Waypoints.nextName(l));
    }

    @Test
    void onlyOneDeathWaypoint() {
        List<Waypoint> l = new ArrayList<>();
        l.add(new Waypoint("Home", 1, 64, 1, "minecraft:overworld", 0xFF0000, false));
        Waypoints.putDeath(l, new Waypoint("x", 5, 70, 5, "minecraft:overworld", 0xFFFFFF, false));
        Waypoints.putDeath(l, new Waypoint("x", 9, 71, 9, "minecraft:the_nether", 0xFFFFFF, false));
        assertEquals(2, l.size());
        assertTrue(l.get(0).death);
        assertEquals(Waypoints.DEATH_NAME, l.get(0).name);
        assertEquals(9, l.get(0).x);
        assertFalse(l.get(1).death);
    }

    @Test
    void reachedUsesBlockCentre() {
        Waypoint w = new Waypoint("a", 10, 64, 10, "minecraft:overworld", 0, true);
        assertTrue(Waypoints.reached(w, 10.5, 64.5, 10.5, 3));
        assertFalse(Waypoints.reached(w, 20, 64, 10, 3));
    }

    @Test
    void projection() {
        assertNull(Waypoints.toScreen(0, 0, 0, -1, 400, 200));
        float[] mid = Waypoints.toScreen(0, 0, 1, 1, 400, 200);
        assertEquals(200f, mid[0], 0.01f);
        assertEquals(100f, mid[1], 0.01f);
        float[] topRight = Waypoints.toScreen(1, 1, 1, 1, 400, 200);
        assertEquals(400f, topRight[0], 0.01f);
        assertEquals(0f, topRight[1], 0.01f);
    }

    @Test
    void jsonRoundTrip() {
        Waypoints.fromJson("{}");
        Waypoints.of("sp:Test").add(new Waypoint("Mine", 1, -2, 3, "minecraft:the_end", 0x38BDF8, false));
        String json = Waypoints.toJson();
        Waypoints.fromJson(json);
        Waypoint w = Waypoints.of("sp:Test").get(0);
        assertEquals("Mine", w.name);
        assertEquals(-2, w.y);
        assertEquals("minecraft:the_end", w.dim);
        assertEquals(0x38BDF8, w.color);
        assertTrue(w.visible);
    }

    @Test
    void chatStamp() {
        assertEquals("[14:05] ", ChatTweaks.stamp(LocalTime.of(14, 5), true));
        assertEquals("[2:05 PM] ", ChatTweaks.stamp(LocalTime.of(14, 5), false));
        assertEquals("[12:00 AM] ", ChatTweaks.stamp(LocalTime.of(0, 0), false));
        assertEquals("[12:30 PM] ", ChatTweaks.stamp(LocalTime.of(12, 30), false));
    }

    @Test
    void chatRepeatsAndCopy() {
        assertEquals("", ChatTweaks.repeatSuffix(1));
        assertEquals(" (x3)", ChatTweaks.repeatSuffix(3));
        assertEquals("<Alex> hi there", ChatTweaks.forCopy("[14:32] <Alex> hi there (x4)"));
        assertEquals("<Alex> hi", ChatTweaks.forCopy("[2:32 PM] <Alex> hi"));
        assertEquals("plain", ChatTweaks.forCopy("plain"));
    }

    @Test
    void mentionNeedsAWholeName() {
        assertTrue(ChatTweaks.mentions("<Sam> hey steve!", "Steve"));
        assertTrue(ChatTweaks.mentions("Steve joined", "Steve"));
        assertFalse(ChatTweaks.mentions("<Sam> hey stevenson", "Steve"));
        assertFalse(ChatTweaks.mentions("nothing", "Steve"));
        assertTrue(ChatTweaks.mentions("stevenson and steve", "Steve"));
    }
}
