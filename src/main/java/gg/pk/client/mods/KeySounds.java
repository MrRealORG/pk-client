package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.ThreadLocalRandom;

/**
 * PK Key Sounds: a soft keyboard sound for every key you press and a click for mouse buttons, in game and in menus.
 * Written for PK from scratch, with PK's own generated sounds (tools/gen_key_sounds.sh). Follows the Master volume.
 */
public final class KeySounds {
    public static final String[] PACKS = {"creamy", "clicky"};
    private static final SoundEvent MOUSE = SoundEvent.of(Identifier.of("pk-client", "keys.mouse"));

    private KeySounds() {}

    public static String label(String pack) { return "clicky".equals(pack) ? "Clicky" : "Creamy"; }

    public static String next(String pack) { return "clicky".equals(pack) ? "creamy" : "clicky"; }

    public static void onKey(int key, int action) {
        PkConfig c = PkConfig.get();
        if (!c.keySounds || action != GLFW.GLFW_PRESS || key == GLFW.GLFW_KEY_UNKNOWN) return;
        String pack = "clicky".equals(c.keySoundPack) ? "clicky" : "creamy";
        boolean big = key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_BACKSPACE
                || key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT;
        play(SoundEvent.of(Identifier.of("pk-client", "keys." + pack + (big ? "_space" : ""))), c.keySoundVolume);
    }

    public static void onMouse(int action) {
        PkConfig c = PkConfig.get();
        if (!c.keySounds || !c.mouseSounds || action != GLFW.GLFW_PRESS) return;
        play(MOUSE, c.keySoundVolume);
    }

    private static void play(SoundEvent e, int volume) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSoundManager() == null || volume <= 0) return;
        float pitch = 0.94f + ThreadLocalRandom.current().nextFloat() * 0.12f;
        mc.getSoundManager().play(PositionedSoundInstance.master(e, pitch, volume / 100f));
    }
}
