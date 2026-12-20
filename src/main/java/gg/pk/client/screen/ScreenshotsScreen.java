package gg.pk.client.screen;

import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Screenshot gallery: newest first, big preview on the left, open / delete on the right. */
public class ScreenshotsScreen extends ToolScreen {
    private static final Identifier TEX = Identifier.of("pk-client", "gallery_preview");
    private final List<File> files = new ArrayList<>();
    private int selected = 0;
    private File loaded;
    private NativeImageBackedTexture tex;
    private int imgW, imgH;
    private String error;

    public ScreenshotsScreen(Screen parent) { super("Screenshots", "PK Screenshots", parent); }

    /** Files are sorted newest first; only png files count. */
    public static List<File> list(File dir) {
        File[] all = dir.listFiles((d, n) -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".png"));
        if (all == null) return new ArrayList<>();
        List<File> out = new ArrayList<>(Arrays.asList(all));
        out.sort(Comparator.comparingLong(File::lastModified).reversed());
        return out;
    }

    private File dir() { return new File(client.runDirectory, "screenshots"); }

    @Override
    protected double leftShare() { return 0.58; }

    @Override
    protected void build() {
        files.clear();
        files.addAll(list(dir()));
        if (selected >= files.size()) selected = Math.max(0, files.size() - 1);
        label(files.size() + (files.size() == 1 ? " screenshot" : " screenshots"));
        if (files.isEmpty()) {
            label("Press F2 in a world to take one. It shows up here.", true);
        }
        int shown = Math.min(files.size(), 40);
        for (int i = 0; i < shown; i++) {
            final int idx = i;
            String name = files.get(i).getName().replace(".png", "");
            PkButton b = new PkButton(0, 0, 0, 0, name, i == selected ? PkButton.Style.PRIMARY : PkButton.Style.RAIL, () -> { selected = idx; clearAndInit(); });
            add(b, 16);
        }
        cursor += 4;
        button("Open folder", PkButton.Style.SECONDARY, () -> Util.getOperatingSystem().open(dir()));
        if (!files.isEmpty() && gg.pk.client.config.PkConfig.get().screenshotShare) {
            button("Send to PK Launcher", PkButton.Style.PRIMARY, () -> gg.pk.client.share.ScreenshotShare.shareFile(files.get(selected)));
        }
        if (!files.isEmpty()) {
            button("Delete this one", PkButton.Style.DANGER, () -> {
                File f = files.get(selected);
                if (f.delete()) { loaded = null; clearAndInit(); }
            });
        }
    }

    private void load() {
        File f = files.isEmpty() ? null : files.get(selected);
        if (f == loaded) return;
        loaded = f;
        error = null;
        if (tex != null) { client.getTextureManager().destroyTexture(TEX); tex = null; }
        if (f == null) return;
        try (InputStream in = Files.newInputStream(f.toPath())) {
            NativeImage img = NativeImage.read(in);
            imgW = img.getWidth();
            imgH = img.getHeight();
            tex = new NativeImageBackedTexture(img);
            client.getTextureManager().registerTexture(TEX, tex);
        } catch (Exception e) {
            error = "Could not read this file.";
        }
    }

    @Override
    protected void drawLeft(DrawContext ctx, int mouseX, int mouseY) {
        load();
        Round.fill(ctx, lx, ly, lw, lh, 4, 0xFF1C1E22);
        Round.outline(ctx, lx, ly, lw, lh, 4, PkTheme.border());
        if (tex == null) {
            String msg = error != null ? error : "Nothing to show yet.";
            PkDraw.textFit(ctx, textRenderer, msg, lx + 10, ly + lh / 2 - 4, lw - 20, PkTheme.muted());
            return;
        }
        int pad = 8, boxW = lw - pad * 2, boxH = lh - pad * 2 - 14;
        double s = Math.min(boxW / (double) imgW, boxH / (double) imgH);
        int w = Math.max(1, (int) (imgW * s)), h = Math.max(1, (int) (imgH * s));
        int x = lx + (lw - w) / 2, y = ly + pad;
        ctx.drawTexture(RenderLayer::getGuiTextured, TEX, x, y, 0, 0, w, h, w, h, imgW, imgH);
        PkDraw.textFit(ctx, textRenderer, imgW + " x " + imgH + "   " + files.get(selected).getName(), lx + 8, ly + lh - 14, lw - 16, PkTheme.muted());
    }

    @Override
    public void removed() {
        if (tex != null) { client.getTextureManager().destroyTexture(TEX); tex = null; }
        super.removed();
    }
}
