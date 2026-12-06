package gg.pk.legacy.mods;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.hud.Toasts;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;

/**
 * Runtime state of the fair PK modules on 1.8.9. Everything here changes only what this player sees or how their own
 * keys behave; nothing gives an advantage the vanilla game wouldn't (no reach change, no auto clicking, no X-ray,
 * no ESP). Called from PkLegacy.tick and the mixins.
 */
public final class Features {
    private Features() {}

    // ------------------------------------------------------------------ zoom

    private static float zoomCur = 1f;
    private static int zoomScroll;   // extra zoom steps from the mouse wheel while zooming
    private static boolean zooming;

    public static boolean zooming() { return zooming; }

    public static void setZooming(boolean on) {
        if (on && !zooming) zoomScroll = 0;
        zooming = on && PkConfig.get().zoom;
        if (zooming && PkConfig.get().zoomSmoothCamera) MinecraftClient.getInstance().options.smoothCameraEnabled = true;
    }

    public static void onZoomScroll(int dWheel) {
        if (!zooming || !PkConfig.get().zoomScroll || dWheel == 0) return;
        zoomScroll = Math.max(-3, Math.min(12, zoomScroll + (dWheel > 0 ? 1 : -1)));
    }

    /** Target zoom factor (pure). */
    public static float zoomTarget(boolean on, int factor, int scroll) {
        if (!on) return 1f;
        return Math.max(1.2f, Math.min(50f, factor * (float) Math.pow(1.25, scroll)));
    }

    /** FOV after zoom. Called every frame from GameRenderer.getFov. */
    private static long zoomLast;

    public static float applyZoom(float fov) {
        PkConfig c = PkConfig.get();
        float target = zoomTarget(zooming, c.zoomFactor, zoomScroll);
        long now = System.nanoTime();
        float dt = zoomLast == 0 ? 0.016f : Math.min(0.1f, (now - zoomLast) / 1e9f);
        zoomLast = now;
        // time-based (getFov runs several times a frame): ~90 % of the way in 120 ms
        zoomCur = c.zoomSmooth && !c.reduceMotion ? gg.pk.legacy.util.Anim.approach(zoomCur, target, 19f, dt) : target;
        if (Math.abs(zoomCur - target) < 0.01f) zoomCur = target;
        return fov / zoomCur;
    }

    /** Mouse turn scale while zoomed so aiming feels the same. */
    public static float sensitivityScale() { return zoomCur <= 1.01f ? 1f : 1f / zoomCur; }

    // ------------------------------------------------------------------ freelook (server-safe)

    private static boolean freelookOn;
    private static float camYaw, camPitch;
    private static int savedPerspective = -1;

    /** Pure rule: allowed when enabled, and on servers only when the player turned on "Allow on servers". */
    public static boolean freelookAllowed(boolean enabled, boolean multiplayer, boolean allowOnServers) {
        return enabled && (!multiplayer || allowOnServers);
    }

    public static void setFreelook(boolean held) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PkConfig c = PkConfig.get();
        boolean want = held && mc.player != null && mc.currentScreen == null
                && freelookAllowed(c.freelook, !mc.isInSingleplayer(), c.freelookServers);
        if (want && !freelookOn) {
            camYaw = mc.player.yaw;
            camPitch = mc.player.pitch;
            if (c.freelookThirdPerson && mc.options.perspective == 0) { savedPerspective = 0; mc.options.perspective = 1; }
        } else if (!want && freelookOn) {
            if (savedPerspective >= 0) { mc.options.perspective = savedPerspective; savedPerspective = -1; }
        }
        freelookOn = want;
    }

    public static boolean freelook() { return freelookOn; }

    public static void freelookTurn(float dx, float dy) {
        camYaw += dx * 0.15f;
        camPitch = Math.max(-90f, Math.min(90f, camPitch - dy * 0.15f));
    }

    public static float camYaw() { return camYaw; }
    public static float camPitch() { return camPitch; }

    // ------------------------------------------------------------------ fullbright, fps boost

    public static boolean fullbright() { return PkConfig.get().fullbright; }

    private static int[] fpsSaved;   // clouds, particles, fancy, shadows(0/1)

    public static void applyFpsBoost() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options == null) return;
        PkConfig c = PkConfig.get();
        if (c.fpsBoost) {
            if (fpsSaved == null) fpsSaved = new int[]{mc.options.cloudMode, mc.options.particle, mc.options.fancyGraphics ? 1 : 0, mc.options.entityShadows ? 1 : 0};
            if (c.fpsBoostClouds) mc.options.cloudMode = 0;
            if (c.fpsBoostParticles) mc.options.particle = 2;
            if (c.fpsBoostShadows) mc.options.entityShadows = false;
            if (c.fpsBoostFastGraphics && mc.options.fancyGraphics) { mc.options.fancyGraphics = false; mc.worldRenderer.reload(); }
        } else if (fpsSaved != null) {
            mc.options.cloudMode = fpsSaved[0];
            mc.options.particle = fpsSaved[1];
            boolean fancy = fpsSaved[2] == 1;
            mc.options.entityShadows = fpsSaved[3] == 1;
            if (mc.options.fancyGraphics != fancy) { mc.options.fancyGraphics = fancy; mc.worldRenderer.reload(); }
            fpsSaved = null;
        }
    }

    // ------------------------------------------------------------------ toggle sprint / sneak

    private static boolean sprintToggled, sneakToggled;

    public static void onSprintKey() { if (PkConfig.get().toggleSprint) sprintToggled = !sprintToggled; }
    public static void onSneakKey() { if (PkConfig.get().toggleSneak) sneakToggled = !sneakToggled; }

    public static boolean sprintHeld() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return PkConfig.get().toggleSprint && sprintToggled && mc.currentScreen == null;
    }

    public static boolean sneakHeld() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return PkConfig.get().toggleSneak && sneakToggled && mc.currentScreen == null;
    }

    public static String movementStatus() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return null;
        if (sneakHeld()) return "Sneaking (Toggled)";
        if (mc.player.isSneaking()) return "Sneaking";
        if (sprintHeld()) return "Sprinting (Toggled)";
        if (mc.player.isSprinting()) return "Sprinting";
        return null;
    }

    // ------------------------------------------------------------------ combo, reach, speed (read-only displays)

    private static int combo;
    private static long comboAt;
    private static Entity pendingTarget;
    private static long pendingAt;
    private static double lastReach = -1;
    private static long reachAt;
    private static int lastHurt;
    private static double speed;
    private static double lastX, lastZ;
    private static boolean haveLast;

    public static int combo() { return System.currentTimeMillis() - comboAt > 3000 ? 0 : combo; }
    public static double lastReach() { return System.currentTimeMillis() - reachAt > 3000 ? -1 : lastReach; }
    public static double speed() { return speed; }

    /** The player attacked: remember the target and how far it was (display only, nothing is changed). */
    public static void onAttack() {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult r = mc.result;
        if (r == null || r.entity == null || mc.player == null || r.pos == null) return;
        Vec3d eye = mc.player.getCameraPosVec(1f);
        lastReach = eye.distanceTo(r.pos);
        reachAt = System.currentTimeMillis();
        pendingTarget = r.entity;
        pendingAt = reachAt;
    }

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null) { haveLast = false; combo = 0; return; }
        // speed (blocks/second from the last tick)
        if (haveLast) {
            double dx = p.x - lastX, dz = p.z - lastZ;
            speed = speed * 0.6 + Math.sqrt(dx * dx + dz * dz) * 20 * 0.4;
        }
        lastX = p.x; lastZ = p.z; haveLast = true;
        // combo: a hit lands when the target starts its hurt animation soon after our attack
        long now = System.currentTimeMillis();
        if (pendingTarget instanceof LivingEntity && now - pendingAt < 600) {
            LivingEntity t = (LivingEntity) pendingTarget;
            if (t.hurtTime >= 9) { combo = (now - comboAt > 3000) ? 1 : combo + 1; comboAt = now; pendingTarget = null; }
        }
        if (p.hurtTime > lastHurt && p.hurtTime >= 9) combo = 0;
        lastHurt = p.hurtTime;
        deathCheck(mc);
        applyFpsBoost();
        if (!zooming && PkConfig.get().zoomSmoothCamera && zoomCur <= 1.01f && smoothByZoom) {
            mc.options.smoothCameraEnabled = false;
            smoothByZoom = false;
        }
        if (zooming && PkConfig.get().zoomSmoothCamera) smoothByZoom = true;
    }

    private static boolean smoothByZoom;

    // ------------------------------------------------------------------ waypoints

    private static boolean wasDead;

    public static String worldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ServerInfo s = mc.getCurrentServerEntry();
        if (s != null && s.address != null) return s.address.toLowerCase();
        if (mc.isInSingleplayer() && mc.getServer() != null) return "sp:" + mc.getServer().getLevelName();
        return "unknown";
    }

    private static void deathCheck(MinecraftClient mc) {
        boolean dead = mc.player.getHealth() <= 0 || mc.currentScreen instanceof DeathScreen;
        if (dead && !wasDead && PkConfig.get().deathWaypoint && PkConfig.get().waypoints) {
            PkConfig c = PkConfig.get();
            for (int i = c.waypointList.size() - 1; i >= 0; i--) {
                PkConfig.Waypoint w = c.waypointList.get(i);
                if (w.death && worldKey().equals(w.world)) c.waypointList.remove(i);
            }
            ClientPlayerEntity p = mc.player;
            PkConfig.Waypoint w = new PkConfig.Waypoint("Death", (int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z),
                    p.dimension, worldKey(), true);
            w.color = "#FF6B6B";
            c.waypointList.add(w);
            PkConfig.save();
            Toasts.show("Death waypoint saved", w.x + " " + w.y + " " + w.z);
        }
        wasDead = dead;
    }

    public static PkConfig.Waypoint addWaypointHere(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null) return null;
        PkConfig.Waypoint w = new PkConfig.Waypoint(name, (int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z),
                p.dimension, worldKey(), false);
        w.color = Colors.hex(PkLegacy.accent());
        PkConfig.get().waypointList.add(w);
        PkConfig.save();
        return w;
    }

    // ------------------------------------------------------------------ crosshair

    /** Remembered from InGameHud.showCrosshair (vanilla's own rule: not in F3, not as spectator...). */
    public static boolean vanillaShowsCrosshair;

    public static void renderCustomCrosshair(int sw, int sh) {
        PkConfig c = PkConfig.get();
        if (!c.crosshair || !vanillaShowsCrosshair || MinecraftClient.getInstance().options.perspective != 0) return;
        drawCrosshair(c.crosshairStyle, sw / 2f, sh / 2f, 1f);
    }

    /** Draws a crosshair centred on cx, cy (also used by the editor preview at a larger scale). */
    public static void drawCrosshair(PkConfig.Crosshair s, float cx, float cy, float scale) {
        int col = Colors.withAlpha(Colors.parse(s.color, 0xFFFFFFFF), Math.round(s.alpha * 2.55f));
        int outline = Colors.withAlpha(0x000000, Math.round(s.alpha * 2.55f * 0.8f));
        float t = Math.max(1, s.thickness) * scale, g = s.gap * scale, len = Math.max(0, s.size) * scale;
        float h = t / 2f;
        GlStateManager.pushMatrix();
        String shape = s.shape == null ? "cross" : s.shape;
        if ("dot".equals(shape)) {
            if (s.outline) Draw.circle(cx, cy, len / 2f + h + scale, outline);
            Draw.circle(cx, cy, Math.max(1f, len / 2f + h), col);
        } else if ("circle".equals(shape)) {
            if (s.outline) Draw.ring(cx, cy, g + len / 2f, t + 2 * scale, outline);
            Draw.ring(cx, cy, g + len / 2f, t, col);
        } else if ("square".equals(shape)) {
            float r = g + len / 2f;
            if (s.outline) box(cx, cy, r, t + 2 * scale, outline);
            box(cx, cy, r, t, col);
        } else {
            boolean tee = "t".equals(shape);
            if (s.outline) arms(cx, cy, g, len, t, scale, outline, true, tee);
            arms(cx, cy, g, len, t, scale, col, false, tee);
        }
        if (s.centerDot && !"dot".equals(shape)) Draw.rect(cx - h, cy - h, cx + h, cy + h, col);
        GlStateManager.popMatrix();
    }

    private static void box(float cx, float cy, float r, float t, int col) {
        Draw.rect(cx - r, cy - r, cx + r, cy - r + t, col);
        Draw.rect(cx - r, cy + r - t, cx + r, cy + r, col);
        Draw.rect(cx - r, cy - r, cx - r + t, cy + r, col);
        Draw.rect(cx + r - t, cy - r, cx + r, cy + r, col);
    }

    private static void arms(float cx, float cy, float g, float len, float t, float scale, int col, boolean outline, boolean tee) {
        float h = t / 2f, o = outline ? scale : 0;
        Draw.rect(cx - g - len - o, cy - h - o, cx - g + o, cy + h + o, col);   // left
        Draw.rect(cx + g - o, cy - h - o, cx + g + len + o, cy + h + o, col);   // right
        if (!tee) Draw.rect(cx - h - o, cy - g - len - o, cx + h + o, cy - g + o, col); // top
        Draw.rect(cx - h - o, cy + g - o, cx + h + o, cy + g + len + o, col);   // bottom
    }

    // ------------------------------------------------------------------ chat

    /** Called for each chat line from the server. */
    public static void onChatLine(String plain) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PkConfig c = PkConfig.get();
        if (!c.autoGG || mc.isInSingleplayer() || mc.player == null || mc.getNetworkHandler() == null) return;
        String msg = AutoGG.check(plain, c.autoGGText, System.currentTimeMillis());
        if (msg != null) mc.player.sendChatMessage(msg);
    }
}
