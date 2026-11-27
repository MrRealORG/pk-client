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
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Every item the PK HUD can show. Each one measures itself, then draws at (0, 0) of its own box; {@link HudLayout}
 * decides where the box sits. Values are always real: an item with nothing to show (no effects, no ping in
 * singleplayer) is hidden in game and shows a muted placeholder only inside the HUD editor.
 */
public enum HudElement {
    FPS("fps", "FPS", c -> c.hudFps, (c, v) -> c.hudFps = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) { return pair("FPS", Integer.toString(mc.getCurrentFps())); }
    },
    CPS("cps", "CPS", c -> c.hudCps, (c, v) -> c.hudCps = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) { return pair("CPS", Cps.left() + " | " + Cps.right()); }
    },
    PING("ping", "Ping", c -> c.hudPing, (c, v) -> c.hudPing = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            if (!mc.isInSingleplayer() && mc.getNetworkHandler() != null && mc.player != null) {
                PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                if (e != null) return pair("Ping", e.getLatency() + " ms");
            }
            return preview ? placeholder("Ping", "on servers") : null;
        }
    },
    SPEED("speed", "Speed", c -> c.hudSpeed, (c, v) -> c.hudSpeed = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) { return pair("Speed", String.format(Locale.ROOT, "%.1f b/s", PkHud.speed())); }
    },
    CLOCK("clock", "Clock", c -> c.hudClock, (c, v) -> c.hudClock = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) { return pair("Time", LocalTime.now().format(CLOCK_FMT)); }
    },
    DAY("day", "Day counter", c -> c.hudDay, (c, v) -> c.hudDay = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            if (mc.world == null) return null;
            return pair("Day", Long.toString(mc.world.getTimeOfDay() / 24000L + 1));
        }
    },
    BIOME("biome", "Biome", c -> c.hudBiome, (c, v) -> c.hudBiome = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            if (mc.world == null || mc.player == null) return null;
            var key = mc.world.getBiome(mc.player.getBlockPos()).getKey();
            if (key.isEmpty()) return preview ? placeholder("Biome", "unknown") : null;
            return pair("Biome", Text.translatable(key.get().getValue().toTranslationKey("biome")).getString());
        }
    },
    MEMORY("memory", "Memory", c -> c.hudMemory, (c, v) -> c.hudMemory = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            Runtime r = Runtime.getRuntime();
            long used = r.totalMemory() - r.freeMemory(), max = r.maxMemory();
            return pair("Mem", (used * 100 / Math.max(1, max)) + "% " + (used >> 20) + "/" + (max >> 20) + " MB");
        }
    },
    SERVER("server", "Server address", c -> c.hudServer, (c, v) -> c.hudServer = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            ServerInfo s = mc.getCurrentServerEntry();
            if (s != null && !mc.isInSingleplayer()) return pair("IP", s.address);
            return preview ? placeholder("IP", "on servers") : null;
        }
    },
    COMBO("combo", "Combo counter", c -> c.hudCombo, (c, v) -> c.hudCombo = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            int n = Combat.combo(System.currentTimeMillis());
            return pair("Combo", Integer.toString(n));
        }
    },
    REACH("reach", "Reach display", c -> c.hudReach, (c, v) -> c.hudReach = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            double r = Combat.reach(System.currentTimeMillis());
            if (r < 0) return preview ? placeholder("Reach", "after a hit") : pair("Reach", "-");
            return pair("Reach", String.format(Locale.ROOT, "%.2f m", r));
        }
    },
    ITEMS("items", "Item counter", c -> c.hudItems, (c, v) -> c.hudItems = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            int[] n = itemCounts(mc);
            int shown = (n[0] > 0 ? 1 : 0) + (n[1] > 0 ? 1 : 0);
            if (shown == 0) return preview ? new int[]{PAD + PkFont.width(tr, "Arrows and totems") + PAD, 15} : null;
            int w = 0;
            if (n[0] > 0) w += 3 + 16 + 3 + PkFont.width(tr, Integer.toString(n[0])) + 3;
            if (n[1] > 0) w += 3 + 16 + 3 + PkFont.width(tr, Integer.toString(n[1])) + 3;
            return new int[]{w + 2, 18};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            int[] n = itemCounts(mc);
            box(ctx, w, h);
            if (n[0] == 0 && n[1] == 0) { PkFont.draw(ctx, tr, "Arrows and totems", PAD, 4, MUTE); return; }
            int x = 3;
            if (n[0] > 0) {
                ctx.drawItem(new ItemStack(net.minecraft.item.Items.ARROW), x, 1);
                x += 19;
                PkFont.draw(ctx, tr, Integer.toString(n[0]), x, 5, INK);
                x += PkFont.width(tr, Integer.toString(n[0])) + 6;
            }
            if (n[1] > 0) {
                ctx.drawItem(new ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING), x, 1);
                x += 19;
                PkFont.draw(ctx, tr, Integer.toString(n[1]), x, 5, n[1] == 1 ? PkTheme.accent() : INK);
            }
        }
    },
    COMPASS("compass", "Direction bar", c -> c.hudCompass, (c, v) -> c.hudCompass = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            return mc.player == null ? null : new int[]{COMPASS_W, 24};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            box(ctx, w, h);
            float heading = Combat.heading(MathHelper.wrapDegrees(mc.player.getYaw()));
            float span = 150f;                 // degrees across the bar
            float ppd = (w - 8) / span;        // pixels per degree
            int cx = w / 2;
            int start = (int) Math.floor((heading - span / 2) / 15f) * 15;
            for (int d = start; d <= heading + span / 2; d += 15) {
                float x = cx + (d - heading) * ppd;
                if (x < 4 || x > w - 4) continue;
                int deg = Math.floorMod(d, 360);
                int ix = Math.round(x);
                float edge = Math.min(x - 4, w - 4 - x) / 18f;   // fade at the ends
                float a = Math.max(0.15f, Math.min(1f, edge));
                if (deg % 45 == 0) {
                    String p = Combat.point(deg);
                    boolean main = deg % 90 == 0;
                    int col = Colors.withAlpha(deg == 0 ? PkTheme.accent() : (main ? INK : MUTE), a);
                    if (main) PkFont.drawBold(ctx, tr, p, ix - PkFont.boldWidth(tr, p) / 2, 4, col);
                    else PkFont.draw(ctx, tr, p, ix - PkFont.width(tr, p) / 2, 4, col);
                } else {
                    ctx.fill(ix, 6, ix + 1, 10, Colors.withAlpha(MUTE, a * 0.8f));
                }
            }
            // centre marker and exact degrees
            ctx.fill(cx - 1, 0, cx + 1, 3, PkTheme.accent());
            String deg = Math.round(heading) % 360 + "\u00b0";
            PkFont.draw(ctx, tr, deg, cx - PkFont.width(tr, deg) / 2, h - 10, MUTE);
        }
    },
    COORDS("coords", "Coordinates", c -> c.hudCoords, (c, v) -> c.hudCoords = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            if (mc.player == null) return null;
            String[] v = coords(mc.player);
            int vw = 0;
            for (String s : v) vw = Math.max(vw, PkFont.width(tr, s));
            int lw = PkFont.width(tr, "X");
            int fw = Math.max(PkFont.boldWidth(tr, "W"), PkFont.width(tr, "+X"));
            return new int[]{PAD + lw + 5 + vw + 10 + fw + PAD, 4 + 3 * LINE + 2};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            box(ctx, w, h);
            String[] v = coords(mc.player);
            String[] l = {"X", "Y", "Z"};
            int lw = PkFont.width(tr, "X");
            for (int i = 0; i < 3; i++) {
                PkFont.draw(ctx, tr, l[i], PAD, 4 + i * LINE, label());
                PkFont.draw(ctx, tr, v[i], PAD + lw + 5, 4 + i * LINE, INK);
            }
            Direction d = mc.player.getHorizontalFacing();
            String letter = d.asString().substring(0, 1).toUpperCase(Locale.ROOT);
            String ax = switch (d) { case NORTH -> "-Z"; case SOUTH -> "+Z"; case EAST -> "+X"; case WEST -> "-X"; default -> ""; };
            int fw = Math.max(PkFont.boldWidth(tr, "W"), PkFont.width(tr, "+X"));
            int fx = w - PAD - fw;
            PkFont.drawBold(ctx, tr, letter, fx + (fw - PkFont.boldWidth(tr, letter)) / 2, 4 + LINE / 2, INK);
            PkFont.draw(ctx, tr, ax, fx + (fw - PkFont.width(tr, ax)) / 2, 4 + LINE / 2 + LINE, MUTE);
        }
    },
    POTIONS("potions", "Potion effects", c -> c.hudPotions, (c, v) -> c.hudPotions = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            List<StatusEffectInstance> list = effects(mc);
            if (list.isEmpty()) return preview ? new int[]{PAD + PkFont.width(tr, "Potion effects") + PAD, 15} : null;
            int w = 0;
            for (StatusEffectInstance e : list) w = Math.max(w, Math.max(PkFont.width(tr, effectName(e)), PkFont.width(tr, effectTime(e))));
            return new int[]{4 + 16 + 5 + w + PAD, list.size() * 22 + 2};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            List<StatusEffectInstance> list = effects(mc);
            box(ctx, w, h);
            if (list.isEmpty()) { PkFont.draw(ctx, tr, "Potion effects", PAD, 4, MUTE); return; }
            for (int i = 0; i < list.size(); i++) {
                StatusEffectInstance e = list.get(i);
                int y = 1 + i * 22;
                var sprite = mc.getStatusEffectSpriteManager().getSprite(e.getEffectType());
                ctx.drawSpriteStretched(RenderLayer::getGuiTextured, sprite, 4, y + 3, 16, 16);
                PkFont.draw(ctx, tr, effectName(e), 25, y + 2, INK);
                boolean ending = !e.isInfinite() && e.getDuration() < 200;
                PkFont.draw(ctx, tr, effectTime(e), 25, y + 11, ending ? PkTheme.accent() : MUTE);
            }
        }
    },
    ARMOR("armor", "Armor and held item", c -> c.hudArmor, (c, v) -> c.hudArmor = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            List<ItemStack> items = armor(mc);
            if (items.isEmpty()) return preview ? new int[]{PAD + PkFont.width(tr, "Armor") + PAD, 15} : null;
            return new int[]{3 + 16 + 4 + PkFont.width(tr, "9999") + PAD, items.size() * 18 + 2};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            List<ItemStack> items = armor(mc);
            box(ctx, w, h);
            if (items.isEmpty()) { PkFont.draw(ctx, tr, "Armor", PAD, 4, MUTE); return; }
            for (int i = 0; i < items.size(); i++) {
                ItemStack st = items.get(i);
                int iy = 1 + i * 18;
                ctx.drawItem(st, 3, iy + 1);
                String n = null;
                int col = INK;
                if (st.isDamageable()) {
                    int left = st.getMaxDamage() - st.getDamage();
                    n = Integer.toString(left);
                    if (left / (float) st.getMaxDamage() < 0.2f) col = PkTheme.accent();
                } else if (st.getCount() > 1) n = Integer.toString(st.getCount());
                if (n != null) PkFont.draw(ctx, tr, n, 23, iy + 5, col);
            }
        }
    },
    KEYSTROKES("keystrokes", "Keystrokes", c -> c.hudKeystrokes, (c, v) -> c.hudKeystrokes = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) { return new int[]{3 * K + 2 * G, 2 * K + G + G + 20 + G + 9}; }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            var o = mc.options;
            key(ctx, tr, K + G, 0, K, K, "W", null, o.forwardKey.isPressed());
            key(ctx, tr, 0, K + G, K, K, "A", null, o.leftKey.isPressed());
            key(ctx, tr, K + G, K + G, K, K, "S", null, o.backKey.isPressed());
            key(ctx, tr, 2 * (K + G), K + G, K, K, "D", null, o.rightKey.isPressed());
            int half = (w - G) / 2, my = 2 * (K + G);
            key(ctx, tr, 0, my, half, 20, "LMB", Cps.left() + " CPS", o.attackKey.isPressed());
            key(ctx, tr, half + G, my, w - half - G, 20, "RMB", Cps.right() + " CPS", o.useKey.isPressed());
            int sy = my + 20 + G;
            boolean jump = o.jumpKey.isPressed();
            Round.fill(ctx, 0, sy, w, 9, 2, jump ? KEY_DOWN : keyBg());
            ctx.fill(w / 2 - 10, sy + 4, w / 2 + 10, sy + 5, jump ? 0xFF141518 : INK);
        }
    },
    PARTY("party", "Party", c -> c.hudParty, (c, v) -> c.hudParty = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            return PartyOverlay.size(tr, preview);
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            PartyOverlay.draw(ctx, tr, w, h, preview);
        }
    };

    static final int PAD = 5, LINE = 10, K = 22, G = 2, COMPASS_W = 150;
    static final int INK = 0xFFF3F1EE, MUTE = 0xFFA3A6AD, KEY_DOWN = 0xE6F3F1EE;
    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public final String id, title;
    private final Predicate<PkConfig> enabled;
    private final java.util.function.BiConsumer<PkConfig, Boolean> setter;

    HudElement(String id, String title, Predicate<PkConfig> enabled, java.util.function.BiConsumer<PkConfig, Boolean> setter) {
        this.id = id;
        this.title = title;
        this.enabled = enabled;
        this.setter = setter;
    }

    public boolean enabled() {
        PkConfig config = PkConfig.get();
        if (!enabled.test(config)) return false;
        // Launcher overlay preferences can hide the matching HUD item; local toggles remain the user's extra opt-out.
        var partyOverlay = gg.pk.client.PkClient.party().overlay();
        return (this != FPS || partyOverlay.fps()) && (this != PING || partyOverlay.ping());
    }
    public void setEnabled(boolean v) { setter.accept(PkConfig.get(), v); }

    /** One-line items return {label, value} (or {label, value, "muted"} for an editor placeholder); null hides them. */
    String[] text(MinecraftClient mc, boolean preview) { return null; }

    /** Box size in HUD pixels, or null when there is nothing to show. */
    int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
        String[] t = text(mc, preview);
        if (t == null) return null;
        return new int[]{PAD + PkFont.width(tr, t[0]) + 4 + PkFont.width(tr, t[1]) + PAD, 15};
    }

    void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
        String[] t = text(mc, preview);
        if (t == null) return;
        box(ctx, w, h);
        boolean muted = t.length > 2;
        PkFont.draw(ctx, tr, t[0], PAD, 4, muted ? MUTE : label());
        PkFont.draw(ctx, tr, t[1], PAD + PkFont.width(tr, t[0]) + 4, 4, muted ? MUTE : INK);
    }

    public static HudElement byId(String id) {
        for (HudElement e : values()) if (e.id.equals(id)) return e;
        return null;
    }

    // ---- shared look

    static void box(DrawContext ctx, int w, int h) {
        if (PkConfig.get().hudBackground) Round.fill(ctx, 0, 0, w, h, 3, Colors.withAlpha(0xFF0B0C0E, 0.62f));
    }

    static int label() { return PkTheme.accent(); }

    static int keyBg() { return Colors.withAlpha(0xFF0B0C0E, PkConfig.get().hudBackground ? 0.62f : 0.3f); }

    static void key(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String label, String sub, boolean down) {
        Round.fill(ctx, x, y, w, h, 3, down ? KEY_DOWN : keyBg());
        int col = down ? 0xFF141518 : INK;
        if (sub == null) {
            PkFont.drawBold(ctx, tr, label, x + (w - PkFont.boldWidth(tr, label)) / 2, y + (h - 8) / 2, col);
        } else {
            PkFont.drawBold(ctx, tr, label, x + (w - PkFont.boldWidth(tr, label)) / 2, y + 2, col);
            float s = 0.75f;
            int sw = (int) (PkFont.width(tr, sub) * s);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x + (w - sw) / 2f, y + 12, 0);
            ctx.getMatrices().scale(s, s, 1);
            PkFont.draw(ctx, tr, sub, 0, 0, down ? 0xFF3A3D44 : MUTE);
            ctx.getMatrices().pop();
        }
    }

    static String[] pair(String l, String v) { return new String[]{l, v}; }
    static String[] placeholder(String l, String v) { return new String[]{l, v, "muted"}; }

    static String[] coords(ClientPlayerEntity p) {
        return new String[]{Integer.toString(MathHelper.floor(p.getX())), Integer.toString(MathHelper.floor(p.getY())), Integer.toString(MathHelper.floor(p.getZ()))};
    }

    static List<StatusEffectInstance> effects(MinecraftClient mc) {
        List<StatusEffectInstance> out = new ArrayList<>();
        if (mc.player == null) return out;
        for (StatusEffectInstance e : mc.player.getStatusEffects()) if (e.shouldShowIcon()) out.add(e);
        return out;
    }

    static String effectName(StatusEffectInstance e) {
        return Text.translatable(e.getEffectType().value().getTranslationKey()).getString()
                + (e.getAmplifier() > 0 ? " " + roman(e.getAmplifier() + 1) : "");
    }

    static String effectTime(StatusEffectInstance e) { return e.isInfinite() ? "\u221e" : PkHud.timeLeft(e.getDuration()); }

    static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : Integer.toString(n);
    }

    /** {arrows of every kind, totems} across the whole inventory, offhand included. */
    static int[] itemCounts(MinecraftClient mc) {
        int[] n = new int[2];
        if (mc.player == null) return n;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack st = inv.getStack(i);
            if (st.isEmpty()) continue;
            if (st.isIn(net.minecraft.registry.tag.ItemTags.ARROWS)) n[0] += st.getCount();
            else if (st.isOf(net.minecraft.item.Items.TOTEM_OF_UNDYING)) n[1] += st.getCount();
        }
        return n;
    }

    static List<ItemStack> armor(MinecraftClient mc) {
        List<ItemStack> items = new ArrayList<>();
        if (mc.player == null) return items;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
        for (EquipmentSlot s : slots) {
            ItemStack st = mc.player.getEquippedStack(s);
            if (!st.isEmpty() && (s != EquipmentSlot.MAINHAND || st.isDamageable())) items.add(st);
        }
        return items;
    }
}
