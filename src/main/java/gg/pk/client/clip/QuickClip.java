package gg.pk.client.clip;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;

/**
 * Quick clip hotkey: tells PK Launcher to save the last N seconds of its Studio replay buffer. The game records
 * nothing itself. Without the launcher (or with an older one) a toast says why nothing happened.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class QuickClip {
    private QuickClip() {}

    private static String pendingId;
    private static long pendingAt;

    public static void init() {
        PkBridge.on(ClipRequest.RESULT, o -> {
            ClipRequest.Result r = ClipRequest.parse(o);
            if (r.id() != null && pendingId != null && !r.id().equals(pendingId)) return;
            pendingId = null;
            toast(r.ok() ? "Clip saved" : "Clip not saved", r.message());
        });
    }

    public static void press() {
        PkConfig c = PkConfig.get();
        if (!c.quickClip) { toast("Quick Clip is off", "Turn it on in the PK Menu."); return; }
        PkBridge b = PkClient.bridge();
        if (b == null || !b.isConnected()) { toast("PK Launcher isn't connected", "Start the game from PK Launcher to save clips."); return; }
        if (!b.hasFeature(ClipRequest.FEATURE)) { toast("Clips need a newer PK Launcher", "Update PK Launcher and turn on Studio's replay buffer."); return; }
        if (pendingId != null && System.currentTimeMillis() - pendingAt < 5000) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        var entry = mc.getCurrentServerEntry();
        pendingId = "pkc-clip-" + Long.toHexString(System.nanoTime());
        pendingAt = System.currentTimeMillis();
        b.send(ClipRequest.build(pendingId, c.clipSeconds, entry != null && !mc.isInSingleplayer() ? entry.address : null));
        toast("Saving clip\u2026", "Last " + ClipRequest.clampSeconds(c.clipSeconds) + " seconds");
    }

    static void toast(String title, String body) {
        MinecraftClient mc = MinecraftClient.getInstance();
        SystemToast.show(mc.getToastManager(), SystemToast.Type.PERIODIC_NOTIFICATION, Text.literal(title), Text.literal(body));
    }
}
