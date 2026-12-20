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

    private static boolean batch;

    /** Switches many modules at once (presets) and saves once at the end. */
    public static void applyBatch(java.util.Map<String, Boolean> plan) {
        ModuleRegistry r = registry();
        batch = true;
        try {
            for (var e : plan.entrySet()) {
                Module m = r.get(e.getKey());
                if (m != null && m.on() != e.getValue()) {
                    try { m.set().accept(e.getValue()); } catch (RuntimeException ex) { gg.pk.client.PkClient.LOG.warn("Preset could not switch {}", e.getKey(), ex); }
                }
            }
        } finally {
            batch = false;
        }
        changed();
    }

    /** Every change: save (which also fires the settings-sync hook) and re-place the HUD. */
    static void changed() {
        if (batch) return;
        PkConfig.save();
        PkHud.markDirty();
    }

    /** Slider moves: re-place the HUD now, write the file once the drag settles. */
    static void changedSoon() {
        if (batch) return;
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
                List.of(sl("Strength", 10, 90, 5, "%", () -> c().motionBlurStrength, v -> c().motionBlurStrength = v),
                        tog("Keep blurring in menus", () -> c().motionBlurInMenus, v -> c().motionBlurInMenus = v),
                        tog("Blur your hand too", () -> c().motionBlurHand, v -> c().motionBlurHand = v)), null,
                "Off with Reduce motion and in replays; HUD and hotbar stay sharp"));
        r.add(m("menublur", "Menu Blur", "Soft, clean blur behind menus", Category.VISUAL, "filter", "blur background menu kawase gaussian glass",
                () -> c().menuBlur > 0, v -> { c().menuBlur = v ? (c().menuBlur > 0 ? c().menuBlur : 8) : 0; gg.pk.client.visual.PkBlur.resetFailure(); },
                List.of(sl("Strength", 1, 20, 1, "", () -> Math.max(1, c().menuBlur), v -> c().menuBlur = v),
                        tog("Use it in every menu", () -> c().betterMenuBlur, v -> c().betterMenuBlur = v)), null,
                "Vanilla menus follow Options > Accessibility > Menu Background Blurriness"));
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

        r.add(m("hudstyle", "HUD Style", "Premium cards, accent, opacity, corners", Category.HUD, "hud", "look style theme accent indigo opacity rounded premium classic",
                () -> "premium".equals(c().hudStyle), v -> c().hudStyle = v ? "premium" : "classic",
                List.of(choice("Style", List.of("premium", "classic"), List.of("Premium", "Classic"), () -> c().hudStyle, v -> c().hudStyle = v),
                        choice("Accent", HUD_ACCENTS, HUD_ACCENT_NAMES, () -> c().hudAccent.toUpperCase(java.util.Locale.ROOT), v -> c().hudAccent = v),
                        sl("Opacity", 0, 100, 5, "%", () -> c().hudOpacity, v -> c().hudOpacity = v),
                        sl("Corners", 0, 8, 1, "px", () -> c().hudRadius, v -> c().hudRadius = v),
                        sl("HUD size", 50, 150, 10, "%", () -> c().hudScale, v -> c().hudScale = v),
                        tog("FPS shows 1% low", () -> c().hudFpsLow, v -> c().hudFpsLow = v),
                        tog("Show HUD in replays (ReplayMod)", () -> c().replayShowHud, v -> c().replayShowHud = v)),
                HUD_EDITOR, null));
        r.add(m("fpsboost", "FPS Boost", "Lighter video settings in one switch", Category.VISUAL, "fps", "performance frames clouds shadows particles lag",
                () -> c().fpsBoost, gg.pk.client.mods.FpsBoost::set, List.of(), null,
                "Turns off clouds and entity shadows, fewer particles; your old settings come back when off"));
        r.add(m("lowshield", "Low Shield", "Your shield sits lower on screen", Category.VISUAL, "armor", "shield block first person",
                () -> c().lowShield, v -> c().lowShield = v,
                List.of(sl("How low", 0, 60, 5, "%", () -> c().lowShieldAmount, v -> c().lowShieldAmount = v)), null, null));
        r.add(m("scoreboard", "Scoreboard", "Hide, shrink or drop the red numbers", Category.HUD, "grid", "sidebar score numbers hide scale",
                () -> c().scoreboardTweaks, v -> c().scoreboardTweaks = v,
                List.of(tog("Hide the scoreboard", () -> c().scoreboardHide, v -> c().scoreboardHide = v),
                        tog("Show red numbers", () -> c().scoreboardNumbers, v -> c().scoreboardNumbers = v),
                        sl("Size", 50, 150, 10, "%", () -> c().scoreboardScale, v -> c().scoreboardScale = v)), null, null));
        r.add(m("bossbar", "Hide Boss Bars", "Clears the bars at the top", Category.HUD, "hud", "boss bar wither dragon top",
                () -> c().bossBarHide, v -> c().bossBarHide = v, List.of(), null, null));

        // ---- World
        r.add(m("timechanger", "Time Changer", "Pick your own time of day", Category.WORLD, "day", "time day night sun moon sky",
                () -> c().timeChanger, v -> c().timeChanger = v,
                List.of(sl("Time", 0, 23000, 1000, " ticks", () -> c().timeOfDay, v -> c().timeOfDay = v)), null,
                "Only your sky changes; the server's time stays the same"));
        r.add(m("weatherchanger", "Weather Changer", "Clear skies, rain or thunder for you", Category.WORLD, "clearwater", "rain snow thunder sky clear",
                () -> c().weatherChanger, v -> c().weatherChanger = v,
                List.of(choice("Weather", List.of("clear", "rain", "thunder"), List.of("Clear", "Rain", "Thunder"), () -> c().weather, v -> c().weather = v)), null,
                "Only what you see changes"));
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
                        tog("Cinematic camera while zoomed", () -> c().zoomCinematic, v -> c().zoomCinematic = v),
                        tog("Press to toggle (no holding)", () -> c().zoomToggle, v -> c().zoomToggle = v)), null, null));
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
        r.add(m("chathistory", "Long Chat History", "Keep up to 1000 chat lines", Category.SOCIAL, "chat", "chat scroll lines history",
                () -> c().chatLongHistory, v -> c().chatLongHistory = v,
                List.of(sl("Lines", 100, 1000, 100, "", () -> c().chatHistory, v -> c().chatHistory = v)), null, null));
        r.add(m("ownnametag", "Own Nametag", "See your name in third person", Category.SOCIAL, "party", "name tag f5 self",
                () -> c().ownNametag, v -> c().ownNametag = v, List.of(), null, null));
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
        // ---- v4 (2026-12-06): presets, content store, emotes, old animations, HUD extras, streamer mode, tab list,
        // hotbar, damage, chat search, mini-map, quick clip. Looks, readouts and comfort only; no cheats.
        r.add(m("presets", "Playstyle Presets", "PvP, Survival, Building, Minimal, Recording, or your own", Category.UTILITY, "grid",
                "preset playstyle profile pvp survival building minimal recording save",
                () -> !c().lastPreset.isEmpty(), v -> open(gg.pk.client.screen.PresetsScreen::new).run(), List.of(),
                open(gg.pk.client.screen.PresetsScreen::new), "One click switches a whole set of modules"));
        r.add(m("store", "Content Store", "Mods, shaders and resource packs from Modrinth", Category.UTILITY, "world",
                "modrinth download install mods shaders resource packs store browse",
                () -> false, v -> open(gg.pk.client.screen.ContentStoreScreen::new).run(), List.of(),
                open(gg.pk.client.screen.ContentStoreScreen::new), "Only for this Minecraft version; new mods need a restart"));
        r.add(m("emotes", "Emotes", "Wave, dance, clap and more (hold G)", Category.SOCIAL, "party",
                "emote dance wave clap point facepalm sit shrug salute wheel",
                () -> c().emotes, v -> { c().emotes = v; if (!v) gg.pk.client.emotes.EmoteState.stopSelf(); },
                List.of(tog("Switch to third person while playing", () -> c().emotesThirdPerson, v -> c().emotesThirdPerson = v),
                        tog("Show my emotes to PK players", () -> c().emotesShare, v -> c().emotesShare = v),
                        tog("See other players' emotes", () -> c().emotesOthers, v -> c().emotesOthers = v)),
                () -> { MinecraftClient mc2 = MinecraftClient.getInstance(); if (mc2.player != null) mc2.setScreen(new gg.pk.client.screen.EmoteWheelScreen(null)); },
                "Others see them only with PK Client and a PK Launcher that shares emotes"));
        r.add(m("oldanim", "Old Animations", "1.7/1.8 sword block, rod, bow, eating, armour flash", Category.VISUAL, "reach",
                "1.7 1.8 old animations block hit blockhit sword rod bow eat swing armor red",
                () -> c().oldAnimations, v -> c().oldAnimations = v,
                List.of(tog("Sword block pose (hold use)", () -> c().oldSwordBlock, v -> c().oldSwordBlock = v),
                        tog("Hide shield while sword blocking", () -> c().oldHideShieldWhenBlocking, v -> c().oldHideShieldWhenBlocking = v),
                        tog("Old fishing rod", () -> c().oldRod, v -> c().oldRod = v),
                        tog("Old bow", () -> c().oldBow, v -> c().oldBow = v),
                        tog("Old eating and drinking", () -> c().oldEat, v -> c().oldEat = v),
                        tog("Swing while using an item", () -> c().oldSwingWhileUsing, v -> c().oldSwingWhileUsing = v),
                        tog("Armour turns red when hurt", () -> c().oldArmorFlash, v -> c().oldArmorFlash = v)), null,
                "Looks only: swords still don't block and nothing changes how you fight"));
        r.add(m("hunger", "Saturation", "Saturation on the food bar and what food will give you", Category.HUD, "items",
                "appleskin saturation hunger food preview exhaustion",
                () -> c().hungerOverlay, v -> c().hungerOverlay = v,
                List.of(tog("Saturation outline", () -> c().hungerSaturation, v -> c().hungerSaturation = v),
                        tog("Preview of held food", () -> c().hungerPreview, v -> c().hungerPreview = v)), null, null));
        r.add(m("arrows", "Arrow Counter", "Arrows you carry", Category.HUD, "items", "arrows bow crossbow ammo count",
                () -> c().hudArrows, v -> c().hudArrows = v,
                List.of(tog("Only while holding a bow", () -> c().arrowsOnlyWithBow, v -> c().arrowsOnlyWithBow = v),
                        tog("Box behind text", () -> c().hudBackground, v -> c().hudBackground = v)), HUD_EDITOR, null));
        r.add(m("packs", "Pack Display", "Your active resource packs", Category.HUD, "themes", "resource pack texture list",
                () -> c().hudPacks, v -> c().hudPacks = v, hudBox(), HUD_EDITOR, null));
        r.add(m("helditem", "Held Item Info", "Name, count and durability of what you hold", Category.HUD, "armor",
                "held item name durability count enchant fade",
                () -> c().hudHeldItem, v -> c().hudHeldItem = v,
                List.of(sl("Fade after", 0, 10, 1, " s", () -> c().heldItemFadeSeconds, v -> c().heldItemFadeSeconds = v),
                        tog("Box behind text", () -> c().hudBackground, v -> c().hudBackground = v)), HUD_EDITOR, "0 s keeps it on screen"));
        r.add(m("hotbar", "Hotbar Tweaks", "Slot numbers, durability, item name", Category.HUD, "keystrokes",
                "hotbar slot numbers durability item name tooltip",
                () -> c().hotbarTweaks, v -> c().hotbarTweaks = v,
                List.of(tog("Slot numbers", () -> c().hotbarNumbers, v -> c().hotbarNumbers = v),
                        tog("Durability on items", () -> c().hotbarDurability, v -> c().hotbarDurability = v),
                        tog("Hide the vanilla item name", () -> c().hotbarHideItemName, v -> c().hotbarHideItemName = v)), null, null));
        r.add(m("tablist", "Tab List", "Ping in numbers, player heads, sorting", Category.HUD, "ping",
                "tab list player list ping numbers heads sort",
                () -> c().tabTweaks, v -> c().tabTweaks = v,
                List.of(tog("Ping in numbers", () -> c().tabNumericPing, v -> c().tabNumericPing = v),
                        tog("Player heads", () -> c().tabHeads, v -> c().tabHeads = v),
                        choice("Sort", List.of("vanilla", "name", "ping"), List.of("Server order", "Name", "Ping"), () -> c().tabSort, v -> c().tabSort = v)), null, null));
        r.add(m("damage", "Damage & Hurt Cam", "Less screen shake when hit, more or fewer crit particles", Category.COMBAT, "hitcolor",
                "hurt cam shake tilt damage particles crit sharpness multiplier",
                () -> c().damageTweaks, v -> { c().damageTweaks = v; gg.pk.client.mods.DamageTweaksGame.applyTilt(); },
                List.of(sl("Hurt cam", 0, 100, 5, "%", () -> c().hurtCam, v -> { c().hurtCam = v; gg.pk.client.mods.DamageTweaksGame.applyTilt(); }),
                        sl("Crit particles", 0, 500, 25, "%", () -> c().critParticles, v -> c().critParticles = v)), null,
                "Hit tint colour lives in Hit Colour; particles show only on real crits"));
        r.add(m("streamer", "Streamer Mode", "Hide your name, the server address, coordinates", Category.SOCIAL, "screenshots",
                "streamer nick hider hide name ip server coordinates record privacy",
                () -> c().streamerMode, v -> c().streamerMode = v,
                List.of(tog("Hide my name", () -> c().streamerHideName, v -> c().streamerHideName = v),
                        choice("Show me as", List.of("You", "Player", "Me", "Streamer"), List.of("You", "Player", "Me", "Streamer"),
                                () -> c().streamerAlias, v -> c().streamerAlias = v),
                        tog("Hide server address", () -> c().streamerHideServer, v -> c().streamerHideServer = v),
                        tog("Hide coordinates (HUD and F3)", () -> c().streamerHideCoords, v -> c().streamerHideCoords = v)), null,
                "Only your screen changes; the server still knows your name"));
        r.add(m("chatsearch", "Chat Search", "Ctrl+F in chat to find any line", Category.SOCIAL, "chat", "chat search find filter ctrl f",
                () -> c().chatSearch, v -> c().chatSearch = v, List.of(),
                () -> { MinecraftClient mc2 = MinecraftClient.getInstance(); if (mc2.world != null) mc2.setScreen(new gg.pk.client.screen.ChatSearchScreen(mc2.currentScreen)); }, null));
        r.add(m("minimap", "Mini-map", "Top-down map of the ground around you", Category.WORLD, "waypoints",
                "minimap map radar top down",
                () -> c().minimap, v -> c().minimap = v,
                List.of(sl("Size", 64, 160, 8, " px", () -> c().minimapSize, v -> c().minimapSize = v),
                        sl("Zoom out", 1, 4, 1, "x", () -> c().minimapZoom, v -> c().minimapZoom = v),
                        tog("Turn with me", () -> c().minimapRotate, v -> c().minimapRotate = v),
                        tog("Coordinates under the map", () -> c().minimapCoords, v -> c().minimapCoords = v)), null,
                "Off by default. Ground only (no caves, no players or mobs); turns off when a server asks"));
        r.add(m("clip", "Quick Clip", "Save the last seconds as a clip (F8)", Category.UTILITY, "screenshots",
                "clip replay buffer studio record save highlight",
                () -> c().quickClip, v -> c().quickClip = v,
                List.of(sl("Clip length", 10, 120, 5, " s", () -> c().clipSeconds, v -> c().clipSeconds = v)), null,
                "Needs PK Launcher with Studio's replay buffer on"));

        // ---- client r3: performance, sharing and safety nets (all client-side, fair on every server)
        r.add(m("dynamicfps", "Dynamic FPS", "Fewer frames when the game is in the background or idle", Category.UTILITY, "fps",
                "performance battery background unfocused afk minimised minimized idle volume mute",
                () -> c().dynamicFps, v -> c().dynamicFps = v,
                List.of(sl("In the background", 5, 120, 5, " FPS", () -> c().unfocusedFps, v -> c().unfocusedFps = v),
                        sl("Minimised", 1, 30, 1, " FPS", () -> c().minimizedFps, v -> c().minimizedFps = v),
                        tog("Slow down when idle", () -> c().afkFps, v -> c().afkFps = v),
                        sl("Idle after", 1, 15, 1, " min", () -> c().afkMinutes, v -> c().afkMinutes = v),
                        sl("Idle FPS", 5, 60, 5, " FPS", () -> c().afkFpsCap, v -> c().afkFpsCap = v),
                        sl("Volume in the background", 0, 100, 10, "%", () -> c().unfocusedVolume, v -> c().unfocusedVolume = v)), null,
                "Only lowers frames; the game keeps running normally"));
        r.add(m("entitycull", "Entity Culling", "Skip drawing far items, stands, frames and mobs", Category.VISUAL, "particles",
                "performance fps entity culling render distance items armor stand item frame painting mobs xp arrows",
                () -> c().entityCull, v -> c().entityCull = v,
                List.of(sl("Dropped items", 8, 128, 8, " blocks", () -> c().cullItems, v -> c().cullItems = v),
                        sl("Armour stands", 8, 128, 8, " blocks", () -> c().cullArmorStands, v -> c().cullArmorStands = v),
                        sl("Item frames, paintings", 8, 128, 8, " blocks", () -> c().cullFrames, v -> c().cullFrames = v),
                        sl("Mobs and animals", 8, 128, 8, " blocks", () -> c().cullMobs, v -> c().cullMobs = v),
                        sl("XP orbs and arrows", 8, 128, 8, " blocks", () -> c().cullOther, v -> c().cullOther = v)), null,
                "Look only. Players are never hidden; 128 = never cull"));
        r.add(m("screenshotshare", "Screenshot Share", "Send F2 screenshots to PK Launcher", Category.UTILITY, "screenshots",
                "screenshot share upload send launcher gallery f2 pkshare",
                () -> c().screenshotShare, v -> c().screenshotShare = v,
                List.of(tog("Send every screenshot automatically", () -> c().screenshotAutoShare, v -> c().screenshotAutoShare = v)), null,
                "Needs PK Launcher with screenshot sharing; files never leave your PC from the game"));
        r.add(m("durability", "Durability Alert", "Warns when a tool or armour piece runs low", Category.COMBAT, "armor",
                "durability warning break tool pickaxe sword armour armor low alert",
                () -> c().durabilityAlert, v -> c().durabilityAlert = v,
                List.of(sl("Warn at", 1, 50, 1, "%", () -> c().durabilityAlertAt, v -> c().durabilityAlertAt = v),
                        tog("Play a sound", () -> c().durabilityAlertSound, v -> c().durabilityAlertSound = v)), null, null));
        r.add(m("reconnect", "Reconnect", "Reconnect button when a server drops you", Category.UTILITY, "server",
                "reconnect rejoin disconnect auto lost connection timeout",
                () -> c().reconnectButton, v -> c().reconnectButton = v,
                List.of(tog("Reconnect automatically", () -> c().autoReconnect, v -> c().autoReconnect = v),
                        sl("Wait before trying", 3, 30, 1, " s", () -> c().autoReconnectSeconds, v -> c().autoReconnectSeconds = v)), null,
                "Auto: 3 tries at most, never after a ban, whitelist or kick"));
        r.add(m("coordshare", "Share Coordinates", "Your position into chat or the clipboard", Category.WORLD, "coords",
                "coordinates share position xyz chat clipboard copy pkcoords",
                () -> c().coordShare, v -> c().coordShare = v,
                List.of(choice("Puts them", List.of("chat", "clipboard"), List.of("In the chat box", "On the clipboard"),
                        () -> c().coordShareMode, v -> c().coordShareMode = v)), null,
                "Bind a key in Controls, or type /pkcoords. Never sends by itself"));
        r.add(m("session", "Session Time", "How long you've been in this world", Category.HUD, "clock", "playtime session timer",
                () -> c().hudSession, v -> c().hudSession = v, hudBox(), HUD_EDITOR, null));
        r.add(m("sprintstatus", "Sprint Status", "Shows when sprint or sneak is toggled", Category.HUD, "togglesprint",
                "toggle sprint sneak status indicator",
                () -> c().hudSprint, v -> c().hudSprint = v, hudBox(), HUD_EDITOR, null));
        r.add(m("menustyle", "Settings List", "Right Shift opens the compact settings list", Category.UTILITY, "gear",
                "menu settings list compact tiles right shift",
                () -> "settings".equals(c().menuOpens), v -> c().menuOpens = v ? "settings" : "tiles", List.of(), null, null));

        // ---- Cosmetics: PK's own 3D pieces, look only, visible to PK Client players. No capes.
        r.add(m("cosmetics", "Cosmetics", "Show cosmetics, others', colour", Category.COSMETICS, "star", "cosmetic wardrobe hat wings pet halo",
                () -> c().cosmetics, v -> { c().cosmetics = v; gg.pk.client.cosmetics.CosmeticState.publish(); },
                List.of(tog("Show other players' cosmetics", () -> c().cosmeticsOthers, v -> { c().cosmeticsOthers = v; gg.pk.client.cosmetics.CosmeticState.publish(); }),
                        tog("Hide head items under a helmet", () -> c().cosmeticsHideWithHelmet, v -> c().cosmeticsHideWithHelmet = v),
                        choice("Colour", HUD_ACCENTS, HUD_ACCENT_NAMES, () -> c().cosmeticColor.toUpperCase(java.util.Locale.ROOT),
                                v -> { c().cosmeticColor = v; gg.pk.client.cosmetics.CosmeticState.publish(); })), null,
                "Others see them only with PK Client"));
        for (gg.pk.client.cosmetics.Cosmetics.Cosmetic cos : gg.pk.client.cosmetics.Cosmetics.all()) {
            String id = cos.id();
            r.add(new Module("cos_" + id, cos.name(), cos.about() + " (" + cos.slot().label + ")", Category.COSMETICS, cos.icon(),
                    "cosmetic " + cos.slot().label.toLowerCase(java.util.Locale.ROOT),
                    () -> c().cosmetics && gg.pk.client.cosmetics.Cosmetics.worn(c().cosmeticSlots, id),
                    v -> gg.pk.client.cosmetics.CosmeticState.set(id, v),
                    List.of(), null, "One per slot: " + cos.slot().label));
        }
        return r;
    }

    /** HUD / cosmetic accents. Indigo first; no gold. */
    private static final List<String> HUD_ACCENTS = List.of("#7C83F7", "#A5ABFF", "#F3F1EE", "#35C3F3", "#2FA35A", "#F2333F", "#FF5FA2");
    private static final List<String> HUD_ACCENT_NAMES = List.of("Indigo", "Soft indigo", "White", "Sky", "Emerald", "PK red", "Rose");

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
