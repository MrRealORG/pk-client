package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.ChatTweaks;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Chat tweaks: settings on the right, a preview of how your chat reads on the left. */
public class ChatTweaksScreen extends ToolScreen {
    public ChatTweaksScreen(Screen parent) { super("Chat", "PK Chat", parent); }

    @Override
    protected double leftShare() { return 0.5; }

    @Override
    protected void build() {
        PkConfig c = PkConfig.get();
        toggle("Timestamps", "[14:32] before each line", () -> c.chatTimestamps, v -> c.chatTimestamps = v);
        if (c.chatTimestamps) toggle("24-hour clock", "Off = 2:32 PM", () -> c.chatHour24, v -> c.chatHour24 = v);
        toggle("Stack repeats", "Repeats show as (x2)", () -> c.chatStack, v -> c.chatStack = v);
        toggle("Highlight your name", "Mentions of you turn yellow", () -> c.chatMention, v -> c.chatMention = v);
        toggle("Right-click to copy", "Right-click a line to copy", () -> c.chatCopy, v -> c.chatCopy = v);
        label("Timestamps use your computer's clock. Copying leaves the timestamp and (x2) out.", true);
    }

    @Override
    protected void drawLeft(DrawContext ctx, int mouseX, int mouseY) {
        PkConfig c = PkConfig.get();
        Round.fill(ctx, lx, ly, lw, lh, 4, 0xFF1C1E22);
        Round.outline(ctx, lx, ly, lw, lh, 4, PkTheme.border());
        PkFont.drawBlock(ctx, textRenderer, "Preview", lx + 8, ly + 8, 0xFFF3F1EE);
        String me = client.player != null ? client.player.getName().getString() : (client.getSession() != null ? client.getSession().getUsername() : "Steve");
        String stamp = c.chatTimestamps ? ChatTweaks.stamp(LocalTime.of(14, 32), c.chatHour24) : "";
        record Line(String stamp, String text, int color) {}
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(stamp, "<Alex> anyone near the village?", 0xFFFFFFFF));
        lines.add(new Line(stamp, "<Sam> " + me + " I'm at spawn", c.chatMention ? 0xFFFFFF55 : 0xFFFFFFFF));
        String spam = "Sam joined the game";
        if (c.chatStack) lines.add(new Line(stamp, spam + ChatTweaks.repeatSuffix(3), 0xFFFFFFFF));
        else for (int i = 0; i < 3; i++) lines.add(new Line(stamp, spam, 0xFFFFFFFF));
        int y = ly + 28;
        int rowH = 11;
        ctx.enableScissor(lx + 4, ly + 22, lx + lw - 4, ly + lh - 4);
        Round.fill(ctx, lx + 6, y - 3, lw - 12, lines.size() * rowH + 6, 3, 0x88000000);
        for (Line l : lines) {
            int x = lx + 10;
            if (!l.stamp.isEmpty()) {
                PkFont.draw(ctx, textRenderer, l.stamp.stripTrailing(), x, y, 0xFFAAAAAA);
                x += PkFont.width(textRenderer, l.stamp);
            }
            String t = l.text;
            String suffix = "";
            int k = t.lastIndexOf(" (x");
            if (k > 0) { suffix = t.substring(k); t = t.substring(0, k); }
            PkFont.draw(ctx, textRenderer, t, x, y, l.color);
            if (!suffix.isEmpty()) PkFont.draw(ctx, textRenderer, suffix, x + PkFont.width(textRenderer, t), y, 0xFFAAAAAA);
            y += rowH;
        }
        ctx.disableScissor();
        PkDraw.textFit(ctx, textRenderer, "Preview only.", lx + 8, ly + lh - 16, lw - 16, PkTheme.muted());
    }
}
