package gg.pk.client.menu;

import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.PkHud;
import gg.pk.client.ui.Pixel;
import gg.pk.client.ui.PixelButton;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.PkIcons;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * "How do you play?" Shown once on the first launch (and from PK Menu, Playstyle): four big pixel cards, PvP,
 * Survival, Builder, Performance. Picking one switches a sensible set of modules and a HUD layout; Skip keeps the
 * defaults. Everything can be changed later in the PK Menu.
 */
public class FirstLaunchScreen extends Screen {
    private final Screen parent;
    private final boolean firstRun;
    private int cardW, cardH, cardsX, cardsY, gap;
    private String applied;
    private long appliedAt;

    public FirstLaunchScreen(Screen parent, boolean firstRun) {
        super(Text.literal("Pick your playstyle"));
        this.parent = parent;
        this.firstRun = firstRun;
    }

    @Override
    protected void init() {
        gap = 8;
        int n = Playstyles.ALL.length;
        cardW = Math.max(70, Math.min(120, (width - 40 - (n - 1) * gap) / n));
        cardH = Math.min(140, Math.max(96, height - 150));
        cardsX = (width - (n * cardW + (n - 1) * gap)) / 2;
        cardsY = Math.max(64, (height - cardH) / 2 + 6);
        String skip = firstRun ? "SKIP" : "BACK";
        int bw = PkFont.blockWidth(textRenderer, skip) + 24;
        addDrawableChild(new PixelButton((width - bw) / 2, cardsY + cardH + 16, bw, 20, skip, false, this::skip));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, client != null && client.world != null ? 0xE6121316 : 0xFF121316);
        // quiet pixel grid
        for (int x = 0; x < width; x += 16) ctx.fill(x, 0, x + 1, height, 0x0AFFFFFF);
        for (int y = 0; y < height; y += 16) ctx.fill(0, y, width, y + 1, 0x0AFFFFFF);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        TextRenderer tr = textRenderer;
        String h = "HOW DO YOU PLAY?";
        int sc = width > 360 ? 2 : 1;
        Pixel.heading(ctx, tr, h, (width - PkFont.blockWidth(tr, h) * sc) / 2, cardsY - 44, sc, Pixel.WHITE);
        String sub = "Pick a starting setup. You can change every module later in the PK Menu (Right Shift).";
        String fit = PkDraw.ellipsize(tr, sub, width - 20);
        PkFont.draw(ctx, tr, fit, (width - PkFont.width(tr, fit)) / 2, cardsY - 22, Pixel.MUTED);
        for (int i = 0; i < Playstyles.ALL.length; i++) {
            Playstyles.Style s = Playstyles.ALL[i];
            int x = cardsX + i * (cardW + gap), y = cardsY;
            boolean hot = mx >= x && my >= y && mx < x + cardW && my < y + cardH;
            boolean chosen = s.id().equals(PkConfig.get().playstyle);
            int lift = hot ? 2 : 0;
            Pixel.shadow(ctx, x, y - lift, cardW, cardH, hot ? 6 : 4);
            Pixel.bevel(ctx, x, y - lift, cardW, cardH, hot ? Pixel.PANEL_HI : Pixel.PANEL, true);
            int accent = Pixel.CATEGORY[1 + (i % 6)];
            Pixel.rect(ctx, x + 2, y - lift, cardW - 4, 3, chosen ? Pixel.accent() : accent);
            Pixel.icon32(ctx, PkIcons.byName(s.icon()), x + (cardW - 32) / 2, y - lift + 14, false);
            String t = s.title().toUpperCase(java.util.Locale.ROOT);
            PkFont.drawBlock(ctx, tr, t, x + (cardW - PkFont.blockWidth(tr, t)) / 2, y - lift + 54, Pixel.WHITE);
            var lines = tr.wrapLines(PkFont.ui(s.about()), cardW - 12);
            int ly = y - lift + 68;
            for (int l = 0; l < lines.size() && ly < y - lift + cardH - 10; l++, ly += 10) {
                int lw = tr.getWidth(lines.get(l));
                ctx.drawText(tr, lines.get(l), x + (cardW - lw) / 2, ly, Pixel.MUTED, false);
            }
            if (chosen) Pixel.chip(ctx, tr, x + (cardW - Pixel.chipWidth(tr, "CHOSEN")) / 2, y - lift + cardH - 16, "CHOSEN", Pixel.accent(), Pixel.WHITE);
        }
        if (applied != null && System.currentTimeMillis() - appliedAt < 2500) {
            String msg = applied + " setup on. Change anything in the PK Menu.";
            int w = PkFont.width(tr, msg) + 16;
            Pixel.panel(ctx, (width - w) / 2, height - 30, w, 18, Pixel.PANEL_HI);
            PkFont.draw(ctx, tr, msg, (width - w) / 2 + 8, height - 25, Pixel.WHITE);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < Playstyles.ALL.length; i++) {
            int x = cardsX + i * (cardW + gap);
            if (mx >= x && my >= cardsY && mx < x + cardW && my < cardsY + cardH) {
                pick(Playstyles.ALL[i]);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void pick(Playstyles.Style s) {
        Playstyles.apply(s.id());
        if (Playstyles.wantsLightVideo(s.id())) lightVideo(MinecraftClient.getInstance());
        PkConfig.save();
        PkHud.markDirty();
        if (client != null) PkButton.playClick(client.getSoundManager());
        applied = s.title();
        appliedAt = System.currentTimeMillis();
        if (firstRun && client != null) client.setScreen(parent);
    }

    /** Performance playstyle: lighter vanilla video settings (only lowers, never raises). */
    static void lightVideo(MinecraftClient mc) {
        var o = mc.options;
        if (o.getViewDistance().getValue() > 8) o.getViewDistance().setValue(8);
        if (o.getSimulationDistance().getValue() > 8) o.getSimulationDistance().setValue(8);
        o.getParticles().setValue(net.minecraft.particle.ParticlesMode.DECREASED);
        o.getCloudRenderMode().setValue(net.minecraft.client.option.CloudRenderMode.OFF);
        o.getEntityShadows().setValue(false);
        o.getBiomeBlendRadius().setValue(0);
        o.write();
    }

    private void skip() {
        PkConfig.get().firstLaunchDone = true;
        PkConfig.save();
        if (client != null) client.setScreen(parent);
    }

    @Override
    public void close() { skip(); }
}
