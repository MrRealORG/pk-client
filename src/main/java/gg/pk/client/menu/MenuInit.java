package gg.pk.client.menu;

import gg.pk.client.PkClient;
import gg.pk.client.config.PkConfig;
import gg.pk.client.link.PkLink;
import gg.pk.client.mods.AutoGG;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.TitleScreen;

/** Wires PK Menu v2 into the game: Auto GG listener, first-launch playstyle picker, fallback bridge status. */
public final class MenuInit {
    private static boolean firstLaunchShown;

    private MenuInit() {}

    public static void init() {
        // Until the protocol-2 bridge installs its own, the status chip follows the existing bridge connection.
        PkLink.setBridgeStatusIfUnset(PkClient::launcherConnected);

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) AutoGG.onGameMessage(message.getString());
        });

        // First launch: show "How do you play?" once, over the title screen.
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (firstLaunchShown || PkConfig.get().firstLaunchDone) return;
            if (!(screen instanceof TitleScreen) && !(screen instanceof gg.pk.client.screen.PkTitleScreen)) return;
            firstLaunchShown = true;
            client.execute(() -> client.setScreen(new FirstLaunchScreen(screen, true)));
        });

        DevShots.init();
    }
}
