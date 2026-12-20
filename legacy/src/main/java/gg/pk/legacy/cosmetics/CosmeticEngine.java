package gg.pk.legacy.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * PK cosmetics v2 engine: reads the shared catalogue (assets/pk-client/cosmetics/pk-cosmetics.json, the same file
 * PK Launcher previews and pk-backend validates) and turns one item + a time into textured, coloured quads. The
 * game side only supplies a {@link Sink} and the anchor matrix (head / body / root of the player model).
 *
 * <p>Pure Java 8 with Gson only (no Minecraft classes), so it is unit-tested and shared word for word by the 1.21.4
 * client and the 1.8.9 legacy port (this copy; keep the two identical apart from the package). Rules mirror PK-Launcher src/lobby/cosmetics/engine.js.
 *
 * <p>Cost: models are baked once (8 corners per part, part rotation included); a frame multiplies baked corners by
 * a few group matrices into reused arrays (no allocation). Particles are stateless, capped at 18 per emitter and
 * {@link #PARTICLE_BUDGET} per player, and skipped at far LOD or with "Reduce cosmetics". Detail parts are dropped at
 * far LOD. A player who wears nothing costs nothing.
 *
 * <p>Animation frames: a part may carry {@code fr = [from, to, n, d]} (flipbook: drawn only on frames from..to-1 of n,
 * d ticks each), and atlas materials 8..15 are animated 4-frame strips ({@link #animMaterial}). Both are pure
 * functions of time, so every client shows the same frame.
 *
 * <p>Look only: no capes, no hitbox, no gameplay effect. Every model is PK's own boxes (no Mojang or third-party art).
 */
public final class CosmeticEngine {
    private CosmeticEngine() {}

    public static final int EFFECT_TICKS = 50;
    public static final int PARTICLE_BUDGET = 24;
    /** Animated atlas materials: cells 8..11 (shimmer) and 12..15 (scan) are 4-frame strips, one frame per 3 ticks. */
    public static final int ANIM_MATERIAL_FIRST = 8, ANIM_MATERIAL_FRAMES = 4, ANIM_MATERIAL_TICKS = 3;

    /** Flipbook frame at time t (ticks): floor(t / d) mod n (0 when n or d is not positive). */
    public static int frameAt(double t, double n, double d) {
        if (!(n > 0) || !(d > 0)) return 0;
        return (int) (Math.floor(Math.max(0.0, t) / d) % n);
    }

    /** Material cell drawn at time t: animated materials step through their 4-cell strip. */
    public static int animMaterial(int m, double t) {
        if (m < ANIM_MATERIAL_FIRST) return m;
        int base = m - ((m - ANIM_MATERIAL_FIRST) % ANIM_MATERIAL_FRAMES);
        return base + ((m - base) + frameAt(t, ANIM_MATERIAL_FRAMES, ANIM_MATERIAL_TICKS)) % ANIM_MATERIAL_FRAMES;
    }
    public static final String RESOURCE = "/assets/pk-client/cosmetics/pk-cosmetics.json";

    /** Receives one quad: 4 corners (x,y,z) in anchor space (model pixels, y down), its outward normal and colour. */
    public interface Sink {
        void quad(float[] v, float nx, float ny, float nz, int rgb, int material, boolean glow);
    }

    /** Per-frame inputs. Reuse one instance (no allocation per frame). */
    public static final class Ctx {
        public float t;              // game ticks (age + partial tick)
        public float walk;           // 0..1 walk speed (limb amplitude)
        public float effAge = -1;    // ticks since an emote started, -1 = none
        public boolean far;          // far LOD: drop detail parts and particles
        public boolean particles = true;
        public int budget = PARTICLE_BUDGET;
        public final int[] pal = new int[3];
    }

    // ------------------------------------------------------------------ catalogue

    public static final class Item {
        public String id, name, about, slot, rarity, anchor;
        public int price;
        public boolean animated, starter;
        public final int[] tint = new int[3];
        public final Set<String> tintable = new HashSet<String>();
        Compiled model;
        public boolean isFree() { return price <= 0; }
    }

    public static final class Catalog {
        public final List<Item> items;
        public final Map<String, Item> byId;
        public final List<String> slots;
        Catalog(List<Item> items, List<String> slots) {
            this.items = Collections.unmodifiableList(items);
            Map<String, Item> m = new LinkedHashMap<String, Item>();
            for (Item i : items) m.put(i.id, i);
            this.byId = Collections.unmodifiableMap(m);
            this.slots = Collections.unmodifiableList(slots);
        }
        public Item get(String id) { return id == null ? null : byId.get(id.toLowerCase(Locale.ROOT)); }
    }

    private static Catalog DEFAULT;

    /** The built-in catalogue (loaded once from the jar). Never null; empty if the resource is missing. */
    public static synchronized Catalog catalog() {
        if (DEFAULT == null) {
            InputStream in = CosmeticEngine.class.getResourceAsStream(RESOURCE);
            try {
                DEFAULT = in == null ? new Catalog(new ArrayList<Item>(), new ArrayList<String>()) : load(in);
            } finally {
                try { if (in != null) in.close(); } catch (Exception ignored) { }
            }
        }
        return DEFAULT;
    }

    @SuppressWarnings("deprecation")
    public static Catalog load(InputStream in) {
        JsonObject root = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> slots = new ArrayList<String>();
        for (JsonElement e : root.getAsJsonArray("slots")) slots.add(e.getAsJsonObject().get("id").getAsString());
        List<Item> items = new ArrayList<Item>();
        for (JsonElement e : root.getAsJsonArray("items")) {
            JsonObject o = e.getAsJsonObject();
            Item it = new Item();
            it.id = o.get("id").getAsString();
            it.name = o.get("name").getAsString();
            it.about = o.has("about") ? o.get("about").getAsString() : "";
            it.slot = o.get("slot").getAsString();
            it.rarity = o.get("rarity").getAsString();
            it.anchor = o.get("anchor").getAsString();
            it.price = o.has("price") ? o.get("price").getAsInt() : 0;
            it.animated = o.has("animated") && o.get("animated").getAsBoolean();
            it.starter = o.has("starter") && o.get("starter").getAsBoolean();
            JsonObject tint = o.getAsJsonObject("tint");
            it.tint[0] = hex(str(tint, "p"), 0xE0303B);
            it.tint[1] = hex(str(tint, "s"), 0xFFFFFF);
            it.tint[2] = hex(str(tint, "a"), 0xE0303B);
            if (o.has("tintable")) for (JsonElement t : o.getAsJsonArray("tintable")) it.tintable.add(t.getAsString());
            it.model = compile(o);
            items.add(it);
        }
        return new Catalog(items, slots);
    }

    private static String str(JsonObject o, String k) { return o != null && o.has(k) ? o.get(k).getAsString() : null; }

    /** '#rrggbb' -> 0xRRGGBB, else {@code fallback}. */
    public static int hex(String s, int fallback) {
        if (s == null) return fallback;
        String h = s.trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (h.length() != 6) return fallback;
        try { return Integer.parseInt(h, 16); } catch (NumberFormatException e) { return fallback; }
    }

    // ------------------------------------------------------------------ compiled model

    static final class Channel { char key0; String k; char w; float a, f, p, o; }
    static final class Group { int parent; final float[] off = new float[3]; final float[] r = new float[3]; Channel[] an; final float[] m = new float[16]; float gl; }
    static final class Part { int g; float[] corners; int role; int rgb; float shade; int mat; boolean glow, detail; float[] fr; }
    static final class Fx { int g; String k; int n; float life, r, h, size; float[][] o; int[] roles; int[] rgbs; float[] shades; boolean glow; }
    static final class Compiled { boolean effect; Group[] groups; Part[] parts; Fx[] fx; }

    static Compiled compile(JsonObject o) {
        Compiled c = new Compiled();
        c.effect = "effect".equals(o.get("slot").getAsString());
        JsonArray gs = o.getAsJsonArray("groups");
        c.groups = new Group[gs.size()];
        float[][] piv = new float[gs.size()][];
        for (int i = 0; i < gs.size(); i++) {
            JsonObject g = gs.get(i).getAsJsonObject();
            Group G = new Group();
            piv[i] = floats(g.getAsJsonArray("p"));
            G.parent = i == 0 ? -1 : g.get("parent").getAsInt();
            if (i > 0 && (G.parent < 0 || G.parent >= i)) throw new IllegalArgumentException("group parent must come first");
            float[] pp = i == 0 ? new float[3] : piv[G.parent];
            for (int k = 0; k < 3; k++) G.off[k] = piv[i][k] - pp[k];
            if (g.has("r")) { float[] r = floats(g.getAsJsonArray("r")); System.arraycopy(r, 0, G.r, 0, 3); }
            JsonArray an = g.has("an") ? g.getAsJsonArray("an") : new JsonArray();
            G.an = new Channel[an.size()];
            for (int k = 0; k < an.size(); k++) {
                JsonObject ch = an.get(k).getAsJsonObject();
                Channel C = new Channel();
                C.k = ch.get("k").getAsString(); C.key0 = C.k.charAt(0);
                String w = ch.has("w") ? ch.get("w").getAsString() : "s";
                C.w = w.isEmpty() ? 's' : w.charAt(0);
                C.a = fl(ch, "a"); C.f = fl(ch, "f"); C.p = fl(ch, "p"); C.o = fl(ch, "o");
                G.an[k] = C;
            }
            ident(G.m);
            c.groups[i] = G;
        }
        JsonArray ps = o.getAsJsonArray("parts");
        c.parts = new Part[ps.size()];
        for (int i = 0; i < ps.size(); i++) {
            JsonObject p = ps.get(i).getAsJsonObject();
            Part P = new Part();
            P.g = p.get("g").getAsInt();
            P.corners = bake(floats(p.getAsJsonArray("b")), p.has("r") ? floats(p.getAsJsonArray("r")) : null);
            float[] ref = new float[3]; parseRef(p.get("c").getAsString(), ref);
            P.role = (int) ref[0]; P.rgb = (int) ref[1]; P.shade = ref[2];
            P.mat = p.get("m").getAsInt();
            int f = p.has("f") ? p.get("f").getAsInt() : 0;
            P.glow = (f & 1) != 0; P.detail = (f & 2) != 0;
            if (p.has("fr")) { float[] fr = floats(p.getAsJsonArray("fr")); if (fr.length == 4) P.fr = fr; } // flipbook [from, to, n, d]
            c.parts[i] = P;
        }
        JsonArray fs = o.has("fx") ? o.getAsJsonArray("fx") : new JsonArray();
        c.fx = new Fx[fs.size()];
        for (int i = 0; i < fs.size(); i++) {
            JsonObject f = fs.get(i).getAsJsonObject();
            Fx F = new Fx();
            F.g = f.has("g") ? f.get("g").getAsInt() : 0;
            F.k = f.get("k").getAsString();
            F.n = Math.min(18, f.get("n").getAsInt());
            F.life = f.has("life") ? f.get("life").getAsFloat() : 20f;
            F.r = fl(f, "r"); F.h = fl(f, "h"); F.size = f.has("size") ? f.get("size").getAsFloat() : 0.5f;
            JsonArray os = f.getAsJsonArray("o");
            F.o = new float[os.size()][];
            for (int k = 0; k < os.size(); k++) F.o[k] = floats(os.get(k).getAsJsonArray());
            JsonArray cs = f.getAsJsonArray("c");
            F.roles = new int[cs.size()]; F.rgbs = new int[cs.size()]; F.shades = new float[cs.size()];
            for (int k = 0; k < cs.size(); k++) { float[] ref = new float[3]; parseRef(cs.get(k).getAsString(), ref); F.roles[k] = (int) ref[0]; F.rgbs[k] = (int) ref[1]; F.shades[k] = ref[2]; }
            F.glow = f.has("e") && f.get("e").getAsInt() != 0;
            c.fx[i] = F;
        }
        return c;
    }

    private static float fl(JsonObject o, String k) { return o.has(k) ? o.get(k).getAsFloat() : 0f; }
    private static float[] floats(JsonArray a) { float[] f = new float[a.size()]; for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat(); return f; }

    /** 'p'|'s'|'a'|'#rrggbb' with optional ':+0.2'/':-0.3' -> {role (-1 = fixed), rgb, shade}. */
    static void parseRef(String ref, float[] out) {
        String base = ref, sh = null;
        int i = ref.indexOf(':');
        if (i >= 0) { base = ref.substring(0, i); sh = ref.substring(i + 1); }
        int role = "p".equals(base) ? 0 : "s".equals(base) ? 1 : "a".equals(base) ? 2 : -1;
        out[0] = role;
        out[1] = role < 0 ? hex(base, 0xFFFFFF) : 0;
        float s = 0f;
        if (sh != null) try { s = Float.parseFloat(sh); } catch (NumberFormatException ignored) { }
        out[2] = s;
    }

    // corner i: x = i&1 ? x2 : x1, y = i&2 ? y2 : y1, z = i&4 ? z2 : z1
    static final int[][] FACES = { {0, 1, 3, 2}, {5, 4, 6, 7}, {4, 0, 2, 6}, {1, 5, 7, 3}, {4, 5, 1, 0}, {2, 3, 7, 6} };

    static float[] bake(float[] b, float[] r) {
        float[] out = new float[24];
        float[] m = ident(new float[16]);
        if (r != null) {
            float cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
            translate(m, cx, cy, cz); rotZYX(m, r[0], r[1], r[2]); translate(m, -cx, -cy, -cz);
        }
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) != 0 ? b[3] : b[0], y = (i & 2) != 0 ? b[4] : b[1], z = (i & 4) != 0 ? b[5] : b[2];
            out[i * 3] = m[0] * x + m[4] * y + m[8] * z + m[12];
            out[i * 3 + 1] = m[1] * x + m[5] * y + m[9] * z + m[13];
            out[i * 3 + 2] = m[2] * x + m[6] * y + m[10] * z + m[14];
        }
        return out;
    }

    // ------------------------------------------------------------------ maths (column-major 4x4)

    static float[] ident(float[] m) { for (int i = 0; i < 16; i++) m[i] = (i % 5 == 0) ? 1f : 0f; return m; }
    static void translate(float[] m, float x, float y, float z) {
        m[12] += m[0] * x + m[4] * y + m[8] * z;
        m[13] += m[1] * x + m[5] * y + m[9] * z;
        m[14] += m[2] * x + m[6] * y + m[10] * z;
        m[15] += m[3] * x + m[7] * y + m[11] * z;
    }
    private static final float[] RT = new float[16], RT2 = new float[16];
    static void rotZYX(float[] m, float rx, float ry, float rz) {
        if (rz != 0) rot(m, 2, rz);
        if (ry != 0) rot(m, 1, ry);
        if (rx != 0) rot(m, 0, rx);
    }
    private static void rot(float[] m, int axis, float deg) {
        double a = Math.toRadians(deg);
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        ident(RT);
        if (axis == 0) { RT[5] = c; RT[6] = s; RT[9] = -s; RT[10] = c; }
        else if (axis == 1) { RT[0] = c; RT[2] = -s; RT[8] = s; RT[10] = c; }
        else { RT[0] = c; RT[1] = s; RT[4] = -s; RT[5] = c; }
        mul(RT2, m, RT);
        System.arraycopy(RT2, 0, m, 0, 16);
    }
    static void mul(float[] o, float[] a, float[] b) {
        for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++)
            o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3];
    }
    static void scale(float[] m, float x, float y, float z) { for (int i = 0; i < 4; i++) { m[i] *= x; m[4 + i] *= y; m[8 + i] *= z; } }

    // ------------------------------------------------------------------ colours + waves

    public static int mix(int rgb, int to, float k) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        int tr = (to >> 16) & 255, tg = (to >> 8) & 255, tb = to & 255;
        return (Math.round(r + (tr - r) * k) << 16) | (Math.round(g + (tg - g) * k) << 8) | Math.round(b + (tb - b) * k);
    }
    private static int shade(int rgb, float k) { return k > 0 ? mix(rgb, 0xFFFFFF, k) : k < 0 ? mix(rgb, 0, -k) : rgb; }
    private static int colorOf(int role, int rgb, float sh, int[] pal) { return shade(role < 0 ? rgb : pal[role], sh); }

    /** Emote effect envelope: pops in over 6 ticks, holds, fades out over the last 10. */
    public static float envelope(float age) {
        if (age < 0 || age > EFFECT_TICKS) return 0f;
        if (age < 6) { float u = age / 6f; return 1f + 0.15f * (float) Math.sin(u * Math.PI) - (1 - u) * (1 - u); }
        if (age > EFFECT_TICKS - 10) return Math.max(0f, (EFFECT_TICKS - age) / 10f);
        return 1f;
    }

    private static float wave(Channel ch, float t, float walk, float effAge) {
        double x = ch.f * t + ch.p;
        switch (ch.w) {
            case 'l': return ch.key0 == 'r' ? (ch.a * t) % 360f : ch.a * t;
            case 'b': { double u = frac(x / (Math.PI * 2)); return u < 0.08 ? (float) Math.sin((u / 0.08) * Math.PI) * ch.a : 0f; }
            case 'm': return (float) Math.sin(x) * ch.a * (0.25f + 0.75f * walk);
            case 'e': return envelope(effAge) * ch.a;
            default: return (float) Math.sin(x) * ch.a;
        }
    }
    private static double frac(double x) { return x - Math.floor(x); }

    // ------------------------------------------------------------------ render

    /** Resolves an item's palette: per-slot colour (primary) over the item's defaults. */
    public static void palette(Item it, Integer primary, int[] out) {
        out[0] = primary != null ? (primary & 0xFFFFFF) : it.tint[0];
        out[1] = it.tint[1];
        out[2] = it.tint[2];
    }

    private static final float[] V = new float[12];
    private static final float[] PC = new float[24];

    /** Draws one item into {@code sink} (render thread only). Returns the particles used. */
    public static int render(Item it, Ctx ctx, Sink sink) {
        Compiled cm = it.model;
        if (cm == null) return 0;
        if (cm.effect && (ctx.effAge < 0 || ctx.effAge > EFFECT_TICKS)) return 0;
        float t = ctx.t, walk = ctx.walk, eff = ctx.effAge;
        Group[] gs = cm.groups;
        for (int i = 0; i < gs.length; i++) {
            Group g = gs[i];
            if (i == 0) { ident(g.m); g.gl = 0; continue; }
            System.arraycopy(gs[g.parent].m, 0, g.m, 0, 16);
            float tx = 0, ty = 0, tz = 0, rx = g.r[0], ry = g.r[1], rz = g.r[2], s = 0, sy = 0, gl = 0;
            for (Channel ch : g.an) {
                float v = ch.o + wave(ch, t, walk, eff);
                String k = ch.k;
                if ("rx".equals(k)) rx += v; else if ("ry".equals(k)) ry += v; else if ("rz".equals(k)) rz += v;
                else if ("tx".equals(k)) tx += v; else if ("ty".equals(k)) ty += v; else if ("tz".equals(k)) tz += v;
                else if ("s".equals(k)) s += v; else if ("sy".equals(k)) sy += v; else if ("gl".equals(k)) gl += v;
            }
            translate(g.m, g.off[0] + tx, g.off[1] + ty, g.off[2] + tz);
            rotZYX(g.m, rx, ry, rz);
            if (s != 0 || sy != 0) scale(g.m, Math.max(0, 1 + s), Math.max(0, 1 + s + sy), Math.max(0, 1 + s));
            g.gl = Math.max(0f, Math.min(1f, gl));
        }
        for (Part p : cm.parts) {
            if (p.detail && ctx.far) continue;
            if (p.fr != null) { int k = frameAt(t, p.fr[2], p.fr[3]); if (k < p.fr[0] || k >= p.fr[1]) continue; }
            Group g = gs[p.g];
            int rgb = colorOf(p.role, p.rgb, p.shade, ctx.pal);
            if (p.glow && g.gl > 0) rgb = mix(rgb, 0xFFFFFF, g.gl * 0.35f);
            box(g.m, p.corners, rgb, animMaterial(p.mat, t), p.glow, sink);
        }
        if (ctx.far || !ctx.particles) return 0;
        int used = 0;
        for (Fx f : cm.fx) {
            Group g = gs[f.g < gs.length ? f.g : 0];
            for (int j = 0; j < f.o.length; j++) for (int i = 0; i < f.n; i++) {
                if (used >= ctx.budget) return used;
                if (particle(f, i, j, t, walk, eff, g.m, ctx.pal, sink)) used++;
            }
        }
        return used;
    }

    static double hash(int i, int j, int c) {
        int h = (i + 1) * 374761393 ^ (j + 7) * 668265263 ^ (c + 13) * (int) 2246822519L;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFFFFFFL) / 4294967296.0;
    }

    private static boolean particle(Fx f, int i, int j, float t, float walk, float eff, float[] gm, int[] pal, Sink sink) {
        int n = f.n;
        float life = f.life <= 0 ? 20 : f.life;
        float[] o = f.o[j];
        double x = 0, y = 0, z = 0, size = f.size, u;
        if ("burst".equals(f.k) || "ring".equals(f.k)) {
            if (eff < 0 || eff > EFFECT_TICKS) return false;
            u = Math.min(1.0, eff / life);
            double eo = 1 - (1 - u) * (1 - u);
            double r1 = hash(i, j, 1), r2 = hash(i, j, 2);
            if ("ring".equals(f.k)) {
                double a = ((double) i / n) * Math.PI * 2;
                x = Math.cos(a) * f.r * eo; z = Math.sin(a) * f.r * eo; size *= 1 - u;
            } else {
                double a = r1 * Math.PI * 2, el = 0.2 + r2 * 1.1;
                x = Math.cos(a) * Math.cos(el) * f.r * eo; z = Math.sin(a) * Math.cos(el) * f.r * eo;
                y = -Math.sin(el) * f.h * eo + 9 * u * u; size *= 1 - u * u;
            }
        } else {
            double k = t / life + (i + 0.5) / n;
            int cyc = (int) Math.floor(k);
            u = k - cyc;
            double r1 = hash(i, j, cyc), r2 = hash(i, j, cyc + 991);
            if ("rise".equals(f.k) || "fall".equals(f.k)) {
                double a = r1 * Math.PI * 2 + u * 1.2, rad = f.r * (0.35 + 0.65 * r2);
                x = Math.cos(a) * rad; z = Math.sin(a) * rad; y = ("rise".equals(f.k) ? -1 : 1) * f.h * u;
                size *= Math.pow(1 - u, 0.7);
            } else if ("orbit".equals(f.k)) {
                double a = ((double) i / n) * Math.PI * 2 + t * 0.06;
                x = Math.cos(a) * f.r; z = Math.sin(a) * f.r; y = (r2 - 0.5) * f.h;
                size *= 0.45 + 0.55 * Math.abs(Math.sin(t * 0.15 + i));
            } else if ("trail".equals(f.k)) {
                x = (r1 - 0.5) * f.r; z = u * (1.5 + walk * 9); y = -u * f.h * (0.5 + 0.5 * r2);
                size *= (1 - u) * (0.55 + 0.45 * walk);
            } else if ("spark".equals(f.k)) {
                x = (r1 - 0.5) * f.r * 1.6; z = u * (1 + walk * 7); y = -Math.sin(u * Math.PI) * f.h * (0.4 + r2);
                size *= 1 - u * 0.6;
            } else if ("puff".equals(f.k)) {
                x = (r1 - 0.5) * f.r; z = u * (1 + walk * 6); y = -u * f.h;
                size *= Math.sin(u * Math.PI) * (0.6 + 0.4 * r2) * (0.25 + 0.75 * walk);
            } else return false;
        }
        if (size <= 0.03) return false;
        float h = (float) (size / 2);
        double spin = Math.toRadians(hash(i, j, 5) * 90 + t * 3);
        float c = (float) Math.cos(spin), s = (float) Math.sin(spin);
        for (int q = 0; q < 8; q++) {
            float lx = (q & 1) != 0 ? h : -h, ly = (q & 2) != 0 ? h : -h, lz = (q & 4) != 0 ? h : -h;
            PC[q * 3] = (float) (o[0] + x) + lx * c + lz * s;
            PC[q * 3 + 1] = (float) (o[1] + y) + ly;
            PC[q * 3 + 2] = (float) (o[2] + z) - lx * s + lz * c;
        }
        int ci = i % f.roles.length;
        box(gm, PC, colorOf(f.roles[ci], f.rgbs[ci], f.shades[ci], pal), f.glow ? 7 : 0, f.glow, sink);
        return true;
    }

    private static void box(float[] m, float[] cr, int rgb, int mat, boolean glow, Sink sink) {
        float cx = 0, cy = 0, cz = 0;
        for (int i = 0; i < 24; i += 3) { cx += cr[i]; cy += cr[i + 1]; cz += cr[i + 2]; }
        cx /= 8; cy /= 8; cz /= 8;
        float bx0 = m[0] * cx + m[4] * cy + m[8] * cz + m[12], by0 = m[1] * cx + m[5] * cy + m[9] * cz + m[13], bz0 = m[2] * cx + m[6] * cy + m[10] * cz + m[14];
        for (int[] fc : FACES) {
            for (int k = 0; k < 4; k++) {
                int i = fc[k] * 3;
                float x = cr[i], y = cr[i + 1], z = cr[i + 2];
                V[k * 3] = m[0] * x + m[4] * y + m[8] * z + m[12];
                V[k * 3 + 1] = m[1] * x + m[5] * y + m[9] * z + m[13];
                V[k * 3 + 2] = m[2] * x + m[6] * y + m[10] * z + m[14];
            }
            float ax = V[3] - V[0], ay = V[4] - V[1], az = V[5] - V[2], bx = V[9] - V[0], by = V[10] - V[1], bz = V[11] - V[2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-9f) continue;
            nx /= l; ny /= l; nz /= l;
            float fx = (V[0] + V[3] + V[6] + V[9]) / 4 - bx0, fy = (V[1] + V[4] + V[7] + V[10]) / 4 - by0, fz = (V[2] + V[5] + V[8] + V[11]) / 4 - bz0;
            if (nx * fx + ny * fy + nz * fz < 0) { nx = -nx; ny = -ny; nz = -nz; }
            sink.quad(V, nx, ny, nz, rgb, mat, glow);
        }
    }

    /** Quads an item draws (tests and budgets). */
    public static int quadCount(Item it, Ctx ctx) {
        final int[] q = {0};
        render(it, ctx, new Sink() { public void quad(float[] v, float nx, float ny, float nz, int rgb, int m, boolean g) { q[0]++; } });
        return q[0];
    }

    /** UV rectangle {u0,v0,u1,v1} of an atlas material cell (64x64 texture, 16x16 cells), pulled in half a texel. */
    public static void cellUv(int m, float[] out) {
        int cx = (m % 4) * 16, cy = (m / 4) * 16;
        out[0] = (cx + 0.5f) / 64f; out[1] = (cy + 0.5f) / 64f; out[2] = (cx + 15.5f) / 64f; out[3] = (cy + 15.5f) / 64f;
    }
}
