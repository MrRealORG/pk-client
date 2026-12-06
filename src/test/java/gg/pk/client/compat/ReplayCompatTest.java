package gg.pk.client.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** ReplayMod detection by class name (works without ReplayMod installed). */
class ReplayCompatTest {
    @Test
    void recognisesReplayModAndJGuiClasses() {
        assertTrue(ReplayCompat.isReplayClassName("com.replaymod.replay.camera.CameraEntity"));
        assertTrue(ReplayCompat.isReplayClassName("com.replaymod.lib.de.johni0702.minecraft.gui.container.AbstractGuiScreen$MinecraftGuiScreen"));
        assertTrue(ReplayCompat.isReplayClassName("de.johni0702.minecraft.gui.container.GuiScreen"));
        assertFalse(ReplayCompat.isReplayClassName("net.minecraft.client.gui.screen.TitleScreen"));
        assertFalse(ReplayCompat.isReplayClassName("gg.pk.client.screen.PkPauseScreen"));
        assertFalse(ReplayCompat.isReplayClassName(null));
    }

    @Test
    void notLoadedMeansNoReplay() {
        ReplayCompat.forceLoaded(false);
        try {
            assertFalse(ReplayCompat.loaded());
            assertFalse(ReplayCompat.inReplay());
            assertFalse(ReplayCompat.hideOverlays());
            assertFalse(ReplayCompat.isReplayScreen(null));
        } finally {
            ReplayCompat.forceLoaded(null);
        }
    }
}
