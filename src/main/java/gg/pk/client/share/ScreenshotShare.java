package gg.pk.client.share;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Screenshot share: after F2, a "[Send to PK Launcher]" link appears under the game's own "Saved screenshot" line
 * (or the shot goes straight to the launcher with Auto send on). The launcher copies the file into its gallery;
 * see {@link ShareRequest} and docs/BRIDGE.md §11. Without the launcher, or with one that does not offer
 * {@code screenshot.share} yet, a toast says so plainly and nothing is sent anywhere.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class ScreenshotShare {
    private ScreenshotShare() {}

    private static Path last;
    private static String pendingId;
    private static long pendingAt;

    public static void init() {
        PkBridge.on(ShareRequest.RESULT, o -> {
            ShareRequest.Result r = ShareRequest.parse(o);
            if (r.id() != null && pendingId != null && !r.id().equals(pendingId)) return;
            pendingId = null;
            toast(r.ok() ? "Screenshot sent" : "Screenshot not sent", r.message());
        });
    }

    /** Wraps the game's "Saved screenshot" message receiver (called on the IO thread after the file is written). */
    public static Consumer<Text> wrap(Consumer<Text> receiver) {
        if (receiver == null) return null;
        return msg -> {
            receiver.accept(msg);
            MinecraftClient mc = MinecraftClient.getInstance();
            if (!PkConfig.get().screenshotShare || gg.pk.client.menu.DevShots.enabled()) return;
            Path newest = newest(mc.runDirectory.toPath().resolve("screenshots"));
            if (newest != null) mc.execute(() -> onSaved(newest));
        };
    }

    static Path newest(Path dir) {
        try (var s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                    .filter(p -> { try { return System.currentTimeMillis() - Files.getLastModifiedTime(p).toMillis() < 15_000; } catch (Exception e) { return false; } })
                    .max(java.util.Comparator.comparingLong(p -> { try { return Files.getLastModifiedTime(p).toMillis(); } catch (Exception e) { return 0L; } }))
                    .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private static void onSaved(Path file) {
        last = file;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (PkConfig.get().screenshotAutoShare && PkClient.launcherConnected()) { share(file); return; }
        if (mc.inGameHud == null) return;
        Text link = Text.literal("[Send to PK Launcher]").styled(s -> s.withColor(0xF2333F).withUnderline(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/pkshare"))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal("Copies this screenshot into PK Launcher's gallery"))));
        mc.inGameHud.getChatHud().addMessage(Text.literal("PK ").formatted(Formatting.DARK_RED, Formatting.BOLD).append(link));
    }

    /** The newest screenshot taken this session, or null. */
    public static Path last() { return last; }

    /** Shares the last screenshot (the /pkshare command and the share key). */
    public static void shareLast() {
        if (last == null || !Files.isRegularFile(last)) { toast("No screenshot yet", "Press F2 first, then share it."); return; }
        share(last);
    }

    /** Sends one screenshot file to PK Launcher. Game thread. */
    public static void share(Path file) {
        if (!PkConfig.get().screenshotShare) { toast("Screenshot share is off", "Turn it on in PK Settings."); return; }
        PkBridge b = PkClient.bridge();
        if (b == null || !b.isConnected()) { toast("PK Launcher isn't connected", "Start the game from PK Launcher to share."); return; }
        if (!b.hasFeature(ShareRequest.FEATURE)) { toast("Sharing needs a newer PK Launcher", "Your screenshot is saved in the screenshots folder."); return; }
        long bytes;
        try { bytes = Files.size(file); } catch (Exception e) { bytes = -1; }
        String problem = ShareRequest.check(file.getFileName().toString(), bytes);
        if (problem != null) { toast("Screenshot not sent", problem); return; }
        if (pendingId != null && System.currentTimeMillis() - pendingAt < 4000) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        var entry = mc.getCurrentServerEntry();
        String server = entry != null && !mc.isInSingleplayer() && !PkConfig.get().streamerMode ? entry.address : null;
        int[] size = pngSize(file);
        pendingId = "pkc-shot-" + Long.toHexString(System.nanoTime());
        pendingAt = System.currentTimeMillis();
        b.send(ShareRequest.build(pendingId, file.toAbsolutePath().toString(), file.getFileName().toString(), bytes,
                size[0], size[1], PkClient.mcVersion(), server));
        toast("Sending screenshot\u2026", file.getFileName().toString());
    }

    /** Width and height from the PNG header (0, 0 when unreadable). */
    static int[] pngSize(Path file) {
        try (var in = Files.newInputStream(file)) {
            byte[] h = in.readNBytes(24);
            if (h.length < 24 || h[1] != 'P' || h[2] != 'N' || h[3] != 'G') return new int[]{0, 0};
            int w = ((h[16] & 0xFF) << 24) | ((h[17] & 0xFF) << 16) | ((h[18] & 0xFF) << 8) | (h[19] & 0xFF);
            int ht = ((h[20] & 0xFF) << 24) | ((h[21] & 0xFF) << 16) | ((h[22] & 0xFF) << 8) | (h[23] & 0xFF);
            return new int[]{w, ht};
        } catch (Exception e) {
            return new int[]{0, 0};
        }
    }

    static void toast(String title, String body) {
        MinecraftClient mc = MinecraftClient.getInstance();
        SystemToast.show(mc.getToastManager(), SystemToast.Type.PERIODIC_NOTIFICATION, Text.literal(title), Text.literal(body));
    }

    /** For the screenshot gallery: share a file the player picked. */
    public static void shareFile(File f) { if (f != null) share(f.toPath()); }
}
