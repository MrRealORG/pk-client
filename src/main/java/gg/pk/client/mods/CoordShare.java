package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.Text;

/**
 * Coordinate share (key, unbound by default, or /pkcoords): puts your block position in the chat box so you can
 * send it with Enter, or copies it to the clipboard. It never sends a chat message by itself. Streamer Mode with
 * "hide coordinates" on blocks it.
 */
public final class CoordShare {
    private CoordShare() {}

    public static String current(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return null;
        return CoordFormat.format(mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.world.getRegistryKey().getValue().toString());
    }

    public static void press(MinecraftClient mc) { press(mc, PkConfig.get().coordShareMode); }

    public static void press(MinecraftClient mc, String mode) {
        PkConfig c = PkConfig.get();
        if (!c.coordShare) { mc.inGameHud.setOverlayMessage(Text.literal("Coordinate share is off (PK Settings)"), false); return; }
        if (c.streamerMode && c.streamerHideCoords) { mc.inGameHud.setOverlayMessage(Text.literal("Streamer Mode is hiding your coordinates"), false); return; }
        String s = current(mc);
        if (s == null) return;
        if ("clipboard".equals(mode)) {
            mc.keyboard.setClipboard(s);
            mc.inGameHud.setOverlayMessage(Text.literal("Copied: " + s), false);
        } else {
            mc.setScreen(new ChatScreen(CoordFormat.forChat(s)));
        }
    }
}
