package gg.pk.legacy.screen;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.module.ModuleCatalog;
import gg.pk.legacy.mods.Features;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;

/** Waypoints for this world/server: add one where you stand, rename (type while selected), recolour, hide, delete. */
public final class WaypointsScreen extends PkScreen {
    private int selected = -1;
    private float scroll;

    public WaypointsScreen(Screen parent) { super(parent); }

    private List<PkConfig.Waypoint> here() {
        List<PkConfig.Waypoint> out = new ArrayList<PkConfig.Waypoint>();
        String key = Features.worldKey();
        for (PkConfig.Waypoint w : PkConfig.get().waypointList) if (key.equals(w.world)) out.add(w);
        return out;
    }

    private float pw() { return Math.min(width - 16, 380); }
    private float ph() { return Math.min(height - 16, 240); }
    private float px() { return (width - pw()) / 2f; }
    private float py() { return (height - ph()) / 2f; }

    @Override
    protected void draw(int mx, int my, float delta) {
        float pw = pw(), ph = ph(), px = px(), py = py();
        Draw.card(px, py, px + pw, py + ph, 8, 0xF512131A, 0x1FFFFFFF);
        title("Waypoints", "This world: " + Features.worldKey(), px + 10, py + 10);
        button("Add here", px + pw - 70, py + 10, 60, 16, true);
        List<PkConfig.Waypoint> list = here();
        float y = py + 38 - scroll;
        Draw.scissor((int) px, (int) py + 34, (int) pw, (int) ph - 62);
        if (list.isEmpty()) Draw.centered("No waypoints yet. Press Add here.", px + pw / 2f, py + 60, Colors.MUTED);
        for (int i = 0; i < list.size(); i++) {
            PkConfig.Waypoint w = list.get(i);
            boolean sel = i == selected;
            Draw.card(px + 10, y, px + pw - 10, y + 22, 4, sel ? Colors.CARD_HOVER : Colors.CARD,
                    sel ? Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0x99) : 0x14FFFFFF);
            Draw.round(px + 16, y + 6, px + 26, y + 16, 2, Colors.parse(w.color, Colors.ACCENT));
            String name = (w.name == null ? "Waypoint" : w.name) + (sel && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
            Draw.text(name, px + 32, y + 7, w.visible ? Colors.TEXT : Colors.DIM);
            String pos = w.x + " " + w.y + " " + w.z + (w.dimension == -1 ? "  Nether" : w.dimension == 1 ? "  End" : "");
            Draw.text(pos, px + pw * 0.45f, y + 7, Colors.MUTED);
            Draw.text(w.visible ? "Shown" : "Hidden", px + pw - 92, y + 7, w.visible ? PkLegacy.accent() : Colors.DIM);
            Draw.text("x", px + pw - 24, y + 7, in(mx, my, px + pw - 30, y, 18, 22) ? Colors.BAD : Colors.DIM);
            y += 25;
        }
        Draw.noScissor();
        Draw.text(selected >= 0 ? "Type to rename. Click the colour to change it." : "Click a waypoint to select it.",
                px + 10, py + ph - 18, Colors.DIM);
        button("Done", px + pw - 60, py + ph - 24, 50, 16, false);
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        float pw = pw(), ph = ph(), px = px(), py = py();
        if (in(mx, my, px + pw - 70, py + 10, 60, 16)) {
            Features.addWaypointHere("Waypoint " + (here().size() + 1));
            selected = here().size() - 1;
            return;
        }
        if (in(mx, my, px + pw - 60, py + ph - 24, 50, 16)) { close(); return; }
        List<PkConfig.Waypoint> list = here();
        float y = py + 38 - scroll;
        for (int i = 0; i < list.size(); i++) {
            PkConfig.Waypoint w = list.get(i);
            if (in(mx, my, px + 10, y, pw - 20, 22)) {
                if (in(mx, my, px + pw - 30, y, 18, 22)) {
                    PkConfig.get().waypointList.remove(w);
                    selected = -1;
                } else if (in(mx, my, px + 14, y, 14, 22)) {
                    w.color = next(w.color);
                } else if (in(mx, my, px + pw - 96, y, 60, 22)) {
                    w.visible = !w.visible;
                } else {
                    selected = i;
                }
                PkConfig.save();
                return;
            }
            y += 25;
        }
    }

    private static String next(String c) {
        String[] all = ModuleCatalog.COLOURS;
        for (int i = 0; i < all.length; i++) if (all[i].equalsIgnoreCase(c)) return all[(i + 1) % all.length];
        return all[0];
    }

    @Override
    protected void scrolled(int dir) { scroll = Math.max(0, scroll - dir * 25); }

    @Override
    protected void keyPressed(char c, int key) {
        List<PkConfig.Waypoint> list = here();
        if (selected >= 0 && selected < list.size() && key != Keyboard.KEY_ESCAPE) {
            PkConfig.Waypoint w = list.get(selected);
            String n = w.name == null ? "" : w.name;
            if (key == Keyboard.KEY_BACK) { if (!n.isEmpty()) w.name = n.substring(0, n.length() - 1); }
            else if (key == Keyboard.KEY_RETURN) selected = -1;
            else if (c >= 32 && c != 127 && n.length() < 24) w.name = n + c;
            return;
        }
        super.keyPressed(c, key);
    }
}
