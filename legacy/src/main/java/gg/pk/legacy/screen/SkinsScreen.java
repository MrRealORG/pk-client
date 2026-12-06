package gg.pk.legacy.screen;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.bridge.PkBridge;
import gg.pk.legacy.bridge.Protocol;
import gg.pk.legacy.hud.Toasts;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.Sys;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Skins through PK Launcher: put PNG skins in the "pk-skins" folder, pick one and Apply. The launcher changes the
 * skin with the official Minecraft Services API (no tokens ever reach the game) and every game gets skin.changed.
 */
public final class SkinsScreen extends PkScreen {
    private final List<File> files = new ArrayList<File>();
    private int selected = -1;
    private boolean slim;
    private String status;

    public SkinsScreen(Screen parent) { super(parent); }

    private File folder() { return new File(client.runDirectory, "pk-skins"); }

    @Override
    public void init() {
        super.init();
        files.clear();
        File dir = folder();
        dir.mkdirs();
        File[] all = dir.listFiles();
        if (all != null) {
            Arrays.sort(all);
            for (File f : all) if (f.isFile() && f.getName().toLowerCase().endsWith(".png")) files.add(f);
        }
    }

    @Override
    protected void draw(int mx, int my, float delta) {
        float pw = Math.min(width - 16, 360), ph = Math.min(height - 16, 230);
        float px = (width - pw) / 2f, py = (height - ph) / 2f;
        Draw.card(px, py, px + pw, py + ph, 8, 0xF512131A, 0x1FFFFFFF);
        PkBridge b = PkLegacy.bridge();
        boolean can = b != null && b.hasFeature("skin.apply");
        title("Skins", can ? "Applied by PK Launcher to your Minecraft account" : "Open PK Launcher to use this.", px + 10, py + 10);
        float y = py + 36;
        if (files.isEmpty()) Draw.text("Put 64x64 PNG skins in the pk-skins folder.", px + 10, y + 4, Colors.MUTED);
        for (int i = 0; i < files.size() && y < py + ph - 50; i++) {
            boolean sel = i == selected;
            Draw.card(px + 10, y, px + pw - 10, y + 18, 4, sel ? Colors.CARD_HOVER : Colors.CARD,
                    sel ? Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0x99) : 0x14FFFFFF);
            Draw.text(files.get(i).getName(), px + 16, y + 5, Colors.TEXT);
            y += 21;
        }
        button(slim ? "Arms: Slim" : "Arms: Classic", px + 10, py + ph - 24, 80, 16, false);
        button("Open folder", px + 96, py + ph - 24, 70, 16, false);
        button("Apply", px + pw - 116, py + ph - 24, 50, 16, can && selected >= 0);
        button("Done", px + pw - 60, py + ph - 24, 50, 16, false);
        if (status != null) Draw.text(status, px + 10, py + ph - 38, Colors.MUTED);
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        float pw = Math.min(width - 16, 360), ph = Math.min(height - 16, 230);
        float px = (width - pw) / 2f, py = (height - ph) / 2f;
        if (in(mx, my, px + pw - 60, py + ph - 24, 50, 16)) { close(); return; }
        if (in(mx, my, px + 10, py + ph - 24, 80, 16)) { slim = !slim; return; }
        if (in(mx, my, px + 96, py + ph - 24, 70, 16)) { Sys.openURL(folder().toURI().toString()); return; }
        if (in(mx, my, px + pw - 116, py + ph - 24, 50, 16)) { apply(); return; }
        float y = py + 36;
        for (int i = 0; i < files.size() && y < py + ph - 50; i++) {
            if (in(mx, my, px + 10, y, pw - 20, 18)) { selected = i; return; }
            y += 21;
        }
    }

    private void apply() {
        PkBridge b = PkLegacy.bridge();
        if (selected < 0 || b == null) return;
        if (!b.hasFeature("skin.apply")) { status = "Open PK Launcher to use this."; return; }
        try {
            byte[] png = read(files.get(selected));
            String err = Protocol.checkSkinPng(png);
            if (err != null) { status = "bad_size".equals(err) ? "Skins must be 64x64 or 64x32 pixels." : "That file isn't a PNG skin."; return; }
            b.applySkin(png, slim);
            status = "Sent to PK Launcher...";
            Toasts.show("Skin", "Applying through PK Launcher");
        } catch (IOException e) {
            status = "Couldn't read that file.";
        }
    }

    private static byte[] read(File f) throws IOException {
        if (f.length() > Protocol.MAX_SKIN_PNG_BYTES) return new byte[Protocol.MAX_SKIN_PNG_BYTES + 1];
        InputStream in = new FileInputStream(f);
        try {
            byte[] b = new byte[(int) f.length()];
            int off = 0, n;
            while (off < b.length && (n = in.read(b, off, b.length - off)) > 0) off += n;
            return b;
        } finally {
            in.close();
        }
    }
}
