package gg.pk.client.hud;

import java.util.List;

/**
 * Pure snapping maths for the HUD editor (unit tested). A dragged box snaps, per axis, to the nearest of: screen
 * edges (with the HUD margin), the screen centre line, and the edges/centres of other boxes, when that target is
 * within {@code threshold} GUI px. If nothing is that close and the grid is on, the position rounds to the grid.
 * The result is always kept fully on screen.
 */
public final class HudSnap {
    private HudSnap() {}

    /** Snapped position plus the guide line drawn while snapping (NaN = no guide on that axis). */
    public record Result(float x, float y, float guideX, float guideY) {}

    /** A box as {x, y, w, h}. */
    public static float[] box(float x, float y, float w, float h) { return new float[]{x, y, w, h}; }

    public static Result snap(float x, float y, float w, float h, int screenW, int screenH, List<float[]> others,
                              int grid, float threshold, int margin, int gap) {
        float[] sx = axis(x, w, screenW, others, true, threshold, margin, gap);
        float[] sy = axis(y, h, screenH, others, false, threshold, margin, gap);
        float nx = sx[0], ny = sy[0];
        if (Float.isNaN(sx[1]) && grid > 1) nx = Math.round(x / grid) * (float) grid;
        if (Float.isNaN(sy[1]) && grid > 1) ny = Math.round(y / grid) * (float) grid;
        nx = clamp(nx, 0, Math.max(0, screenW - w));
        ny = clamp(ny, 0, Math.max(0, screenH - h));
        return new Result(nx, ny, sx[1], sy[1]);
    }

    /** {position, guide or NaN} for one axis. */
    static float[] axis(float pos, float size, int screen, List<float[]> others, boolean xAxis, float threshold, int margin, int gap) {
        float best = pos, guide = Float.NaN, dist = threshold + 0.001f;
        // screen edges and centre
        float[][] fixed = {
                {margin, margin},
                {screen - margin - size, screen - margin},
                {(screen - size) / 2f, screen / 2f},
        };
        for (float[] t : fixed) {
            float d = Math.abs(t[0] - pos);
            if (d < dist) { dist = d; best = t[0]; guide = t[1]; }
        }
        if (others != null) {
            for (float[] o : others) {
                float a = xAxis ? o[0] : o[1];
                float len = xAxis ? o[2] : o[3];
                float b = a + len, mid = a + len / 2f;
                float[][] t = {
                        {a, a},                    // same start
                        {b - size, b},             // same end
                        {b + gap, b},              // right after
                        {a - size - gap, a},       // right before
                        {mid - size / 2f, mid},    // centres line up
                };
                for (float[] c : t) {
                    float d = Math.abs(c[0] - pos);
                    if (d < dist) { dist = d; best = c[0]; guide = c[1]; }
                }
            }
        }
        return new float[]{best, guide};
    }

    /** Scale step used by the wheel and the corner handle: 10 % steps inside [min, max]. */
    public static float stepScale(float current, int direction, float min, float max) {
        float s = Math.round(current * 10f) / 10f + (direction > 0 ? 0.1f : direction < 0 ? -0.1f : 0f);
        return clamp(Math.round(s * 10f) / 10f, min, max);
    }

    static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
}
