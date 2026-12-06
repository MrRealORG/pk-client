package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;

import java.util.Locale;

/**
 * Auto GG: when a server announces the end of a game you are in, say your gg message once. Servers only, at most
 * once every 15 seconds, never a command. Same behaviour major clients ship; it sends one normal chat line.
 */
public final class AutoGG {
    public static final long COOLDOWN_MS = 15_000;
    private static long last;

    /** End-of-game lines used by common minigame servers (lower case, matched anywhere in the line). */
    private static final String[] TRIGGERS = {
            "winner:", "1st killer", "won the game", "you won", "victory!", "game over!", "#1 victory royale",
            "1st place", "the game has ended", "match complete", "you died! want to play again"
    };

    private AutoGG() {}

    /** Pure rule (unit tested): does this server line end a game? */
    public static boolean isGameEnd(String line) {
        if (line == null) return false;
        String l = line.toLowerCase(Locale.ROOT);
        for (String t : TRIGGERS) if (l.contains(t)) return true;
        return false;
    }

    /** Pure rule: may we send now? */
    public static boolean ready(long now, long lastSent) { return now - lastSent >= COOLDOWN_MS; }

    public static void onGameMessage(String line) {
        PkConfig c = PkConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.autoGG || mc.isInSingleplayer() || mc.getNetworkHandler() == null || mc.player == null) return;
        if (!isGameEnd(line)) return;
        long now = System.currentTimeMillis();
        if (!ready(now, last)) return;
        last = now;
        String msg = c.autoGGText == null || c.autoGGText.isBlank() || c.autoGGText.startsWith("/") ? "gg" : c.autoGGText;
        mc.getNetworkHandler().sendChatMessage(msg);
    }
}
