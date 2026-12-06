package gg.pk.client.visual;

import java.util.Arrays;

/** Real frame timings, recorded once per rendered frame. Nothing here is estimated. */
public final class FrameStats {
    private static final int SIZE = 1200;
    private static final long[] frameNanos = new long[SIZE];
    private static int count;
    private static int head;
    private static long last;

    private FrameStats() {}

    private static long frames;

    /** Number of frames finished so far (changes once per frame, at the end of MinecraftClient.render). */
    public static long frameNumber() { return frames; }

    public static void onFrame() {
        frames++;
        long now = System.nanoTime();
        if (last != 0) {
            long dt = now - last;
            if (dt > 0 && dt < 5_000_000_000L) {
                frameNanos[head] = dt;
                head = (head + 1) % SIZE;
                if (count < SIZE) count++;
            }
        }
        last = now;
    }

    public static int samples() { return count; }

    /** Average FPS of the slowest fraction of recorded frames (0.01 = 1% low). -1 when not enough data. */
    public static int lowFps(double fraction) {
        int n = count;
        if (n < 100) return -1;
        long[] copy = new long[n];
        for (int i = 0; i < n; i++) copy[i] = frameNanos[(head - 1 - i + SIZE) % SIZE];
        Arrays.sort(copy);
        int k = Math.max(1, (int) Math.round(n * fraction));
        long sum = 0;
        for (int i = n - k; i < n; i++) sum += copy[i];
        double avg = sum / (double) k;
        return (int) Math.round(1_000_000_000.0 / avg);
    }

    /** Frame time in milliseconds, i frames ago (0 = newest). */
    public static float frameMs(int ago) {
        if (ago >= count) return 0f;
        return frameNanos[(head - 1 - ago + SIZE) % SIZE] / 1_000_000f;
    }
}
