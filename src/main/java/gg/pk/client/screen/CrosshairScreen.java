package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.Crosshair;
import gg.pk.client.mods.HitColor;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.theme.ThemeBackground;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.PkSlider;
import gg.pk.client.ui.PkSwatch;
import gg.pk.client.ui.PkToggle;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Aim editor: crosshair, hit colour and block outline, each with a big live preview on the left and its
 * settings on the right. Everything saves as you change it.
 */
public class CrosshairScreen extends Screen {
    private enum Section { CROSSHAIR("Crosshair"), HIT("Hit colour"), OUTLINE("Block outline");
        final String title;
        Section(String t) { title = t; }
    }

    private static Section lastSection = Section.CROSSHAIR;
    private static boolean previewOnMob;

    private final Screen parent;
    private Section section = lastSection;
    private long openedAt;
    private int scroll, contentH;
    private int wx, wy, ww, wh, lx, ly, lw, lh, rx, ry, rw, rh;
    private record Placed(ClickableWidget w, int relY) {}
    private final List<Placed> placed = new ArrayList<>();
    private final List<Object[]> labels = new ArrayList<>();   // {String, relY}
    private int cursor;

    public CrosshairScreen(Screen parent) {
        super(Text.literal("Aim"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        TextRenderer tr = textRenderer;
        ww = Math.min(width - 16, 520);
        wh = Math.min(height - 16, 310);
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;

        // section tabs in the header
        int total = 0;
        for (Section s : Section.values()) total += PkFont.blockWidth(tr, s.title) + 14;
        int tx = Math.max(wx + 92, wx + (ww - total) / 2);
        for (Section s : Section.values()) {
            int w = PkFont.blockWidth(tr, s.title) + 14;
            addDrawableChild(new MenuTabs.Tab(tx, wy + 4, w, 20, s.title, s == section, () -> {
                section = s; lastSection = s; scroll = 0; clearAndInit();
            }));
            tx += w;
        }
        addDrawableChild(new PkButton(wx + ww - 20, wy + 6, 16, 16, "\u00d7", PkButton.Style.GHOST, this::close));

        int top = wy + 36, bottom = wy + wh - 8;
        lx = wx + 8;
        ly = top;
        lw = (int) ((ww - 16) * 0.52);
        lh = bottom - top - (section == Section.CROSSHAIR ? 24 : 0);
        rx = lx + lw + 10;
        ry = top;
        rw = wx + ww - 10 - rx;
        rh = bottom - top;
        if (section == Section.CROSSHAIR) {
            addDrawableChild(new PkToggle(lx, ly + lh + 4, lw, 20, "Preview on a mob", null, () -> previewOnMob, v -> previewOnMob = v));
        }

        placed.clear();
        labels.clear();
        cursor = 0;
        PkConfig c = PkConfig.get();
        switch (section) {
            case CROSSHAIR -> {
                toggle("PK crosshair", "Off = Minecraft's crosshair", () -> c.crosshairCustom, v -> c.crosshairCustom = v);
                label("Shape");
                styleChips();
                slider("Size", 1, 20, () -> c.crosshairSize, v -> c.crosshairSize = v, v -> v + " px");
                slider("Gap", 0, 12, () -> c.crosshairGap, v -> c.crosshairGap = v, v -> v + " px");
                slider("Thickness", 1, 6, () -> c.crosshairThickness, v -> c.crosshairThickness = v, v -> v + " px");
                slider("Opacity", 10, 100, () -> c.crosshairOpacity, v -> c.crosshairOpacity = v, v -> v + "%");
                label("Colour");
                swatches(Crosshair.SWATCHES, () -> c.crosshairColor, v -> c.crosshairColor = v);
                toggle("Outline", "A thin dark edge so it shows on snow", () -> c.crosshairOutline, v -> c.crosshairOutline = v);
                toggle("Centre dot", null, () -> c.crosshairDot, v -> c.crosshairDot = v);
                toggle("Colour on mobs and players", "Changes colour while you aim at one", () -> c.crosshairHighlight, v -> c.crosshairHighlight = v);
                if (c.crosshairHighlight) swatches(Crosshair.SWATCHES, () -> c.crosshairTargetColor, v -> c.crosshairTargetColor = v);
                reset(() -> {
                    PkConfig d = new PkConfig();
                    c.crosshairStyle = d.crosshairStyle; c.crosshairSize = d.crosshairSize; c.crosshairGap = d.crosshairGap;
                    c.crosshairThickness = d.crosshairThickness; c.crosshairOpacity = d.crosshairOpacity; c.crosshairColor = d.crosshairColor;
                    c.crosshairOutline = d.crosshairOutline; c.crosshairDot = d.crosshairDot; c.crosshairHighlight = d.crosshairHighlight;
                    c.crosshairTargetColor = d.crosshairTargetColor;
                });
            }
            case HIT -> {
                toggle("PK hit colour", "Off = Minecraft's red flash", () -> c.hitColorCustom, v -> { c.hitColorCustom = v; HitColor.apply(); });
                label("Colour");
                swatches(Crosshair.SWATCHES, () -> c.hitColor, v -> { c.hitColor = v; HitColor.apply(); });
                slider("Strength", 0, 90, () -> c.hitOpacity, v -> { c.hitOpacity = v; HitColor.apply(); }, v -> v + "%");
                label("The flash a mob or player shows when it gets hit. Looks only, nothing else changes.", true);
                reset(() -> { PkConfig d = new PkConfig(); c.hitColor = d.hitColor; c.hitOpacity = d.hitOpacity; HitColor.apply(); });
            }
            case OUTLINE -> {
                toggle("PK block outline", "Off = Minecraft's thin black lines", () -> c.blockOutlineCustom, v -> c.blockOutlineCustom = v);
                label("Colour");
                swatches(Crosshair.SWATCHES, () -> c.blockOutlineColor, v -> c.blockOutlineColor = v);
                slider("Opacity", 10, 100, () -> c.blockOutlineOpacity, v -> c.blockOutlineOpacity = v, v -> v + "%");
                toggle("Thick outline", "A wider line, easier to see", () -> c.blockOutlineThick, v -> c.blockOutlineThick = v);
                reset(() -> { PkConfig d = new PkConfig(); c.blockOutlineColor = d.blockOutlineColor; c.blockOutlineOpacity = d.blockOutlineOpacity; c.blockOutlineThick = d.blockOutlineThick; });
            }
        }
        contentH = cursor;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - rh)));
        for (Placed p : placed) {
            int y = ry + p.relY - scroll;
            p.w.setY(y);
            p.w.visible = y >= ry && y + p.w.getHeight() <= ry + rh;
            addDrawableChild(p.w);
        }
    }

    // ---------------------------------------------------------------- builders

    private void add(ClickableWidget w, int h) {
        w.setX(rx);
        w.setWidth(rw);
        w.setHeight(h);
        placed.add(new Placed(w, cursor));
        cursor += h + 3;
    }

    private void toggle(String label, String hint, java.util.function.BooleanSupplier get, Consumer<Boolean> set) {
        add(new PkToggle(0, 0, 0, 0, label, hint, get, v -> { set.accept(v); PkConfig.save(); }), hint != null ? 24 : 18);
    }

    private void slider(String label, int min, int max, java.util.function.IntSupplier get, java.util.function.IntConsumer set, java.util.function.IntFunction<String> fmt) {
        add(new PkSlider(0, 0, 0, 0, label, min, max, get, v -> { set.accept(v); PkConfig.save(); }, fmt), 18);
    }

    private void label(String text) { label(text, false); }

    private void label(String text, boolean wrap) {
        if (wrap) {
            var lines = textRenderer.wrapLines(PkFont.ui(text), rw - 4);
            for (var l : lines) { labels.add(new Object[]{l, cursor + 2, Boolean.TRUE}); cursor += 10; }
            cursor += 4;
            return;
        }
        cursor += 3;
        labels.add(new Object[]{text.toUpperCase(java.util.Locale.ROOT), cursor, Boolean.FALSE});
        cursor += 12;
    }

    private void swatches(int[] colors, Supplier<String> get, Consumer<String> set) {
        int s = 12, gap = 7, x = rx + 3;
        for (int col : colors) {
            if (x + s > rx + rw) { cursor += s + gap; x = rx + 3; }
            String hex = Colors.toHex(col);
            PkSwatch w = new PkSwatch(x, 0, s, col, hex, () -> hex.equalsIgnoreCase(get.get()), () -> { set.accept(hex); PkConfig.save(); });
            placed.add(new Placed(w, cursor + 2));
            x += s + gap;
        }
        cursor += s + 8;
    }

    private void styleChips() {
        int x = rx;
        for (Crosshair.Style st : Crosshair.Style.values()) {
            int w = PkFont.width(textRenderer, st.label) + 14;
            if (x + w > rx + rw && x > rx) { cursor += 19; x = rx; }
            boolean sel = st.id.equals(PkConfig.get().crosshairStyle);
            PkButton b = new PkButton(x, 0, w, 16, st.label, sel ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY, () -> {
                PkConfig.get().crosshairStyle = st.id;
                PkConfig.save();
                clearAndInit();
            });
            placed.add(new Placed(b, cursor));
            x += w + 4;
        }
        cursor += 20;
    }

    private void reset(Runnable r) {
        cursor += 4;
        int w = PkFont.width(textRenderer, "Reset") + 22;
        PkButton b = new PkButton(rx, 0, w, 16, "Reset", PkButton.Style.SECONDARY, () -> { r.run(); PkConfig.save(); clearAndInit(); });
        placed.add(new Placed(b, cursor));
        cursor += 20;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (mx >= rx && contentH > rh) {
            scroll += (int) Math.round(-v * 20);
            clearAndInit();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return true; }

    // ---------------------------------------------------------------- drawing

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float p = PkConfig.get().reduceMotion ? 1f : Ease.progress(openedAt, 180);
        if (client.world == null) {
            if (ThemeBackground.current() == ThemeBackground.Theme.WORLD) {
                renderPanoramaBackground(ctx, delta);
                gg.pk.client.visual.PkBlur.behindMenu(ctx);
                ctx.fill(0, 0, width, height, Colors.withAlpha(PkTheme.background(), 0.55f));
            } else ThemeBackground.render(ctx, ThemeBackground.current(), 0, 0, width, height, ThemeBackground.time());
        } else {
            gg.pk.client.visual.PkBlur.behindMenu(ctx);
            ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.35f * p));
        }
        TextRenderer tr = textRenderer;
        Round.fill(ctx, wx, wy, ww, wh, 7, Colors.withAlpha(PkTheme.background(), 0.95f));
        Round.outline(ctx, wx, wy, ww, wh, 7, PkTheme.border());
        PkDraw.mark(ctx, wx + 8, wy + 7, 14);
        PkFont.drawBlock(ctx, tr, "PK Aim", wx + 26, wy + 11, 0xFFF3F1EE);
        ctx.fill(wx + 1, wy + 27, wx + ww - 1, wy + 28, PkTheme.border());

        ctx.enableScissor(lx, ly, lx + lw, ly + lh);
        switch (section) {
            case CROSSHAIR -> previewCrosshair(ctx);
            case HIT -> previewHit(ctx);
            case OUTLINE -> previewOutline(ctx);
        }
        ctx.disableScissor();
        Round.outline(ctx, lx, ly, lw, lh, 4, PkTheme.border());

        for (Object[] l : labels) {
            int y = ry + (int) l[1] - scroll;
            if (y < ry || y + 9 > ry + rh) continue;
            if ((Boolean) l[2]) ctx.drawText(tr, (net.minecraft.text.OrderedText) l[0], rx + 3, y, PkTheme.muted(), false);
            else PkDraw.text(ctx, tr, (String) l[0], rx + 3, y, PkTheme.muted());
        }
        if (contentH > rh) {
            int barH = Math.max(16, rh * rh / contentH);
            int barY = ry + (int) ((rh - barH) * (scroll / (double) (contentH - rh)));
            Round.fill(ctx, wx + ww - 5, barY, 2, barH, 1, PkTheme.border());
        }
    }

    /** A small sunny pixel scene for previews: sky, far hills and grass. */
    private void scene(DrawContext ctx, int ground) {
        int p = Math.max(1, lh / 60);
        ctx.fill(lx, ly, lx + lw, ly + lh, 0xFF86B8E8);
        ctx.fill(lx, ly, lx + lw, ly + lh / 4, 0xFF78ACE0);
        for (int i = 0; i * p * 4 < lw + p * 4; i++) {
            int bump = (int) Math.round((Math.sin(i * 0.4) + 1.2) * p * 3);
            ctx.fill(lx + i * p * 4, ground - p * 6 - bump, lx + i * p * 4 + p * 4, ground, 0xFF6E9F5C);
        }
        ctx.fill(lx, ground, lx + lw, ly + lh, 0xFF8A5A35);
        ctx.fill(lx, ground, lx + lw, ground + p * 3, 0xFF5D9B3A);
        for (int i = 0; i * p * 6 < lw; i++) ctx.fill(lx + i * p * 6 + p * 2, ground + p * 3, lx + i * p * 6 + p * 3, ground + p * 4, 0xFF4E8730);
    }

    /** A front-on pixel zombie, z GUI units per skin pixel, feet at (cx, feet). */
    private static void zombie(DrawContext ctx, int cx, int feet, int z, int tint, float tintA) {
        int x = cx - 4 * z, y = feet - 32 * z;
        int[][] parts = {
                {0, 0, 8, 8, 0xFF5E8F4A},   // head
                {0, 8, 8, 12, 0xFF2E8C8C},  // shirt
                {-4, 8, 4, 12, 0xFF5E8F4A}, // arms
                {8, 8, 4, 12, 0xFF5E8F4A},
                {0, 20, 4, 12, 0xFF3A3F8C}, // legs
                {4, 20, 4, 12, 0xFF343884},
                {1, 3, 2, 1, 0xFF1E2A18},   // eyes
                {5, 3, 2, 1, 0xFF1E2A18},
                {2, 6, 4, 1, 0xFF3F6232},   // mouth
                {0, 0, 8, 2, 0xFF4F7A3D},   // hair shade
        };
        for (int[] pt : parts) {
            int c = tintA > 0 ? Colors.mix(pt[4], tint | 0xFF000000, tintA) : pt[4];
            ctx.fill(x + pt[0] * z, y + pt[1] * z, x + (pt[0] + pt[2]) * z, y + (pt[1] + pt[3]) * z, c);
        }
    }

    private void previewCrosshair(DrawContext ctx) {
        int ground = ly + lh * 3 / 4;
        scene(ctx, ground);
        int cx = lx + lw / 2, cy = ly + lh / 2;
        if (previewOnMob) zombie(ctx, cx, ground + Math.max(1, lh / 60) * 2, Math.max(2, lh / 44), 0, 0);
        PkConfig c = PkConfig.get();
        // magnified crosshair on a faint pixel grid
        int extent = c.crosshairGap + c.crosshairSize + c.crosshairThickness + 4;
        int z = Math.max(2, Math.min(7, (Math.min(lw, lh) - 40) / (extent * 2 + 2)));
        int box = (extent * 2 + 2) * z;
        int gx = cx - box / 2, gy = cy - box / 2;
        for (int i = 0; i <= extent * 2 + 2; i++) {
            ctx.fill(gx + i * z, gy, gx + i * z + 1, gy + box, 0x14000000);
            ctx.fill(gx, gy + i * z, gx + box, gy + i * z + 1, 0x14000000);
        }
        int color = Crosshair.color(previewOnMob);
        if (!c.crosshairCustom) {
            String t = "Turn on PK crosshair to use these settings";
            PkDraw.textFit(ctx, textRenderer, t, lx + 6, ly + 6, lw - 12, 0xFF1E2A3A);
            color = Colors.withAlpha(color, 0.45f);
        }
        ctx.getMatrices().push();
        ctx.getMatrices().translate(cx, cy, 0);
        ctx.getMatrices().scale(z, z, 1);
        Crosshair.draw(ctx, 0, 0, color);
        ctx.getMatrices().pop();
        // actual size, in real screen pixels, bottom right
        int ax = lx + lw - 34, ay = ly + lh - 34;
        Round.fill(ctx, ax, ay, 28, 28, 3, 0xCC141518);
        double s = client.getWindow().getScaleFactor();
        ctx.getMatrices().push();
        ctx.getMatrices().scale((float) (1 / s), (float) (1 / s), 1);
        Crosshair.draw(ctx, (int) Math.round((ax + 14) * s), (int) Math.round((ay + 14) * s), color);
        ctx.getMatrices().pop();
        PkFont.drawBlock(ctx, textRenderer, "1:1", ax - PkFont.blockWidth(textRenderer, "1:1") - 4, ay + 18, 0xFF1E2A3A);
    }

    private void previewHit(DrawContext ctx) {
        int ground = ly + lh * 4 / 5;
        scene(ctx, ground);
        int z = Math.max(2, Math.min(5, (lh - 30) / 36));
        int argb = HitColor.hurtArgb();
        float a = ((argb >>> 24) & 0xFF) / 255f;
        // the right one flashes like a real hit: on for a moment, then off
        double t = ThemeBackground.time();
        boolean flash = PkConfig.get().reduceMotion || (t % 1.6) < 0.5;
        zombie(ctx, lx + lw / 4 + z * 2, ground + z, z, 0, 0);
        zombie(ctx, lx + lw * 3 / 4 - z * 2, ground + z, z, argb & 0xFFFFFF, flash ? a : 0);
        int ty = ly + 6;
        PkFont.drawBlock(ctx, textRenderer, "Normal", lx + lw / 4 + z * 2 - PkFont.blockWidth(textRenderer, "Normal") / 2, ty, 0xFF1E2A3A);
        PkFont.drawBlock(ctx, textRenderer, "Hit", lx + lw * 3 / 4 - z * 2 - PkFont.blockWidth(textRenderer, "Hit") / 2, ty, 0xFF1E2A3A);
    }

    private void previewOutline(DrawContext ctx) {
        int ground = ly + lh * 4 / 5;
        scene(ctx, ground);
        // a big grass block sitting on the ground, outlined like the block you look at
        int z = Math.max(3, Math.min(8, (lh - 40) / 22));
        int s = 16 * z, bx = lx + (lw - s) / 2, by = ground - s + z * 2;
        ctx.fill(bx, by, bx + s, by + s, 0xFF8A5A35);
        ctx.fill(bx, by, bx + s, by + 4 * z, 0xFF5D9B3A);
        int[][] specks = {{1, 4, 2}, {5, 5, 1}, {9, 4, 3}, {13, 5, 1}, {3, 8, 1}, {7, 10, 2}, {11, 9, 1}, {2, 13, 2}, {12, 13, 1}, {6, 14, 1}};
        for (int[] k : specks) ctx.fill(bx + k[0] * z, by + k[1] * z, bx + (k[0] + k[2]) * z, by + (k[1] + 1) * z, k[1] < 6 ? 0xFF4E8730 : 0xFF7A4E2C);
        PkConfig c = PkConfig.get();
        int col = Crosshair.outlineColor(0x66000000);
        int th = c.blockOutlineCustom && c.blockOutlineThick ? Math.max(2, z / 2) : 1;
        int o = 1;
        ctx.fill(bx - o - th, by - o - th, bx + s + o + th, by - o, col);
        ctx.fill(bx - o - th, by + s + o, bx + s + o + th, by + s + o + th, col);
        ctx.fill(bx - o - th, by - o, bx - o, by + s + o, col);
        ctx.fill(bx + s + o, by - o, bx + s + o + th, by + s + o, col);
    }
}
