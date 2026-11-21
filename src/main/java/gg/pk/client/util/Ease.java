package gg.pk.client.util;

import gg.pk.client.config.PkConfig;

/** Small animation helpers. Every animation respects Reduce motion. */
public final class Ease {
    private Ease() {}

    public static float outCubic(float t) {
        t = Math.max(0f, Math.min(1f, t));
        float u = 1f - t;
        return 1f - u * u * u;
    }

    /** Progress 0..1 of an animation that started at startMs and lasts durationMs. */
    public static float progress(long startMs, long durationMs) {
        if (PkConfig.get().reduceMotion || durationMs <= 0) return 1f;
        return outCubic((System.currentTimeMillis() - startMs) / (float) durationMs);
    }

    /** Frame-rate independent approach of current toward target (used for hover fades). */
    public static float approach(float current, float target, float deltaMs, float durationMs) {
        if (PkConfig.get().reduceMotion) return target;
        float step = durationMs <= 0 ? 1f : deltaMs / durationMs;
        if (current < target) return Math.min(target, current + step);
        return Math.max(target, current - step);
    }
}
