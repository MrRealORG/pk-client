package gg.pk.client.hud;

import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.text.Text;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PK HUD: small, clean live readouts. Top-left: FPS, CPS, ping, speed, clock, coordinates. Right: potion times
 * and armor. Bottom-right: keystrokes. Hidden with F1 and while the debug screen is open. Real values only.
 */
public final class PkHud {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static double lastX, lastZ;
    private static long lastTick;
    private static double speed;   // blocks per second, horizontal

    private PkHud() {}

    /** Called each client tick to measure horizontal speed. */
    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) { lastTick = 0; return; }
        long now = System.currentTimeMillis();
        if (lastTick != 0) {
            double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
            double inst = Math.sqrt(dx * dx + dz * dz) * 20.0;   // per tick -> per second
            speed = speed * 0.7 + inst * 0.3;
        }
        lastX = p.getX();
        lastZ = p.getZ();
        lastTick = now;
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        PkConfig c = PkConfig.get();
        TextRenderer tr = mc.textRenderer;
        float scale = c.hudScale / 100f;
        int sw = (int) (ctx.getScaledWindowWidth() / scale), sh = (int) (ctx.getScaledWindowHeight() / scale);
        ctx.getMatrices().push();
        ctx.getMatrices().scale(scale, scale, 1f);

        // ---- top-left stack
        List<String[]> lines = new ArrayList<>();
        if (c.hudFps) lines.add(new String[]{"FPS", Integer.toString(mc.getCurrentFps())});
        if (c.hudCps) lines.add(new String[]{"CPS", Cps.left() + " | " + Cps.right()});
        if (c.hudPing && !mc.isInSingleplayer() && mc.getNetworkHandler() != null) {
            PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (e != null) lines.add(new String[]{"Ping", e.getLatency() + " ms"});
        }
        if (c.hudSpeed) lines.add(new String[]{"Speed", String.format(Locale.ROOT, "%.1f b/s", speed)});
        if (c.hudClock) lines.add(new String[]{"Time", LocalTime.now().format(CLOCK)});
        if (c.hudCoords) {
            ClientPlayerEntity p = mc.player;
            lines.add(new String[]{"XYZ", String.format(Locale.ROOT, "%d %d %d", MathHelper.floor(p.getX()), MathHelper.floor(p.getY()), MathHelper.floor(p.getZ()))});
            Direction d = p.getHorizontalFacing();
            lines.add(new String[]{"Facing", cap(d.asString()) + " " + axis(d)});
        }
        int y = 4;
        for (String[] l : lines) {
            y += chip(ctx, tr, 4, y, l[0], l[1], c.hudBackground) + 2;
        }

        // ---- right side: potions with time left, then armor
        int ry = 4;
        if (c.hudPotions) {
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                if (!e.shouldShowIcon()) continue;
                String name = Text.translatable(e.getEffectType().value().getTranslationKey()).getString()
                        + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "");
                String time = e.isInfinite() ? "\u221e" : timeLeft(e.getDuration());
                int w = 4 + 12 + 4 + Math.max(PkFont.width(tr, name), PkFont.width(tr, time)) + 6;
                int x = sw - 4 - w;
                if (c.hudBackground) Round.fill(ctx, x, ry, w, 24, 4, Colors.withAlpha(0xFF0E0F12, 0.55f));
                var sprite = mc.getStatusEffectSpriteManager().getSprite(e.getEffectType());
                ctx.drawSpriteStretched(RenderLayer::getGuiTextured, sprite, x + 4, ry + 6, 12, 12);
                PkFont.draw(ctx, tr, name, x + 20, ry + 3, 0xFFF3F1EE);
                boolean ending = !e.isInfinite() && e.getDuration() < 200;
                PkFont.draw(ctx, tr, time, x + 20, ry + 13, ending ? PkTheme.accent() : 0xFFA3A6AD);
                ry += 26;
            }
        }
        if (c.hudArmor) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
            List<ItemStack> items = new ArrayList<>();
            for (EquipmentSlot s : slots) {
                ItemStack st = mc.player.getEquippedStack(s);
                if (!st.isEmpty() && (s != EquipmentSlot.MAINHAND || st.isDamageable())) items.add(st);
            }
            if (!items.isEmpty()) {
                int w = 4 + 16 + 4 + PkFont.width(tr, "9999") + 4;
                int h = items.size() * 18 + 4;
                int ay = Math.max(ry + 4, sh / 2 - h / 2);
                int x = sw - 4 - w;
                if (c.hudBackground) Round.fill(ctx, x, ay, w, h, 4, Colors.withAlpha(0xFF0E0F12, 0.55f));
                for (int i = 0; i < items.size(); i++) {
                    ItemStack st = items.get(i);
                    int iy = ay + 2 + i * 18;
                    ctx.drawItem(st, x + 3, iy + 1);
                    if (st.isDamageable()) {
                        int left = st.getMaxDamage() - st.getDamage();
                        float frac = left / (float) st.getMaxDamage();
                        int col = frac < 0.2f ? PkTheme.accent() : 0xFFF3F1EE;
                        PkFont.draw(ctx, tr, Integer.toString(left), x + 23, iy + 5, col);
                    } else if (st.getCount() > 1) {
                        PkFont.draw(ctx, tr, Integer.toString(st.getCount()), x + 23, iy + 5, 0xFFF3F1EE);
                    }
                }
            }
        }

        // ---- bottom-right: keystrokes
        if (c.hudKeystrokes) keystrokes(ctx, tr, mc, sw - 4 - 3 * 20 - 4, sh - 4 - 3 * 20 - 16 - 4, c.hudBackground);

        ctx.getMatrices().pop();
    }

    private static int chip(DrawContext ctx, TextRenderer tr, int x, int y, String label, String value, boolean bg) {
        int lw = PkFont.width(tr, label), vw = PkFont.width(tr, value);
        int w = 6 + lw + 5 + vw + 6, h = 14;
        if (bg) Round.fill(ctx, x, y, w, h, 4, Colors.withAlpha(0xFF0E0F12, 0.55f));
        PkFont.draw(ctx, tr, label, x + 6, y + 3, 0xFFA3A6AD);
        PkFont.draw(ctx, tr, value, x + 6 + lw + 5, y + 3, 0xFFF3F1EE);
        return h;
    }

    private static void keystrokes(DrawContext ctx, TextRenderer tr, MinecraftClient mc, int x, int y, boolean bg) {
        key(ctx, tr, x + 20, y, 20, 20, "W", mc.options.forwardKey, bg);
        key(ctx, tr, x, y + 22, 20, 20, "A", mc.options.leftKey, bg);
        key(ctx, tr, x + 20 + 2, y + 22, 18, 20, "S", mc.options.backKey, bg);
        key(ctx, tr, x + 42, y + 22, 20, 20, "D", mc.options.rightKey, bg);
        int half = 30;
        keyText(ctx, tr, x, y + 44, half, 16, PkFont.blockWidth(tr, "LMB " + Cps.left()) <= half - 4 ? "LMB " + Cps.left() : "LMB", mc.options.attackKey.isPressed(), bg);
        keyText(ctx, tr, x + half + 2, y + 44, half, 16, PkFont.blockWidth(tr, "RMB " + Cps.right()) <= half - 4 ? "RMB " + Cps.right() : "RMB", mc.options.useKey.isPressed(), bg);
        keyText(ctx, tr, x, y + 62, 62, 12, "", mc.options.jumpKey.isPressed(), bg);
    }

    private static void key(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String label, KeyBinding kb, boolean bg) {
        keyText(ctx, tr, x, y, w, h, label, kb.isPressed(), bg);
    }

    private static void keyText(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String label, boolean down, boolean bg) {
        int fill = down ? Colors.withAlpha(0xFFF3F1EE, 0.85f) : Colors.withAlpha(0xFF0E0F12, bg ? 0.55f : 0.25f);
        Round.fill(ctx, x, y, w, h, 3, fill);
        if (!label.isEmpty()) {
            int lw = PkFont.blockWidth(tr, label);
            PkFont.drawBlock(ctx, tr, label, x + (w - lw) / 2, y + (h - 7) / 2, down ? 0xFF141518 : 0xFFF3F1EE);
        }
    }

    static String timeLeft(int ticks) {
        int s = Math.max(0, ticks / 20);
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    private static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    private static String axis(Direction d) {
        return switch (d) {
            case NORTH -> "(-Z)";
            case SOUTH -> "(+Z)";
            case EAST -> "(+X)";
            case WEST -> "(-X)";
            default -> "";
        };
    }
}
