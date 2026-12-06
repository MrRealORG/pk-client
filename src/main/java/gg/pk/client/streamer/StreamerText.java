package gg.pk.client.streamer;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.util.Optional;

/** Streamer mode on real game text: swaps your name for your alias and keeps every colour and style. */
public final class StreamerText {
    private StreamerText() {}

    public static boolean on() { return PkConfig.get().streamerMode; }

    public static boolean hideName() { PkConfig c = PkConfig.get(); return c.streamerMode && c.streamerHideName; }

    public static boolean hideServer() { PkConfig c = PkConfig.get(); return c.streamerMode && c.streamerHideServer; }

    public static boolean hideCoords() { PkConfig c = PkConfig.get(); return c.streamerMode && c.streamerHideCoords; }

    /** Your Minecraft name, or null outside a world. */
    public static String selfName() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) return mc.player.getGameProfile().getName();
        return mc.getSession() != null ? mc.getSession().getUsername() : null;
    }

    /** {@code text} with your name replaced (styles kept); the same object when your name isn't in it. */
    public static Text scrub(Text text) {
        if (text == null || !hideName()) return text;
        String name = selfName();
        if (name == null || !Streamer.containsName(text.getString(), name)) return text;
        String alias = PkConfig.get().streamerAlias;
        MutableText out = Text.empty();
        text.visit((Style style, String part) -> {
            out.append(Text.literal(Streamer.replaceName(part, name, alias)).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    public static String server(String address) { return address != null && hideServer() ? Streamer.HIDDEN_SERVER : address; }
}
