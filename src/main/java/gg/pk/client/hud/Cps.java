package gg.pk.client.hud;

import java.util.ArrayDeque;

/** Clicks per second over the last second, left and right. Fed by MouseMixin on the client thread. */
public final class Cps {
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
    private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();

    private Cps() {}

    public static void click(int button) {
        long now = System.currentTimeMillis();
        if (button == 0) LEFT.addLast(now);
        else if (button == 1) RIGHT.addLast(now);
    }

    private static int count(ArrayDeque<Long> q) {
        long cut = System.currentTimeMillis() - 1000;
        while (!q.isEmpty() && q.peekFirst() < cut) q.removeFirst();
        return q.size();
    }

    public static int left() { return count(LEFT); }

    public static int right() { return count(RIGHT); }

    /** Test hook. */
    static void clear() { LEFT.clear(); RIGHT.clear(); }
}
