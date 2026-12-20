package gg.pk.legacy.r3;

import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.hud.Toasts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.Display;

/**
 * Client r3 on 1.8.9: Dynamic FPS (background / minimised), durability alert, session timer and the server to
 * reconnect to. Fair, look-only features; nothing here changes how the game plays.
 */
public final class R3 {
    private R3() {}

    private static final int[] LAST_PCT = new int[5];
    private static final ItemStack[] LAST_ITEM = new ItemStack[5];
    private static ServerInfo lastServer;

    public static int frameCap(int vanilla) {
        PkConfig c = PkConfig.get();
        boolean focused, minimized;
        try { focused = Display.isActive(); minimized = !Display.isVisible(); } catch (Throwable t) { focused = true; minimized = false; }
        return R3Rules.limit(vanilla, c.dynamicFps, focused, minimized, c.unfocusedFps, c.minimizedFps);
    }

    public static ServerInfo lastServer() { return lastServer; }

    public static void tick(MinecraftClient mc) {
        ServerInfo s = mc.getCurrentServerEntry();
        if (mc.world != null && s != null && !mc.isInSingleplayer()) lastServer = s;
        R3Rules.sessionTick(mc.world == null ? null : mc.isInSingleplayer() ? "sp" : s != null ? "mp:" + s.address : "world", System.currentTimeMillis());
        durability(mc.player);
    }

    private static void durability(ClientPlayerEntity p) {
        PkConfig c = PkConfig.get();
        if (p == null || !c.durabilityAlert) { java.util.Arrays.fill(LAST_ITEM, null); return; }
        for (int i = 0; i < 5; i++) {
            ItemStack st = i == 0 ? p.inventory.getMainHandStack() : p.inventory.armor[i - 1];
            ItemStack prevItem = LAST_ITEM[i];
            int prev = prevItem != null && st != null && prevItem.getItem() == st.getItem() ? LAST_PCT[i] : -2;
            int pct = st == null || !st.isDamageable() ? -1 : R3Rules.percentLeft(st.getMaxDamage(), st.getDamage());
            if (R3Rules.crossed(prev, pct, c.durabilityAlertAt)) Toasts.show("Low durability", st.getCustomName() + " is at " + pct + "%");
            LAST_PCT[i] = pct;
            LAST_ITEM[i] = st == null ? null : st.copy();
        }
    }
}
