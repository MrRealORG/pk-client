package gg.pk.client.minimap;

import gg.pk.client.config.PkConfig;
import gg.pk.client.streamer.StreamerText;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.Heightmap;

/**
 * Optional mini-map, OFF by default. Fair by design: it shows only the top surface of chunks your game has
 * already loaded (what you could see from above), north up or turning with you. No cave view, no players, mobs
 * or items, no radar of any kind. Turns itself off for the rest of a server visit when the server sends a
 * known "no mini-map" code (see {@link MinimapGuard}). Off in ReplayMod replays.
 */
public final class Minimap {
    private Minimap() {}

    private static final int SIZE = 128;
    private static final Identifier ID = Identifier.of("pk-client", "minimap");
    private static NativeImageBackedTexture tex;
    private static long ticks;
    private static boolean serverDisabled;
    private static int centerX, centerZ, zoom = 1;
    private static final BlockPos.Mutable POS = new BlockPos.Mutable();

    public static void init() {
        ClientReceiveMessageEvents.GAME.register((Text message, boolean overlay) -> check(message));
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> check(message));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> serverDisabled = false);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> serverDisabled = false);
    }

    private static void check(Text message) {
        if (message == null || serverDisabled) return;
        if (MinimapGuard.isDisableSignal(message.getString())) {
            serverDisabled = true;
            if (PkConfig.get().minimap) {
                MinecraftClient mc = MinecraftClient.getInstance();
                net.minecraft.client.toast.SystemToast.show(mc.getToastManager(), net.minecraft.client.toast.SystemToast.Type.PERIODIC_NOTIFICATION,
                        Text.literal("PK mini-map off"), Text.literal(MinimapGuard.NOTE));
            }
        }
    }

    public static boolean serverDisabled() { return serverDisabled; }

    public static boolean active(MinecraftClient mc) {
        return PkConfig.get().minimap && !serverDisabled && mc.world != null && mc.player != null
                && !gg.pk.client.compat.ReplayCompat.inReplay();
    }

    public static void tick(MinecraftClient mc) {
        if (!active(mc)) return;
        if (tex == null) {
            tex = new NativeImageBackedTexture(SIZE, SIZE, true);
            mc.getTextureManager().registerTexture(ID, tex);
        }
        zoom = PkConfig.get().minimapZoom;
        centerX = mc.player.getBlockX();
        centerZ = mc.player.getBlockZ();
        int[] rows = MinimapMath.rowsForTick(ticks++, SIZE, 4);
        NativeImage img = tex.getImage();
        if (img == null) return;
        ClientWorld w = mc.world;
        for (int py = rows[0]; py < rows[1]; py++) {
            int z = centerZ + (py - SIZE / 2) * zoom;
            int prevH = Integer.MIN_VALUE;
            for (int px = 0; px < SIZE; px++) {
                int x = centerX + (px - SIZE / 2) * zoom;
                int northH = height(w, x, z - zoom);
                int h = height(w, x, z);
                img.setColorArgb(px, py, h == Integer.MIN_VALUE ? 0xFF0E0F12 : 0xFF000000 | colour(w, x, z, h, northH));
                prevH = h;
            }
        }
        tex.upload();
    }

    private static int height(ClientWorld w, int x, int z) {
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return Integer.MIN_VALUE;
        return w.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
    }

    private static int colour(ClientWorld w, int x, int z, int y, int northY) {
        int bottom = w.getBottomY();
        for (int i = 0; i < 4 && y > bottom; i++, y--) {
            POS.set(x, y, z);
            BlockState s = w.getBlockState(POS);
            MapColor mc = s.getMapColor(w, POS);
            if (mc == MapColor.CLEAR) continue;
            if (s.getFluidState().isIn(FluidTags.WATER)) {
                int depth = 0;
                while (depth < 10 && y - depth > bottom && w.getBlockState(POS.set(x, y - depth - 1, z)).getFluidState().isIn(FluidTags.WATER)) depth++;
                return MinimapMath.waterDepth(mc.color, depth);
            }
            return MinimapMath.shade(mc.color, northY == Integer.MIN_VALUE ? 0 : y - northY);
        }
        return 0x0E0F12;
    }

    /** Draws the map in the top-right corner of the HUD. */
    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!active(mc) || tex == null || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
        PkConfig c = PkConfig.get();
        int size = c.minimapSize;
        int x = ctx.getScaledWindowWidth() - size - 6, y = 6;
        Round.fill(ctx, x - 2, y - 2, size + 4, size + 4, 6, Colors.withAlpha(0xFF101116, 0.8f));
        ctx.enableScissor(x, y, x + size, y + size);
        var m = ctx.getMatrices();
        m.push();
        m.translate(x + size / 2f, y + size / 2f, 0);
        float yaw = mc.player.getYaw();
        if (c.minimapRotate) m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180f - yaw));
        // fractional offset so the map glides instead of stepping block by block
        float fx = (float) (mc.player.getX() - Math.floor(mc.player.getX())) / zoom, fz = (float) (mc.player.getZ() - Math.floor(mc.player.getZ())) / zoom;
        float scale = size / (float) SIZE;
        float drawn = SIZE * scale * (c.minimapRotate ? 1.42f : 1f);
        int ds = Math.round(drawn);
        m.translate(-ds / 2f - fx * scale, -ds / 2f - fz * scale, 0);
        int region = c.minimapRotate ? Math.min(SIZE, Math.round(SIZE * 1.42f)) : SIZE;
        int off = (SIZE - region) / 2;
        ctx.drawTexture(RenderLayer::getGuiTextured, ID, 0, 0, off, off, ds, ds, region, region, SIZE, SIZE);
        m.pop();
        // you: a small arrow in the middle (turns with you on a north-up map)
        m.push();
        m.translate(x + size / 2f, y + size / 2f, 0);
        if (!c.minimapRotate) m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(yaw + 180f));
        ctx.fill(-1, -4, 1, 3, 0xFFFFFFFF);
        ctx.fill(-3, -1, -1, 1, 0xFFFFFFFF);
        ctx.fill(1, -1, 3, 1, 0xFFFFFFFF);
        ctx.fill(-1, -4, 1, -2, 0xFF7C83F7);
        m.pop();
        ctx.disableScissor();
        // N marker
        if (!c.minimapRotate) ctx.drawText(mc.textRenderer, "N", x + size / 2 - 2, y + 2, 0xFFF5F5F7, true);
        if (c.minimapCoords) {
            String t = StreamerText.hideCoords() ? "hidden" : MathHelper.floor(mc.player.getX()) + ", " + MathHelper.floor(mc.player.getY()) + ", " + MathHelper.floor(mc.player.getZ());
            int tw = mc.textRenderer.getWidth(t);
            ctx.drawText(mc.textRenderer, t, x + (size - tw) / 2, y + size + 4, 0xFFF5F5F7, true);
        }
    }
}
