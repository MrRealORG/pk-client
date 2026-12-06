package gg.pk.client.menu;

import gg.pk.client.config.ColorFilter;
import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.PkHud;
import gg.pk.client.menu.ModuleRegistry.Category;
import gg.pk.client.menu.ModuleRegistry.Choice;
import gg.pk.client.menu.ModuleRegistry.Module;
import gg.pk.client.menu.ModuleRegistry.Setting;
import gg.pk.client.menu.ModuleRegistry.Slider;
import gg.pk.client.menu.ModuleRegistry.Toggle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The real PK modules on the menu grid. Every switch changes a real setting in config/pk-client.json (existing
 * PK Client features are reused: HUD items, crosshair, waypoints, chat tweaks, zoom, freelook, fullbright...).
 * Client-side only; nothing here reads or sends anything a vanilla client couldn't. Freelook is off on servers
 * unless the player allows it.
 */
public final class PkModules {
    private static ModuleRegistry registry;

    private PkModules() {}

    public static ModuleRegistry registry() {
        if (registry == null) registry = build();
        return registry;
    }

    /** Every change: save (which also fires the settings-sync hook) and re-place the HUD. */
    static void changed() {
        PkConfig.save();
        PkHud.markDirty();
    }

    /** Slider moves: re-place the HUD now, write the file once the drag settles. */
    static void changedSoon() {
        PkConfig.saveSoon();
        PkHud.markDirty();
    }

    private static PkConfig c() { return PkConfig.get(); }

    private static Toggle tog(String label, BooleanSupplier g, Consumer<Boolean> s) {
        return new Toggle(label, g, v -> { s.accept(v); changed(); });
    }

    private static Slider sl(String label, int min, int max, int step, String unit, java.util.function.IntSupplier g, java.util.function.IntConsumer s) {
        return new Slider(label, min, max, step, unit, g, v -> { s.accept(v); changedSoon(); });
    }

    private static final List<String> COLOUR_IDS = List.of("#F2333F", "#FFFFFF", "#F5C02E", "#2FA35A", "#35C3F3", "#FF8A2A", "#FF5FA2", "#121316");
    private static final List<String> COLOUR_NAMES = List.of("PK red", "White", "Gold", "Green", "Sky", "Orange", "Pink", "Black");

    private static Choice colour(String label, java.util.function.Supplier<String> g, Consumer<String> s) {
        return new Choice(label, COLOUR_IDS, COLOUR_NAMES, () -> g.get().toUpperCase(java.util.Locale.ROOT), v -> { s.accept(v); changed(); });
    }

    private static Choice choice(String label, List<String> ids, List<String> labels, java.util.function.Supplier<String> g, Consumer<String> s) {
        return new Choice(label, ids, labels, g, v -> { s.accept(v); changed(); });
    }

    /** Opens a screen with the current screen as its parent. */
    private static Runnable open(Function<Screen, Screen> make) {
        return () -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            mc.setScreen(make.apply(mc.currentScreen));
        };
    }

    private static final Runnable HUD_EDITOR = open(gg.pk.client.screen.HudEditorScreen::new);

    private static Module m(String id, String name, String about, Category cat, String icon, String keywords,
                            BooleanSupplier g, Consumer<Boolean> s, List<Setting> settings, Runnable editor, String serverNote) {
        return new Module(id, name, about, cat, icon, keywords, g, v -> { s.accept(v); changed(); }, settings, editor, serverNote);
    }

    private static List<Setting> hudBox() {
        return List.of(tog("Box behind text", () -> c().hudBackground, v -> c().hudBackground = v),
                sl("HUD size", 50, 150, 10, "%", () -> c().hudScale, v -> c().hudScale = v));
    }

    static ModuleRegistry build() {
        ModuleRegistry r = new ModuleRegistry();
        MinecraftClient mc = MinecraftClient.getInstance();

        // ---- HUD
        r.add(m("fps", "FPS", "Frames per second", Category.HUD, "fps", "frames performance counter",
                () -> c().hudFps, v -> c().hudFps = v, hudBox(), HUD_EDITOR, null));
        r.add(m("cps", "CPS", "Clicks per second, left and right", Category.HUD, "cps", "clicks mouse",
                () -> c().hudCps, v -> c().hudCps = v, hudBox(), HUD_EDITOR, null));
        r.add(m("keystrokes", "Keystrokes", "W A S D, mouse buttons and jump", Category.HUD, "keystrokes", "keys wasd",
                () -> c().hudKeystrokes, v -> c().hudKeystrokes = v, hudBox(), HUD_EDITOR, null));
        r.add(m("armor", "Armour", "Armour and held item durability", Category.HUD, "armor", "armor durability",
                () -> c().hudArmor, v -> c().hudArmor = v, hudBox(), HUD_EDITOR, null));
        r.add(m("potions", "Potions", "Effects with time left", Category.HUD, "potions", "effects status",
                () -> c().hudPotions, v -> c().hudPotions = v, hudBox(), HUD_EDITOR, null));
        r.add(m("coords", "Coordinates", "X Y Z, facing and biome", Category.HUD, "coords", "position xyz biome direction",
                () -> c().hudCoords, v -> c().hudCoords = v,
                List.of(tog("Show biome", () -> c().coordsBiome, v -> c().coordsBiome = v),
                        tog("Box behind text", () -> c().hudBackground, v -> c().hudBackground = v)), HUD_EDITOR, null));
        r.add(m("compass", "Direction Bar", "Compass strip with degrees", Category.HUD, "compass", "heading north",
                () -> c().hudCompass, v -> c().hudCompass = v, hudBox(), HUD_EDITOR, null));
        r.add(m("ping", "Ping", "Your ping on servers", Category.HUD, "ping", "latency ms",
                () -> c().hudPing, v -> c().hudPing = v, hudBox(), HUD_EDITOR, null));
        r.add(m("clock", "Clock", "Your computer's time", Category.HUD, "clock", "time",
                () -> c().hudClock, v -> c().hudClock = v, hudBox(), HUD_EDITOR, null));
        r.add(m("speed", "Speed", "Blocks per second", Category.HUD, "speed", "velocity",
                () -> c().hudSpeed, v -> c().hudSpeed = v, hudBox(), HUD_EDITOR, null));
        r.add(m("memory", "Memory", "How much memory the game uses", Category.HUD, "memory", "ram",
                () -> c().hudMemory, v -> c().hudMemory = v, hudBox(), HUD_EDITOR, null));
        r.add(m("server", "Server Address", "The server you're on", Category.HUD, "server", "ip",
                () -> c().hudServer, v -> c().hudServer = v, hudBox(), HUD_EDITOR, null));
        r.add(m("items", "Item Counter", "Arrows and totems", Category.HUD, "items", "arrows totem",
                () -> c().hudItems, v -> c().hudItems = v, hudBox(), HUD_EDITOR, null));

        // ---- Combat (looks and readouts only)
        r.add(m("crosshair", "Crosshair", "Shape, size, colour, gap, dynamic", Category.COMBAT, "crosshair", "aim reticle",
                () -> c().crosshairCustom, v -> c().crosshairCustom = v,
                List.of(choice("Shape", styleIds(), styleNames(), () -> c().crosshairStyle, v -> c().crosshairStyle = v),
                        sl("Size", 1, 20, 1, "px", () -> c().crosshairSize, v -> c().crosshairSize = v),
                        sl("Gap", 0, 12, 1, "px", () -> c().crosshairGap, v -> c().crosshairGap = v),
                        sl("Thickness", 1, 6, 1, "px", () -> c().crosshairThickness, v -> c().crosshairThickness = v),
                        colour("Colour", () -> c().crosshairColor, v -> c().crosshairColor = v),
                        tog("Dynamic (opens while moving)", () -> c().crosshairDynamic, v -> c().crosshairDynamic = v),
                        tog("Outline", () -> c().crosshairOutline, v -> c().crosshairOutline = v),
                        tog("Centre dot", () -> c().crosshairDot, v -> c().crosshairDot = v)),
                open(gg.pk.client.screen.CrosshairScreen::new), null));
        r.add(m("hitcolor", "Hit Colour", "Tint mobs and players when they get hit", Category.COMBAT, "hitcolor", "damage tint red",
                () -> c().hitColorCustom, v -> c().hitColorCustom = v,
                List.of(colour("Colour", () -> c().hitColor, v -> c().hitColor = v),
                        sl("Strength", 0, 90, 5, "%", () -> c().hitOpacity, v -> c().hitOpacity = v)), null, null));
        r.add(m("reach", "Reach Display", "Distance of your last hit", Category.COMBAT, "reach", "distance hit",
                () -> c().hudReach, v -> c().hudReach = v, hudBox(), HUD_EDITOR, null));
        r.add(m("combo", "Combo Counter", "Hits in a row", Category.COMBAT, "combo", "hits streak",
                () -> c().hudCombo, v -> c().hudCombo = v, hudBox(), HUD_EDITOR, null));
        // Totems: readouts only. No auto-totem, no item moving: you still swap your own totems.
        r.add(m("totempops", "Totem Pop Counter", "Counts totems players pop", Category.COMBAT, "totempop", "totem pop counter nametag",
                () -> c().totemPops, v -> c().totemPops = v,
                List.of(tog("On nametags", () -> c().totemPopNametags, v -> c().totemPopNametags = v),
                        tog("Message in chat", () -> c().totemPopChat, v -> c().totemPopChat = v),
                        tog("HUD list", () -> c().hudTotemPops, v -> c().hudTotemPops = v),
                        tog("Box behind text", () -> c().hudBackground, v -> c().hudBackground = v)), HUD_EDITOR,
                "Only shows pops the server already shows everyone"));
        r.add(m("totems", "Totem Count", "How many totems you carry", Category.COMBAT, "totem", "totem count hud",
                () -> c().hudTotems, v -> c().hudTotems = v, hudBox(), HUD_EDITOR, null));
        r.add(m("lowtotem", "Low Totem Warning", "Red banner when totems run low", Category.COMBAT, "lowtotem", "totem warning alert low",
                () -> c().lowTotemWarning, v -> c().lowTotemWarning = v,
                List.of(sl("Warn at", 0, 5, 1, "", () -> c().lowTotemAt, v -> c().lowTotemAt = v),
                        tog("Sound", () -> c().lowTotemSound, v -> c().lowTotemSound = v),
                        tog("Offhand empty reminder", () -> c().offhandReminder, v -> c().offhandReminder = v)), null,
                "A reminder only: you swap totems yourself"));

        // ---- Visual
        r.add(m("motionblur", "Motion Blur", "Smooth trails when you turn", Category.VISUAL, "motionblur", "blur smooth trail cinematic",
                () -> c().motionBlur, v -> { c().motionBlur = v; gg.pk.client.visual.MotionBlur.resetFailure(); },
                List.of(sl("Strength", 10, 90, 5, "%", () -> c().motionBlurStrength, v -> c().motionBlurStrength = v)), null,
                "Off while Reduce motion is on"));
        r.add(m("particles", "Particle Limit", "Skip far-away particles for more FPS", Category.VISUAL, "particles", "performance fps particles cull",
                () -> c().particleLimit, v -> c().particleLimit = v,
                List.of(sl("Distance", 4, 64, 4, " blocks", () -> c().particleDistance, v -> c().particleDistance = v)), null, null));
        r.add(m("colours", "PK Colours", "Accent colour, presets, Dark or Light", Category.VISUAL, "themes", "color colour accent theme light dark picker preset",
                () -> !c().customAccent.isEmpty() || c().lightMode, v -> {
                    if (!v) { c().customAccent = ""; c().accentPreset = ""; c().lightMode = false; }
                    else if (c().customAccent.isEmpty()) c().customAccent = "#F2333F";
                    gg.pk.client.ui.Pixel.applyMode(c().lightMode);
                },
                List.of(choice("Mode", List.of("dark", "light"), List.of("Dark", "Light"),
                                () -> c().lightMode ? "light" : "dark",
                                v -> { c().lightMode = "light".equals(v); gg.pk.client.ui.Pixel.applyMode(c().lightMode); }),
                        tog("HUD follows Light mode", () -> c().lightHud, v -> c().lightHud = v),
                        choice("Accent preset", presetIds(), presetNames(), () -> c().accentPreset.isEmpty() ? "custom" : c().accentPreset, v -> {
                            if ("custom".equals(v)) c().accentPreset = "";
                            for (var p : gg.pk.client.screen.ColorPickerScreen.PRESETS) if (p.id().equals(v)) {
                                c().customAccent = gg.pk.client.util.Colors.toHex(p.accent()); c().accentPreset = p.id();
                            }
                        })),
                open(gg.pk.client.screen.ColorPickerScreen::new), null));
        r.add(m("inventory", "Smooth Inventory", "Inventories pop open and close smoothly", Category.VISUAL, "items", "inventory chest animation tint colour",
                () -> c().inventoryAnim || c().inventoryTint, v -> { c().inventoryAnim = v; if (!v) c().inventoryTint = false; },
                List.of(tog("Open / close animation", () -> c().inventoryAnim, v -> c().inventoryAnim = v),
                        tog("Colour tint", () -> c().inventoryTint, v -> c().inventoryTint = v),
                        sl("Tint strength", 5, 60, 5, "%", () -> c().inventoryTintStrength, v -> c().inventoryTintStrength = v),
                        colour("Tint colour", () -> c().inventoryColor.isEmpty() ? "#F2333F" : c().inventoryColor, v -> c().inventoryColor = v)),
                open(gg.pk.client.screen.ColorPickerScreen::new), "Animation is off while Reduce motion is on"));
        r.add(m("fullbright", "Fullbright", "See in the dark", Category.VISUAL, "fullbright", "gamma brightness night",
                () -> c().fullbright, v -> c().fullbright = v, List.of(), null, null));
        r.add(m("outline", "Block Outline", "Colour of the block you look at", Category.VISUAL, "outline", "selection highlight",
                () -> c().blockOutlineCustom, v -> c().blockOutlineCustom = v,
                List.of(colour("Colour", () -> c().blockOutlineColor, v -> c().blockOutlineColor = v),
                        sl("Opacity", 10, 100, 10, "%", () -> c().blockOutlineOpacity, v -> c().blockOutlineOpacity = v),
                        tog("Thick lines", () -> c().blockOutlineThick, v -> c().blockOutlineThick = v)), null, null));
        r.add(m("lowfire", "Low Fire", "Fire on screen sits lower", Category.VISUAL, "lowfire", "burning overlay",
                () -> c().lowFire, v -> c().lowFire = v,
                List.of(sl("How low", 0, 80, 10, "%", () -> c().lowFireAmount, v -> c().lowFireAmount = v)), null, null));
        r.add(m("clearwater", "Clear Water", "See further under water", Category.VISUAL, "clearwater", "fog underwater",
                () -> c().clearWater, v -> c().clearWater = v, List.of(), null, null));
        r.add(m("itemphysics", "Item Physics", "Dropped items lie flat and stop spinning", Category.VISUAL, "itemphysics", "drops ground",
                () -> c().itemPhysics, v -> c().itemPhysics = v, List.of(), null, null));
        r.add(m("filter", "Colour Filter", "Tint the world, not the HUD", Category.VISUAL, "filter", "color grade",
                () -> !"none".equals(c().colorFilter), v -> {
                    PkConfig cfg = c();
                    if (v) cfg.colorFilter = cfg.lastColorFilter == null || cfg.lastColorFilter.equals("none") ? "warm" : cfg.lastColorFilter;
                    else { cfg.lastColorFilter = cfg.colorFilter; cfg.colorFilter = "none"; }
                    gg.pk.client.visual.ColorFilterRenderer.resetFailure();
                }, List.of(choice("Filter", filterIds(), filterNames(), () -> c().colorFilter, v -> {
                    c().colorFilter = v;
                    gg.pk.client.visual.ColorFilterRenderer.resetFailure();
                })), null, null));

        // ---- World
        r.add(m("waypoints", "Waypoints", "Beams and markers for your places", Category.WORLD, "waypoints", "markers beacon home",
                () -> c().waypoints, v -> c().waypoints = v,
                List.of(tog("Beams", () -> c().waypointBeams, v -> c().waypointBeams = v),
                        tog("Labels", () -> c().waypointLabels, v -> c().waypointLabels = v)),
                open(gg.pk.client.screen.WaypointsScreen::new), null));
        r.add(m("deathpoint", "Death Waypoint", "Marks where you died", Category.WORLD, "waypoints", "death grave",
                () -> c().deathWaypoint, v -> c().deathWaypoint = v,
                List.of(tog("Remove when you get back", () -> c().deathClear, v -> c().deathClear = v)), null, null));
        r.add(m("day", "Day Counter", "Which Minecraft day it is", Category.WORLD, "day", "days",
                () -> c().hudDay, v -> c().hudDay = v, hudBox(), HUD_EDITOR, null));
        r.add(m("biome", "Biome", "The biome you're standing in", Category.WORLD, "world", "biome",
                () -> c().hudBiome, v -> c().hudBiome = v, hudBox(), HUD_EDITOR, null));

        // ---- Utility
        r.add(m("zoom", "Zoom", "Hold C to zoom, scroll to adjust", Category.UTILITY, "zoom", "spyglass optifine",
                () -> c().zoom, v -> c().zoom = v,
                List.of(sl("Zoom", 2, 10, 1, "x", () -> c().zoomLevel, v -> c().zoomLevel = v),
                        tog("Smooth zoom", () -> c().zoomSmooth, v -> c().zoomSmooth = v),
                        tog("Scroll to adjust", () -> c().zoomScroll, v -> c().zoomScroll = v),
                        tog("Calmer mouse while zoomed", () -> c().zoomSensitivity, v -> c().zoomSensitivity = v),
                        tog("Cinematic camera while zoomed", () -> c().zoomCinematic, v -> c().zoomCinematic = v)), null, null));
        r.add(m("freelook", "Freelook", "Hold Left Alt to look around", Category.UTILITY, "freelook", "perspective camera 360",
                () -> c().freelook, v -> c().freelook = v,
                List.of(tog("Allow on servers", () -> c().freelookServers, v -> c().freelookServers = v)), null,
                "Off on servers unless you allow it"));
        r.add(new Module("togglesprint", "Toggle Sprint", "Tap to sprint", Category.UTILITY, "togglesprint", "run",
                () -> mc.options.getSprintToggled().getValue(),
                v -> { mc.options.getSprintToggled().setValue(v); mc.options.write(); }, List.of(), null, null));
        r.add(new Module("togglesneak", "Toggle Sneak", "Tap to sneak", Category.UTILITY, "togglesneak", "crouch shift",
                () -> mc.options.getSneakToggled().getValue(),
                v -> { mc.options.getSneakToggled().setValue(v); mc.options.write(); }, List.of(), null, null));
        r.add(m("screenshots", "Screenshots", "Browse, open and delete screenshots", Category.UTILITY, "screenshots", "gallery f2",
                () -> c().screenshotGallery, v -> c().screenshotGallery = v, List.of(),
                open(gg.pk.client.screen.ScreenshotsScreen::new), null));
        r.add(m("keysounds", "Key Sounds", "Creamy keyboard and mouse sounds", Category.UTILITY, "keysounds", "audio click",
                () -> c().keySounds, v -> c().keySounds = v,
                List.of(choice("Sound", List.of("creamy", "clicky"), List.of("Creamy", "Clicky"), () -> c().keySoundPack, v -> c().keySoundPack = v),
                        sl("Volume", 0, 100, 10, "%", () -> c().keySoundVolume, v -> c().keySoundVolume = v),
                        tog("Mouse clicks too", () -> c().mouseSounds, v -> c().mouseSounds = v)), null, null));

        // ---- Social
        r.add(m("chat", "Chat Tweaks", "Timestamps, copy a line, stack spam", Category.SOCIAL, "chat", "messages spam timestamp copy",
                () -> c().chatTimestamps || c().chatStack || c().chatCopy,
                v -> { c().chatStack = v; c().chatCopy = v; c().chatMention = v; if (!v) c().chatTimestamps = false; },
                List.of(tog("Timestamps", () -> c().chatTimestamps, v -> c().chatTimestamps = v),
                        tog("24-hour time", () -> c().chatHour24, v -> c().chatHour24 = v),
                        tog("Stack repeated lines", () -> c().chatStack, v -> c().chatStack = v),
                        tog("Click a line to copy", () -> c().chatCopy, v -> c().chatCopy = v),
                        tog("Highlight my name", () -> c().chatMention, v -> c().chatMention = v)),
                open(gg.pk.client.screen.ChatTweaksScreen::new), null));
        r.add(m("autogg", "Auto GG", "Says gg when your game ends", Category.SOCIAL, "autogg", "good game",
                () -> c().autoGG, v -> c().autoGG = v,
                List.of(choice("Message", List.of("gg", "GG", "gg wp", "good game"), List.of("gg", "GG", "gg wp", "good game"),
                        () -> c().autoGGText, v -> c().autoGGText = v)), null, "Servers only, at most once every 15 s"));
        r.add(new Module("pkskins", "PK Skins", "PK skins on players, with slim arms", Category.SOCIAL, "party", "skin skins refresh slim alex steve",
                gg.pk.client.pk.PkSkins::enabled, gg.pk.client.pk.PkSocial::setPkSkins, List.of(),
                () -> {
                    gg.pk.client.pk.PkSocial.refreshSkins();
                    MinecraftClient.getInstance().inGameHud.setOverlayMessage(net.minecraft.text.Text.literal("PK skins refreshed"), false);
                }, "Needs PK Launcher for PK skins; vanilla skin otherwise"));
        r.add(m("party", "Party HUD", "Your PK Party and who is talking", Category.SOCIAL, "party", "friends voice",
                () -> c().hudParty, v -> c().hudParty = v, hudBox(), HUD_EDITOR, "Needs PK Launcher"));
        return r;
    }

    private static List<String> presetIds() {
        List<String> l = new ArrayList<>();
        l.add("custom");
        for (var p : gg.pk.client.screen.ColorPickerScreen.PRESETS) l.add(p.id());
        return l;
    }

    private static List<String> presetNames() {
        List<String> l = new ArrayList<>();
        l.add("Custom");
        for (var p : gg.pk.client.screen.ColorPickerScreen.PRESETS) l.add(p.name());
        return l;
    }

    private static List<String> styleIds() {
        List<String> l = new ArrayList<>();
        for (var s : gg.pk.client.mods.Crosshair.Style.values()) l.add(s.id);
        return l;
    }

    private static List<String> styleNames() {
        List<String> l = new ArrayList<>();
        for (var s : gg.pk.client.mods.Crosshair.Style.values()) l.add(s.label);
        return l;
    }

    private static List<String> filterIds() {
        List<String> l = new ArrayList<>();
        for (var f : ColorFilter.values()) l.add(f.id);
        return l;
    }

    private static List<String> filterNames() {
        List<String> l = new ArrayList<>();
        for (var f : ColorFilter.values()) l.add(f.label);
        return l;
    }
}
