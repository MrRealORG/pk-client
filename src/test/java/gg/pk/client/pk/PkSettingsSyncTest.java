package gg.pk.client.pk;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PkSettingsSyncTest {
    private final List<JsonObject> sent = new ArrayList<>();
    private boolean online = true;
    private final PkSettingsSync sync = new PkSettingsSync(o -> { if (!online) return false; sent.add(o.deepCopy()); return true; });

    private static JsonObject j(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    @Test
    void debouncedAndOnlyWhenChanged() {
        assertTrue(sync.publish(j("{\"version\":1,\"preset\":\"pvp\"}"), 0));
        assertFalse(sync.tick(100), "waits 250 ms");
        assertTrue(sync.publish(j("{\"version\":1,\"preset\":\"max_fps\"}"), 200));
        assertFalse(sync.tick(400));
        assertTrue(sync.tick(450));
        assertEquals(1, sent.size(), "two quick changes = one message");
        assertEquals("max_fps", sent.get(0).get("preset").getAsString());
        sync.publish(j("{\"version\":1,\"preset\":\"max_fps\"}"), 1000);
        assertFalse(sync.tick(2000), "unchanged objects are not sent");
    }

    @Test
    void launcherChangesAreAppliedNotEchoed() {
        List<JsonObject> applied = new ArrayList<>();
        sync.addApplier(o -> {
            applied.add(o);
            sync.publish(j("{\"echo\":true}"), 0); // a module setter reacting to the change must not echo it
        });
        sync.onRemote(j("{\"version\":1,\"modules\":{\"zoom\":{\"enabled\":false}}}"));
        assertEquals(1, applied.size());
        assertFalse(sync.hasPending());
        assertFalse(sync.tick(10_000));
        assertTrue(sent.isEmpty());
        sync.publish(j("{\"version\":1,\"modules\":{\"zoom\":{\"enabled\":false}}}"), 0);
        assertFalse(sync.tick(1_000), "same as what the launcher sent: nothing to send");
    }

    @Test
    void moduleChangedMergesIntoTheSharedObject() {
        sync.onRemote(j("{\"version\":1,\"preset\":\"pvp\",\"modules\":{\"zoom\":{\"enabled\":true,\"settings\":{\"level\":3}}}}"));
        assertTrue(sync.moduleChanged("fps_counter", true, j("{\"showLow\":true}"), 0));
        assertTrue(sync.moduleChanged("zoom", false, null, 10));
        assertTrue(sync.tick(300));
        JsonObject s = sent.get(0);
        assertEquals("pvp", s.get("preset").getAsString());
        assertFalse(s.getAsJsonObject("modules").getAsJsonObject("zoom").get("enabled").getAsBoolean());
        assertEquals(3, s.getAsJsonObject("modules").getAsJsonObject("zoom").getAsJsonObject("settings").get("level").getAsInt(),
                "a toggle keeps the module's settings");
        assertTrue(s.getAsJsonObject("modules").getAsJsonObject("fps_counter").getAsJsonObject("settings").get("showLow").getAsBoolean());
        assertFalse(sync.moduleChanged("", true, null, 0));
    }

    @Test
    void offlineKeepsThePendingChange() {
        online = false;
        sync.publish(j("{\"version\":1}"), 0);
        assertFalse(sync.tick(500));
        assertTrue(sync.hasPending());
        online = true;
        assertTrue(sync.tick(600));
        assertFalse(sync.hasPending());
    }

    @Test
    void refusesOversizedObjects() {
        JsonObject big = new JsonObject();
        big.addProperty("x", "y".repeat(70_000));
        assertFalse(sync.publish(big, 0));
        assertNull(sync.current());
    }

    @Test
    void rolesHaveTheirColours() {
        assertEquals(0xFFF2333F, PkRoles.of("owner").background);
        assertEquals("\u265B OWNER", PkRoles.OWNER.badgeText());
        assertEquals(0xFF22B8CF, PkRoles.of("mod").background);
        assertEquals(0xFF2FA35A, PkRoles.of("creator").background);
        assertEquals(PkRoles.MEMBER, PkRoles.of("weird"));
        assertEquals(PkRoles.MEMBER, PkRoles.of(null));
    }
}
