package gg.pk.client.screen;

import gg.pk.client.chat.ChatSearch;
import gg.pk.client.mods.ChatCopier;
import gg.pk.client.mods.ChatTweaks;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.Round;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Chat search (Ctrl+F in chat): every stored chat line that has all your words; click a line to copy it. */
public class ChatSearchScreen extends ToolScreen {
    private String query = "";
    private List<String> all = List.of();
    private final List<String> hits = new ArrayList<>();
    private int listScroll;
    private TextFieldWidget field;

    public ChatSearchScreen(Screen parent) { super("Chat search", "Search Chat", parent); }

    @Override
    protected double leftShare() { return 0.66; }

    private void refresh() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        all = mc.inGameHud == null ? List.of() : ((ChatCopier) mc.inGameHud.getChatHud()).pk$allMessages();
        hits.clear();
        for (int i : ChatSearch.filter(all, query)) hits.add(all.get(i));
        listScroll = 0;
    }

    @Override
    protected void build() {
        if (all.isEmpty()) refresh();
        field = new TextFieldWidget(textRenderer, 0, 0, 0, 0, Text.literal("Search"));
        field.setMaxLength(80);
        field.setText(query);
        field.setPlaceholder(Text.literal("Words to find"));
        field.setChangedListener(s -> { query = s; refresh(); });
        add(field, 16);
        label(all.size() + (all.size() == 1 ? " line in chat" : " lines in chat"));
        button("Copy all matches", PkButton.Style.SECONDARY, () -> {
            StringBuilder sb = new StringBuilder();
            for (int i = hits.size() - 1; i >= 0; i--) sb.append(ChatTweaks.forCopy(hits.get(i))).append('\n');
            client.keyboard.setClipboard(sb.toString());
        });
        label("Click a line to copy it. Newest lines are at the top.", true);
    }

    @Override
    protected void init() {
        super.init();
        if (field != null) setInitialFocus(field);
    }

    private static final int ROW = 11;

    @Override
    protected void drawLeft(DrawContext ctx, int mouseX, int mouseY) {
        Round.fill(ctx, lx, ly, lw, lh, 5, PkTheme.panel());
        Round.outline(ctx, lx, ly, lw, lh, 5, PkTheme.border());
        PkDraw.textFit(ctx, textRenderer, hits.size() + (hits.size() == 1 ? " match" : " matches"), lx + 6, ly - 10, lw - 12, PkTheme.muted());
        if (hits.isEmpty()) {
            PkDraw.textFit(ctx, textRenderer, all.isEmpty() ? "Chat is empty." : "No line has all of those words.", lx + 8, ly + 8, lw - 16, PkTheme.muted());
            return;
        }
        int rows = (lh - 8) / ROW;
        for (int r = 0; r < rows && r + listScroll < hits.size(); r++) {
            int y = ly + 4 + r * ROW;
            boolean hot = mouseX >= lx && mouseX < lx + lw && mouseY >= y && mouseY < y + ROW;
            if (hot) ctx.fill(lx + 2, y - 1, lx + lw - 2, y + ROW - 1, 0x22FFFFFF);
            PkDraw.textFit(ctx, textRenderer, hits.get(r + listScroll), lx + 6, y + 1, lw - 12, hot ? 0xFFFFFFFF : 0xFFE0E0E6);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= lx && mx < lx + lw && my >= ly + 4 && my < ly + lh) {
            int r = (int) ((my - ly - 4) / ROW) + listScroll;
            if (r >= 0 && r < hits.size()) {
                String t = ChatTweaks.forCopy(hits.get(r));
                client.keyboard.setClipboard(t);
                if (client.inGameHud != null) client.inGameHud.setOverlayMessage(Text.literal("Copied"), false);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (mx < rx) {
            int rows = (lh - 8) / ROW;
            listScroll = Math.max(0, Math.min(Math.max(0, hits.size() - rows), listScroll - (int) Math.signum(v) * 3));
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }
}
