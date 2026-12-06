package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.PkHud;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.Pixel;
import gg.pk.client.ui.PixelButton;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkFont;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Hsv;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

/**
 * PK Colours: accent colour for the PK Menu, HUD labels and PK screens, plus the inventory tint colour, in the PK
 * Pixel look. Presets on the left, a pixel-block colour picker (saturation/brightness grid + hue strip), a hex box,
 * and the Dark / Light switch. Every change shows at once and is saved.
 */
public class ColorPickerScreen extends Screen {
    public record Preset(String id, String name, int accent) {}

    public static final List<Preset> PRESETS = List.of(
            new Preset("pk", "PK Red", 0xFFF2333F), new Preset("ocean", "Ocean", 0xFF2F9BFF),
            new Preset("emerald", "Emerald", 0xFF16B77A), new Preset("sunset", "Sunset", 0xFFFF7A1A),
            new Preset("violet", "Violet", 0xFF7B5CFF), new Preset("rose", "Rose", 0xFFE94BA8),
            new Preset("gold", "Gold", 0xFFF5B700), new Preset("mono", "Mono", 0xFFD8D8D8));

    private static final int CELL = 6, GW = 24, GH = 14, HUE_CELLS = 36;

    private final Screen parent;
    /** What the picker edits: "accent" or "inventory". */
    private String target = "accent";
    private float h, s, v;
    private int px, py, pw, ph, gx, gy, hx, hy;
    private TextFieldWidget hex;
    private boolean draggingGrid, draggingHue;

    public ColorPickerScreen(Screen parent) {
        super(Text.literal("PK Colours"));
        this.parent = parent;
        load();
    }

    private int current() {
        PkConfig c = PkConfig.get();
        Integer col = Colors.parseHex("inventory".equals(target) ? c.inventoryColor : c.customAccent);
        return col != null ? col : PkTheme.accent();
    }

    private void load() {
        float[] hsv = Hsv.fromRgb(current());
        h = hsv[0]; s = hsv[1]; v = hsv[2];
    }

    @Override
    protected void init() {
        Pixel.applyMode(PkConfig.get().lightMode);
        pw = Math.min(360, width - 16);
        ph = Math.min(232, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        gx = px + 112;
        gy = py + 52;
        hx = gx;
        hy = gy + GH * CELL + 6;
        hex = new TextFieldWidget(textRenderer, gx, hy + 16, 64, 14, Text.literal("Hex"));
        hex.setMaxLength(7);
        hex.setText(Colors.toHex(current()));
        hex.setChangedListener(t -> {
            Integer col = Colors.parseHex(t.startsWith("#") ? t : "#" + t);
            if (col != null && t.replace("#", "").length() == 6) { float[] hsv = Hsv.fromRgb(col); h = hsv[0]; s = hsv[1]; v = hsv[2]; write(col, false); }
        });
        addDrawableChild(hex);
        int by = py + ph - 26;
        addDrawableChild(new PixelButton(px + 8, by, 84, 18, PkConfig.get().lightMode ? "LIGHT" : "DARK", false, () -> {
            PkConfig c = PkConfig.get();
            c.lightMode = !c.lightMode;
            Pixel.applyMode(c.lightMode);
            save();
            clearAndInit();
        }));
        addDrawableChild(new PixelButton(px + 96, by, 96, 18, "inventory".equals(target) ? "EDIT: INVENTORY" : "EDIT: ACCENT", false, () -> {
            target = "inventory".equals(target) ? "accent" : "inventory";
            load();
            clearAndInit();
        }));
        addDrawableChild(new PixelButton(px + 196, by, 70, 18, "RESET", false, () -> {
            PkConfig c = PkConfig.get();
            if ("inventory".equals(target)) c.inventoryColor = ""; else { c.customAccent = ""; c.accentPreset = ""; }
            save();
            load();
            clearAndInit();
        }));
        addDrawableChild(new PixelButton(px + pw - 78, by, 70, 18, "DONE", true, this::close));
    }

    private void write(int rgb, boolean updateHex) {
        PkConfig c = PkConfig.get();
        String hx = Colors.toHex(rgb);
        if ("inventory".equals(target)) c.inventoryColor = hx;
        else { c.customAccent = hx; c.accentPreset = ""; }
        if (updateHex && hex != null) hex.setText(hx);
        PkConfig.saveSoon();
        PkHud.markDirty();
    }

    private void save() { PkConfig.save(); PkHud.markDirty(); }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        int bg = Pixel.BG;
        ctx.fill(0, 0, width, height, client != null && client.world != null ? ((bg & 0xFFFFFF) | 0xD0000000) : bg);
        Pixel.shadow(ctx, px, py, pw, ph, 4);
        Pixel.panel(ctx, px, py, pw, ph, Pixel.PANEL);
        Pixel.rect(ctx, px + 2, py, pw - 4, 2, Pixel.accent());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        TextRenderer tr = textRenderer;
        Pixel.heading(ctx, tr, "PK COLOURS", px + 8, py + 8, 2, Pixel.INK);
        PkFont.draw(ctx, tr, "inventory".equals(target) ? "Inventory tint colour" : "Accent for PK menus, HUD and PK screens", px + 8, py + 30, Pixel.MUTED);
        // presets
        for (int i = 0; i < PRESETS.size(); i++) {
            Preset p = PRESETS.get(i);
            int x = px + 8, y = py + 46 + i * 17;
            boolean hot = mx >= x && mx < x + 96 && my >= y && my < y + 15;
            boolean sel = p.accent() == current();
            Pixel.bevel(ctx, x, y, 96, 15, hot || sel ? Pixel.HOT2 : Pixel.PANEL_HI, true);
            Pixel.rect(ctx, x + 4, y + 3, 9, 9, 0xFF000000);
            Pixel.rect(ctx, x + 5, y + 4, 7, 7, p.accent());
            PkFont.draw(ctx, tr, p.name(), x + 18, y + 4, sel ? Pixel.INK : Pixel.SOFT);
        }
        // saturation (x) / brightness (y) grid for the current hue
        Pixel.rect(ctx, gx - 2, gy - 2, GW * CELL + 4, GH * CELL + 4, 0xFF000000);
        for (int cx = 0; cx < GW; cx++) for (int cy = 0; cy < GH; cy++) {
            int col = Hsv.toRgb(h, cx / (float) (GW - 1), 1f - cy / (float) (GH - 1));
            Pixel.rect(ctx, gx + cx * CELL, gy + cy * CELL, CELL, CELL, col);
        }
        int sx = gx + Math.round(s * (GW - 1)) * CELL, sy = gy + Math.round((1 - v) * (GH - 1)) * CELL;
        Pixel.frame(ctx, sx - 1, sy - 1, CELL + 2, CELL + 2, v > 0.5f ? 0xFF000000 : 0xFFFFFFFF);
        // hue strip
        int hw = GW * CELL / HUE_CELLS;
        Pixel.rect(ctx, hx - 2, hy - 2, HUE_CELLS * hw + 4, 12, 0xFF000000);
        for (int i = 0; i < HUE_CELLS; i++) Pixel.rect(ctx, hx + i * hw, hy, hw, 8, Hsv.toRgb(i * 360f / HUE_CELLS, 1, 1));
        int hcx = hx + Math.round(h / 360f * (HUE_CELLS - 1)) * hw;
        Pixel.frame(ctx, hcx - 1, hy - 2, hw + 2, 12, 0xFFFFFFFF);
        // preview
        int prev = current();
        int pxv = gx + 72, pyv = hy + 16;
        Pixel.rect(ctx, pxv, pyv, 40, 14, 0xFF000000);
        Pixel.rect(ctx, pxv + 1, pyv + 1, 38, 12, prev);
        PkFont.draw(ctx, tr, "Preview", pxv + 44, pyv + 3, Pixel.MUTED);
    }

    private boolean pick(double mx, double my) {
        if (mx >= gx && mx < gx + GW * CELL && my >= gy && my < gy + GH * CELL) {
            s = (int) ((mx - gx) / CELL) / (float) (GW - 1);
            v = 1f - (int) ((my - gy) / CELL) / (float) (GH - 1);
            draggingGrid = true;
            write(Hsv.toRgb(h, s, v), true);
            return true;
        }
        int hw = GW * CELL / HUE_CELLS;
        if (mx >= hx && mx < hx + HUE_CELLS * hw && my >= hy - 2 && my < hy + 10) {
            h = (int) ((mx - hx) / hw) * 360f / HUE_CELLS;
            draggingHue = true;
            write(Hsv.toRgb(h, s, v), true);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < PRESETS.size(); i++) {
            int x = px + 8, y = py + 46 + i * 17;
            if (mx >= x && mx < x + 96 && my >= y && my < y + 15) {
                Preset p = PRESETS.get(i);
                float[] hsv = Hsv.fromRgb(p.accent());
                h = hsv[0]; s = hsv[1]; v = hsv[2];
                write(p.accent(), true);
                if (!"inventory".equals(target)) PkConfig.get().accentPreset = p.id();
                if (client != null) PkButton.playClick(client.getSoundManager());
                return true;
            }
        }
        if (button == 0 && pick(mx, my)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingGrid) {
            s = (float) Math.max(0, Math.min(GW - 1, (int) ((mx - gx) / CELL))) / (GW - 1);
            v = 1f - (float) Math.max(0, Math.min(GH - 1, (int) ((my - gy) / CELL))) / (GH - 1);
            write(Hsv.toRgb(h, s, v), true);
            return true;
        }
        if (draggingHue) {
            int hw = GW * CELL / HUE_CELLS;
            h = Math.max(0, Math.min(HUE_CELLS - 1, (int) ((mx - hx) / hw))) * 360f / HUE_CELLS;
            write(Hsv.toRgb(h, s, v), true);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        draggingGrid = draggingHue = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void close() {
        PkConfig.flush(true);
        PkConfig.save();
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return false; }

    static String lower(String s) { return s.toLowerCase(Locale.ROOT); }
}
