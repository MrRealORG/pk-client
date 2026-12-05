package gg.pk.client.menu;

import gg.pk.client.link.PkLink;
import gg.pk.client.ui.Pixel;
import gg.pk.client.ui.PixelButton;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.PkIcons;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;

/**
 * PK Party, in game. Shows who is in your party and who is talking (voice runs in PK Launcher). Starting, joining
 * and inviting happen in PK Launcher; this screen says so plainly when the launcher is not connected.
 */
public class PartyScreen extends Screen {
    private final Screen parent;
    private int px, py, pw, ph;

    public PartyScreen(Screen parent) {
        super(Text.literal("PK Party"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(260, width - 24);
        ph = Math.min(220, height - 40);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        addDrawableChild(new PixelButton(px + pw - 78, py + ph - 28, 70, 20, "BACK", false, this::close));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, client != null && client.world != null ? 0xE0121316 : 0xFF121316);
        TextRenderer tr = textRenderer;
        Pixel.panel(ctx, px, py, pw, ph, Pixel.PANEL);
        Pixel.rect(ctx, px + 2, py, pw - 4, 2, Pixel.accent());
        Pixel.icon32(ctx, PkIcons.PARTY, px + 10, py + 10, false);
        Pixel.heading(ctx, tr, "PK PARTY", px + 50, py + 14, 2, Pixel.WHITE);
        boolean on = PkLink.connected();
        String chip = on ? "PK CONNECTED" : "OFFLINE";
        Pixel.chip(ctx, tr, px + 50, py + 32, chip, on ? 0xFF1E5A36 : Pixel.PANEL_HI, Pixel.WHITE);
        Pixel.rule(ctx, px + 10, py + 52, pw - 20, 0xFF3A3C44);
        List<PkLink.PartyMember> members = PkLink.party();
        int y = py + 60;
        if (!on) {
            PkFont.draw(ctx, tr, "Open PK Launcher to start or join a PK Party.", px + 12, y, Pixel.MUTED);
            PkFont.draw(ctx, tr, "Voice and party chat run in the launcher.", px + 12, y + 12, Pixel.MUTED);
        } else if (members.isEmpty()) {
            PkFont.draw(ctx, tr, "You're not in a party yet.", px + 12, y, Pixel.WHITE);
            PkFont.draw(ctx, tr, "Start one or invite friends in PK Launcher.", px + 12, y + 12, Pixel.MUTED);
        } else {
            for (int i = 0; i < members.size() && y < py + ph - 40; i++, y += 20) {
                PkLink.PartyMember m = members.get(i);
                Pixel.bevel(ctx, px + 10, y, pw - 20, 18, m.speaking() ? Pixel.PANEL_HI : 0xFF202127, true);
                Pixel.rect(ctx, px + 16, y + 6, 6, 6, m.speaking() ? Pixel.accent() : Pixel.MUTED);
                PkFont.draw(ctx, tr, m.name(), px + 28, y + 5, Pixel.WHITE);
                int rx = px + pw - 16;
                if (m.host()) rx -= Pixel.chip(ctx, tr, rx - Pixel.chipWidth(tr, "HOST"), y + 3, "HOST", Pixel.GOLD, 0xFF121316) + 4;
                if (m.muted()) Pixel.chip(ctx, tr, rx - Pixel.chipWidth(tr, "MUTED"), y + 3, "MUTED", Pixel.PANEL_HI, Pixel.MUTED);
            }
        }
    }

    @Override
    public void close() { if (client != null) client.setScreen(parent); }
}
