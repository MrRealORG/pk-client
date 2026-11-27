package gg.pk.client;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.Freelook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PkConfigSafetyTest {
    @TempDir
    Path tempDir;

    @Test
    void freelookIsOffOnServersByDefault() {
        PkConfig.load(tempDir.resolve("new-config.json"));
        assertFalse(PkConfig.get().freelookServers);
        assertFalse(Freelook.allowed(PkConfig.get().freelook, true, PkConfig.get().freelookServers));
        assertTrue(Freelook.allowed(PkConfig.get().freelook, false, PkConfig.get().freelookServers));
    }

    @Test
    void migratesTheOldUnsafeDefaultToOptOut() throws IOException {
        Path file = tempDir.resolve("legacy-config.json");
        Files.writeString(file, "{\"freelookServers\":true}");

        PkConfig.load(file);

        assertFalse(PkConfig.get().freelookServers);
        assertTrue(Files.readString(file).contains("\"serverSafetyVersion\": 1"));
    }

    @Test
    void migratesAnOlderExplicitSafetyVersion() throws IOException {
        Path file = tempDir.resolve("old-version-config.json");
        Files.writeString(file, "{\"freelookServers\":true,\"serverSafetyVersion\":0}");

        PkConfig.load(file);

        assertFalse(PkConfig.get().freelookServers);
        assertTrue(Files.readString(file).contains("\"serverSafetyVersion\": 1"));
    }

    @Test
    void keepsAnExplicitAllowListChoiceFromTheCurrentSchema() throws IOException {
        Path file = tempDir.resolve("current-config.json");
        Files.writeString(file, "{\"freelookServers\":true,\"serverSafetyVersion\":1}");

        PkConfig.load(file);

        assertTrue(PkConfig.get().freelookServers);
    }
}
