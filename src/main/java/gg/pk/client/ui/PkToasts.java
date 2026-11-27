package gg.pk.client.ui;

import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayDeque;

/** Small, plain-word PK notifications for bridge and module events. All calls are made on the client thread. */
public final class PkToasts {
    private static final int MAX_VISIBLE = 3;
    private static final int WIDTH = 184;
    private static final int HEIGHT = 30;
    private static final long LIFETIME_MS = 4_000;
    private static final ArrayDeque<Notice> NOTICES = new ArrayDeque<>();

    private record Notice(String title, String body, long createdAt) {}

    private PkToasts() {}

    public static void show(String title, String body) {
        String safeTitle = fit(title == null || title.isBlank() ? "PK Client" : title, 36);
        String safeBody = fit(body == null || body.isBlank() ? "Done." : body, 160);
        while (NOTICES.size() >= MAX_VISIBLE) NOTICES.removeFirst();
        NOTICES.addLast(new Notice(safeTitle, safeBody, System.currentTimeMillis()));
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        while (!NOTICES.isEmpty() && now - NOTICES.peekFirst().createdAt() >= LIFETIME_MS) NOTICES.removeFirst();
    }

    public static void render(DrawContext ctx) {
        if (NOTICES.isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        long now = System.currentTimeMillis();
        int x = ctx.getScaledWindowWidth() - WIDTH - 7;
        int y = 7;
        int visible = 0;
        for (Notice notice : NOTICES) {
            long age = now - notice.createdAt();
            if (age < 0 || age >= LIFETIME_MS) continue;
            int alpha = age > LIFETIME_MS - 500 ? (int) (255 * (LIFETIME_MS - age) / 500f) : 255;
            int bg = Colors.withAlpha(PkTheme.background(), 0.94f * alpha / 255f);
            int border = Colors.withAlpha(PkTheme.border(), alpha / 255f);
            Round.fill(ctx, x, y, WIDTH, HEIGHT, 4, bg);
            Round.outline(ctx, x, y, WIDTH, HEIGHT, 4, border);
            ctx.fill(x + 1, y + 4, x + 3, y + HEIGHT - 4, Colors.withAlpha(PkTheme.accent(), alpha / 255f));
            PkDraw.textFit(ctx, tr, notice.title(), x + 8, y + 4, WIDTH - 16, Colors.withAlpha(PkTheme.text(), alpha / 255f));
            PkDraw.textFit(ctx, tr, notice.body(), x + 8, y + 16, WIDTH - 16, Colors.withAlpha(PkTheme.muted(), alpha / 255f));
            y += HEIGHT + 4;
            if (++visible >= MAX_VISIBLE) break;
        }
    }

    private static String fit(String value, int max) {
        String clean = value.replace('\n', ' ').replace('\r', ' ').trim();
        if (clean.codePointCount(0, clean.length()) <= max) return clean;
        return clean.substring(0, clean.offsetByCodePoints(0, max - 1)) + '\u2026';
    }
}
