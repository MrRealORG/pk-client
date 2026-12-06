package gg.pk.legacy.hud;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Anim;
import gg.pk.legacy.util.Colors;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Small PK notifications (top right): launcher messages, skin applied, account switch, waypoint saved. */
public final class Toasts {
    private Toasts() {}

    private static final class Toast {
        final String title, body;
        final long born = System.currentTimeMillis();
        Toast(String title, String body) { this.title = title; this.body = body; }
    }

    private static final List<Toast> LIST = new ArrayList<Toast>();
    private static final long LIFE = 4500;

    public static void show(String title, String body) {
        synchronized (LIST) {
            LIST.add(new Toast(title, body == null ? "" : body));
            while (LIST.size() > 4) LIST.remove(0);
        }
    }

    public static void render(int sw, int sh) {
        long now = System.currentTimeMillis();
        int y = 6;
        synchronized (LIST) {
            for (Iterator<Toast> it = LIST.iterator(); it.hasNext(); ) {
                Toast t = it.next();
                long age = now - t.born;
                if (age > LIFE) { it.remove(); continue; }
                float in = Anim.easeOut(age / 220f), out = Anim.easeOut((LIFE - age) / 220f);
                float a = Math.min(in, out);
                int w = Math.max(Draw.width(t.title), Draw.width(t.body)) + 22;
                float x = sw - (w + 6) * a;
                Draw.card(x, y, x + w, y + 26, 4, Colors.alpha(0xEE15161C, a), Colors.alpha(0x33FFFFFF, a));
                Draw.rect(x + 5, y + 6, x + 7, y + 20, Colors.alpha(PkLegacy.accent(), a));
                Draw.text(t.title, x + 12, y + 4, Colors.alpha(Colors.TEXT, a));
                Draw.text(t.body, x + 12, y + 14, Colors.alpha(0xFF9A9DAB, a));
                y += 30;
            }
        }
    }
}
