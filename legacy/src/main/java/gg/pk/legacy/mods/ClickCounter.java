package gg.pk.legacy.mods;

import java.util.ArrayDeque;
import java.util.Deque;

/** Clicks per second over the last second (left and right counted apart). Pure, unit-tested. */
public final class ClickCounter {
    private final Deque<Long> clicks = new ArrayDeque<Long>();

    public void click(long nowMs) { clicks.addLast(nowMs); trim(nowMs); }

    public int cps(long nowMs) { trim(nowMs); return clicks.size(); }

    private void trim(long now) { while (!clicks.isEmpty() && now - clicks.peekFirst() >= 1000) clicks.removeFirst(); }

    public static final ClickCounter LEFT = new ClickCounter();
    public static final ClickCounter RIGHT = new ClickCounter();
}
