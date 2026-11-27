package gg.pk.client.mods;

import gg.pk.client.PkClient;
import gg.pk.client.config.PkConfig;
import gg.pk.client.install.ModrinthInstaller;
import gg.pk.client.screen.PkMenuScreen;
import gg.pk.client.ui.Icons;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Everything on the PK Menu mod grid. Toggles change real settings; installs fetch the official mod from Modrinth. */
public final class Modules {
    public enum Category { ALL("All"), HUD("HUD"), PVP("PvP"), VISUAL("Visual"), UTILITY("Utility"), INSTALL("Get");
        public final String title;
        Category(String t) { this.title = t; }
    }

    /** A toggle module, or an installable one (slug != null). */
    public record Module(String id, String name, String about, Category category, int icon,
                         BooleanSupplier get, Consumer<Boolean> set, PkMenuScreen.Page options,
                         String slug, String modId, boolean isNew) {
        public boolean installable() { return slug != null; }
        public boolean installed() { return modId != null && FabricLoader.getInstance().isModLoaded(modId); }
    }

    private static final java.util.Map<String, ModrinthInstaller> INSTALLS = new java.util.HashMap<>();
    private static List<Module> all;

    private Modules() {}

    public static ModrinthInstaller installer(Module m) {
        return INSTALLS.computeIfAbsent(m.id(), k -> {
            ModrinthInstaller i = new ModrinthInstaller(PkClient.version(), PkClient.mcVersion());
            if (m.id().equals("shaders")) i.add("sodium", "sodium", "Sodium", "needed for Iris");
            i.add(m.slug(), m.modId(), m.name(), m.about());
            return i;
        });
    }

    private static Module t(String id, String name, String about, Category c, int icon, BooleanSupplier g, Consumer<Boolean> s, PkMenuScreen.Page opt) {
        return new Module(id, name, about, c, icon, g, v -> { s.accept(v); PkConfig.save(); }, opt, null, null, false);
    }

    private static Module tn(String id, String name, String about, Category c, int icon, BooleanSupplier g, Consumer<Boolean> s, PkMenuScreen.Page opt) {
        return new Module(id, name, about, c, icon, g, v -> { s.accept(v); PkConfig.save(); }, opt, null, null, true);
    }

    private static Module get(String id, String name, String about, int icon, String slug, String modId, PkMenuScreen.Page opt) {
        return new Module(id, name, about, Category.INSTALL, icon, () -> false, v -> {}, opt, slug, modId, false);
    }

    public static List<Module> all() {
        if (all != null) return all;
        PkConfig c = PkConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        List<Module> l = new ArrayList<>();
        l.add(t("fps", "FPS", "Frames per second", Category.HUD, Icons.FPS, () -> PkConfig.get().hudFps, v -> PkConfig.get().hudFps = v, PkMenuScreen.Page.HUD));
        l.add(t("coords", "Coordinates", "X Y Z and facing", Category.HUD, Icons.COMPASS, () -> PkConfig.get().hudCoords, v -> PkConfig.get().hudCoords = v, PkMenuScreen.Page.HUD));
        l.add(t("ping", "Ping", "Your ping on servers", Category.HUD, Icons.PING, () -> PkConfig.get().hudPing, v -> PkConfig.get().hudPing = v, PkMenuScreen.Page.HUD));
        l.add(t("potions", "Potion Effects", "Effects with time left", Category.HUD, Icons.POTION, () -> PkConfig.get().hudPotions, v -> PkConfig.get().hudPotions = v, PkMenuScreen.Page.HUD));
        l.add(t("armor", "Armor Status", "Durability left", Category.HUD, Icons.ARMOR, () -> PkConfig.get().hudArmor, v -> PkConfig.get().hudArmor = v, PkMenuScreen.Page.HUD));
        l.add(t("clock", "Clock", "Your computer's time", Category.HUD, Icons.CLOCK, () -> PkConfig.get().hudClock, v -> PkConfig.get().hudClock = v, PkMenuScreen.Page.HUD));
        l.add(t("keysounds", "Key Sounds", "Creamy keyboard and mouse sounds", Category.UTILITY, Icons.KEYBOARD, () -> PkConfig.get().keySounds, v -> PkConfig.get().keySounds = v, PkMenuScreen.Page.PVP));
        l.add(t("day", "Day Counter", "Which Minecraft day it is", Category.HUD, Icons.CLOCK, () -> PkConfig.get().hudDay, v -> PkConfig.get().hudDay = v, PkMenuScreen.Page.HUD));
        l.add(t("biome", "Biome", "The biome you're standing in", Category.HUD, Icons.COMPASS, () -> PkConfig.get().hudBiome, v -> PkConfig.get().hudBiome = v, PkMenuScreen.Page.HUD));
        l.add(t("memory", "Memory", "How much memory the game uses", Category.HUD, Icons.PERFORMANCE, () -> PkConfig.get().hudMemory, v -> PkConfig.get().hudMemory = v, PkMenuScreen.Page.HUD));
        l.add(t("server", "Server Address", "The server you're on", Category.HUD, Icons.SERVER, () -> PkConfig.get().hudServer, v -> PkConfig.get().hudServer = v, PkMenuScreen.Page.HUD));
        l.add(tn("compass", "Direction Bar", "Compass strip at the top", Category.HUD, Icons.COMPASS, () -> PkConfig.get().hudCompass, v -> PkConfig.get().hudCompass = v, PkMenuScreen.Page.HUD));
        l.add(tn("combo", "Combo Counter", "Hits in a row", Category.PVP, Icons.PVP, () -> PkConfig.get().hudCombo, v -> PkConfig.get().hudCombo = v, PkMenuScreen.Page.HUD));
        l.add(tn("reach", "Reach Display", "Distance of your last hit", Category.PVP, Icons.PVP, () -> PkConfig.get().hudReach, v -> PkConfig.get().hudReach = v, PkMenuScreen.Page.HUD));
        l.add(tn("items", "Item Counter", "Arrows and totems", Category.HUD, Icons.ARMOR, () -> PkConfig.get().hudItems, v -> PkConfig.get().hudItems = v, PkMenuScreen.Page.HUD));
        l.add(t("speed", "Speed", "Blocks per second", Category.HUD, Icons.SPEED, () -> PkConfig.get().hudSpeed, v -> PkConfig.get().hudSpeed = v, PkMenuScreen.Page.HUD));
        l.add(t("keystrokes", "Keystrokes", "Keys you press", Category.PVP, Icons.KEYBOARD, () -> PkConfig.get().hudKeystrokes, v -> PkConfig.get().hudKeystrokes = v, PkMenuScreen.Page.PVP));
        l.add(t("cps", "CPS", "Clicks per second", Category.PVP, Icons.MOUSE, () -> PkConfig.get().hudCps, v -> PkConfig.get().hudCps = v, PkMenuScreen.Page.PVP));
        l.add(t("togglesprint", "Toggle Sprint", "Tap to sprint", Category.PVP, Icons.SPRINT,
                () -> mc.options.getSprintToggled().getValue(), v -> { mc.options.getSprintToggled().setValue(v); mc.options.write(); }, PkMenuScreen.Page.PVP));
        l.add(t("togglesneak", "Toggle Sneak", "Tap to sneak", Category.PVP, Icons.SNEAK,
                () -> mc.options.getSneakToggled().getValue(), v -> { mc.options.getSneakToggled().setValue(v); mc.options.write(); }, PkMenuScreen.Page.PVP));
        l.add(tn("zoom", "Zoom", "Hold C, scroll to adjust", Category.UTILITY, Icons.SEARCH, () -> PkConfig.get().zoom, v -> PkConfig.get().zoom = v, null));
        l.add(tn("freelook", "Freelook", "Hold Left Alt to look around", Category.UTILITY, Icons.SEARCH, () -> PkConfig.get().freelook, v -> PkConfig.get().freelook = v, null));
        l.add(tn("waypoints", "Waypoints", "Beams and markers for your places, and where you died", Category.UTILITY, Icons.COMPASS,
                () -> PkConfig.get().waypoints, v -> PkConfig.get().waypoints = v, null));
        l.add(tn("party", "Party Overlay", "Party members and chat from PK Launcher", Category.UTILITY, Icons.VOICE,
                () -> PkConfig.get().hudParty, v -> PkConfig.get().hudParty = v, PkMenuScreen.Page.FRIENDS));
        l.add(tn("screenshots", "Screenshots", "Browse, open and delete your screenshots", Category.UTILITY, Icons.SEARCH,
                () -> PkConfig.get().screenshotGallery, v -> PkConfig.get().screenshotGallery = v, null));
        l.add(tn("chat", "Chat Tweaks", "Timestamps, stacked repeats, copy a line", Category.UTILITY, Icons.FRIENDS,
                () -> PkConfig.get().chatTimestamps || PkConfig.get().chatStack || PkConfig.get().chatCopy || PkConfig.get().chatMention,
                v -> { PkConfig c2 = PkConfig.get(); c2.chatStack = v; c2.chatCopy = v; c2.chatMention = v; c2.chatTimestamps = v && c2.chatTimestamps; }, null));
        l.add(tn("fullbright", "Fullbright", "See in the dark", Category.VISUAL, Icons.BULB, () -> PkConfig.get().fullbright, v -> PkConfig.get().fullbright = v, null));
        l.add(t("filter", "Colour Filter", "Tint the world, not the HUD", Category.VISUAL, Icons.VISUALS,
                () -> !"none".equals(PkConfig.get().colorFilter), v -> {
                    PkConfig cfg = PkConfig.get();
                    if (v) cfg.colorFilter = cfg.lastColorFilter == null || cfg.lastColorFilter.equals("none") ? "warm" : cfg.lastColorFilter;
                    else { cfg.lastColorFilter = cfg.colorFilter; cfg.colorFilter = "none"; }
                    gg.pk.client.visual.ColorFilterRenderer.resetFailure();
                }, PkMenuScreen.Page.VISUALS));
        l.add(tn("crosshair", "Crosshair", "Your own crosshair, hit colour and block outline", Category.PVP, Icons.PVP,
                () -> PkConfig.get().crosshairCustom, v -> PkConfig.get().crosshairCustom = v, null));
        l.add(tn("themes", "Menu Themes", "Animated pixel backgrounds", Category.VISUAL, Icons.VISUALS,
                () -> !"world".equals(PkConfig.get().menuTheme), v -> PkConfig.get().menuTheme = v ? "pk-red" : "world", PkMenuScreen.Page.SETTINGS));
        l.add(get("replay", "Replay", "Record and watch games (ReplayMod)", Icons.REPLAY, "replaymod", "replaymod", null));
        l.add(get("voice", "Voice Chat", "Proximity voice (Simple Voice Chat)", Icons.VOICE, "simple-voice-chat", "voicechat", PkMenuScreen.Page.VOICE));
        l.add(get("shaders", "Shaders", "Iris + Sodium", Icons.SHADERS, "iris", "iris", PkMenuScreen.Page.SHADERS));
        l.add(get("sodium", "Sodium", "Much higher FPS", Icons.PERFORMANCE, "sodium", "sodium", PkMenuScreen.Page.PERFORMANCE));
        all = l;
        return l;
    }
}
