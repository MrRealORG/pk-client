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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Discover: search Modrinth and install mods, resource packs and shader packs in one click.
 * Uses the public Modrinth API only. Every file is matched to this Minecraft version (and Fabric for mods)
 * and checked with SHA-512 before it is kept. Required dependencies of a mod are installed with it.
 */
public final class Discover {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    private static final String API = "https://api.modrinth.com/v2";
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10)).build();
    private static final ExecutorService SEARCH = Executors.newSingleThreadExecutor(r -> daemon(r, "PK Discover"));
    private static final ExecutorService DOWNLOAD = Executors.newFixedThreadPool(2, r -> daemon(r, "PK Discover Download"));

    private static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }

    public enum Kind {
        MOD("mod", "mods", "Mods", true),
        PACK("resourcepack", "resourcepacks", "Resource Packs", false),
        SHADER("shader", "shaderpacks", "Shaders", false);

        public final String projectType, folder, title;
        public final boolean needsRestart;

        Kind(String projectType, String folder, String title, boolean needsRestart) {
            this.projectType = projectType;
            this.folder = folder;
            this.title = title;
            this.needsRestart = needsRestart;
        }
    }

    public record Hit(String id, String slug, String title, String author, String description, long downloads, String iconUrl) {}

    public enum State { NONE, WORKING, DONE, FAILED }

    public static final class Status {
        public volatile State state = State.NONE;
        public volatile String message;
        public volatile long bytes, total;
        public volatile String file;
    }

    /** One search box per kind. */
    public static final class Search {
        public final Kind kind;
        public volatile String query = "";
        public volatile List<Hit> hits = List.of();
        public volatile boolean loading;
        public volatile String error;
        private final AtomicInteger generation = new AtomicInteger();

        Search(Kind kind) { this.kind = kind; }

        /** Runs a search (empty query = most downloaded for this version). onDone runs on the search thread. */
        public void run(String q, String mcVersion, Runnable onDone) {
            query = q == null ? "" : q.trim();
            int gen = generation.incrementAndGet();
            loading = true;
            error = null;
            SEARCH.execute(() -> {
                if (gen != generation.get()) return;
                try {
                    List<Hit> found = search(kind, query, mcVersion);
                    if (gen != generation.get()) return;
                    hits = found;
                } catch (Exception e) {
                    if (gen != generation.get()) return;
                    LOG.debug("Modrinth search failed", e);
                    error = "Can't reach Modrinth right now. Check your internet and try again.";
                    hits = List.of();
                } finally {
                    if (gen == generation.get()) loading = false;
                }
                if (onDone != null) onDone.run();
            });
        }
    }

    private static final Map<Kind, Search> SEARCHES = new ConcurrentHashMap<>();
    private static final Map<String, Status> STATUS = new ConcurrentHashMap<>();
    private static volatile String userAgent = "TeamRealHackers/pk-client (mrrealorg.github.io/pk-launcher-web)";

    private Discover() {}

    public static void init(String pkVersion) {
        userAgent = "TeamRealHackers/pk-client/" + pkVersion + " (mrrealorg.github.io/pk-launcher-web)";
    }

    public static Search search(Kind kind) { return SEARCHES.computeIfAbsent(kind, Search::new); }

    public static Status status(String projectId) { return STATUS.computeIfAbsent(projectId, k -> new Status()); }

    public static boolean anyModInstalled() {
        return STATUS.values().stream().anyMatch(s -> s.state == State.DONE && s.file != null && s.file.endsWith(".jar"));
    }

    // ------------------------------------------------------------------ search

    static String facets(Kind kind, String mcVersion) {
        StringBuilder f = new StringBuilder("[[\"project_type:").append(kind.projectType).append("\"]");
        if (kind != Kind.PACK) f.append(",[\"versions:").append(mcVersion).append("\"]");
        else f.append(",[\"versions:").append(mcVersion).append("\",\"versions:").append(minorLine(mcVersion)).append("\"]");
        if (kind == Kind.MOD) f.append(",[\"categories:fabric\"]");
        if (kind == Kind.SHADER) f.append(",[\"categories:iris\"]");
        return f.append("]").toString();
    }

    /** "1.21.4" -> "1.21" (packs are often tagged with the main line). */
    static String minorLine(String v) {
        String[] p = v.split("\\.");
        return p.length >= 2 ? p[0] + "." + p[1] : v;
    }

    static List<Hit> search(Kind kind, String query, String mcVersion) throws IOException, InterruptedException {
        String url = API + "/search?limit=20&index=" + (query.isEmpty() ? "downloads" : "relevance")
                + "&query=" + enc(query) + "&facets=" + enc(facets(kind, mcVersion));
        JsonObject root = JsonParser.parseString(get(url)).getAsJsonObject();
        return parseHits(root);
    }

    static List<Hit> parseHits(JsonObject root) {
        List<Hit> out = new ArrayList<>();
        JsonArray arr = root.has("hits") && root.get("hits").isJsonArray() ? root.getAsJsonArray("hits") : new JsonArray();
        for (JsonElement e : arr) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            String id = str(o, "project_id");
            String title = str(o, "title");
            if (id == null || title == null) continue;
            out.add(new Hit(id, str(o, "slug"), title, str(o, "author"), str(o, "description"),
                    o.has("downloads") && o.get("downloads").isJsonPrimitive() ? o.get("downloads").getAsLong() : 0,
                    str(o, "icon_url")));
        }
        return out;
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : null;
    }

    // ------------------------------------------------------------------ install

    public static void install(Kind kind, Hit hit, String mcVersion) {
        Status st = status(hit.id());
        if (st.state == State.WORKING || st.state == State.DONE) return;
        st.state = State.WORKING;
        st.message = "Checking";
        st.bytes = 0;
        st.total = 0;
        DOWNLOAD.execute(() -> {
            try {
                JsonObject file = findFile(kind, hit.id(), mcVersion, st);
                if (file == null) {
                    fail(st, "Not out for Minecraft " + mcVersion + " yet");
                    return;
                }
                Path dir = FabricLoader.getInstance().getGameDir().resolve(kind.folder);
                download(file, dir, st);
                if (st.state == State.FAILED) return;
                st.state = State.DONE;
                st.message = kind.needsRestart ? "Installed, restart to use" : "Installed";
            } catch (IOException e) {
                LOG.warn("Install of {} failed", hit.slug(), e);
                fail(st, "Can't reach Modrinth, try again");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                fail(st, "Stopped");
            } catch (Exception e) {
                LOG.warn("Install of {} failed", hit.slug(), e);
                fail(st, "Download failed, try again");
            }
        });
    }

    /** Newest matching file; for mods, also installs required dependencies first. */
    private static JsonObject findFile(Kind kind, String projectId, String mcVersion, Status st) throws Exception {
        JsonObject version = bestVersion(kind, projectId, mcVersion);
        if (version == null) return null;
        if (kind == Kind.MOD && version.has("dependencies")) {
            for (JsonElement de : version.getAsJsonArray("dependencies")) {
                JsonObject d = de.getAsJsonObject();
                if (!"required".equals(str(d, "dependency_type"))) continue;
                String depId = str(d, "project_id");
                if (depId == null || depId.equals(projectId)) continue;
                Status ds = status(depId);
                if (ds.state == State.DONE) continue;
                JsonObject dv = bestVersion(Kind.MOD, depId, mcVersion);
                if (dv == null) continue;
                JsonObject df = primary(dv);
                if (df == null) continue;
                Path mods = FabricLoader.getInstance().getGameDir().resolve("mods");
                if (alreadyLoaded(depId)) continue;
                st.message = "Adding what it needs";
                download(df, mods, ds);
                if (ds.state != State.FAILED) { ds.state = State.DONE; ds.message = "Installed, restart to use"; }
            }
        }
        return primary(version);
    }

    /** Fabric API and similar are usually already here; compare against loaded mod ids by Modrinth slug. */
    private static boolean alreadyLoaded(String projectId) {
        try {
            JsonObject p = JsonParser.parseString(get(API + "/project/" + enc(projectId))).getAsJsonObject();
            String slug = str(p, "slug");
            if (slug == null) return false;
            String guess = slug.replace("-", "_");
            return FabricLoader.getInstance().isModLoaded(slug) || FabricLoader.getInstance().isModLoaded(guess)
                    || ("fabric-api".equals(slug) && FabricLoader.getInstance().isModLoaded("fabric-api"));
        } catch (Exception e) {
            return false;
        }
    }

    private static JsonObject bestVersion(Kind kind, String projectId, String mcVersion) throws Exception {
        String q = "?game_versions=" + enc("[\"" + mcVersion + "\"]");
        if (kind == Kind.MOD) q += "&loaders=" + enc("[\"fabric\"]");
        JsonArray versions = JsonParser.parseString(get(API + "/project/" + enc(projectId) + "/version" + q)).getAsJsonArray();
        if (versions.isEmpty() && kind == Kind.PACK) {
            // many packs are tagged only with the main line (1.21) or not updated for every patch
            q = "?game_versions=" + enc("[\"" + minorLine(mcVersion) + "\"]");
            versions = JsonParser.parseString(get(API + "/project/" + enc(projectId) + "/version" + q)).getAsJsonArray();
        }
        JsonObject best = null;
        for (JsonElement e : versions) {
            JsonObject v = e.getAsJsonObject();
            boolean release = "release".equals(str(v, "version_type"));
            if (best == null || (release && !"release".equals(str(best, "version_type")))) best = v;
            if (release) break;   // newest first
        }
        return best;
    }

    private static JsonObject primary(JsonObject version) {
        JsonObject primary = null;
        for (JsonElement f : version.getAsJsonArray("files")) {
            JsonObject fo = f.getAsJsonObject();
            if (primary == null || (fo.has("primary") && fo.get("primary").getAsBoolean())) primary = fo;
        }
        return primary;
    }

    /** Safe file name: no folders, no "..", and the right ending for the folder. */
    static boolean safeName(String name, String folder) {
        if (name == null || name.isBlank() || name.contains("/") || name.contains("\\") || name.contains("..")) return false;
        String n = name.toLowerCase(java.util.Locale.ROOT);
        return folder.equals("mods") ? n.endsWith(".jar") : n.endsWith(".zip");
    }

    private static void download(JsonObject file, Path dir, Status st) throws Exception {
        String filename = str(file, "filename");
        if (!safeName(filename, dir.getFileName().toString())) { fail(st, "Download failed, try again"); return; }
        Files.createDirectories(dir);
        Path target = dir.resolve(filename);
        String sha512 = file.getAsJsonObject("hashes").get("sha512").getAsString();
        st.file = filename;
        if (Files.isRegularFile(target) && sha512.equalsIgnoreCase(hash(target))) return;
        st.total = file.has("size") ? file.get("size").getAsLong() : 0;
        st.message = "Downloading";
        Path part = dir.resolve(filename + ".pkpart");
        HttpRequest req = HttpRequest.newBuilder(URI.create(str(file, "url")))
                .header("User-Agent", userAgent).timeout(Duration.ofMinutes(5)).build();
        HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (res.statusCode() != 200) { res.body().close(); fail(st, "Download failed, try again"); return; }
        MessageDigest md = MessageDigest.getInstance("SHA-512");
        try (InputStream in = res.body(); OutputStream out = Files.newOutputStream(part)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                md.update(buf, 0, n);
                st.bytes += n;
            }
        }
        if (!HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(sha512)) {
            Files.deleteIfExists(part);
            fail(st, "The download was damaged, try again");
            return;
        }
        Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void fail(Status st, String msg) {
        st.message = msg;
        st.state = State.FAILED;
    }

    private static String get(String url) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", userAgent)
                .timeout(Duration.ofSeconds(20)).build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IOException("Modrinth status " + res.statusCode());
        return res.body();
    }

    /** Downloads small images (project icons). Returns null on failure. */
    public static byte[] fetchBytes(String url, int maxBytes) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", userAgent)
                    .timeout(Duration.ofSeconds(15)).build();
            HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() != 200 || res.body().length > maxBytes) return null;
            return res.body();
        } catch (Exception e) {
            return null;
        }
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

    /** "1.2M downloads" style. */
    public static String downloads(long n) {
        if (n >= 1_000_000) return String.format(java.util.Locale.ROOT, "%.1fM", n / 1_000_000.0);
        if (n >= 1_000) return String.format(java.util.Locale.ROOT, "%.1fK", n / 1_000.0);
        return Long.toString(n);
    }
}
