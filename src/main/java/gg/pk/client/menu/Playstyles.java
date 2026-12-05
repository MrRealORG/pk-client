package gg.pk.client.menu;

import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.HudPresets;

/**
 * First-launch playstyle presets (PvP, Survival, Builder, Performance). Each one is a starting point: it switches
 * a sensible set of PK modules and a HUD layout. The player can change anything afterwards. Pure config changes
 * (unit tested); Performance also asks the game to lower a few video options ({@link #wantsLightVideo}).
 */
public final class Playstyles {
    private Playstyles() {}

    public record Style(String id, String title, String about, String icon) {}

    public static final Style PVP = new Style("pvp", "PvP", "Keystrokes, CPS, combo, crosshair, hit colour, low fire", "reach");
    public static final Style SURVIVAL = new Style("survival", "Survival", "Coordinates, waypoints, death point, clock, item physics", "waypoints");
    public static final Style BUILDER = new Style("builder", "Builder", "Coordinates, fullbright, zoom, freelook, clear water, block outline", "outline");
    public static final Style PERFORMANCE = new Style("performance", "Performance", "Tiny HUD, fewer effects, lighter video settings", "fps");
    public static final Style[] ALL = {PVP, SURVIVAL, BUILDER, PERFORMANCE};

    public static Style byId(String id) {
        for (Style s : ALL) if (s.id().equals(id)) return s;
        return null;
    }

    /** Applies a playstyle to the config (does not save). */
    public static void apply(String id) {
        PkConfig c = PkConfig.get();
        switch (id) {
            case "pvp" -> {
                HudPresets.apply(HudPresets.PVP);
                c.crosshairCustom = true; c.crosshairDynamic = false;
                c.hitColorCustom = true; c.lowFire = true; c.itemPhysics = false; c.fullbright = false;
                c.blockOutlineCustom = true; c.clearWater = false; c.zoom = true;
                c.chatStack = true; c.autoGG = false;
            }
            case "survival" -> {
                HudPresets.apply(HudPresets.SURVIVAL);
                c.waypoints = true; c.deathWaypoint = true; c.waypointBeams = true;
                c.itemPhysics = true; c.crosshairCustom = false; c.lowFire = true;
                c.coordsBiome = true; c.zoom = true; c.chatTimestamps = true;
            }
            case "builder" -> {
                HudPresets.apply(HudPresets.SURVIVAL);
                c.hudKeystrokes = false; c.coordsBiome = true;
                c.fullbright = true; c.zoom = true; c.freelook = true; c.clearWater = true;
                c.blockOutlineCustom = true; c.blockOutlineThick = true; c.waypoints = true; c.itemPhysics = false;
            }
            case "performance" -> {
                HudPresets.apply(HudPresets.MINIMAL);
                c.itemPhysics = false; c.waypointBeams = false; c.worldBackground = false;
                c.colorFilter = "none"; c.fullbright = false; c.keySounds = false;
            }
            default -> { return; }
        }
        c.playstyle = id;
        c.firstLaunchDone = true;
    }

    /** Performance also lowers vanilla video options (render distance, particles, clouds), done by the game side. */
    public static boolean wantsLightVideo(String id) { return "performance".equals(id); }
}
