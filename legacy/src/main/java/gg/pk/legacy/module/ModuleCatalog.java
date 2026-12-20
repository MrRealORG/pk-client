package gg.pk.legacy.module;

import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.cosmetics.Cosmetics;
import gg.pk.legacy.hud.Hud;
import gg.pk.legacy.module.Modules.Action;
import gg.pk.legacy.module.Modules.Bool;
import gg.pk.legacy.module.Modules.Category;
import gg.pk.legacy.module.Modules.Choice;
import gg.pk.legacy.module.Modules.Int;
import gg.pk.legacy.module.Modules.Module;
import gg.pk.legacy.module.Modules.SetBool;
import gg.pk.legacy.module.Modules.SetInt;
import gg.pk.legacy.module.Modules.SetStr;
import gg.pk.legacy.module.Modules.Setting;
import gg.pk.legacy.module.Modules.Slider;
import gg.pk.legacy.module.Modules.Str;
import gg.pk.legacy.module.Modules.Toggle;
import gg.pk.legacy.screen.Screens;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Every PK module on 1.8.9, in menu order. Module ids are the 1.21 client's ids, so client.settings from PK Launcher
 * toggles the same modules on both versions. Fair features only: no X-ray, auto-totem, autoclicker, reach change or
 * ESP. Java 8 anonymous classes on purpose (no lambdas needed, but kept readable).
 */
public final class ModuleCatalog {
    private ModuleCatalog() {}

    /** Launcher ids are the module ids (same as the 1.21 client). */
    public static String toLauncherId(String id) { return id; }
    public static String fromLauncherId(String id) { return id; }

    private static PkConfig c() { return PkConfig.get(); }

    private static List<Setting> list(Setting... s) { return new ArrayList<Setting>(Arrays.asList(s)); }

    public static void register(Modules r) {
        // ---------------------------------------------------------------- HUD widgets
        for (int i = 0; i < Hud.IDS.length; i++) {
            final String id = Hud.IDS[i];
            String mid = "sprint".equals(id) ? "sprintstatus" : id;
            Category cat = ("reach".equals(id) || "combo".equals(id) || "cps".equals(id) || "keystrokes".equals(id)
                    || "armor".equals(id) || "potions".equals(id)) ? Category.COMBAT : Category.HUD;
            if ("coords".equals(id) || "compass".equals(id)) cat = Category.WORLD;
            r.add(new Module(mid, Hud.NAMES[i], "Show " + Hud.NAMES[i].toLowerCase() + " on your HUD. Drag it in Edit HUD.",
                    cat, Hud.ICONS[i], "hud widget",
                    new Bool() { public boolean get() { return c().widget(id).enabled; } },
                    new SetBool() { public void set(boolean v) { c().widget(id).enabled = v; } },
                    list(new Slider("Size", 50, 200, 5, "%",
                                    new Int() { public int get() { return Math.round(c().widget(id).scale * 100); } },
                                    new SetInt() { public void set(int v) { c().widget(id).scale = v / 100f; } }),
                            new Action("Edit HUD layout", Screens.HUD_EDITOR)), null));
        }
        r.add(new Module("hudstyle", "HUD Style", "Premium cards (soft dark card, hairline edge) or classic text.", Category.HUD, "hud",
                "premium classic opacity look", alwaysOn(), noop(),
                list(new Choice("Style", new String[]{"premium", "classic"}, new String[]{"Premium", "Classic"},
                                new Str() { public String get() { return c().hudStyle; } },
                                new SetStr() { public void set(String v) { c().hudStyle = v; } }),
                        new Slider("Card opacity", 0, 100, 5, "%",
                                new Int() { public int get() { return c().hudOpacity; } },
                                new SetInt() { public void set(int v) { c().hudOpacity = v; } }),
                        new Action("Edit HUD layout", Screens.HUD_EDITOR)), null));

        // ---------------------------------------------------------------- combat visuals (fair)
        r.add(new Module("crosshair", "Crosshair", "Your own crosshair: shape, size, gap, colour, outline.", Category.COMBAT, "crosshair",
                "aim custom dot circle", new Bool() { public boolean get() { return c().crosshair; } },
                new SetBool() { public void set(boolean v) { c().crosshair = v; } },
                list(new Action("Open crosshair editor", Screens.CROSSHAIR)), null));
        r.add(new Module("hitcolor", "Hit Colour", "Change the red flash when an entity is hurt.", Category.COMBAT, "hitcolor",
                "damage tint red", new Bool() { public boolean get() { return c().hitColor; } },
                new SetBool() { public void set(boolean v) { c().hitColor = v; } },
                list(colourChoice("Colour", new Str() { public String get() { return c().hitColorValue; } },
                                new SetStr() { public void set(String v) { c().hitColorValue = v; } }),
                        new Slider("Strength", 10, 80, 5, "%", new Int() { public int get() { return c().hitColorAlpha; } },
                                new SetInt() { public void set(int v) { c().hitColorAlpha = v; } })), null));

        // ---------------------------------------------------------------- visual
        r.add(new Module("zoom", "Zoom", "Hold C to zoom. Scroll while zooming to zoom more.", Category.VISUAL, "zoom",
                "optifine spyglass", new Bool() { public boolean get() { return c().zoom; } },
                new SetBool() { public void set(boolean v) { c().zoom = v; } },
                list(new Slider("Zoom", 2, 10, 1, "x", new Int() { public int get() { return c().zoomFactor; } },
                                new SetInt() { public void set(int v) { c().zoomFactor = v; } }),
                        toggle("Smooth zoom", new Bool() { public boolean get() { return c().zoomSmooth; } },
                                new SetBool() { public void set(boolean v) { c().zoomSmooth = v; } }),
                        toggle("Scroll to zoom", new Bool() { public boolean get() { return c().zoomScroll; } },
                                new SetBool() { public void set(boolean v) { c().zoomScroll = v; } }),
                        toggle("Cinematic camera while zoomed", new Bool() { public boolean get() { return c().zoomSmoothCamera; } },
                                new SetBool() { public void set(boolean v) { c().zoomSmoothCamera = v; } })), null));
        // ---------------------------------------------------------------- client r3
        r.add(new Module("dynamicfps", "Dynamic FPS", "Fewer frames while the game is in the background or minimised.", Category.UTILITY, "fps",
                "performance battery background unfocused minimised", new Bool() { public boolean get() { return c().dynamicFps; } },
                new SetBool() { public void set(boolean v) { c().dynamicFps = v; } },
                list(new Slider("In the background", 5, 120, 5, " FPS", new Int() { public int get() { return c().unfocusedFps; } },
                                new SetInt() { public void set(int v) { c().unfocusedFps = v; } }),
                        new Slider("Minimised", 1, 30, 1, " FPS", new Int() { public int get() { return c().minimizedFps; } },
                                new SetInt() { public void set(int v) { c().minimizedFps = v; } })), null));
        r.add(new Module("durability", "Durability Alert", "A note when a tool or armour piece runs low.", Category.COMBAT, "armor",
                "durability warning break tool armour", new Bool() { public boolean get() { return c().durabilityAlert; } },
                new SetBool() { public void set(boolean v) { c().durabilityAlert = v; } },
                list(new Slider("Warn at", 1, 50, 1, "%", new Int() { public int get() { return c().durabilityAlertAt; } },
                        new SetInt() { public void set(int v) { c().durabilityAlertAt = v; } })), null));
        r.add(new Module("reconnect", "Reconnect", "Reconnect button when a server drops you.", Category.UTILITY, "server",
                "reconnect rejoin disconnect", new Bool() { public boolean get() { return c().reconnectButton; } },
                new SetBool() { public void set(boolean v) { c().reconnectButton = v; } }, list(), null));
        r.add(new Module("freelook", "Freelook", "Hold Left Alt to look around without turning.", Category.VISUAL, "freelook",
                "perspective camera 360", new Bool() { public boolean get() { return c().freelook; } },
                new SetBool() { public void set(boolean v) { c().freelook = v; } },
                list(toggle("Allow on servers", new Bool() { public boolean get() { return c().freelookServers; } },
                                new SetBool() { public void set(boolean v) { c().freelookServers = v; } }),
                        toggle("Switch to third person", new Bool() { public boolean get() { return c().freelookThirdPerson; } },
                                new SetBool() { public void set(boolean v) { c().freelookThirdPerson = v; } })),
                "Off on servers unless you allow it: some servers don't permit freelook."));
        r.add(new Module("fullbright", "Fullbright", "See in the dark without night vision.", Category.VISUAL, "fullbright",
                "gamma brightness light", new Bool() { public boolean get() { return c().fullbright; } },
                new SetBool() { public void set(boolean v) { c().fullbright = v; } }, null, null));
        r.add(new Module("outline", "Block Outline", "Colour and thickness of the block you look at.", Category.VISUAL, "outline",
                "selection box highlight", new Bool() { public boolean get() { return c().blockOutline; } },
                new SetBool() { public void set(boolean v) { c().blockOutline = v; } },
                list(colourChoice("Colour", new Str() { public String get() { return c().outlineColor; } },
                                new SetStr() { public void set(String v) { c().outlineColor = v; } }),
                        new Slider("Thickness", 1, 5, 1, "px", new Int() { public int get() { return c().outlineWidth; } },
                                new SetInt() { public void set(int v) { c().outlineWidth = v; } }),
                        new Slider("Opacity", 10, 100, 5, "%", new Int() { public int get() { return c().outlineAlpha; } },
                                new SetInt() { public void set(int v) { c().outlineAlpha = v; } })), null));
        r.add(new Module("lowfire", "Low Fire", "Moves the burning overlay down so you can see.", Category.VISUAL, "lowfire",
                "fire overlay", new Bool() { public boolean get() { return c().lowFire; } },
                new SetBool() { public void set(boolean v) { c().lowFire = v; } },
                list(new Slider("Lower by", 10, 60, 5, "%", new Int() { public int get() { return c().lowFireAmount; } },
                        new SetInt() { public void set(int v) { c().lowFireAmount = v; } })), null));
        r.add(new Module("menublur", "Menu Blur", "Blurs the world behind PK menus.", Category.VISUAL, "filter",
                "background blur", new Bool() { public boolean get() { return c().menuBlur; } },
                new SetBool() { public void set(boolean v) { c().menuBlur = v; } },
                list(new Slider("Strength", 1, 20, 1, "", new Int() { public int get() { return c().menuBlurStrength; } },
                                new SetInt() { public void set(int v) { c().menuBlurStrength = v; } }),
                        toggle("Blur every menu", new Bool() { public boolean get() { return c().menuBlurEverywhere; } },
                                new SetBool() { public void set(boolean v) { c().menuBlurEverywhere = v; } })), null));
        r.add(new Module("motionblur", "Motion Blur", "Smooth trails when you turn. Off by default.", Category.VISUAL, "motionblur",
                "trail cinematic", new Bool() { public boolean get() { return c().motionBlur; } },
                new SetBool() { public void set(boolean v) { c().motionBlur = v; } },
                list(new Slider("Strength", 10, 90, 5, "%", new Int() { public int get() { return c().motionBlurStrength; } },
                        new SetInt() { public void set(int v) { c().motionBlurStrength = v; } })), null));
        r.add(new Module("colours", "PK Colours", "Accent colour for PK menus and HUD.", Category.VISUAL, "themes",
                "theme accent indigo colour color", alwaysOn(), noop(),
                list(colourChoice("Accent", new Str() { public String get() { return c().accent; } },
                                new SetStr() { public void set(String v) { c().accent = v; } }),
                        toggle("Follow PK Launcher theme", new Bool() { public boolean get() { return c().followLauncherTheme; } },
                                new SetBool() { public void set(boolean v) { c().followLauncherTheme = v; } }),
                        toggle("Reduce motion", new Bool() { public boolean get() { return c().reduceMotion; } },
                                new SetBool() { public void set(boolean v) { c().reduceMotion = v; } }),
                        colourChoice("Cosmetic colour", new Str() { public String get() { return c().cosmeticColor; } },
                                new SetStr() { public void set(String v) { c().cosmeticColor = v; } })), null));
        r.add(new Module("scoreboard", "Scoreboard", "Hide the sidebar, hide the red numbers, or resize it.", Category.VISUAL, "hud",
                "sidebar numbers", new Bool() { public boolean get() { return c().scoreboard; } },
                new SetBool() { public void set(boolean v) { c().scoreboard = v; } },
                list(toggle("Hide scoreboard", new Bool() { public boolean get() { return c().scoreboardHide; } },
                                new SetBool() { public void set(boolean v) { c().scoreboardHide = v; } }),
                        toggle("Show red numbers", new Bool() { public boolean get() { return c().scoreboardNumbers; } },
                                new SetBool() { public void set(boolean v) { c().scoreboardNumbers = v; } }),
                        new Slider("Size", 50, 150, 5, "%", new Int() { public int get() { return c().scoreboardScale; } },
                                new SetInt() { public void set(int v) { c().scoreboardScale = v; } })), null));

        // ---------------------------------------------------------------- world / utility
        r.add(new Module("fpsboost", "FPS Boost", "Turns off clouds, shadows and extra particles. Restores them when off.",
                Category.UTILITY, "particles", "performance speed lag", new Bool() { public boolean get() { return c().fpsBoost; } },
                new SetBool() { public void set(boolean v) { c().fpsBoost = v; } },
                list(toggle("No clouds", new Bool() { public boolean get() { return c().fpsBoostClouds; } },
                                new SetBool() { public void set(boolean v) { c().fpsBoostClouds = v; } }),
                        toggle("No entity shadows", new Bool() { public boolean get() { return c().fpsBoostShadows; } },
                                new SetBool() { public void set(boolean v) { c().fpsBoostShadows = v; } }),
                        toggle("Fewer particles", new Bool() { public boolean get() { return c().fpsBoostParticles; } },
                                new SetBool() { public void set(boolean v) { c().fpsBoostParticles = v; } }),
                        toggle("Fast graphics", new Bool() { public boolean get() { return c().fpsBoostFastGraphics; } },
                                new SetBool() { public void set(boolean v) { c().fpsBoostFastGraphics = v; } })), null));
        r.add(new Module("togglesprint", "Toggle Sprint", "Press your sprint key once to keep sprinting.", Category.UTILITY,
                "togglesprint", "run", new Bool() { public boolean get() { return c().toggleSprint; } },
                new SetBool() { public void set(boolean v) { c().toggleSprint = v; } }, null, null));
        r.add(new Module("togglesneak", "Toggle Sneak", "Press your sneak key once to keep sneaking.", Category.UTILITY,
                "togglesneak", "crouch shift", new Bool() { public boolean get() { return c().toggleSneak; } },
                new SetBool() { public void set(boolean v) { c().toggleSneak = v; } }, null, null));
        r.add(new Module("waypoints", "Waypoints", "Save places and see them in the world with a beam and distance.",
                Category.WORLD, "waypoints", "marker home beacon", new Bool() { public boolean get() { return c().waypoints; } },
                new SetBool() { public void set(boolean v) { c().waypoints = v; } },
                list(new Action("Open waypoints", Screens.WAYPOINTS),
                        toggle("Show beams", new Bool() { public boolean get() { return c().waypointBeams; } },
                                new SetBool() { public void set(boolean v) { c().waypointBeams = v; } })), null));
        r.add(new Module("deathpoint", "Death Waypoint", "Saves a waypoint where you die.", Category.WORLD, "waypoints",
                "death grave", new Bool() { public boolean get() { return c().deathWaypoint; } },
                new SetBool() { public void set(boolean v) { c().deathWaypoint = v; } }, null, null));

        // ---------------------------------------------------------------- social
        r.add(new Module("chat", "Chat Tweaks", "Timestamps, stack repeated lines, clear background.", Category.SOCIAL, "chat",
                "time stack spam", new Bool() { public boolean get() { return c().chatTweaks; } },
                new SetBool() { public void set(boolean v) { c().chatTweaks = v; } },
                list(toggle("Timestamps", new Bool() { public boolean get() { return c().chatTimestamps; } },
                                new SetBool() { public void set(boolean v) { c().chatTimestamps = v; } }),
                        toggle("Stack repeated messages", new Bool() { public boolean get() { return c().chatStack; } },
                                new SetBool() { public void set(boolean v) { c().chatStack = v; } }),
                        toggle("No chat background", new Bool() { public boolean get() { return c().chatNoBackground; } },
                                new SetBool() { public void set(boolean v) { c().chatNoBackground = v; } })), null));
        r.add(new Module("autogg", "Auto GG", "Says gg once when a server game ends (one normal chat line, 15 s cooldown).",
                Category.SOCIAL, "autogg", "good game", new Bool() { public boolean get() { return c().autoGG; } },
                new SetBool() { public void set(boolean v) { c().autoGG = v; } },
                list(new Choice("Message", new String[]{"gg", "GG", "gg wp", "Good game!"},
                        new String[]{"gg", "GG", "gg wp", "Good game!"},
                        new Str() { public String get() { return c().autoGGText; } },
                        new SetStr() { public void set(String v) { c().autoGGText = v; } })), null));
        r.add(new Module("pklauncher", "PK Launcher", "Skins, accounts and theme from PK Launcher.", Category.SOCIAL, "pk",
                "skins account bridge launcher", alwaysOn(), noop(),
                list(new Action("Skins", Screens.SKINS), new Action("Accounts", Screens.ACCOUNTS)), null));

        // ---------------------------------------------------------------- cosmetics (10 original, no capes)
        for (final Cosmetics.Cosmetic cos : Cosmetics.all()) {
            r.add(new Module("cos_" + cos.id, cos.name, cos.about + " (" + cos.slot.label + ")", Category.COSMETICS, cos.icon,
                    "cosmetic " + cos.slot.label.toLowerCase(),
                    new Bool() { public boolean get() { return Cosmetics.worn(c().cosmetics, cos.id); } },
                    new SetBool() { public void set(boolean v) {
                        if (v) Cosmetics.equip(c().cosmetics, cos.id); else Cosmetics.unequip(c().cosmetics, cos.id);
                    } }, list(colourChoice("Colour", new Str() { public String get() { return c().cosmeticColor; } },
                            new SetStr() { public void set(String v) { c().cosmeticColor = v; } })), null));
        }
        r.add(new Module("cosmetics", "Cosmetic Options", "Hide head items under a helmet; show other PK players' cosmetics.",
                Category.COSMETICS, "gear", "helmet others", alwaysOn(), noop(),
                list(toggle("Hide head items under a helmet", new Bool() { public boolean get() { return c().cosmeticsHideWithHelmet; } },
                                new SetBool() { public void set(boolean v) { c().cosmeticsHideWithHelmet = v; } }),
                        toggle("Show other players' cosmetics", new Bool() { public boolean get() { return c().cosmeticsShowOthers; } },
                                new SetBool() { public void set(boolean v) { c().cosmeticsShowOthers = v; } })), null));
    }

    private static Toggle toggle(String label, Bool g, SetBool s) { return new Toggle(label, g, s); }

    private static Bool alwaysOn() { return new Bool() { public boolean get() { return true; } }; }

    private static SetBool noop() { return new SetBool() { public void set(boolean v) { } }; }

    /** PK palette (indigo first). */
    public static final String[] COLOURS = {"#7C83F7", "#5C7CFA", "#22B8CF", "#51CF66", "#FCC419", "#FF922B", "#FF6B6B", "#F06595", "#CC5DE8", "#FFFFFF"};
    public static final String[] COLOUR_NAMES = {"Indigo", "Blue", "Cyan", "Green", "Yellow", "Orange", "Red", "Pink", "Violet", "White"};

    private static Choice colourChoice(String label, Str g, SetStr s) { return new Choice(label, COLOURS, COLOUR_NAMES, g, s); }

    /** Used by PkLegacy to know whether a module counts as always-on (its tile has no switch). */
    public static boolean isSettingsOnly(Module m) {
        return "hudstyle".equals(m.id) || "colours".equals(m.id) || "pklauncher".equals(m.id) || "cosmetics".equals(m.id);
    }

}
