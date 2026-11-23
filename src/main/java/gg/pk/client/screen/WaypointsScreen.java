package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.WaypointRender;
import gg.pk.client.mods.Waypoints;
import gg.pk.client.mods.Waypoints.Waypoint;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;

/** Waypoints: your places in this world on the left, the selected one and the settings on the right. */
public class WaypointsScreen extends ToolScreen {
    private static final int ROW = 26;
    private static Waypoint selected;
    private int listScroll;

    public WaypointsScreen(Screen parent) { super("Waypoints", "PK Waypoints", parent); }

    private List<Waypoint> list() { return WaypointRender.here(); }

    @Override
    protected double leftShare() { return 0.46; }

    @Override
    protected void build() {
        PkConfig c = PkConfig.get();
        List<Waypoint> here = list();
        boolean inWorld = WaypointRender.worldKey() != null;
        if (selected != null && !here.contains(selected)) selected = null;
        if (selected == null && !here.isEmpty()) selected = here.get(0);

        if (inWorld) {
            PkButton add = new PkButton(rx, 0, rw, 18, "Add waypoint where I stand", PkButton.Style.PRIMARY, () -> {
                Waypoint w = WaypointRender.addHere(null);
                if (w != null) { selected = w; listScroll = Integer.MAX_VALUE; }
                clearAndInit();
            });
            add(add, 18);
        } else {
            label("Join a world to add waypoints. Your settings are here already.", true);
        }

        if (selected != null) {
            Waypoint w = selected;
            label(w.death ? "Last death" : "Selected");
            if (!w.death) {
                TextFieldWidget name = new TextFieldWidget(textRenderer, 0, 0, rw, 16, Text.literal("Name"));
                name.setMaxLength(24);
                name.setText(w.name);
                name.setChangedListener(s -> { String t = s.strip(); if (!t.isEmpty()) { w.name = t; Waypoints.save(); } });
                add(name, 16);
            }
            if (!w.death) {
                label("Colour");
                swatches(Waypoints.COLORS, () -> w.color, v -> { w.color = v; Waypoints.save(); });
            }
            label("Position");
            int fw = (rw - 8) / 3;
            int y0 = cursor;
            int[] vals = {w.x, w.y, w.z};
            String[] names = {"X", "Y", "Z"};
            for (int i = 0; i < 3; i++) {
                final int idx = i;
                TextFieldWidget f = new TextFieldWidget(textRenderer, rx + i * (fw + 4), 0, fw, 16, Text.literal(names[i]));
                f.setMaxLength(8);
                f.setText(String.valueOf(vals[i]));
                f.setChangedListener(s -> {
                    try {
                        int v = Integer.parseInt(s.strip());
                        if (idx == 0) w.x = v; else if (idx == 1) w.y = v; else w.z = v;
                        Waypoints.save();
                    } catch (NumberFormatException ignored) { }
                });
                addAt(f, y0);
            }
            cursor += 20;
            toggle("Show in the world", null, () -> w.visible, v -> w.visible = v);
            int bx = rx, by = cursor;
            var here1 = button("Move here", PkButton.Style.SECONDARY, bx, by, () -> {
                if (client.player != null) {
                    w.x = (int) Math.floor(client.player.getX()); w.y = (int) Math.floor(client.player.getY()); w.z = (int) Math.floor(client.player.getZ());
                    w.dim = WaypointRender.dimension();
                    Waypoints.save();
                    clearAndInit();
                }
            });
            here1.active = inWorld;
            bx += here1.getWidth() + 4;
            var copy = button("Copy", PkButton.Style.SECONDARY, bx, by, () -> client.keyboard.setClipboard(w.x + " " + w.y + " " + w.z));
            bx += copy.getWidth() + 4;
            button("Delete", PkButton.Style.DANGER, bx, by, () -> {
                String key = WaypointRender.worldKey();
                if (key != null) { Waypoints.of(key).remove(w); Waypoints.save(); }
                selected = null;
                clearAndInit();
            });
            cursor += 22;
        }

        label("Settings");
        toggle("Waypoints", "Off hides all markers", () -> c.waypoints, v -> c.waypoints = v);
        toggle("Beams", "A line of light above each", () -> c.waypointBeams, v -> c.waypointBeams = v);
        toggle("Labels", "Marker and distance on screen", () -> c.waypointLabels, v -> c.waypointLabels = v);
        toggle("Mark where I die", "Adds a Last death waypoint", () -> c.deathWaypoint, v -> c.deathWaypoint = v);
        toggle("Remove it when I get back", "When you get within 3 blocks", () -> c.deathClear, v -> c.deathClear = v);
        label("Waypoints are saved for each world and server, and only show in the dimension where you made them. They never leave your computer.", true);
    }

    // ---------------------------------------------------------------- left: the list

    private int listTop() { return ly + 22; }

    private int listHeight() { return lh - 26; }

    @Override
    protected void drawLeft(DrawContext ctx, int mouseX, int mouseY) {
        Round.fill(ctx, lx, ly, lw, lh, 4, 0xFF1C1E22);
        Round.outline(ctx, lx, ly, lw, lh, 4, PkTheme.border());
        List<Waypoint> here = list();
        String title = WaypointRender.worldKey() == null ? "No world open" : here.size() + (here.size() == 1 ? " waypoint" : " waypoints");
        PkFont.drawBlock(ctx, textRenderer, title, lx + 8, ly + 8, 0xFFF3F1EE);
        int top = listTop(), h = listHeight();
        int max = Math.max(0, here.size() * ROW - h);
        listScroll = Math.max(0, Math.min(listScroll, max));
        ctx.enableScissor(lx + 2, top, lx + lw - 2, top + h);
        double px = client.player != null ? client.player.getX() : 0, py = client.player != null ? client.player.getY() : 0, pz = client.player != null ? client.player.getZ() : 0;
        for (int i = 0; i < here.size(); i++) {
            Waypoint w = here.get(i);
            int y = top + i * ROW - listScroll;
            if (y + ROW < top || y > top + h) continue;
            boolean sel = w == selected, hov = mouseX >= lx + 4 && mouseX < lx + lw - 4 && mouseY >= y && mouseY < y + ROW - 2 && mouseY >= top && mouseY < top + h;
            int bg = sel ? Colors.withAlpha(PkTheme.accent(), 0.22f) : hov ? PkTheme.panelRaised() : 0x00000000;
            if ((bg >>> 24) != 0) Round.fill(ctx, lx + 4, y, lw - 8, ROW - 2, 4, bg);
            if (sel) Round.outline(ctx, lx + 4, y, lw - 8, ROW - 2, 4, Colors.withAlpha(PkTheme.accent(), 0.7f));
            int col = 0xFF000000 | w.color;
            Round.fill(ctx, lx + 10, y + 7, 10, 10, 2, w.visible ? col : Colors.withAlpha(col, 0.3f));
            int tx = lx + 26, right = lx + lw - 34;
            PkDraw.textFit(ctx, textRenderer, w.name, tx, y + 4, right - tx, w.visible ? 0xFFF3F1EE : PkTheme.muted());
            String sub = w.x + " " + w.y + " " + w.z + (client.player != null ? "  " + Waypoints.distanceText(w.distanceTo(px, py, pz)) : "");
            PkDraw.textFit(ctx, textRenderer, sub, tx, y + 15, right - tx, PkTheme.muted());
            // eye switch
            int sx = lx + lw - 28, sy = y + 7;
            Round.fill(ctx, sx, sy, 18, 10, 5, w.visible ? PkTheme.accent() : PkTheme.border());
            Round.fill(ctx, w.visible ? sx + 9 : sx + 1, sy + 1, 8, 8, 4, 0xFFFFFFFF);
        }
        ctx.disableScissor();
        if (here.isEmpty()) {
            String t = WaypointRender.worldKey() == null ? "Open a world to see its waypoints." : "Nothing here yet. Add one where you stand.";
            var lines = textRenderer.wrapLines(PkFont.ui(t), lw - 24);
            int y = top + 8;
            for (var l : lines) { ctx.drawText(textRenderer, l, lx + 12, y, PkTheme.muted(), false); y += 10; }
        } else if (max > 0) {
            int barH = Math.max(14, h * h / (here.size() * ROW));
            int barY = top + (int) ((h - barH) * (listScroll / (double) max));
            Round.fill(ctx, lx + lw - 5, barY, 2, barH, 1, PkTheme.border());
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= lx && mx < lx + lw && my >= listTop() && my < listTop() + listHeight()) {
            List<Waypoint> here = list();
            int i = (int) ((my - listTop() + listScroll) / ROW);
            if (i >= 0 && i < here.size()) {
                Waypoint w = here.get(i);
                if (mx >= lx + lw - 30) { w.visible = !w.visible; Waypoints.save(); }
                else selected = w;
                clearAndInit();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (mx < rx) { listScroll += (int) Math.round(-v * 24); return true; }
        return super.mouseScrolled(mx, my, h, v);
    }
}
