package gg.pk.client.hud;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** Compact launcher-party HUD: members, speaking/mic state and the last few chat lines. */
public final class PartyOverlay {
    private static final int WIDTH = 152;
    private static final int PAD = 5;
    private static final int HEADER_H = 12;
    private static final int ROW_H = 11;
    private static final int CHAT_FADE_AFTER_MS = 10_000;
    private static final int CHAT_REMOVE_AFTER_MS = 12_000;

    private PartyOverlay() {}

    public static int[] size(TextRenderer tr, boolean preview) {
        BridgeMessages.PartyState state = PkClient.party();
        if (preview && (state == null || !state.inParty())) return new int[]{WIDTH, 51};
        if (state == null || !state.inParty()) return null;

        BridgeMessages.PartyOverlay options = state.overlay();
        boolean showMembers = options.party();
        boolean showChat = options.chat();
        int chatCount = showChat ? visibleChatCount(state.chat(), System.currentTimeMillis()) : 0;
        if (!showMembers && chatCount == 0) return null;

        int height = PAD + HEADER_H + 3;
        if (showMembers) height += Math.max(ROW_H, Math.min(5, state.members().size()) * ROW_H);
        if (chatCount > 0) height += (showMembers ? 3 : 0) + HEADER_H + chatCount * ROW_H;
        return new int[]{WIDTH, height + PAD};
    }

    public static void draw(DrawContext ctx, TextRenderer tr, int width, int height, boolean preview) {
        BridgeMessages.PartyState state = PkClient.party();
        boolean emptyPreview = preview && (state == null || !state.inParty());
        if (emptyPreview) {
            panel(ctx, width, height);
            PkFont.drawBlock(ctx, tr, "PARTY 3/5", PAD + 1, PAD, PkTheme.text());
            PkFont.draw(ctx, tr, "Ayyan is speaking", PAD + 1, 21, PkTheme.accent());
            PkFont.draw(ctx, tr, "Ayyan: join bedwars?", PAD + 1, 34, PkTheme.muted());
            return;
        }
        if (state == null || !state.inParty()) return;

        long now = System.currentTimeMillis();
        BridgeMessages.PartyOverlay options = state.overlay();
        boolean showMembers = options.party();
        boolean showChat = options.chat();
        int chatCount = showChat ? visibleChatCount(state.chat(), now) : 0;
        panel(ctx, width, height);

        String title = showMembers ? "PARTY " + state.size() + "/" + state.max() : "PARTY CHAT";
        PkFont.drawBlock(ctx, tr, title, PAD + 1, PAD, PkTheme.text());
        int y = PAD + HEADER_H;
        ctx.fill(PAD, y, width - PAD, y + 1, PkTheme.border());
        y += 3;

        if (showMembers) {
            List<BridgeMessages.PartyMember> members = state.members();
            if (members.isEmpty()) {
                PkFont.draw(ctx, tr, "Waiting for party members", PAD + 1, y + 1, PkTheme.muted());
                y += ROW_H;
            } else {
                int shown = Math.min(5, members.size());
                for (int i = 0; i < shown; i++) {
                    BridgeMessages.PartyMember member = members.get(i);
                    int color = member.speaking() ? PkTheme.accent() : member.me() ? PkTheme.text() : PkTheme.muted();
                    if (member.speaking()) ctx.fill(PAD, y + 3, PAD + 3, y + 7, PkTheme.accent());
                    String name = member.name() + (member.me() ? " (you)" : "") + (member.host() ? " *" : "");
                    String status = member.speaking() ? "TALK" : member.muted() ? "MUTE" : member.micOff() ? "OFF"
                            : member.deafened() ? "DEAF" : member.screen() ? "SHARE" : "";
                    int statusW = PkFont.width(tr, status);
                    int maxName = width - PAD * 2 - 7 - statusW - (status.isEmpty() ? 0 : 4);
                    PkDraw.textFit(ctx, tr, name, PAD + 7, y + 1, maxName, color);
                    if (!status.isEmpty()) PkFont.draw(ctx, tr, status, width - PAD - statusW, y + 1,
                            member.muted() || member.micOff() ? 0xFFFF6B73 : member.speaking() ? PkTheme.accent() : PkTheme.muted());
                    y += ROW_H;
                }
            }
        }

        if (chatCount > 0) {
            if (showMembers) y += 1;
            PkFont.drawBlock(ctx, tr, "CHAT", PAD + 1, y, PkTheme.muted());
            y += HEADER_H;
            List<BridgeMessages.PartyChat> lines = state.chat();
            int from = Math.max(0, lines.size() - 5);
            for (int i = from; i < lines.size(); i++) {
                BridgeMessages.PartyChat line = lines.get(i);
                long age = line.ts() <= 0 ? 0 : Math.max(0, now - line.ts());
                if (age > CHAT_REMOVE_AFTER_MS) continue;
                float opacity = age <= CHAT_FADE_AFTER_MS ? 1f : Math.max(0f, 1f - (age - CHAT_FADE_AFTER_MS) / 2000f);
                String text = "[PARTY] " + line.name() + ": " + line.body().replace('\n', ' ').replace('\r', ' ');
                PkDraw.textFit(ctx, tr, text, PAD + 1, y + 1, width - PAD * 2 - 2,
                        Colors.withAlpha(PkTheme.muted(), opacity));
                y += ROW_H;
            }
        }
    }

    private static void panel(DrawContext ctx, int width, int height) {
        int fill = Colors.withAlpha(0xFF0B0C0E, PkConfig.get().hudBackground ? 0.88f : 0.48f);
        Round.fill(ctx, 0, 0, width, height, 3, fill);
        Round.outline(ctx, 0, 0, width, height, 3, Colors.withAlpha(PkTheme.border(), 0.9f));
        ctx.fill(0, 4, 2, height - 4, PkTheme.accent());
    }

    private static int visibleChatCount(List<BridgeMessages.PartyChat> lines, long now) {
        int count = 0;
        int from = Math.max(0, lines.size() - 5);
        for (int i = from; i < lines.size(); i++) {
            long ts = lines.get(i).ts();
            if (ts <= 0 || now - ts <= CHAT_REMOVE_AFTER_MS) count++;
        }
        return count;
    }

}
