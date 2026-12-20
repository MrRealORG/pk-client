package gg.pk.client.net;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mixin.DisconnectedScreenAccessor;
import gg.pk.client.ui.PkButton;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;

/**
 * Reconnect: a "Reconnect" button on the disconnect screen for the server you were just on, and (off by default)
 * an automatic retry after a few seconds, at most {@link ReconnectPlan#MAX_TRIES} times. Never retries after a ban,
 * whitelist, duplicate-login or kick message. Singleplayer is left alone.
 */
public final class Reconnect {
    private Reconnect() {}

    private static ServerInfo lastServer;
    private static int attempt;
    private static long autoAt;
    private static String autoReason;

    public static void init() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ServerInfo s = client.getCurrentServerEntry();
            if (s != null && !client.isInSingleplayer()) { lastServer = s; attempt = 0; }
            else lastServer = null;
        });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof DisconnectedScreen) || lastServer == null || !PkConfig.get().reconnectButton) return;
            ServerInfo target = lastServer;
            Screens.getButtons(screen).add(new PkButton(w / 2 - 60, h - 30, 120, 20, "Reconnect", PkButton.Style.PRIMARY,
                    () -> connect(client, target)));
            String reason = reason(screen);
            int wait = PkConfig.get().autoReconnect && ReconnectPlan.allowedFor(reason)
                    ? ReconnectPlan.delaySeconds(PkConfig.get().autoReconnectSeconds, attempt) : -1;
            autoAt = wait < 0 ? 0 : System.currentTimeMillis() + wait * 1000L;
            autoReason = wait < 0 && PkConfig.get().autoReconnect ? (ReconnectPlan.allowedFor(reason) ? "Auto reconnect gave up after "
                    + ReconnectPlan.MAX_TRIES + " tries" : "Auto reconnect skipped for this message") : null;
            ScreenEvents.afterTick(screen).register(s -> {
                if (autoAt > 0 && System.currentTimeMillis() >= autoAt && client.currentScreen == s) {
                    autoAt = 0;
                    attempt++;
                    connect(client, target);
                }
            });
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, d) -> {
                String line = autoAt > 0 ? "Reconnecting in " + Math.max(1, (autoAt - System.currentTimeMillis() + 999) / 1000) + " s"
                        + "  (try " + (attempt + 1) + " of " + ReconnectPlan.MAX_TRIES + ")" : autoReason;
                if (line != null) ctx.drawCenteredTextWithShadow(client.textRenderer, line, w / 2, h - 42, 0xFFB9BBC6);
            });
        });
    }

    private static String reason(Screen screen) {
        try {
            var info = ((DisconnectedScreenAccessor) screen).pk$info();
            return info == null || info.reason() == null ? null : info.reason().getString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Stops a pending auto reconnect (the player pressed a button or left the screen). */
    public static void cancel() { autoAt = 0; }

    private static void connect(MinecraftClient mc, ServerInfo info) {
        autoAt = 0;
        ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), mc, ServerAddress.parse(info.address), info, false, null);
    }
}
