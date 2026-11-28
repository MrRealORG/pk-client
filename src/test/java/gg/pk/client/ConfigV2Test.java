package gg.pk.client;

import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.HudPresets;
import gg.pk.client.link.PkLink;
import gg.pk.client.menu.Playstyles;
import gg.pk.client.mods.AutoGG;
import gg.pk.client.mods.Crosshair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ConfigV2Test {
    @TempDir Path dir;

    @Test
    void saveLoadRoundTripAndSyncHook() throws Exception {
        Path f = dir.resolve("pk-client.json");
        PkConfig.load(f);
        AtomicReference<String> synced = new AtomicReference<>();
        PkLink.setSettingsSync(synced::set);
        try {
            PkConfig c = PkConfig.get();
            c.favourites.add("autogg");
            c.lowFire = true;
            c.lowFireAmount = 60;
            c.hudGridSize = 8;
            PkConfig.save();
            assertNotNull(synced.get());
            assertTrue(synced.get().contains("\"lowFireAmount\": 60"));
            PkConfig.load(f);
            PkConfig d = PkConfig.get();
            assertTrue(d.lowFire);
            assertEquals(60, d.lowFireAmount);
            assertEquals(8, d.hudGridSize);
            assertTrue(d.favourites.contains("autogg"));
        } finally {
            PkLink.setSettingsSync(null);
        }
    }

    @Test
    void sanitisesHandEditedFile() throws Exception {
        Path f = dir.resolve("pk-client.json");
        Files.writeString(f, "{\"lowFireAmount\": 500, \"hudGridSize\": 0, \"autoGGText\": \"/kill\", \"playstyle\": \"cheat\","
                + " \"favourites\": [\"fps\", null, \"Bad Id\", \"fps\"], \"freelookServers\": false}");
        PkConfig.load(f);
        PkConfig c = PkConfig.get();
        assertEquals(80, c.lowFireAmount);
        assertEquals(2, c.hudGridSize);
        assertEquals("gg", c.autoGGText);           // never a command
        assertEquals("", c.playstyle);
        assertEquals(java.util.List.of("fps"), c.favourites);
    }

    @Test
    void brokenFileFallsBackToDefaults() throws Exception {
        Path f = dir.resolve("pk-client.json");
        Files.writeString(f, "{ not json");
        PkConfig.load(f);
        assertFalse(PkConfig.get().freelookServers);   // freelook off on servers by default
        assertFalse(PkConfig.get().firstLaunchDone);
    }

    @Test
    void presetsAndPlaystyles() {
        PkConfig.load(dir.resolve("x.json"));
        HudPresets.apply(HudPresets.STREAMER);
        PkConfig c = PkConfig.get();
        assertFalse(c.hudCoords);
        assertFalse(c.hudServer);
        assertTrue(c.hudKeystrokes);
        assertEquals("streamer", c.hudPreset);
        Playstyles.apply("pvp");
        assertTrue(c.crosshairCustom && c.hudCps && c.lowFire);
        assertTrue(c.firstLaunchDone);
        assertEquals("pvp", c.playstyle);
        assertTrue(Playstyles.wantsLightVideo("performance"));
    }

    @Test
    void linkDefaultsAreOffline() {
        PkLink.setBridgeStatus(null);
        assertFalse(PkLink.connected());
        assertNull(PkLink.profile());
        assertTrue(PkLink.party().isEmpty());
        PkLink.setPartySource(() -> { throw new IllegalStateException(); });
        assertTrue(PkLink.party().isEmpty());          // a failing source never breaks the HUD
        PkLink.setPartySource(null);
    }

    @Test
    void autoGgAndDynamicCrosshair() {
        assertTrue(AutoGG.isGameEnd("                Winner: Red Team"));
        assertTrue(AutoGG.isGameEnd("1st Killer - Steve"));
        assertFalse(AutoGG.isGameEnd("<Steve> who is the winner here"));
        assertFalse(AutoGG.ready(10_000, 0));
        assertTrue(AutoGG.ready(15_000, 0));
        assertEquals(0, Crosshair.spread(false, 9, 0));
        assertEquals(0, Crosshair.spread(true, 0, 1f));
        assertTrue(Crosshair.spread(true, 5.6, 1f) > 0);
        assertTrue(Crosshair.spread(true, 100, 0f) <= 6);
    }
}
