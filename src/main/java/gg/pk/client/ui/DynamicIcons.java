package gg.pk.client.ui;

import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Real mod icons and server favicons, read off the render thread and uploaded on it. */
public final class DynamicIcons {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    private record Icon(Identifier id, int w, int h) {}
    private static final Icon MISSING = new Icon(null, 0, 0);
    private static final Map<String, Icon> CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PK Icons");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private DynamicIcons() {}

    /** Draws the mod's icon, or a neutral tile while loading / when it has none. */
    public static void drawMod(DrawContext ctx, ModContainer mod, int x, int y, int size) {
        String key = "mod/" + sanitize(mod.getMetadata().getId());
        Icon icon = CACHE.get(key);
        if (icon == null) {
            CACHE.put(key, MISSING);
            IO.execute(() -> loadMod(key, mod));
        }
        draw(ctx, CACHE.get(key), x, y, size);
    }

    /** Draws a server favicon from its PNG bytes (as sent in the server list ping). */
    public static void drawFavicon(DrawContext ctx, String address, byte[] png, int x, int y, int size) {
        if (png == null) { draw(ctx, MISSING, x, y, size); return; }
        String key = "server/" + sanitize(address) + "_" + Integer.toHexString(java.util.Arrays.hashCode(png));
        Icon icon = CACHE.get(key);
        if (icon == null) {
            CACHE.put(key, MISSING);
            byte[] copy = png.clone();
            IO.execute(() -> decodeAndUpload(key, copy));
        }
        draw(ctx, CACHE.get(key), x, y, size);
    }

    /** Draws a web image (PNG) such as a Modrinth project icon; a calm placeholder until it loads or if it can't. */
    public static void drawUrl(DrawContext ctx, String url, int x, int y, int size) {
        if (url == null || url.isBlank() || !url.startsWith("https://")) { draw(ctx, MISSING, x, y, size); return; }
        String key = "web/" + Integer.toHexString(url.hashCode());
        if (!CACHE.containsKey(key)) {
            CACHE.put(key, MISSING);
            IO.execute(() -> {
                byte[] b = gg.pk.client.install.Discover.fetchBytes(url, 512 * 1024);
                if (b != null && b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P') decodeAndUpload(key, b);
            });
        }
        draw(ctx, CACHE.get(key), x, y, size);
    }

    private static void draw(DrawContext ctx, Icon icon, int x, int y, int size) {
        if (icon == null || icon.id() == null) {
            PkDraw.soft(ctx, x, y, size, size, gg.pk.client.theme.PkTheme.panelRaised());
            return;
        }
        ctx.drawTexture(RenderLayer::getGuiTextured, icon.id(), x, y, 0f, 0f, size, size, icon.w(), icon.h(), icon.w(), icon.h());
    }

    private static void loadMod(String key, ModContainer mod) {
        try {
            Optional<String> path = mod.getMetadata().getIconPath(64);
            if (path.isEmpty()) return;
            Optional<Path> file = mod.findPath(path.get());
            if (file.isEmpty()) return;
            decodeAndUpload(key, Files.readAllBytes(file.get()));
        } catch (Exception e) {
            LOG.debug("No icon for {}", key, e);
        }
    }

    private static void decodeAndUpload(String key, byte[] bytes) {
        NativeImage img;
        try {
            img = NativeImage.read(bytes);
        } catch (Exception e) {
            return;
        }
        if (img.getWidth() <= 0 || img.getHeight() <= 0 || img.getWidth() > 1024 || img.getHeight() > 1024) {
            img.close();
            return;
        }
        NativeImage finalImg = img;
        MinecraftClient.getInstance().execute(() -> {
            try {
                Identifier id = Identifier.of("pk-client", "dynamic/" + key);
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(finalImg));
                CACHE.put(key, new Icon(id, finalImg.getWidth(), finalImg.getHeight()));
            } catch (Exception e) {
                finalImg.close();
            }
        });
    }

    static String sanitize(String s) {
        String out = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
        return out.isEmpty() ? "x" : out;
    }
}
