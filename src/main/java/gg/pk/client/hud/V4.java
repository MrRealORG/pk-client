package gg.pk.client.hud;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.ResourcePackProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Per-tick values for the v4 HUD items (arrow counter, pack display, held item info). Game thread only. */
final class V4 {
    private V4() {}

    static int arrows;
    static String arrowsTxt = "0";
    static List<String> packs = List.of();
    private static int packsKey = -1;
    static ItemStack held;
    static String heldName, heldInfo = "";
    private static ItemStack lastHeld = ItemStack.EMPTY;
    private static long heldSince;

    static boolean holdingBow(MinecraftClient mc) {
        if (mc.player == null) return false;
        ItemStack m = mc.player.getMainHandStack(), o = mc.player.getOffHandStack();
        return m.getItem() instanceof BowItem || m.getItem() instanceof CrossbowItem
                || o.getItem() instanceof BowItem || o.getItem() instanceof CrossbowItem;
    }

    static void refresh(MinecraftClient mc) {
        PkConfig c = PkConfig.get();
        if (c.hudArrows) {
            int n = HudElement.itemCounts(mc)[0];
            if (n != arrows || arrowsTxt == null) { arrows = n; arrowsTxt = Integer.toString(n); }
        }
        if (c.hudPacks) refreshPacks(mc);
        if (c.hudHeldItem) refreshHeld(mc);
    }

    private static void refreshPacks(MinecraftClient mc) {
        var profiles = mc.getResourcePackManager().getEnabledProfiles();
        int key = profiles.hashCode();
        if (key == packsKey) return;
        packsKey = key;
        List<String> out = new ArrayList<>();
        for (ResourcePackProfile p : profiles) {
            if (p.isRequired()) continue;   // vanilla and mod resources
            String id = p.getId();
            if (id.equals("vanilla") || id.equals("fabric") || id.startsWith("fabric-") || id.equals("pk-client:pk-look")) continue;
            String name = p.getDisplayName().getString().replaceAll("\u00a7.", "");
            if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) name = name.substring(0, name.length() - 4);
            if (name.length() > 28) name = name.substring(0, 27) + "\u2026";
            out.add(name);
        }
        java.util.Collections.reverse(out);   // top of the list (highest priority) first, as in the pack screen
        packs = out.size() > 8 ? List.copyOf(out.subList(0, 8)) : List.copyOf(out);
    }

    private static void refreshHeld(MinecraftClient mc) {
        if (mc.player == null) { held = null; heldName = null; return; }
        ItemStack st = mc.player.getMainHandStack();
        if (st.isEmpty()) { held = null; heldName = null; lastHeld = ItemStack.EMPTY; return; }
        if (!ItemStack.areItemsAndComponentsEqual(st, lastHeld)) { heldSince = System.currentTimeMillis(); lastHeld = st.copy(); }
        held = st;
        heldName = st.getName().getString();
        if (heldName.length() > 32) heldName = heldName.substring(0, 31) + "\u2026";
        int total = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (ItemStack.areItemsEqual(s, st)) total += s.getCount();
        }
        StringBuilder info = new StringBuilder();
        if (st.isDamageable()) {
            int pct = HungerMath.durabilityPercent(st.getMaxDamage(), st.getDamage());
            info.append(st.getMaxDamage() - st.getDamage()).append('/').append(st.getMaxDamage()).append("  ").append(pct).append('%');
        } else {
            info.append(total).append(total == 1 ? " in inventory" : " in inventory");
        }
        int ench = st.getEnchantments().getSize();
        if (ench > 0) info.append("  \u00b7  ").append(ench).append(ench == 1 ? " enchant" : " enchants");
        heldInfo = info.toString();
    }

    /** 1 right after the held item changes, fading to 0 after the chosen time (never fades at 0 s). */
    static float heldAlpha() {
        int s = PkConfig.get().heldItemFadeSeconds;
        if (s <= 0) return 1f;
        long age = System.currentTimeMillis() - heldSince;
        long hold = s * 1000L;
        if (age <= hold) return 1f;
        return Math.max(0f, 1f - (age - hold) / 400f);
    }
}
