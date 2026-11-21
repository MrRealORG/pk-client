package gg.pk.client.install;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Installs mods from the official Modrinth API into the instance's mods folder: version-matched, SHA-512 checked,
 * written atomically. Runs off the render thread; screens read {@link #steps()} to draw the plan view.
 * New mods take effect after a restart (live switching comes with Hotwire in v0.3).
 */
public final class ModrinthInstaller {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    private static final String API = "https://api.modrinth.com/v2";
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PK Installer");
        t.setDaemon(true);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public enum StepState { WAITING, CHECKING, DOWNLOADING, DONE, ALREADY, FAILED }

    /** One line of the plan view. Fields are volatile because the worker updates them while the UI draws. */
    public static final class Step {
        public final String slug;
        public final String name;
        public final String reason;
        public volatile StepState state = StepState.WAITING;
        public volatile long bytes;
        public volatile long total;
        public volatile String error;

        Step(String slug, String name, String reason) {
            this.slug = slug;
            this.name = name;
            this.reason = reason;
        }
    }

    private final String userAgent;
    private final String mcVersion;
    private final List<Step> steps = new ArrayList<>();
    private volatile boolean running;
    private volatile boolean finished;

    public ModrinthInstaller(String pkVersion, String mcVersion) {
        this.userAgent = "TeamRealHackers/pk-client/" + pkVersion + " (mrrealorg.github.io/pk-launcher-web)";
        this.mcVersion = mcVersion;
    }

    /** Adds a mod to the plan. Mods already loaded are marked as already there. */
    public ModrinthInstaller add(String slug, String modId, String name, String reason) {
        Step s = new Step(slug, name, reason);
        if (modId != null && FabricLoader.getInstance().isModLoaded(modId)) s.state = StepState.ALREADY;
        steps.add(s);
        return this;
    }

    public List<Step> steps() { return steps; }

    public boolean isRunning() { return running; }

    public boolean isFinished() { return finished; }

    public boolean anyFailed() { return steps.stream().anyMatch(s -> s.state == StepState.FAILED); }

    public boolean installedSomething() { return steps.stream().anyMatch(s -> s.state == StepState.DONE); }

    public boolean nothingToDo() { return steps.stream().allMatch(s -> s.state == StepState.ALREADY); }

    public synchronized void start() {
        if (running) return;
        running = true;
        finished = false;
        for (Step s : steps) if (s.state == StepState.FAILED) { s.state = StepState.WAITING; s.error = null; }
        WORKER.execute(() -> {
            try {
                for (Step s : steps) {
                    if (s.state == StepState.ALREADY || s.state == StepState.DONE) continue;
                    install(s);
                }
            } finally {
                running = false;
                finished = true;
            }
        });
    }

    private void install(Step step) {
        step.state = StepState.CHECKING;
        try {
            Path mods = FabricLoader.getInstance().getGameDir().resolve("mods");
            Files.createDirectories(mods);
            JsonObject file = findFile(step.slug);
            if (file == null) {
                fail(step, step.name + " isn't out for Minecraft " + mcVersion + " yet.");
                return;
            }
            String filename = file.get("filename").getAsString();
            if (!filename.endsWith(".jar") || filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
                fail(step, "Download failed, try again.");
                return;
            }
            Path target = mods.resolve(filename);
            String sha512 = file.getAsJsonObject("hashes").get("sha512").getAsString();
            if (Files.isRegularFile(target) && sha512.equalsIgnoreCase(hash(target))) {
                step.state = StepState.DONE; // already downloaded, waiting for a restart
                return;
            }
            step.total = file.has("size") ? file.get("size").getAsLong() : 0;
            step.state = StepState.DOWNLOADING;
            Path part = mods.resolve(filename + ".pkpart");
            HttpRequest req = HttpRequest.newBuilder(URI.create(file.get("url").getAsString()))
                    .header("User-Agent", userAgent).timeout(Duration.ofMinutes(5)).build();
            HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
            if (res.statusCode() != 200) {
                res.body().close();
                fail(step, "Download failed, try again.");
                return;
            }
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            try (InputStream in = res.body(); OutputStream out = Files.newOutputStream(part)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    md.update(buf, 0, n);
                    step.bytes += n;
                }
            }
            if (!HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(sha512)) {
                Files.deleteIfExists(part);
                fail(step, "The download was damaged, try again.");
                return;
            }
            Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
            step.state = StepState.DONE;
        } catch (IOException e) {
            LOG.warn("Install of {} failed", step.slug, e);
            fail(step, "No internet, or Modrinth didn't answer. Try again.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(step, "Download stopped.");
        } catch (Exception e) {
            LOG.warn("Install of {} failed", step.slug, e);
            fail(step, "Download failed, try again.");
        }
    }

    private static void fail(Step step, String message) {
        step.error = message;
        step.state = StepState.FAILED;
    }

    /** Newest Fabric file for this Minecraft version, preferring releases over betas. */
    private JsonObject findFile(String slug) throws IOException, InterruptedException {
        String q = "?loaders=" + enc("[\"fabric\"]") + "&game_versions=" + enc("[\"" + mcVersion + "\"]");
        HttpRequest req = HttpRequest.newBuilder(URI.create(API + "/project/" + enc(slug) + "/version" + q))
                .header("User-Agent", userAgent).timeout(Duration.ofSeconds(20)).build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IOException("Modrinth status " + res.statusCode());
        JsonArray versions = JsonParser.parseString(res.body()).getAsJsonArray();
        JsonObject best = null;
        for (JsonElement e : versions) {
            JsonObject v = e.getAsJsonObject();
            boolean release = "release".equals(v.get("version_type").getAsString());
            if (best == null || (release && !"release".equals(best.get("version_type").getAsString()))) best = v;
            if (release) break; // list is newest first
        }
        if (best == null) return null;
        JsonArray files = best.getAsJsonArray("files");
        JsonObject primary = null;
        for (JsonElement f : files) {
            JsonObject fo = f.getAsJsonObject();
            if (primary == null || (fo.has("primary") && fo.get("primary").getAsBoolean())) primary = fo;
        }
        return primary;
    }

    private static String hash(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-512");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    /** "1.2 MB" style sizes for the plan view. */
    public static String size(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024 * 1024) return Math.max(1, bytes / 1024) + " KB";
        return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }
}
