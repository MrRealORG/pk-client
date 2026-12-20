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
        @Override String[] text(MinecraftClient mc, boolean preview) {
            if (PkConfig.get().hudFpsLow) {
                int low = gg.pk.client.visual.FrameStats.lowFps(0.01);
                if (low > 0) return pair("FPS", mc.getCurrentFps() + "  \u00b7  " + low + " low");
            }
            return pair("FPS", Integer.toString(mc.getCurrentFps()));
        }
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
            return pair("Day", Long.toString(gg.pk.client.mods.WorldLook.realTimeOfDay(mc.world) / 24000L + 1));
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
            if (s != null && !mc.isInSingleplayer()) return pair("IP", gg.pk.client.streamer.StreamerText.server(s.address));
            return preview ? placeholder("IP", "on servers") : null;
        }
    },
    SESSION("session", "Session time", c -> c.hudSession, (c, v) -> c.hudSession = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            long ms = SessionClock.sinceMs(System.currentTimeMillis());
            if (ms < 0) return preview ? placeholder("Session", "in a world") : null;
            return pair("Session", SessionClock.format(ms));
        }
    },
    SPRINT("sprint", "Sprint and sneak status", c -> c.hudSprint, (c, v) -> c.hudSprint = v) {
        @Override String[] text(MinecraftClient mc, boolean preview) {
            ClientPlayerEntity p = mc.player;
            if (p == null) return preview ? placeholder("Sprint", "toggled") : null;
            boolean sprintToggle = mc.options.getSprintToggled().getValue(), sneakToggle = mc.options.getSneakToggled().getValue();
            if (p.isSneaking()) return pair("Sneak", sneakToggle && mc.options.sneakKey.isPressed() ? "toggled" : "held");
            if (p.isSprinting()) return pair("Sprint", sprintToggle && mc.options.sprintKey.isPressed() ? "toggled" : "on");
            return preview ? placeholder("Sprint", "toggled") : null;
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
            int[] n = Snap.COUNTS;
            int shown = (n[0] > 0 ? 1 : 0) + (n[1] > 0 ? 1 : 0);
            if (shown == 0) return preview ? new int[]{PAD + PkFont.width(tr, "Arrows and totems") + PAD, 15} : null;
            int w = 0;
            if (n[0] > 0) w += 3 + 16 + 3 + PkFont.width(tr, Snap.COUNT_TXT[0]) + 3;
            if (n[1] > 0) w += 3 + 16 + 3 + PkFont.width(tr, Snap.COUNT_TXT[1]) + 3;
            return new int[]{w + 2, 18};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            int[] n = Snap.COUNTS;
            box(ctx, w, h);
            if (n[0] == 0 && n[1] == 0) { PkFont.draw(ctx, tr, "Arrows and totems", PAD, 4, MUTE); return; }
            int x = 3;
            if (n[0] > 0) {
                ctx.drawItem(Snap.ARROW, x, 1);
                x += 19;
                PkFont.draw(ctx, tr, Snap.COUNT_TXT[0], x, 5, INK);
                x += PkFont.width(tr, Snap.COUNT_TXT[0]) + 6;
            }
            if (n[1] > 0) {
                ctx.drawItem(Snap.TOTEM, x, 1);
                x += 19;
                PkFont.draw(ctx, tr, Snap.COUNT_TXT[1], x, 5, n[1] == 1 ? accent() : INK);
            }
        }
    },
    TOTEMS("totems", "Totem count", c -> c.hudTotems, (c, v) -> c.hudTotems = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            if (mc.player == null) return null;
            return new int[]{3 + 16 + 4 + Math.max(PkFont.width(tr, "00"), PkFont.width(tr, Snap.TOTEM_TXT)) + PAD, 18};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            box(ctx, w, h);
            if (Snap.TOTEM == null) return;
            ctx.drawItem(Snap.TOTEM, 3, 1);
            int n = gg.pk.client.mods.Totems.count();
            boolean low = n <= PkConfig.get().lowTotemAt;
            PkFont.draw(ctx, tr, Snap.TOTEM_TXT, 23, 5, low ? accent() : INK);
        }
    },
    TOTEM_POPS("totempops", "Totem pops", c -> c.hudTotemPops && c.totemPops, (c, v) -> c.hudTotemPops = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            List<String[]> rows = Snap.POPS;
            if (rows.isEmpty()) return preview ? new int[]{PAD + PkFont.width(tr, "Totem pops") + PAD, 15} : null;
            int w = PkFont.width(tr, "TOTEM POPS");
            for (String[] r : rows) w = Math.max(w, PkFont.width(tr, r[0]) + 8 + PkFont.width(tr, r[1]));
            return new int[]{PAD + w + PAD, 4 + LINE + rows.size() * LINE + 2};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            List<String[]> rows = Snap.POPS;
            box(ctx, w, h);
            if (rows.isEmpty()) { PkFont.draw(ctx, tr, "Totem pops", PAD, 4, MUTE); return; }
            PkFont.draw(ctx, tr, "TOTEM POPS", PAD, 4, label());
            for (int i = 0; i < rows.size(); i++) {
                int y = 4 + LINE + i * LINE;
                PkFont.draw(ctx, tr, rows.get(i)[0], PAD, y, INK);
                PkFont.draw(ctx, tr, rows.get(i)[1], w - PAD - PkFont.width(tr, rows.get(i)[1]), y, accent());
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
                    int col = Colors.withAlpha(deg == 0 ? accent() : (main ? INK : MUTE), a);
                    if (main) PkFont.drawBold(ctx, tr, p, ix - PkFont.boldWidth(tr, p) / 2, 4, col);
                    else PkFont.draw(ctx, tr, p, ix - PkFont.width(tr, p) / 2, 4, col);
                } else {
                    ctx.fill(ix, 6, ix + 1, 10, Colors.withAlpha(MUTE, a * 0.8f));
                }
            }
            // centre marker and exact degrees
            ctx.fill(cx - 1, 0, cx + 1, 3, accent());
            String deg = Snap.degrees(Math.round(heading));
            PkFont.draw(ctx, tr, deg, cx - PkFont.width(tr, deg) / 2, h - 10, MUTE);
        }
    },
    COORDS("coords", "Coordinates", c -> c.hudCoords, (c, v) -> c.hudCoords = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            if (mc.player == null) return null;
            String[] v = Snap.COORDS;
            int vw = 0;
            for (String s : v) vw = Math.max(vw, PkFont.width(tr, s));
            int lw = PkFont.width(tr, "X");
            int fw = Math.max(PkFont.boldWidth(tr, "W"), PkFont.width(tr, "+X"));
            int w = PAD + lw + 5 + vw + 10 + fw + PAD;
            boolean biome = PkConfig.get().coordsBiome && Snap.biome != null;
            if (biome) w = Math.max(w, PAD + PkFont.width(tr, Snap.biome) + PAD);
            return new int[]{w, 4 + 3 * LINE + 2 + (biome ? LINE : 0)};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            box(ctx, w, h);
            String[] v = gg.pk.client.streamer.StreamerText.hideCoords() ? HIDDEN3 : Snap.COORDS;
            int lw = PkFont.width(tr, "X");
            for (int i = 0; i < 3; i++) {
                PkFont.draw(ctx, tr, AXES[i], PAD, 4 + i * LINE, label());
                PkFont.draw(ctx, tr, v[i], PAD + lw + 5, 4 + i * LINE, INK);
            }
            int fw = Math.max(PkFont.boldWidth(tr, "W"), PkFont.width(tr, "+X"));
            int fx = w - PAD - fw;
            PkFont.drawBold(ctx, tr, Snap.facing, fx + (fw - PkFont.boldWidth(tr, Snap.facing)) / 2, 4 + LINE / 2, INK);
            PkFont.draw(ctx, tr, Snap.facingAxis, fx + (fw - PkFont.width(tr, Snap.facingAxis)) / 2, 4 + LINE / 2 + LINE, MUTE);
            if (PkConfig.get().coordsBiome && Snap.biome != null) PkFont.draw(ctx, tr, Snap.biome, PAD, 4 + 3 * LINE, MUTE);
        }
    },
    POTIONS("potions", "Potion effects", c -> c.hudPotions, (c, v) -> c.hudPotions = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            List<StatusEffectInstance> list = Snap.EFFECTS;
            if (list.isEmpty()) return preview ? new int[]{PAD + PkFont.width(tr, "Potion effects") + PAD, 15} : null;
            int w = 0;
            for (int i = 0; i < list.size(); i++) w = Math.max(w, Math.max(PkFont.width(tr, Snap.EFFECT_NAME.get(i)), PkFont.width(tr, Snap.EFFECT_TIME.get(i))));
            return new int[]{4 + 16 + 5 + w + PAD, list.size() * 22 + 2};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            List<StatusEffectInstance> list = Snap.EFFECTS;
            box(ctx, w, h);
            if (list.isEmpty()) { PkFont.draw(ctx, tr, "Potion effects", PAD, 4, MUTE); return; }
            for (int i = 0; i < list.size(); i++) {
                StatusEffectInstance e = list.get(i);
                int y = 1 + i * 22;
                var sprite = mc.getStatusEffectSpriteManager().getSprite(e.getEffectType());
                ctx.drawSpriteStretched(GUI_TEXTURED, sprite, 4, y + 3, 16, 16);
                PkFont.draw(ctx, tr, Snap.EFFECT_NAME.get(i), 25, y + 2, INK);
                boolean ending = !e.isInfinite() && e.getDuration() < 200;
                PkFont.draw(ctx, tr, Snap.EFFECT_TIME.get(i), 25, y + 11, ending ? accent() : MUTE);
            }
        }
    },
    ARMOR("armor", "Armor and held item", c -> c.hudArmor, (c, v) -> c.hudArmor = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            List<ItemStack> items = Snap.ARMOR;
            if (items.isEmpty()) return preview ? new int[]{PAD + PkFont.width(tr, "Armor") + PAD, 15} : null;
            return new int[]{3 + 16 + 4 + PkFont.width(tr, "9999") + PAD, items.size() * 18 + 2};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            List<ItemStack> items = Snap.ARMOR;
            box(ctx, w, h);
            if (items.isEmpty()) { PkFont.draw(ctx, tr, "Armor", PAD, 4, MUTE); return; }
            for (int i = 0; i < items.size(); i++) {
                ItemStack st = items.get(i);
                int iy = 1 + i * 18;
                ctx.drawItem(st, 3, iy + 1);
                String n = Snap.ARMOR_TXT.get(i);
                if (n != null) PkFont.draw(ctx, tr, n, 23, iy + 5, Snap.ARMOR_LOW.get(i) ? accent() : INK);
            }
        }
    },
    PARTY("party", "PK Party", c -> c.hudParty, (c, v) -> c.hudParty = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            List<gg.pk.client.link.PkLink.PartyMember> m = Snap.PARTY;
            if (m.isEmpty()) return preview ? new int[]{PAD + PkFont.width(tr, "PK Party") + PAD, 15} : null;
            int w = PkFont.width(tr, "PK PARTY");
            for (int i = 0; i < m.size(); i++) w = Math.max(w, 10 + PkFont.width(tr, m.get(i).name()) + (m.get(i).host() ? 8 : 0));
            return new int[]{PAD + w + PAD, 4 + LINE + m.size() * LINE + 2};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            List<gg.pk.client.link.PkLink.PartyMember> m = Snap.PARTY;
            box(ctx, w, h);
            if (m.isEmpty()) { PkFont.draw(ctx, tr, "PK Party", PAD, 4, MUTE); return; }
            PkFont.draw(ctx, tr, "PK PARTY", PAD, 4, label());
            for (int i = 0; i < m.size(); i++) {
                var p = m.get(i);
                int y = 4 + LINE + i * LINE;
                // speaking = solid square in accent, muted = hollow grey, idle = small grey square
                int dot = p.speaking() ? accent() : MUTE;
                if (p.muted()) {
                    ctx.fill(PAD, y + 1, PAD + 6, y + 2, dot); ctx.fill(PAD, y + 5, PAD + 6, y + 6, dot);
                    ctx.fill(PAD, y + 1, PAD + 1, y + 6, dot); ctx.fill(PAD + 5, y + 1, PAD + 6, y + 6, dot);
                } else ctx.fill(PAD + (p.speaking() ? 0 : 1), y + (p.speaking() ? 1 : 2), PAD + (p.speaking() ? 6 : 5), y + (p.speaking() ? 7 : 6), dot);
                PkFont.draw(ctx, tr, p.name(), PAD + 10, y, p.speaking() ? INK : MUTE);
                if (p.host()) ctx.fill(PAD + 10 + PkFont.width(tr, p.name()) + 3, y + 3, PAD + 10 + PkFont.width(tr, p.name()) + 7, y + 7, accent());
            }
        }
    },
    ARROWS("arrows", "Arrow counter", c -> c.hudArrows, (c, v) -> c.hudArrows = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            if (mc.player == null) return preview ? new int[]{PAD + PkFont.width(tr, "Arrows") + PAD, 15} : null;
            if (!preview && PkConfig.get().arrowsOnlyWithBow && !V4.holdingBow(mc)) return null;
            return new int[]{3 + 16 + 4 + Math.max(PkFont.width(tr, "000"), PkFont.width(tr, V4.arrowsTxt)) + PAD, 18};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            box(ctx, w, h);
            if (Snap.ARROW != null) ctx.drawItem(Snap.ARROW, 3, 1);
            PkFont.draw(ctx, tr, V4.arrowsTxt, 3 + 16 + 4, 5, V4.arrows == 0 ? accent() : INK);
        }
    },
    PACKS("packs", "Pack display", c -> c.hudPacks, (c, v) -> c.hudPacks = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            List<String> p = V4.packs;
            if (p.isEmpty()) return preview ? new int[]{PAD + PkFont.width(tr, "No resource packs") + PAD, 15} : null;
            int w = PkFont.width(tr, "Packs");
            for (String s : p) w = Math.max(w, PkFont.width(tr, s));
            return new int[]{PAD + w + PAD, 4 + LINE * (p.size() + 1) + 1};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            box(ctx, w, h);
            List<String> p = V4.packs;
            if (p.isEmpty()) { PkFont.draw(ctx, tr, "No resource packs", PAD, 4, MUTE); return; }
            PkFont.draw(ctx, tr, "Packs", PAD, 4, label());
            for (int i = 0; i < p.size(); i++) PkFont.draw(ctx, tr, p.get(i), PAD, 4 + LINE * (i + 1), INK);
        }
    },
    HELD("helditem", "Held item info", c -> c.hudHeldItem, (c, v) -> c.hudHeldItem = v) {
        @Override int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
            if (V4.heldName == null) return preview ? new int[]{PAD + PkFont.width(tr, "Held item") + PAD, 18} : null;
            if (!preview && V4.heldAlpha() <= 0.02f) return null;
            int w = Math.max(PkFont.width(tr, V4.heldName), PkFont.width(tr, V4.heldInfo));
            return new int[]{3 + 16 + 4 + w + PAD, 22};
        }
        @Override void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
            if (V4.heldName == null) { box(ctx, w, h); PkFont.draw(ctx, tr, "Held item", PAD, 5, MUTE); return; }
            float a = preview ? 1f : V4.heldAlpha();
            if (pass != 2) {
                PkConfig c = PkConfig.get();
                if (c.hudBackground) Round.fill(ctx, 0, 0, w, h, premium() ? c.hudRadius : 3,
                        Colors.withAlpha(light ? 0xFFF7F7FA : 0xFF101116, a * (premium() ? c.hudOpacity / 100f : 0.62f)));
            }
            if (pass == 1) return;
            if (V4.held != null && a > 0.5f) ctx.drawItem(V4.held, 3, 3);
            PkFont.draw(ctx, tr, V4.heldName, 3 + 16 + 4, 2, Colors.withAlpha(INK, a));
            PkFont.draw(ctx, tr, V4.heldInfo, 3 + 16 + 4, 12, Colors.withAlpha(MUTE, a));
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
            key(ctx, tr, 0, my, half, 20, "LMB", Snap.cpsLeft, o.attackKey.isPressed());
            key(ctx, tr, half + G, my, w - half - G, 20, "RMB", Snap.cpsRight, o.useKey.isPressed());
            int sy = my + 20 + G;
            boolean jump = o.jumpKey.isPressed();
            Round.fill(ctx, 0, sy, w, 9, 2, jump ? KEY_DOWN : keyBg());
            ctx.fill(w / 2 - 10, sy + 4, w / 2 + 10, sy + 5, jump ? KEY_DOWN_INK : INK);
        }
    };

    static final int PAD = 5, LINE = 10, K = 22, G = 2, COMPASS_W = 150;
    private static final String[] AXES = {"X", "Y", "Z"};
    private static final String[] HIDDEN3 = {"hidden", "hidden", "hidden"};
    private static final java.util.function.Function<net.minecraft.util.Identifier, RenderLayer> GUI_TEXTURED = RenderLayer::getGuiTextured;

    /**
     * Per-tick snapshot of everything the HUD shows (20 times a second, on the client thread). The render path
     * (every frame) only reads these fields, so drawing the HUD allocates nothing; strings are made at most once
     * per tick and only when a value changed.
     */
    static final class Snap {
        static final int[] COUNTS = new int[2];
        static final String[] COUNT_TXT = {"0", "0"};
        static final String[] COORDS = {"0", "0", "0"};
        private static final int[] COORD_N = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        static String facing = "N", facingAxis = "-Z", biome;
        private static Object biomeKey;
        static final List<StatusEffectInstance> EFFECTS = new ArrayList<>();
        static final List<String> EFFECT_NAME = new ArrayList<>(), EFFECT_TIME = new ArrayList<>();
        static final List<ItemStack> ARMOR = new ArrayList<>();
        static final List<String> ARMOR_TXT = new ArrayList<>();
        static final List<Boolean> ARMOR_LOW = new ArrayList<>();
        static String cpsLeft = "0 CPS", cpsRight = "0 CPS";
        private static int cpsL = -1, cpsR = -1;
        static List<gg.pk.client.link.PkLink.PartyMember> PARTY = List.of();
        static ItemStack ARROW, TOTEM;
        static String TOTEM_TXT = "0";
        private static int totemN = -1;
        static List<String[]> POPS = List.of();
        private static long popsAt;
        private static final String[] DEG = new String[360];
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};

        static String degrees(int d) {
            d = Math.floorMod(d, 360);
            String s = DEG[d];
            if (s == null) DEG[d] = s = d + "\u00b0";
            return s;
        }

        static String num(int[] cache, int i, String old, int value) {
            if (cache[i] == value && old != null) return old;
            cache[i] = value;
            return Integer.toString(value);
        }

        static void refresh(MinecraftClient mc) {
            if (ARROW == null) { ARROW = new ItemStack(net.minecraft.item.Items.ARROW); TOTEM = new ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING); }
            int l = Cps.left(), r = Cps.right();
            if (l != cpsL) { cpsL = l; cpsLeft = l + " CPS"; }
            if (r != cpsR) { cpsR = r; cpsRight = r + " CPS"; }
            PARTY = gg.pk.client.link.PkLink.party();
            int tn = gg.pk.client.mods.Totems.count();
            if (tn != totemN) { totemN = tn; TOTEM_TXT = Integer.toString(tn); }
            long now = System.currentTimeMillis();
            if (now - popsAt > 250) {   // 4 times a second is plenty for a list of names
                popsAt = now;
                List<String[]> rows = new ArrayList<>();
                for (var e : gg.pk.client.mods.Totems.POPS.recent(5)) rows.add(new String[]{e.name(), Integer.toString(e.pops())});
                POPS = rows;
            }
            ClientPlayerEntity p = mc.player;
            EFFECTS.clear(); EFFECT_NAME.clear(); EFFECT_TIME.clear();
            ARMOR.clear(); ARMOR_TXT.clear(); ARMOR_LOW.clear();
            if (p == null) return;
            int[] old = {COUNTS[0], COUNTS[1]};
            int[] n = itemCounts(mc);
            COUNTS[0] = n[0]; COUNTS[1] = n[1];
            if (old[0] != n[0] || COUNT_TXT[0] == null) COUNT_TXT[0] = Integer.toString(n[0]);
            if (old[1] != n[1] || COUNT_TXT[1] == null) COUNT_TXT[1] = Integer.toString(n[1]);
            COORDS[0] = num(COORD_N, 0, COORDS[0], MathHelper.floor(p.getX()));
            COORDS[1] = num(COORD_N, 1, COORDS[1], MathHelper.floor(p.getY()));
            COORDS[2] = num(COORD_N, 2, COORDS[2], MathHelper.floor(p.getZ()));
            Direction d = p.getHorizontalFacing();
            facing = switch (d) { case NORTH -> "N"; case SOUTH -> "S"; case EAST -> "E"; case WEST -> "W"; default -> ""; };
            facingAxis = switch (d) { case NORTH -> "-Z"; case SOUTH -> "+Z"; case EAST -> "+X"; case WEST -> "-X"; default -> ""; };
            if (mc.world != null) {
                var key = mc.world.getBiome(p.getBlockPos()).getKey();
                Object k = key.isPresent() ? key.get() : null;
                if (k != biomeKey) {
                    biomeKey = k;
                    biome = key.isEmpty() ? null : Text.translatable(key.get().getValue().toTranslationKey("biome")).getString();
                }
            }
            for (StatusEffectInstance e : p.getStatusEffects()) {
                if (!e.shouldShowIcon()) continue;
                EFFECTS.add(e);
                EFFECT_NAME.add(effectName(e));
                EFFECT_TIME.add(effectTime(e));
            }
            for (EquipmentSlot s : SLOTS) {
                ItemStack st = p.getEquippedStack(s);
                if (st.isEmpty() || (s == EquipmentSlot.MAINHAND && !st.isDamageable())) continue;
                ARMOR.add(st);
                if (st.isDamageable()) {
                    int left = st.getMaxDamage() - st.getDamage();
                    ARMOR_TXT.add(Integer.toString(left));
                    ARMOR_LOW.add(left / (float) st.getMaxDamage() < 0.2f);
                } else {
                    ARMOR_TXT.add(st.getCount() > 1 ? Integer.toString(st.getCount()) : null);
                    ARMOR_LOW.add(false);
                }
            }
        }
    }

    /** Called once per client tick: snapshot every value the HUD draws. */
    public static void refreshAll(MinecraftClient mc) {
        Snap.refresh(mc);
        V4.refresh(mc);
        for (HudElement e : VALUES) e.snap = e.enabled() ? e.text(mc, false) : null;
    }

    /** Cached values() (values() clones the array every call). */
    public static final HudElement[] VALUES = values();
    /** HUD colours; {@link #applyMode} swaps them for Light mode. */
    static int INK = 0xFFF5F5F7, MUTE = 0xFF9A9BA4, KEY_DOWN = 0xEAF5F5F7, KEY_DOWN_INK = 0xFF131418, BOX = 0xFF0B0C0E;
    private static boolean light;

    /** Light HUD: pale boxes with dark text. Called every tick (no-op unless it changed). */
    public static void applyMode(boolean l) {
        if (l == light) return;
        light = l;
        if (l) { INK = 0xFF16171B; MUTE = 0xFF6B6D76; KEY_DOWN = 0xE616171B; KEY_DOWN_INK = 0xFFF5F5F7; BOX = 0xFFF4F2EE; }
        else { INK = 0xFFF5F5F7; MUTE = 0xFF9A9BA4; KEY_DOWN = 0xEAF5F5F7; KEY_DOWN_INK = 0xFF131418; BOX = 0xFF0B0C0E; }
    }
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

    public boolean enabled() { return enabled.test(PkConfig.get()); }
    public void setEnabled(boolean v) { setter.accept(PkConfig.get(), v); }

    /** One-line items return {label, value} (or {label, value, "muted"} for an editor placeholder); null hides them. */
    String[] text(MinecraftClient mc, boolean preview) { return null; }

    /** Text for this tick (game mode), refreshed by {@link #refreshAll}; the render path only reads it. */
    private String[] snap;

    private String[] shown(MinecraftClient mc, boolean preview) { return preview ? text(mc, true) : snap; }

    /** Box size in HUD pixels, or null when there is nothing to show. */
    int[] size(MinecraftClient mc, TextRenderer tr, boolean preview) {
        String[] t = shown(mc, preview);
        if (t == null) return null;
        return new int[]{PAD + PkFont.width(tr, t[0]) + 4 + PkFont.width(tr, t[1]) + PAD, 15};
    }

    void draw(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int w, int h, boolean preview) {
        String[] t = shown(mc, preview);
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

    /** 0 = draw everything (editor), 1 = backgrounds only, 2 = content only. The HUD draws all backgrounds, then
     *  all content, so the GPU gets one batch of quads and one of text instead of switching per item. */
    static int pass;

    static void box(DrawContext ctx, int w, int h) {
        if (pass == 2) return;
        PkConfig c = PkConfig.get();
        if (!c.hudBackground) return;
        if (!premium()) { Round.fill(ctx, 0, 0, w, h, 3, Colors.withAlpha(BOX, light ? 0.78f : 0.62f)); return; }
        // premium: soft dark card, hairline edge (Apple-style; no glow, no gradients)
        float a = Math.min(1f, c.hudOpacity / 100f * (light ? 1.12f : 1f));
        int r = c.hudRadius;
        Round.fill(ctx, 0, 0, w, h, r, Colors.withAlpha(light ? 0xFFF7F7FA : 0xFF101116, a));
        if (a > 0.05f) Round.outline(ctx, 0, 0, w, h, r, Colors.withAlpha(light ? 0xFF000000 : 0xFFFFFFFF, 0.08f * Math.min(1f, a * 1.5f)));
    }

    /** Premium HUD look (the default) or the PK 0.5 classic boxes. */
    static boolean premium() { return !"classic".equals(PkConfig.get().hudStyle); }

    private static String accentHex;
    private static int accentArgb;

    /** HUD accent: indigo by default (premium), the PK accent in classic or when the HUD accent is empty. */
    static int accent() {
        PkConfig c = PkConfig.get();
        if (!premium() || c.hudAccent == null || c.hudAccent.isEmpty()) return PkTheme.accent();
        if (!c.hudAccent.equals(accentHex)) {
            Integer v = Colors.parseHex(c.hudAccent);
            accentHex = c.hudAccent;
            accentArgb = v == null ? 0xFF7C83F7 : v;
        }
        return accentArgb;
    }

    /** Items whose background is the plain box (everything but keystrokes, which draws its own keys). */
    boolean hasBox() { return this != KEYSTROKES; }

    /** Small labels ("FPS", "Ping"): calm grey in premium (the value is the hero), the accent in classic. */
    static int label() { return premium() ? MUTE : PkTheme.accent(); }

    static int keyBg() {
        PkConfig c = PkConfig.get();
        if (premium()) return Colors.withAlpha(light ? 0xFFF7F7FA : 0xFF101116, c.hudBackground ? Math.max(0.3f, c.hudOpacity / 100f) : 0.3f);
        return Colors.withAlpha(BOX, c.hudBackground ? (light ? 0.78f : 0.62f) : 0.3f);
    }

    static void key(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String label, String sub, boolean down) {
        int kr = premium() ? Math.max(2, PkConfig.get().hudRadius) : 3;
        Round.fill(ctx, x, y, w, h, kr, down ? KEY_DOWN : keyBg());
        int col = down ? KEY_DOWN_INK : INK;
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
