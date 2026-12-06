package gg.pk.legacy.screen;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.module.Modules;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Anim;
import gg.pk.legacy.util.Colors;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws a module's settings as rows (switches, sliders, choices with colour swatches, buttons) and handles input. */
public final class SettingsPanel {
    public static final int ROW = 22;
    private final Map<Modules.Setting, Float> anim = new HashMap<Modules.Setting, Float>();
    private Modules.Slider dragging;
    private float dragX, dragW;
    private Runnable onChange;

    public void onChange(Runnable r) { onChange = r; }

    private void changed() { if (onChange != null) onChange.run(); }

    public int height(List<Modules.Setting> s) { return s.size() * ROW; }

    public void render(List<Modules.Setting> settings, float x, float y, float w, int mx, int my) {
        float yy = y;
        for (Modules.Setting s : settings) {
            boolean hover = mx >= x && mx < x + w && my >= yy && my < yy + ROW - 2;
            Draw.card(x, yy, x + w, yy + ROW - 3, 4, hover ? Colors.CARD_HOVER : Colors.CARD, 0x14FFFFFF);
            Draw.text(s.label, x + 8, yy + 6, Colors.TEXT);
            if (s instanceof Modules.Toggle) {
                Modules.Toggle t = (Modules.Toggle) s;
                Float v = anim.get(s);
                float cur = Anim.approach(v == null ? (t.get.get() ? 1 : 0) : v, t.get.get() ? 1 : 0, 18f, 1 / 60f);
                anim.put(s, cur);
                PkScreen.knob(x + w - 24, yy + 5.5f, cur);
            } else if (s instanceof Modules.Slider) {
                Modules.Slider sl = (Modules.Slider) s;
                float sx = x + w * 0.5f, sw = w * 0.5f - 46;
                if (dragging == sl) {
                    float f = Math.max(0, Math.min(1, (mx - dragX) / dragW));
                    int nv = sl.clamp(Math.round(sl.min + f * (sl.max - sl.min)));
                    if (nv != sl.get.get()) { sl.set.set(nv); changed(); }
                }
                float f = (sl.get.get() - sl.min) / (float) Math.max(1, sl.max - sl.min);
                Draw.round(sx, yy + 8, sx + sw, yy + 11, 1.5f, 0xFF3A3C48);
                Draw.round(sx, yy + 8, sx + sw * f, yy + 11, 1.5f, PkLegacy.accent());
                Draw.circle(sx + sw * f, yy + 9.5f, 4f, 0xFFFFFFFF);
                String val = sl.get.get() + sl.unit;
                Draw.text(val, x + w - 8 - Draw.width(val), yy + 6, Colors.MUTED);
            } else if (s instanceof Modules.Choice) {
                Modules.Choice ch = (Modules.Choice) s;
                String label = ch.currentLabel();
                float lx = x + w - 8 - Draw.width(label);
                Draw.text(label, lx, yy + 6, Colors.MUTED);
                String id = ch.get.get();
                if (id != null && id.startsWith("#")) Draw.round(lx - 13, yy + 5, lx - 4, yy + 14, 2, Colors.parse(id, 0xFFFFFFFF));
                Draw.text(">", x + w - 6, yy + 6, Colors.DIM);
            } else if (s instanceof Modules.Action) {
                Draw.text("Open >", x + w - 8 - Draw.width("Open >"), yy + 6, PkLegacy.accent());
            }
            yy += ROW;
        }
    }

    /** Returns true when the click was used. Right click on a choice goes backwards. */
    public boolean click(List<Modules.Setting> settings, float x, float y, float w, int mx, int my, int button) {
        if (mx < x || mx >= x + w || my < y) return false;
        int i = (int) ((my - y) / ROW);
        if (i < 0 || i >= settings.size()) return false;
        Modules.Setting s = settings.get(i);
        if (s instanceof Modules.Toggle) {
            Modules.Toggle t = (Modules.Toggle) s;
            t.set.set(!t.get.get());
        } else if (s instanceof Modules.Slider) {
            dragging = (Modules.Slider) s;
            dragX = x + w * 0.5f;
            dragW = w * 0.5f - 46;
            return true;
        } else if (s instanceof Modules.Choice) {
            Modules.Choice ch = (Modules.Choice) s;
            int idx = ch.index() + (button == 1 ? ch.ids.length - 1 : 1);
            ch.set.set(ch.ids[idx % ch.ids.length]);
        } else if (s instanceof Modules.Action) {
            ((Modules.Action) s).run.run();
        }
        changed();
        return true;
    }

    public void release() {
        if (dragging != null) changed();
        dragging = null;
    }
}
