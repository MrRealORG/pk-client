package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import gg.pk.client.ui.PkFont;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;

import java.util.EnumMap;
import java.util.Map;

/**
 * Durability alert: when the tool in your hand or a piece of armour you wear drops to the warning level, a short
 * PK-red banner shows above the hotbar (and a soft ping plays, if you want). Reads only your own items, which the
 * vanilla HUD already shows; nothing is sent anywhere.
 */
public final class DurabilityAlert {
    private DurabilityAlert() {}

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<EquipmentSlot, Integer> LAST_PCT = new EnumMap<>(EquipmentSlot.class);
    private static final Map<EquipmentSlot, ItemStack> LAST_ITEM = new EnumMap<>(EquipmentSlot.class);
    private static String banner;
    private static long bannerUntil;

    public static void tick(MinecraftClient mc) {
        PkConfig c = PkConfig.get();
        if (!c.durabilityAlert || mc.player == null) { LAST_PCT.clear(); LAST_ITEM.clear(); return; }
        for (EquipmentSlot slot : SLOTS) {
            ItemStack s = mc.player.getEquippedStack(slot);
            ItemStack prevItem = LAST_ITEM.get(slot);
            int prev = prevItem != null && !s.isEmpty() && prevItem.getItem() == s.getItem() ? LAST_PCT.getOrDefault(slot, -2) : -2;
            int pct = s.isEmpty() || !s.isDamageable() ? -1 : DurabilityMath.percentLeft(s.getMaxDamage(), s.getDamage());
            if (DurabilityMath.crossed(prev, pct, c.durabilityAlertAt)) {
                banner = DurabilityMath.label(s.getName().getString(), pct);
                bannerUntil = System.currentTimeMillis() + 2600;
                if (c.durabilityAlertSound) mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.7f, 0.6f));
            }
            LAST_PCT.put(slot, pct);
            LAST_ITEM.put(slot, s.isEmpty() ? null : s.copy());
        }
    }

    public static void render(DrawContext ctx) {
        if (banner == null) return;
        long left = bannerUntil - System.currentTimeMillis();
        if (left <= 0) { banner = null; return; }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        int tw = PkFont.width(mc.textRenderer, banner);
        int w = tw + 16, h = 14, x = (sw - w) / 2, y = sh - 74;
        int a = left < 300 ? (int) (255 * left / 300) : 255;
        ctx.fill(x, y, x + w, y + h, (Math.min(a, 0xE6) << 24) | 0x121316);
        ctx.fill(x, y, x + 2, y + h, (a << 24) | 0xF2333F);
        PkFont.draw(ctx, mc.textRenderer, banner, x + 9, y + 3, (a << 24) | 0xFFFFFF);
    }

    /** Dev screenshots: show the banner with sample text. */
    public static void preview(String text) { banner = text; bannerUntil = System.currentTimeMillis() + 60_000; }
}
