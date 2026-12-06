package gg.pk.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;

import java.util.List;
import java.util.Locale;

/**
 * PK HUD: small, clean live readouts in the PK look. Each item is a {@link HudElement}, placed by {@link HudLayout}
 * and moved with the HUD editor. Hidden with F1 and while the debug screen is open. Real values only.
 *
 * Performance (docs/CLIENT.md 1.4): values and placement are worked out once per client tick (20/s) into
 * {@link HudElement#refreshAll} and the {@link #placed} array; the per-frame render only walks that array, uses
 * cached text widths/styled text (PkFont), and draws in two batched passes (all backgrounds, then all content).
 * Nothing is allocated per frame by PK code.
 */
public final class PkHud {
    private static double lastX, lastZ;
    private static boolean measured;
    private static double speed;   // blocks per second, horizontal

    private static final HudLayout.Placed[] placed = new HudLayout.Placed[HudElement.VALUES.length];
    private static int placedCount;
    private static int placedW = -1, placedH = -1;
    private static boolean dirty = true;

    private PkHud() {}

    public static double speed() { return speed; }

    /** Settings changed (item on/off, moved, scaled): re-place on the next frame. */
    public static void markDirty() { dirty = true; }

    /** Called each client tick: speed, value snapshot, placement. */
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) { measured = false; speed = 0; placedCount = 0; return; }
        if (measured) {
            double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
            double inst = Math.sqrt(dx * dx + dz * dz) * 20.0;   // per tick -> per second
            speed = speed * 0.7 + inst * 0.3;
            if (speed < 0.05) speed = 0;
        }
        lastX = p.getX();
        lastZ = p.getZ();
        measured = true;
        var cfg = gg.pk.client.config.PkConfig.get();
        HudElement.applyMode(cfg.lightMode && cfg.lightHud);
        HudElement.refreshAll(mc);
        dirty = true;
    }

    private static void place(MinecraftClient mc, int sw, int sh) {
        List<HudLayout.Placed> list = HudLayout.place(mc, sw, sh, false);
        placedCount = Math.min(list.size(), placed.length);
        for (int i = 0; i < placedCount; i++) placed[i] = list.get(i);
        placedW = sw;
        placedH = sh;
        dirty = false;
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        if (mc.currentScreen instanceof gg.pk.client.screen.HudEditorScreen) return;   // the editor draws its own copy
        if (gg.pk.client.compat.ReplayCompat.hideOverlays()) return;                     // ReplayMod: keep replays clean
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        if (dirty || sw != placedW || sh != placedH) place(mc, sw, sh);
        var m = ctx.getMatrices();
        // pass 1: every background box in one batch
        HudElement.pass = 1;
        for (int i = 0; i < placedCount; i++) {
            HudLayout.Placed p = placed[i];
            if (!p.e().hasBox()) continue;
            m.push();
            m.translate(p.x(), p.y(), 0);
            m.scale(p.s(), p.s(), 1f);
            HudElement.box(ctx, p.w(), p.h());
            m.pop();
        }
        // pass 2: content (text, items, keys)
        HudElement.pass = 2;
        for (int i = 0; i < placedCount; i++) HudLayout.draw(ctx, mc, placed[i], false);
        HudElement.pass = 0;
        drawTotemBanner(ctx, mc, sw);
    }

    /** Low totem / offhand banner: centred under the direction bar, red, fades out. */
    private static void drawTotemBanner(DrawContext ctx, MinecraftClient mc, int sw) {
        String b = gg.pk.client.mods.Totems.banner(System.currentTimeMillis());
        if (b == null) return;
        var tr = mc.textRenderer;
        int w = gg.pk.client.ui.PkFont.boldWidth(tr, b) + 16, h = 16;
        int x = (sw - w) / 2, y = 34;
        boolean blink = !gg.pk.client.config.PkConfig.get().reduceMotion && (System.currentTimeMillis() / 300) % 2 == 0;
        ctx.fill(x, y, x + w, y + h, 0xE0121316);
        int red = gg.pk.client.theme.PkTheme.accent();
        ctx.fill(x, y, x + w, y + 2, red);
        ctx.fill(x, y + h - 2, x + w, y + h, red);
        gg.pk.client.ui.PkFont.drawBold(ctx, tr, b, x + 8, y + 4, blink ? 0xFFFFFFFF : red);
    }

    static String timeLeft(int ticks) {
        int s = Math.max(0, ticks / 20);
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
