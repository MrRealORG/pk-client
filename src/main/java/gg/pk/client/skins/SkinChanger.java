package gg.pk.client.skins;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Skin changer. Picks a PNG, checks it is a real Minecraft skin (64x64 or 64x32), keeps it in your skin library
 * (config/pk-client/skins) and uploads it with Mojang's official Minecraft Services API using the signed-in
 * Microsoft account. Without a Microsoft session it can only be tried on locally, and says so.
 */
public final class SkinChanger {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    private static final String API = "https://api.minecraftservices.com/minecraft/profile/skins";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PK Skins");
        t.setDaemon(true);
        return t;
    });

    public record Saved(Path file, boolean slim, String hash) {}

    private SkinChanger() {}

    public static Path libraryDir() { return FabricLoader.getInstance().getConfigDir().resolve("pk-client").resolve("skins"); }

    /** True when skins can really be uploaded (a Microsoft account is signed in). */
    public static boolean canUpload() {
        Session s = MinecraftClient.getInstance().getSession();
        return s.getAccountType() == Session.AccountType.MSA && s.getAccessToken() != null && s.getAccessToken().length() > 20;
    }

    /** Opens the system file picker for a PNG. Returns null if cancelled. Runs on the calling thread. */
    public static Path pickFile() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            filters.put(stack.UTF8("*.png"));
            filters.flip();
            String home = System.getProperty("user.home");
            String path = TinyFileDialogs.tinyfd_openFileDialog("Choose a skin (PNG)", home + java.io.File.separator, filters, "Minecraft skin (*.png)", false);
            return path == null ? null : Path.of(path);
        } catch (Throwable t) {
            LOG.warn("File picker failed", t);
            return null;
        }
    }

    /** Checks the PNG header and size without decoding the whole image. Returns null if fine, else a reason. */
    public static String check(byte[] png) {
        if (png == null || png.length < 33) return "That file isn't a PNG image.";
        if ((png[0] & 0xFF) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return "That file isn't a PNG image.";
        if (png.length > 1024 * 1024) return "That file is too big for a skin.";
        int w = ((png[16] & 0xFF) << 24) | ((png[17] & 0xFF) << 16) | ((png[18] & 0xFF) << 8) | (png[19] & 0xFF);
        int h = ((png[20] & 0xFF) << 24) | ((png[21] & 0xFF) << 16) | ((png[22] & 0xFF) << 8) | (png[23] & 0xFF);
        if (w != 64 || (h != 64 && h != 32)) return "A skin must be 64x64 (or old 64x32). This one is " + w + "x" + h + ".";
        return null;
    }

    /** Copies a checked skin into the library. Returns the saved entry. */
    public static Saved save(byte[] png, boolean slim) throws Exception {
        Files.createDirectories(libraryDir());
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(png)).substring(0, 16);
        Path file = libraryDir().resolve(hash + (slim ? ".slim" : ".classic") + ".png");
        // one file per skin: drop the other arm style if it was saved before
        Files.deleteIfExists(libraryDir().resolve(hash + (slim ? ".classic" : ".slim") + ".png"));
        Files.write(file, png);
        return new Saved(file, slim, hash);
    }

    public static List<Saved> library() {
        List<Saved> out = new ArrayList<>();
        try (var stream = Files.list(libraryDir())) {
            stream.filter(p -> p.getFileName().toString().endsWith(".png"))
                    .sorted((a, b) -> Long.compare(b.toFile().lastModified(), a.toFile().lastModified()))
                    .forEach(p -> {
                        String n = p.getFileName().toString();
                        String[] parts = n.split("\\.");
                        if (parts.length == 3) out.add(new Saved(p, parts[1].equals("slim"), parts[0]));
                    });
        } catch (IOException ignored) {
            // no library yet
        }
        return out;
    }

    public static void delete(Saved s) {
        try { Files.deleteIfExists(s.file()); } catch (IOException ignored) { }
    }

    /** Uploads to the Minecraft account. done receives null on success, else a plain reason. Off-thread. */
    public static void upload(byte[] png, boolean slim, Consumer<String> done) {
        String token = MinecraftClient.getInstance().getSession().getAccessToken();
        WORKER.execute(() -> {
            try {
                String boundary = "----PKSkin" + UUID.randomUUID().toString().replace("-", "");
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (slim ? "slim" : "classic") + "\r\n"
                        + "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n";
                body.write(head.getBytes(StandardCharsets.UTF_8));
                body.write(png);
                body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
                HttpRequest req = HttpRequest.newBuilder(URI.create(API))
                        .header("Authorization", "Bearer " + token)
                        .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                        .timeout(Duration.ofSeconds(30))
                        .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                done.accept(reason(res));
            } catch (IOException e) {
                done.accept("No internet, or Minecraft's skin service didn't answer. Try again.");
            } catch (Exception e) {
                LOG.warn("Skin upload failed", e);
                done.accept("Upload failed, try again.");
            }
        });
    }

    /** Back to the default skin on the account. */
    public static void reset(Consumer<String> done) {
        String token = MinecraftClient.getInstance().getSession().getAccessToken();
        WORKER.execute(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(API + "/active"))
                        .header("Authorization", "Bearer " + token).timeout(Duration.ofSeconds(20)).DELETE().build();
                done.accept(reason(HTTP.send(req, HttpResponse.BodyHandlers.ofString())));
            } catch (Exception e) {
                done.accept("No internet, or Minecraft's skin service didn't answer. Try again.");
            }
        });
    }

    static String reason(HttpResponse<String> res) {
        int c = res.statusCode();
        if (c >= 200 && c < 300) return null;
        if (c == 401) return "Your sign-in has expired. Restart the game from PK Launcher and try again.";
        if (c == 429) return "Too many skin changes in a short time. Wait a minute and try again.";
        if (c == 400) {
            try {
                JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
                if (o.has("errorMessage")) return "Mojang said: " + o.get("errorMessage").getAsString();
            } catch (Exception ignored) { }
            return "Mojang didn't accept this skin.";
        }
        return "Minecraft's skin service had a problem (" + c + "). Try again later.";
    }
}
