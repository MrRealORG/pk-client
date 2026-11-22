package gg.pk.client.screen;

import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkFont;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** The Blockletter tab row at the top of the PK Menu windows (Mods, Themes, Skins, Store, Settings). */
public final class MenuTabs {
    public static final String[] TABS = {"Mods", "Themes", "Skins", "Store", "Settings"};

    private MenuTabs() {}

    /** Width all tabs need. */
    public static int width(TextRenderer tr) {
        int w = 0;
        for (String t : TABS) w += PkFont.blockWidth(tr, t) + 14;
        return w;
    }

    /**
     * Builds the tab widgets for a window. {@code root} is the screen the PK Menu was opened from, so switching
     * tabs never stacks screens: closing any tab goes back there.
     */
    public static List<Tab> build(TextRenderer tr, Screen current, Screen root, int wx, int wy, int ww, String selected) {
        List<Tab> out = new ArrayList<>();
        int tx = wx + (ww - width(tr)) / 2;
        if (tx < wx + 92) tx = wx + 92;
        for (String t : TABS) {
            int w = PkFont.blockWidth(tr, t) + 14;
            out.add(new Tab(tx, wy + 4, w, 20, t, t.equals(selected), () -> open(t, current, root)));
            tx += w;
        }
        return out;
    }

    public static int end(List<Tab> tabs) {
        return tabs.isEmpty() ? 0 : tabs.get(tabs.size() - 1).getX() + tabs.get(tabs.size() - 1).getWidth();
    }

    static void open(String tab, Screen current, Screen root) {
        MinecraftClient mc = MinecraftClient.getInstance();
        switch (tab) {
            case "Mods" -> mc.setScreen(new PkModsScreen(root));
            case "Themes" -> mc.setScreen(new ThemeStoreScreen(root));
            case "Skins" -> mc.setScreen(new PkMenuScreen(current, PkMenuScreen.Page.SKINS));
            case "Store" -> mc.setScreen(new PkMenuScreen(current, PkMenuScreen.Page.PACKS));
            case "Settings" -> mc.setScreen(new PkMenuScreen(current, PkMenuScreen.Page.HOME));
            default -> { }
        }
    }

    public static final class Tab extends PressableWidget {
        private final boolean selected;
        private final Runnable action;

        Tab(int x, int y, int w, int h, String label, boolean selected, Runnable action) {
            super(x, y, w, h, Text.literal(label));
            this.selected = selected;
            this.action = action;
        }

        @Override
        public void onPress() { if (!selected) action.run(); }

        @Override
        public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

        @Override
        protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            String l = getMessage().getString();
            int c = selected ? 0xFFF3F1EE : (isHovered() || isFocused() ? 0xFFD6D7DA : PkTheme.muted());
            int lw = PkFont.blockWidth(tr, l);
            PkFont.drawBlock(ctx, tr, l, getX() + (getWidth() - lw) / 2, getY() + 7, c);
            if (selected) ctx.fill(getX() + 5, getY() + getHeight() + 1, getX() + getWidth() - 5, getY() + getHeight() + 3, PkTheme.accent());
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
    }
}
