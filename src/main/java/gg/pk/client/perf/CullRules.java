package gg.pk.client.perf;

/**
 * Entity culling rules, pure Java. Far entities of the chosen kinds are simply not drawn; they still exist,
 * still tick and still collide. Players are never culled (hiding a player could only hurt the person who hides it),
 * and nothing is ever drawn that vanilla would not draw, so this is look-only and safe on any server.
 */
public final class CullRules {
    private CullRules() {}

    public enum Kind { PLAYER, ITEM, ARMOR_STAND, FRAME, MOB, OTHER, NEVER }

    /** 128 on a slider means "never cull this kind". */
    public static final int OFF = 128;

    /**
     * True when an entity of {@code kind} at squared distance {@code distSq} should be skipped.
     * Entities that are riding/ridden by the player or glowing are handled by the caller (pass NEVER).
     */
    public static boolean cull(boolean enabled, Kind kind, double distSq, int items, int stands, int frames, int mobs, int other) {
        if (!enabled || kind == null) return false;
        int max = switch (kind) {
            case PLAYER, NEVER -> OFF;
            case ITEM -> items;
            case ARMOR_STAND -> stands;
            case FRAME -> frames;
            case MOB -> mobs;
            case OTHER -> other;
        };
        if (max >= OFF) return false;
        double m = Math.max(8, max);
        return distSq > m * m;
    }
}
