package gg.pk.client.ui;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;

/**
 * Draws a player's skin standing, front view, from the skin texture itself (head, body, arms, legs and their
 * outer layers). Used for the lobby hero. The skin comes from PK Launcher when it sends one, else from the account.
 */
public final class SkinView {
    private static final Identifier LAUNCHER_SKIN = Identifier.of("pk-client", "dynamic/launcher_skin");
    private static boolean launcherSkinReady;
    private static boolean launcherSlim;
    private static boolean launcherLegacy;
    private static String launcherName;
    private static String source;   // what the player sees under their skin

    private SkinView() {}

    /** Stores the skin PK Launcher sent. Must run on the game thread. */
    public static void setLauncherSkin(byte[] png, boolean slim, String name) {
        try {
            NativeImage img = NativeImage.read(png);
            if (img.getWidth() != 64 || (img.getHeight() != 64 && img.getHeight() != 32)) {
                img.close();
                return;
            }
            launcherLegacy = img.getHeight() == 32;
            MinecraftClient.getInstance().getTextureManager().registerTexture(LAUNCHER_SKIN, new NativeImageBackedTexture(img));
            launcherSkinReady = true;
            launcherSlim = slim;
            launcherName = name;
            source = "Skin from PK Launcher";
        } catch (Exception ignored) {
            // a bad image from the launcher just means we keep the account skin
        }
    }

    public static String launcherName() { return launcherSkinReady ? launcherName : null; }

    /** Shows a skin chosen in PK Menu (uploaded, or tried on locally). Must run on the game thread. */
    public static boolean setLocalSkin(byte[] png, boolean slim, String name, String sourceLabel) {
        boolean before = launcherSkinReady;
        launcherSkinReady = false;
        setLauncherSkin(png, slim, name);
        if (launcherSkinReady) { source = sourceLabel; return true; }
        launcherSkinReady = before;
        return false;
    }

    /** Back to the account's own skin. */
    public static void clearLocalSkin() { launcherSkinReady = false; source = null; }

    public static String source() { return launcherSkinReady ? source : "Skin from your account"; }

    public static boolean slim() {
        if (launcherSkinReady) return launcherSlim;
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.getSkinProvider().getSkinTextures(mc.getGameProfile()).model() == SkinTextures.Model.SLIM;
    }

    /** Draws the standing skin with its feet at (cx, bottom), height in pixels. */
    public static void draw(DrawContext ctx, int cx, int bottom, int height) {
        Identifier tex;
        boolean slim, legacy;
        if (launcherSkinReady) {
            tex = LAUNCHER_SKIN;
            slim = launcherSlim;
            legacy = launcherLegacy;
        } else {
            MinecraftClient mc = MinecraftClient.getInstance();
            SkinTextures st = mc.getSkinProvider().getSkinTextures(mc.getGameProfile());
            tex = st.texture();
            slim = st.model() == SkinTextures.Model.SLIM;
            legacy = false;
        }
        int u = Math.max(1, height / 32);                    // one skin pixel, in screen pixels
        float bob = PkConfig.get().reduceMotion ? 0f : (float) Math.sin(System.currentTimeMillis() / 700.0);
        int lift = Math.round(bob * u * 0.5f);
        int top = bottom - 32 * u;
        int left = cx - 8 * u;
        int arm = slim ? 3 : 4;
        int texH = legacy ? 32 : 64;
        // legs
        part(ctx, tex, texH, left + 4 * u, top + 20 * u, 4, 12, 4, 20, u);                              // right leg
        part(ctx, tex, texH, left + 8 * u, top + 20 * u, 4, 12, legacy ? 4 : 20, legacy ? 20 : 52, u);   // left leg
        // body
        part(ctx, tex, texH, left + 4 * u, top + 8 * u + lift, 8, 12, 20, 20, u);
        // arms
        part(ctx, tex, texH, left + (4 - arm) * u, top + 8 * u + lift, arm, 12, 44, 20, u);              // right arm
        part(ctx, tex, texH, left + 12 * u, top + 8 * u + lift, arm, 12, legacy ? 44 : 36, legacy ? 20 : 52, u);
        // head
        part(ctx, tex, texH, left + 4 * u, top + lift, 8, 8, 8, 8, u);
        // outer layers (64x64 skins only, except the hat)
        if (!legacy) {
            part(ctx, tex, texH, left + 4 * u, top + 20 * u, 4, 12, 4, 36, u);
            part(ctx, tex, texH, left + 8 * u, top + 20 * u, 4, 12, 4, 52, u);
            part(ctx, tex, texH, left + 4 * u, top + 8 * u + lift, 8, 12, 20, 36, u);
            part(ctx, tex, texH, left + (4 - arm) * u, top + 8 * u + lift, arm, 12, 44, 36, u);
            part(ctx, tex, texH, left + 12 * u, top + 8 * u + lift, arm, 12, 52, 52, u);
        }
        part(ctx, tex, texH, left + 4 * u, top + lift, 8, 8, 40, 8, u);
    }

    /** Player face (head plus hat layer), size x size, for account chips. */
    public static void face(DrawContext ctx, int x, int y, int size) {
        Identifier tex;
        int texH = 64;
        if (launcherSkinReady) { tex = LAUNCHER_SKIN; if (launcherLegacy) texH = 32; }
        else {
            MinecraftClient mc = MinecraftClient.getInstance();
            tex = mc.getSkinProvider().getSkinTextures(mc.getGameProfile()).texture();
        }
        ctx.drawTexture(RenderLayer::getGuiTextured, tex, x, y, 8, 8, size, size, 8, 8, 64, texH);
        ctx.drawTexture(RenderLayer::getGuiTextured, tex, x, y, 40, 8, size, size, 8, 8, 64, texH);
    }

    private static final java.util.Map<String, Identifier> FILES = new java.util.HashMap<>();

    /** Face of a skin file in the library (loaded once, on the game thread). */
    public static void faceFromFile(DrawContext ctx, java.nio.file.Path file, String key, int x, int y, int size) {
        Identifier id = FILES.computeIfAbsent(key, k -> {
            try {
                NativeImage img = NativeImage.read(java.nio.file.Files.readAllBytes(file));
                Identifier nid = Identifier.of("pk-client", "dynamic/skinlib_" + k.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_"));
                MinecraftClient.getInstance().getTextureManager().registerTexture(nid, new NativeImageBackedTexture(img));
                return nid;
            } catch (Exception e) {
                return null;
            }
        });
        if (id == null) { PkDraw.soft(ctx, x, y, size, size, gg.pk.client.theme.PkTheme.panelRaised()); return; }
        ctx.drawTexture(RenderLayer::getGuiTextured, id, x, y, 8, 8, size, size, 8, 8, 64, 64);
        ctx.drawTexture(RenderLayer::getGuiTextured, id, x, y, 40, 8, size, size, 8, 8, 64, 64);
    }

    private static void part(DrawContext ctx, Identifier tex, int texH, int x, int y, int w, int h, int su, int sv, int u) {
        ctx.drawTexture(RenderLayer::getGuiTextured, tex, x, y, su, sv, w * u, h * u, w, h, 64, texH);
    }
}
