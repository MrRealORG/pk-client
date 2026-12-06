package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.Waypoints.Waypoint;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.block.entity.BeaconBlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/** Draws waypoints (beam in the world, label on screen), and drops a death waypoint when you die. */
public final class WaypointRender {
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f PROJ = new Matrix4f();
    private static Vec3d cam = Vec3d.ZERO;
    private static boolean haveMatrices;
    private static boolean deathDone;
    private static Vec3d lastAlive;
    private static String lastKey = "";

    private WaypointRender() {}

    /** The key a world's waypoints are saved under: the saved world's name, or the server address. */
    public static String worldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return null;
        if (mc.isInSingleplayer() && mc.getServer() != null) return "sp:" + mc.getServer().getSaveProperties().getLevelName();
        var entry = mc.getCurrentServerEntry();
        return "mp:" + (entry != null && entry.address != null ? entry.address.toLowerCase(java.util.Locale.ROOT) : "unknown");
    }

    public static String dimension() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world == null ? "minecraft:overworld" : mc.world.getRegistryKey().getValue().toString();
    }

    /** Waypoints of this world in the dimension you are in, in list order. */
    public static List<Waypoint> here() {
        String key = worldKey();
        if (key == null) return List.of();
        String dim = dimension();
        List<Waypoint> out = new ArrayList<>();
        for (Waypoint w : Waypoints.of(key)) if (dim.equals(w.dim)) out.add(w);
        return out;
    }

    /** Adds a waypoint where you stand. Returns it, or null when you are not in a world or the list is full. */
    public static Waypoint addHere(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        String key = worldKey();
        if (p == null || key == null) return null;
        List<Waypoint> all = Waypoints.of(key);
        if (all.size() >= Waypoints.MAX_PER_WORLD) return null;
        String n = name == null || name.isBlank() ? Waypoints.nextName(all) : Waypoints.cleanName(name);
        int color = Waypoints.COLORS[all.size() % Waypoints.COLORS.length];
        Waypoint w = new Waypoint(n, (int) Math.floor(p.getX()), (int) Math.floor(p.getY()), (int) Math.floor(p.getZ()), dimension(), color, false);
        all.add(w);
        Waypoints.save();
        return w;
    }

    // ---------------------------------------------------------------- every tick: death + reaching

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        String key = worldKey();
        if (p == null || key == null) { lastAlive = null; deathDone = false; return; }
        if (!key.equals(lastKey)) { lastKey = key; lastAlive = null; deathDone = false; }
        PkConfig c = PkConfig.get();
        boolean dead = p.isDead() || p.getHealth() <= 0 || mc.currentScreen instanceof DeathScreen;
        if (!dead) {
            deathDone = false;
            lastAlive = p.getPos();
            if (c.deathWaypoint && c.deathClear) {
                List<Waypoint> all = Waypoints.of(key);
                String dim = dimension();
                boolean removed = all.removeIf(w -> w.death && dim.equals(w.dim) && Waypoints.reached(w, p.getX(), p.getY(), p.getZ(), 3.0));
                if (removed) Waypoints.save();
            }
        } else if (!deathDone) {
            deathDone = true;
            if (c.deathWaypoint) {
                Vec3d at = lastAlive != null ? lastAlive : p.getPos();
                Waypoints.putDeath(Waypoints.of(key), new Waypoint(Waypoints.DEATH_NAME, (int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z), dimension(), 0xFFFFFF, true));
                Waypoints.save();
            }
        }
    }

    // ---------------------------------------------------------------- world: beams

    /** Called after the translucent world is drawn. Also remembers the camera matrices for the labels. */
    public static void renderWorld(WorldRenderContext ctx) {
        cam = ctx.camera().getPos();
        VIEW.set(ctx.positionMatrix());
        PROJ.set(ctx.projectionMatrix());
        haveMatrices = true;
        PkConfig c = PkConfig.get();
        if (!c.waypoints || !c.waypointBeams) return;
        MatrixStack ms = ctx.matrixStack();
        if (ms == null || ctx.consumers() == null || ctx.world() == null) return;
        long time = ctx.world().getTime();
        float tickDelta = ctx.tickCounter().getTickDelta(false);
        for (Waypoint w : here()) {
            if (!w.visible) continue;
            double dx = w.x + 0.5 - cam.x, dz = w.z + 0.5 - cam.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (horizontal < 3) continue; // you are standing in it
            ms.push();
            ms.translate(w.x - cam.x, w.y - cam.y, w.z - cam.z);
            int height = Math.max(32, 320 - w.y);
            // a bit wider than a beacon beam, and wider again with distance so far ones still show
            float inner = (float) Math.min(0.5, 0.3 + horizontal / 300.0);
            BeaconBlockEntityRenderer.renderBeam(ms, ctx.consumers(), BeaconBlockEntityRenderer.BEAM_TEXTURE, tickDelta, 1f, time,
                    0, height, 0xFF000000 | w.color, inner, inner * 1.5f);
            ms.pop();
        }
    }

    // ---------------------------------------------------------------- screen: labels

    public static void renderHud(DrawContext ctx) {
        PkConfig c = PkConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.waypoints || !c.waypointLabels || !haveMatrices || mc.player == null || mc.world == null) return;
        if (gg.pk.client.compat.ReplayCompat.loaded() && gg.pk.client.compat.ReplayCompat.inReplay()) return;   // your waypoints don't belong on a recording
        TextRenderer tr = mc.textRenderer;
        int gw = ctx.getScaledWindowWidth(), gh = ctx.getScaledWindowHeight();
        Vec3d eye = cam;
        record Shown(Waypoint w, float x, float y, double dist) {}
        List<Shown> shown = new ArrayList<>();
        for (Waypoint w : here()) {
            if (!w.visible) continue;
            Vector4f v = new Vector4f((float) (w.x + 0.5 - eye.x), (float) (w.y + 1.6 - eye.y), (float) (w.z + 0.5 - eye.z), 1f);
            v.mul(VIEW).mul(PROJ);
            float[] s = Waypoints.toScreen(v.x, v.y, v.z, v.w, gw, gh);
            if (s == null) continue;
            if (s[0] < 6 || s[0] > gw - 6 || s[1] < 12 || s[1] > gh - 12) continue;
            shown.add(new Shown(w, s[0], s[1], w.distanceTo(eye.x, eye.y, eye.z)));
        }
        shown.sort((a, b) -> Double.compare(b.dist, a.dist)); // far first, near ones on top
        for (Shown s : shown) {
            int col = 0xFF000000 | s.w.color;
            int x = Math.round(s.x), y = Math.round(s.y);
            // aiming at it: show the name too
            boolean aimed = Math.abs(s.x - gw / 2f) < 36 && Math.abs(s.y - gh / 2f) < 36;
            String dist = Waypoints.distanceText(s.dist);
            String text = aimed || s.w.death ? s.w.name + "  " + dist : dist;
            int tw = PkFont.width(tr, text);
            int bw = tw + 10, bh = 13;
            Round.fill(ctx, x - bw / 2f, y + 6, bw, bh, 3, 0xC4141518);
            PkFont.draw(ctx, tr, text, x - tw / 2, y + 9, 0xFFF3F1EE);
            diamond(ctx, x, y - 1, col);
        }
    }

    /** A pixel diamond with a dark edge. */
    private static void diamond(DrawContext ctx, int cx, int cy, int color) {
        for (int r = 5; r >= 4; r--) {
            int c = r == 5 ? 0xFF141518 : color;
            for (int dy = -r; dy <= r; dy++) {
                int half = r - Math.abs(dy);
                ctx.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, c);
            }
        }
        ctx.fill(cx - 1, cy - 1, cx + 2, cy + 2, Colors.withAlpha(0xFFFFFFFF, 0.55f));
    }

    /** Short line for the pause: where you are relative to a waypoint, e.g. for the chat message. */
    public static Text describe(Waypoint w) { return Text.literal(w.name + " at " + w.x + " " + w.y + " " + w.z); }
}
