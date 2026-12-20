package gg.pk.legacy.hud;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.mods.ClickCounter;
import gg.pk.legacy.mods.Compass;
import gg.pk.legacy.mods.Features;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.util.Window;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.item.ItemStack;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PK HUD on 1.8.9: the widgets (ids match the 1.21 client and client.settings "hud"), drawn as premium cards (soft
 * dark card, 1-px hairline, grey label, white value, indigo accent; no gradient text, no glow) or the classic text
 * style. Positions are fractions of the screen so they survive GUI-scale and window changes.
 */
public final class Hud {
    private Hud() {}

    public static final String[] IDS = {"fps", "cps", "ping", "coords", "compass", "clock", "combo", "reach", "speed",
            "server", "memory", "potions", "keystrokes", "armor", "sprint", "session"};
    public static final String[] NAMES = {"FPS", "CPS", "Ping", "Coordinates", "Direction", "Clock", "Combo counter",
            "Reach display", "Speed", "Server address", "Memory", "Potion effects", "Keystrokes", "Armor and held item",
            "Sprint / sneak status", "Session time"};
    public static final String[] ICONS = {"fps", "cps", "ping", "coords", "compass", "clock", "combo", "reach", "speed",
            "server", "memory", "potions", "keystrokes", "armor", "togglesprint", "clock"};

    /** Last drawn size per widget (GUI px, before scale) for the editor. */
    public static final Map<String, int[]> SIZES = new LinkedHashMap<String, int[]>();
    private static final SimpleDateFormat CLOCK = new SimpleDateFormat("HH:mm");

    public static String nameOf(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return NAMES[i];
        return id;
    }

    public static String iconOf(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return ICONS[i];
        return "hud";
    }

    static boolean premium() { return !"classic".equals(PkConfig.get().hudStyle); }

    /** Draws every enabled widget (in game, not in the editor). */
    public static void render(float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden || mc.options.debugEnabled) return;
        Window w = new Window(mc);
        int sw = w.getWidth(), sh = w.getHeight();
        PkConfig c = PkConfig.get();
        GlStateManager.pushMatrix();
        try {
            for (String id : IDS) {
                PkConfig.Widget wd = c.widget(id);
                if (!wd.enabled) continue;
                drawAt(id, wd, sw, sh, false);
            }
            Features.renderCustomCrosshair(sw, sh);
            Toasts.render(sw, sh);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.enableBlend();
        }
    }

    /** Draws one widget at its saved position; returns its on-screen box {x, y, w, h} (scaled). */
    public static int[] drawAt(String id, PkConfig.Widget wd, int sw, int sh, boolean preview) {
        int[] size = SIZES.containsKey(id) ? SIZES.get(id) : new int[]{60, 14};
        float scale = Math.max(0.5f, Math.min(3f, wd.scale));
        int bw = Math.round(size[0] * scale), bh = Math.round(size[1] * scale);
        int x = Math.round(wd.x * sw), y = Math.round(wd.y * sh);
        x = Math.max(0, Math.min(sw - bw, x));
        y = Math.max(0, Math.min(sh - bh, y));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(scale, scale, 1f);
        int[] drawn = draw(id, preview);
        GlStateManager.popMatrix();
        if (drawn != null) SIZES.put(id, drawn);
        else if (preview) SIZES.put(id, new int[]{60, 14});
        return new int[]{x, y, bw, bh};
    }

    /** Draws at 0,0 in local space; returns {w, h} or null when there is nothing to show. */
    public static int[] draw(String id, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if ("keystrokes".equals(id)) return keystrokes(mc.options);
        if ("armor".equals(id)) return armor(p, preview);
        if ("potions".equals(id)) return potions(p, preview);
        if ("coords".equals(id)) {
            if (p == null) return pair("XYZ", "0 64 0");
            return lines("Position", new String[]{
                    String.format("X %.1f", p.x), String.format("Y %.1f", p.getBoundingBox().minY), String.format("Z %.1f", p.z)},
                    Compass.cardinal(p.yaw) + " " + Compass.axis(p.yaw));
        }
        String[] kv = line(id, mc, p, preview);
        if (kv == null) return preview ? pair(nameOf(id), "-") : null;
        return pair(kv[0], kv[1]);
    }

    private static String[] line(String id, MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
        long now = System.currentTimeMillis();
        if ("fps".equals(id)) return new String[]{"FPS", String.valueOf(MinecraftClient.getCurrentFps())};
        if ("cps".equals(id)) return new String[]{"CPS", ClickCounter.LEFT.cps(now) + " | " + ClickCounter.RIGHT.cps(now)};
        if ("ping".equals(id)) {
            int ping = ping(mc);
            return ping < 0 ? (preview ? new String[]{"Ping", "0 ms"} : null) : new String[]{"Ping", ping + " ms"};
        }
        if ("compass".equals(id)) {
            if (p == null) return new String[]{"Facing", "N"};
            float yaw = Compass.wrap(p.yaw);
            return new String[]{"Facing", Compass.cardinal(yaw) + " " + Compass.axis(yaw) + " " + Math.round(yaw) + "°"};
        }
        if ("clock".equals(id)) return new String[]{"Time", CLOCK.format(new Date())};
        if ("combo".equals(id)) {
            int c = Features.combo();
            return c <= 0 && !preview ? new String[]{"Combo", "0"} : new String[]{"Combo", String.valueOf(c)};
        }
        if ("reach".equals(id)) {
            double r = Features.lastReach();
            return new String[]{"Reach", r <= 0 ? "-" : String.format("%.2f", r)};
        }
        if ("speed".equals(id)) return new String[]{"Speed", String.format("%.1f b/s", Features.speed())};
        if ("server".equals(id)) {
            ServerInfo s = mc.getCurrentServerEntry();
            if (s != null && s.address != null) return new String[]{"Server", s.address};
            return mc.isInSingleplayer() ? new String[]{"Server", "Singleplayer"} : (preview ? new String[]{"Server", "play.example.net"} : null);
        }
        if ("memory".equals(id)) {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L, max = rt.maxMemory() / 1048576L;
            return new String[]{"Memory", (max > 0 ? used * 100 / max : 0) + "% " + used + "/" + max + " MB"};
        }
        if ("session".equals(id)) {
            long ms = gg.pk.legacy.r3.R3Rules.sessionMs(now);
            return ms < 0 ? (preview ? new String[]{"Session", "0:00"} : null) : new String[]{"Session", gg.pk.legacy.r3.R3Rules.formatSession(ms)};
        }
        if ("sprint".equals(id)) {
            String s = Features.movementStatus();
            return s == null ? (preview ? new String[]{"", "Sprinting (Toggled)"} : null) : new String[]{"", s};
        }
        return null;
    }

    public static int ping(MinecraftClient mc) {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.isInSingleplayer()) return -1;
        PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e == null ? -1 : e.getLatency();
    }

    // ------------------------------------------------------------------ card styles

    static int cardFill() { return Colors.withAlpha(0x101116, Math.round(PkConfig.get().hudOpacity * 2.55f)); }

    static int[] pair(String label, String value) {
        boolean prem = premium();
        int lw = label.isEmpty() ? 0 : Draw.width(label) + 5;
        int w = lw + Draw.width(value) + 10, h = 14;
        if (prem) {
            Draw.card(0, 0, w, h, 3, cardFill(), 0x1FFFFFFF);
            if (lw > 0) Draw.text(label, 5, 3, 0xFF9A9DAB);
            Draw.text(value, 5 + lw, 3, Colors.TEXT);
        } else {
            if (lw > 0) Draw.textShadow(label + ":", 5, 3, PkLegacy.accent());
            Draw.textShadow(value, 5 + lw + (lw > 0 ? 3 : 0), 3, 0xFFFFFFFF);
        }
        return new int[]{w, h};
    }

    static int[] lines(String title, String[] rows, String tail) {
        int w = Draw.width(title) + 10;
        for (String r : rows) w = Math.max(w, Draw.width(r) + 10);
        if (tail != null) w = Math.max(w, Draw.width(tail) + 10);
        int h = 6 + 10 * (rows.length + 1 + (tail != null ? 1 : 0));
        if (premium()) Draw.card(0, 0, w, h, 3, cardFill(), 0x1FFFFFFF);
        Draw.text(title, 5, 4, 0xFF9A9DAB);
        int y = 14;
        for (String r : rows) { Draw.text(r, 5, y, Colors.TEXT); y += 10; }
        if (tail != null) Draw.text(tail, 5, y, PkLegacy.accent());
        return new int[]{w, h};
    }

    static int[] keystrokes(GameOptions o) {
        int k = 22, g = 2;
        key(o.forwardKey, "W", k + g, 0, k, k);
        key(o.leftKey, "A", 0, k + g, k, k);
        key(o.backKey, "S", k + g, k + g, k, k);
        key(o.rightKey, "D", 2 * (k + g), k + g, k, k);
        int row = 2 * (k + g);
        int half = (3 * k + 2 * g - g) / 2;
        long now = System.currentTimeMillis();
        key(o.attackKey, "LMB", 0, row, half, k, ClickCounter.LEFT.cps(now) + " CPS");
        key(o.useKey, "RMB", half + g, row, 3 * k + 2 * g - half - g, k, ClickCounter.RIGHT.cps(now) + " CPS");
        key(o.jumpKey, "", 0, row + k + g, 3 * k + 2 * g, 10);
        return new int[]{3 * k + 2 * g, row + k + g + 10};
    }

    private static final Map<KeyBinding, Float> PRESS = new LinkedHashMap<KeyBinding, Float>();

    private static void key(KeyBinding kb, String label, int x, int y, int w, int h) { key(kb, label, x, y, w, h, null); }

    private static void key(KeyBinding kb, String label, int x, int y, int w, int h, String sub) {
        boolean down = kb.isPressed();
        Float f = PRESS.get(kb);
        float v = f == null ? 0 : f;
        v += (down ? 1 : -1) * 0.25f;
        v = Math.max(0, Math.min(1, v));
        PRESS.put(kb, v);
        int fill = Colors.mix(cardFill(), Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0xE0), v);
        Draw.card(x, y, x + w, y + h, 3, fill, 0x1FFFFFFF);
        if (label.isEmpty()) {
            Draw.rect(x + w / 2f - 10, y + h / 2f - 0.5f, x + w / 2f + 10, y + h / 2f + 0.5f, Colors.TEXT);
            return;
        }
        if (sub == null) Draw.centered(label, x + w / 2f, y + (h - 8) / 2f, Colors.TEXT);
        else {
            Draw.centered(label, x + w / 2f, y + 3, Colors.TEXT);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + w / 2f, y + 13, 0);
            GlStateManager.scale(0.5f, 0.5f, 1f);
            Draw.centered(sub, 0, 0, 0xFFC9CBD6);
            GlStateManager.popMatrix();
        }
    }

    static int[] armor(ClientPlayerEntity p, boolean preview) {
        List<ItemStack> items = new ArrayList<ItemStack>();
        if (p != null) {
            for (int i = 3; i >= 0; i--) { ItemStack s = p.inventory.getArmor(i); if (s != null) items.add(s); }
            ItemStack hand = p.getMainHandStack();
            if (hand != null) items.add(hand);
        }
        if (items.isEmpty()) return preview ? pair("Armor", "none") : null;
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = 0, y = 0;
        int[] widths = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = items.get(i);
            String t = durability(s);
            widths[i] = 20 + (t == null ? 0 : Draw.width(t) + 2);
            w = Math.max(w, widths[i]);
        }
        if (premium()) Draw.card(0, 0, w + 6, items.size() * 18 + 4, 3, cardFill(), 0x1FFFFFFF);
        GlStateManager.pushMatrix();
        DiffuseLighting.enableNormally();
        GlStateManager.enableRescaleNormal();
        for (ItemStack s : items) {
            mc.getItemRenderer().renderInGuiWithOverrides(s, 3, y + 3);
            y += 18;
        }
        DiffuseLighting.disable();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableLighting();
        GlStateManager.popMatrix();
        y = 0;
        for (ItemStack s : items) {
            String t = durability(s);
            if (t != null) Draw.text(t, 22, y + 8, durColor(s));
            y += 18;
        }
        return new int[]{w + 6, items.size() * 18 + 4};
    }

    static String durability(ItemStack s) {
        if (s.isDamageable() && s.getMaxDamage() > 0) return String.valueOf(s.getMaxDamage() - s.getDamage());
        return s.count > 1 ? String.valueOf(s.count) : null;
    }

    static int durColor(ItemStack s) {
        if (!s.isDamageable() || s.getMaxDamage() <= 0) return Colors.TEXT;
        float f = (s.getMaxDamage() - s.getDamage()) / (float) s.getMaxDamage();
        return f > 0.5f ? Colors.TEXT : f > 0.2f ? 0xFFFFC857 : Colors.BAD;
    }

    static int[] potions(ClientPlayerEntity p, boolean preview) {
        Collection<StatusEffectInstance> fx = p == null ? null : p.getStatusEffectInstances();
        List<String[]> rows = new ArrayList<String[]>();
        if (fx != null) for (StatusEffectInstance e : fx) {
            StatusEffect se = e.getEffectId() >= 0 && e.getEffectId() < StatusEffect.STATUS_EFFECTS.length
                    ? StatusEffect.STATUS_EFFECTS[e.getEffectId()] : null;
            if (se == null) continue;
            String name = I18n.translate(se.getTranslationKey());
            if (e.getAmplifier() > 0) name += " " + roman(e.getAmplifier() + 1);
            rows.add(new String[]{name, StatusEffect.getFormattedDuration(e), se.isNegative() ? "bad" : ""});
        }
        if (rows.isEmpty()) {
            if (!preview) return null;
            rows.add(new String[]{"Speed II", "1:30", ""});
        }
        int w = 0;
        for (String[] r : rows) w = Math.max(w, Draw.width(r[0]) + Draw.width(r[1]) + 16);
        int h = rows.size() * 11 + 5;
        if (premium()) Draw.card(0, 0, w, h, 3, cardFill(), 0x1FFFFFFF);
        int y = 4;
        for (String[] r : rows) {
            Draw.text(r[0], 5, y, "bad".equals(r[2]) ? 0xFFFF8A8A : Colors.TEXT);
            Draw.text(r[1], w - 5 - Draw.width(r[1]), y, 0xFF9A9DAB);
            y += 11;
        }
        return new int[]{w, h};
    }

    static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }
}
