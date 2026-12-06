package gg.pk.legacy.util;

/** Time-based easing so menus move the same at any FPS. */
public final class Anim {
    private Anim() {}

    public static float clamp01(float t) { return t < 0 ? 0 : t > 1 ? 1 : t; }

    /** Ease-out cubic. */
    public static float easeOut(float t) { t = clamp01(t); float u = 1 - t; return 1 - u * u * u; }

    /** Ease-in-out cubic. */
    public static float easeInOut(float t) {
        t = clamp01(t);
        return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    /** Frame-rate independent approach of {@code cur} to {@code target}; {@code speed} ≈ 1/seconds. */
    public static float approach(float cur, float target, float speed, float dtSeconds) {
        float k = 1f - (float) Math.exp(-speed * dtSeconds);
        float v = cur + (target - cur) * k;
        return Math.abs(target - v) < 0.001f ? target : v;
    }

    /** A 0→1 value that moves towards on/off over {@code ms}. */
    public static final class Fade {
        private float v;
        private long last = -1;
        public float update(boolean on, float ms) {
            long now = System.nanoTime();
            float dt = last < 0 ? 0 : (now - last) / 1_000_000f;
            last = now;
            float step = ms <= 0 ? 1 : dt / ms;
            v = on ? Math.min(1, v + step) : Math.max(0, v - step);
            return v;
        }
        public float value() { return v; }
        public void set(float value) { v = clamp01(value); last = -1; }
    }
}
