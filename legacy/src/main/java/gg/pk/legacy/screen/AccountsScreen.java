package gg.pk.legacy.screen;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.bridge.PkBridge;
import gg.pk.legacy.bridge.Protocol;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.gui.screen.Screen;

import java.util.List;

/**
 * Saved PK Launcher accounts. Picking one asks the launcher to make it active; the running game keeps its session
 * (no token is handed over) and the launcher offers to restart the game as that account.
 */
public final class AccountsScreen extends PkScreen {
    public AccountsScreen(Screen parent) { super(parent); }

    @Override
    public void init() {
        super.init();
        PkBridge b = PkLegacy.bridge();
        if (b != null && b.hasFeature("account.list")) b.request("account.list");
    }

    @Override
    protected void draw(int mx, int my, float delta) {
        float pw = Math.min(width - 16, 320), ph = Math.min(height - 16, 220);
        float px = (width - pw) / 2f, py = (height - ph) / 2f;
        Draw.card(px, py, px + pw, py + ph, 8, 0xF512131A, 0x1FFFFFFF);
        PkBridge b = PkLegacy.bridge();
        boolean can = b != null && b.hasFeature("account.switch");
        title("Accounts", can ? "Switching restarts the game from PK Launcher" : "Open PK Launcher to use this.", px + 10, py + 10);
        List<Protocol.Account> list = PkLegacy.accounts();
        float y = py + 36;
        for (Protocol.Account a : list) {
            if (y > py + ph - 44) break;
            boolean hover = in(mx, my, px + 10, y, pw - 20, 20);
            Draw.card(px + 10, y, px + pw - 10, y + 20, 4, hover ? Colors.CARD_HOVER : Colors.CARD,
                    a.active ? Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0x99) : 0x14FFFFFF);
            Draw.text(a.name, px + 16, y + 6, Colors.TEXT);
            String t = a.active ? "Active" : (a.type == null ? "" : a.type);
            Draw.text(t, px + pw - 16 - Draw.width(t), y + 6, a.active ? PkLegacy.accent() : Colors.MUTED);
            y += 23;
        }
        if (list.isEmpty()) Draw.text(can ? "No saved accounts." : "", px + 10, y + 4, Colors.MUTED);
        button("Done", px + pw - 60, py + ph - 24, 50, 16, false);
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        float pw = Math.min(width - 16, 320), ph = Math.min(height - 16, 220);
        float px = (width - pw) / 2f, py = (height - ph) / 2f;
        if (in(mx, my, px + pw - 60, py + ph - 24, 50, 16)) { close(); return; }
        float y = py + 36;
        for (Protocol.Account a : PkLegacy.accounts()) {
            if (y > py + ph - 44) break;
            if (in(mx, my, px + 10, y, pw - 20, 20)) {
                if (!a.active && PkLegacy.bridge() != null) PkLegacy.bridge().switchAccount(a.uuid);
                return;
            }
            y += 23;
        }
    }
}
