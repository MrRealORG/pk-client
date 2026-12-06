package gg.pk.client.pk;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * PK skins on player models and tab heads. Downloads (https only, ≤ 16 KB) and decoding happen on the "PK Skins"
 * daemon thread; the texture is registered on the render thread. Any problem = the vanilla skin stays.
 * {@link #apply} runs every frame for every player and does not allocate once a skin is in place.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkSkins {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    static final int MAX_SKINS = 128;
    /** Launcher-supplied PNGs (skin.changed, pk.profile.skinPng) follow the launcher's own limit. */
    static final int MAX_LAUNCHER_PNG = 256 * 1024;

    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PK Skins");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL) // never https -> http
            .build();
    private static final AtomicInteger SEQ = new AtomicInteger();

    private static final class Slot {
        final String key;
        final boolean slim;
        volatile Identifier texture;
        volatile SkinTextures base;
        volatile SkinTextures result;
        Slot(String key, boolean slim) { this.key = key; this.slim = slim; }
    }

    private static final ConcurrentHashMap<UUID, Slot> SLOTS = new ConcurrentHashMap<>();
    /** Skin keys that failed to download or decode, with when: tried again after {@link #RETRY_MS}. */
    private static final ConcurrentHashMap<String, Long> FAILED = new ConcurrentHashMap<>();
    static final long RETRY_MS = 60_000;
    private static volatile boolean enabled = true;
    private static volatile int revision;

    private PkSkins() {}

    public static boolean enabled() { return enabled; }

    public static void setEnabled(boolean on) { enabled = on; revision++; }

    public static int revision() { return revision; }

    /** True when a PK skin texture is ready for this player. */
    public static boolean has(UUID uuid) {
        Slot s = uuid == null ? null : SLOTS.get(uuid);
        return s != null && s.texture != null;
    }

    /** Shows the PK skin at {@code url} for this player (no-op when already showing it). Game thread. */
    public static void request(UUID uuid, String url, boolean slim) {
        if (uuid == null) return;
        if (url == null || !SkinCheck.isAllowedUrl(url)) { drop(uuid); return; }
        String key = url + (slim ? "#slim" : "#wide");
        Slot old = SLOTS.get(uuid);
        if (old != null && old.key.equals(key)) return;
        Long failedAt = FAILED.get(key);
        if (failedAt != null && System.currentTimeMillis() - failedAt < RETRY_MS) return;   // keep the vanilla skin for now
        if (old == null && SLOTS.size() >= MAX_SKINS && !evictAbsent()) return;
        Slot s = new Slot(key, slim);
        SLOTS.put(uuid, s);
        release(old);
        IO.execute(() -> {
            byte[] png = download(url);
            if (png == null || !decode(uuid, s, png, SkinCheck.MAX_DOWNLOAD_BYTES)) failed(uuid, s);
        });
    }

    /** Shows a PNG the launcher sent (own skin: skin.changed or pk.profile.skinPng). Game thread. */
    public static void setFromPng(UUID uuid, byte[] png, boolean slim) {
        if (uuid == null || png == null) return;
        String key = "png:" + java.util.Arrays.hashCode(png) + ":" + png.length + (slim ? "#slim" : "#wide");
        Slot old = SLOTS.get(uuid);
        if (old != null && old.key.equals(key)) return;
        Slot s = new Slot(key, slim);
        SLOTS.put(uuid, s);
        release(old);
        byte[] copy = png.clone();
        IO.execute(() -> { if (!decode(uuid, s, copy, MAX_LAUNCHER_PNG)) failed(uuid, s); });
    }

    /**
     * A download or decode failed: forget the slot (so it neither blocks the player nor fills the cache) and remember
     * the key for a minute, then a later lookup may try again. Worker thread.
     */
    private static void failed(UUID uuid, Slot s) {
        FAILED.put(s.key, System.currentTimeMillis());
        if (FAILED.size() > 512) FAILED.clear();
        MinecraftClient.getInstance().execute(() -> SLOTS.remove(uuid, s));
    }

    /** Cache full: drop skins of players who are no longer in the world. True when room was made. Game thread. */
    private static boolean evictAbsent() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) return false;
        boolean freed = false;
        UUID self = mc.getSession() == null ? null : mc.getSession().getUuidOrNull();
        for (UUID u : SLOTS.keySet()) {
            if (u.equals(self) || mc.getNetworkHandler().getPlayerListEntry(u) != null) continue;
            drop(u);
            freed = true;
        }
        return freed;
    }

    /** Refresh: forget every PK skin and every failure, so the next lookups download them fresh. Game thread. */
    public static void refreshAll() {
        FAILED.clear();
        for (UUID u : SLOTS.keySet()) drop(u);
        revision++;
    }

    /** The PK skin texture for this player (null = none ready), for menus that draw the skin themselves. */
    public static Identifier texture(UUID uuid) {
        Slot s = uuid == null || !enabled ? null : SLOTS.get(uuid);
        return s == null ? null : s.texture;
    }

    /** Slim arms for the PK skin of this player (only meaningful when {@link #texture} is not null). */
    public static boolean slim(UUID uuid) {
        Slot s = uuid == null ? null : SLOTS.get(uuid);
        return s != null && s.slim;
    }

    /** Back to the vanilla skin for this player. */
    public static void drop(UUID uuid) {
        if (uuid != null) release(SLOTS.remove(uuid));
    }

    /** Drops every PK skin except {@code keep} (leaving a server). */
    public static void clearExcept(UUID keep) {
        for (UUID u : SLOTS.keySet()) if (!u.equals(keep)) drop(u);
    }

    /** The skin to draw for this player: the PK skin when one is ready, else {@code vanilla}. Any thread. */
    public static SkinTextures apply(UUID uuid, SkinTextures vanilla) {
        if (!enabled || uuid == null || vanilla == null) return vanilla;
        Slot s = SLOTS.get(uuid);
        if (s == null) return vanilla;
        Identifier tex = s.texture;
        if (tex == null) return vanilla;
        SkinTextures r = s.result;
        SkinTextures b = s.base;
        if (r != null && (b == vanilla || vanilla.equals(b))) return r;
        r = new SkinTextures(tex, null, vanilla.capeTexture(), vanilla.elytraTexture(),
                s.slim ? SkinTextures.Model.SLIM : SkinTextures.Model.WIDE, vanilla.secure());
        s.base = vanilla;
        s.result = r;
        return r;
    }

    // ------------------------------------------------------------ worker thread

    static byte[] download(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "PK-Client").header("Accept", "image/png").GET().build();
            HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = res.body()) {
                if (res.statusCode() != 200 || !"https".equals(res.uri().getScheme())) return null;
                long len = res.headers().firstValueAsLong("Content-Length").orElse(-1);
                if (len > SkinCheck.MAX_DOWNLOAD_BYTES) return null;
                byte[] data = in.readNBytes(SkinCheck.MAX_DOWNLOAD_BYTES + 1);
                return data.length > SkinCheck.MAX_DOWNLOAD_BYTES ? null : data;
            }
        } catch (Exception e) {
            LOG.debug("PK skin download failed: {}", e.toString());
            return null;
        }
    }

    /** Decodes on the worker thread and registers on the game thread. False when the PNG is not a usable skin. */
    private static boolean decode(UUID uuid, Slot slot, byte[] png, int maxBytes) {
        if (SkinCheck.checkPng(png, maxBytes) != null) return false;
        NativeImage out = null;
        try (NativeImage src = NativeImage.read(png)) {
            int w = src.getWidth(), h = src.getHeight();
            if (w != 64 || (h != 64 && h != 32)) return false;
            int[] argb = new int[64 * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < 64; x++) argb[y * 64 + x] = src.getColorArgb(x, y);
            int[] px = SkinCheck.normalize(argb, h);
            out = new NativeImage(64, 64, true);
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) out.setColorArgb(x, y, px[y * 64 + x]);
        } catch (Exception e) {
            LOG.debug("PK skin unreadable: {}", e.toString());
            if (out != null) out.close();
            return false;
        }
        NativeImage image = out;
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (SLOTS.get(uuid) != slot) { image.close(); return; }
            try {
                Identifier id = Identifier.of("pk-client", "pk_skin/" + SEQ.incrementAndGet());
                client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(image));
                slot.texture = id;
                revision++;
            } catch (RuntimeException e) {
                image.close();
                LOG.debug("PK skin texture failed: {}", e.toString());
            }
        });
        return true;
    }

    private static void release(Slot s) {
        if (s == null) return;
        Identifier id = s.texture;
        s.texture = null;
        if (id != null) MinecraftClient.getInstance().execute(() -> MinecraftClient.getInstance().getTextureManager().destroyTexture(id));
    }
}
