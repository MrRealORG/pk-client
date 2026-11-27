package gg.pk.client.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;

import java.util.Locale;

/**
 * PK HUD: small, clean live readouts in the PK look. Each item is a {@link HudElement}, placed by {@link HudLayout}
 * and moved with the HUD editor. Hidden with F1 and while the debug screen is open. Real values only.
 */
public final class PkHud {
    private static double lastX, lastZ;
    private static boolean measured;
    private static double speed;   // blocks per second, horizontal

    private PkHud() {}

    public static double speed() { return speed; }

    /** Called each client tick to measure horizontal speed. */
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) { measured = false; speed = 0; return; }
        if (measured) {
            double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
            double inst = Math.sqrt(dx * dx + dz * dz) * 20.0;   // per tick -> per second
            speed = speed * 0.7 + inst * 0.3;
            if (speed < 0.05) speed = 0;
        }
        lastX = p.getX();
        lastZ = p.getZ();
        measured = true;
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        if (mc.currentScreen instanceof gg.pk.client.screen.HudEditorScreen) return;   // the editor draws its own copy
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        for (HudLayout.Placed p : HudLayout.place(mc, sw, sh, false)) HudLayout.draw(ctx, mc, p, false);
        gg.pk.client.ui.PkToasts.render(ctx);
    }

    static String timeLeft(int ticks) {
        int s = Math.max(0, ticks / 20);
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }
}
