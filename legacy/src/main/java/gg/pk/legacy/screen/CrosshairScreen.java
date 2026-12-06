package gg.pk.legacy.screen;

import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.module.ModuleCatalog;
import gg.pk.legacy.module.Modules;
import gg.pk.legacy.mods.Features;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;

/** Crosshair editor: live preview (large and real size) and the shape, size, gap, thickness, colour, outline rows. */
public final class CrosshairScreen extends PkScreen {
    private final SettingsPanel panel = new SettingsPanel();
    private final List<Modules.Setting> rows = new ArrayList<Modules.Setting>();

    public CrosshairScreen(Screen parent) {
        super(parent);
        rows.add(new Modules.Toggle("Use PK crosshair", new Modules.Bool() { public boolean get() { return PkConfig.get().crosshair; } },
                new Modules.SetBool() { public void set(boolean v) { PkConfig.get().crosshair = v; } }));
        rows.add(new Modules.Choice("Shape", new String[]{"cross", "t", "dot", "circle", "square"},
                new String[]{"Cross", "T", "Dot", "Circle", "Square"},
                new Modules.Str() { public String get() { return s().shape; } },
                new Modules.SetStr() { public void set(String v) { s().shape = v; } }));
        rows.add(new Modules.Slider("Size", 0, 12, 1, "px", new Modules.Int() { public int get() { return s().size; } },
                new Modules.SetInt() { public void set(int v) { s().size = v; } }));
        rows.add(new Modules.Slider("Gap", 0, 8, 1, "px", new Modules.Int() { public int get() { return s().gap; } },
                new Modules.SetInt() { public void set(int v) { s().gap = v; } }));
        rows.add(new Modules.Slider("Thickness", 1, 4, 1, "px", new Modules.Int() { public int get() { return s().thickness; } },
                new Modules.SetInt() { public void set(int v) { s().thickness = v; } }));
        rows.add(new Modules.Choice("Colour", ModuleCatalog.COLOURS, ModuleCatalog.COLOUR_NAMES,
                new Modules.Str() { public String get() { return s().color; } },
                new Modules.SetStr() { public void set(String v) { s().color = v; } }));
        rows.add(new Modules.Slider("Opacity", 20, 100, 5, "%", new Modules.Int() { public int get() { return s().alpha; } },
                new Modules.SetInt() { public void set(int v) { s().alpha = v; } }));
        rows.add(new Modules.Toggle("Outline", new Modules.Bool() { public boolean get() { return s().outline; } },
                new Modules.SetBool() { public void set(boolean v) { s().outline = v; } }));
        rows.add(new Modules.Toggle("Centre dot", new Modules.Bool() { public boolean get() { return s().centerDot; } },
                new Modules.SetBool() { public void set(boolean v) { s().centerDot = v; } }));
    }

    private static PkConfig.Crosshair s() { return PkConfig.get().crosshairStyle; }

    @Override
    protected void draw(int mx, int my, float delta) {
        float pw = Math.min(width - 16, 400), ph = Math.min(height - 16, 240);
        float px = (width - pw) / 2f, py = (height - ph) / 2f;
        Draw.card(px, py, px + pw, py + ph, 8, 0xF512131A, 0x1FFFFFFF);
        title("Crosshair", "Only changes how your crosshair looks", px + 10, py + 10);
        float prevW = 140;
        Draw.card(px + 10, py + 36, px + 10 + prevW, py + 36 + prevW, 6, 0xFF2B3A2A, 0x22FFFFFF);
        Draw.rect(px + 10, py + 36 + prevW * 0.6f, px + 10 + prevW, py + 36 + prevW, 0xFF3B2F25);
        Features.drawCrosshair(s(), px + 10 + prevW / 2f, py + 36 + prevW / 2f, 4f);
        Draw.text("Actual size", px + 10, py + 44 + prevW, Colors.MUTED);
        Features.drawCrosshair(s(), px + 10 + prevW - 12, py + 48 + prevW, 1f);
        panel.render(rows, px + prevW + 20, py + 36, pw - prevW - 30, mx, my);
        button("Done", px + pw - 60, py + ph - 24, 50, 16, true);
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        float pw = Math.min(width - 16, 400), ph = Math.min(height - 16, 240);
        float px = (width - pw) / 2f, py = (height - ph) / 2f;
        if (in(mx, my, px + pw - 60, py + ph - 24, 50, 16)) { close(); return; }
        panel.click(rows, px + 160, py + 36, pw - 170, mx, my, button);
    }

    @Override
    protected void mouseReleased(int mx, int my, int button) { panel.release(); }
}
