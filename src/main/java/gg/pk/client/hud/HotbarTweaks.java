package gg.pk.client.hud;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** Hotbar slot numbers and durability numbers, drawn over the vanilla hotbar. */
public final class HotbarTweaks {
    private HotbarTweaks() {}

    private static final String[] NUM = {"1", "2", "3", "4", "5", "6", "7", "8", "9"};

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        PkConfig c = PkConfig.get();
        int x0 = ctx.getScaledWindowWidth() / 2 - 90, y = ctx.getScaledWindowHeight() - 16 - 3;
        var m = ctx.getMatrices();
        m.push();
        m.translate(0, 0, 300);
        for (int i = 0; i < 9; i++) {
            int x = x0 + i * 20 + 2;
            if (c.hotbarNumbers) small(ctx, mc, NUM[i], x - 1, y - 1, i == mc.player.getInventory().selectedSlot ? 0xFFFFFFFF : 0xB0FFFFFF);
            if (c.hotbarDurability) {
                ItemStack st = mc.player.getInventory().getStack(i);
                if (st.isDamageable() && st.isDamaged()) {
                    int pct = HungerMath.durabilityPercent(st.getMaxDamage(), st.getDamage());
                    String t = pct + "%";
                    int col = pct <= 10 ? 0xFFF2333F : pct <= 30 ? 0xFFFF8A2A : 0xFFF5F5F7;
                    small(ctx, mc, t, x + 17 - (int) Math.ceil(mc.textRenderer.getWidth(t) * 0.5f), y - 1, col);
                }
            }
        }
        m.pop();
    }

    private static void small(DrawContext ctx, MinecraftClient mc, String s, int x, int y, int color) {
        var m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(0.5f, 0.5f, 1f);
        ctx.drawText(mc.textRenderer, s, 0, 0, color, true);
        m.pop();
    }
}
