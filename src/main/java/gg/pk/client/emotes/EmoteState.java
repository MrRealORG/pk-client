package gg.pk.client.emotes;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who is playing which emote (game thread). Your own emote starts from the emote wheel and stops when you move,
 * jump, sneak or attack. Other PK players' emotes arrive from PK Launcher (feature "emotes") when "See other
 * players' emotes" is on. Look only: nothing is sent to the Minecraft server.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class EmoteState {
    private EmoteState() {}

    public record Playing(String id, long startMs) {
        public float seconds(long now) { return (now - startMs) / 1000f; }
    }

    private static final Map<UUID, Playing> PLAYING = new ConcurrentHashMap<>();
    private static Perspective before;
    private static Vec3d startPos;
    private static UUID selfId;

    public static void init() {
        PkBridge.on(EmoteSync.PLAYED, o -> {
            EmoteSync.Played p = EmoteSync.parse(o);
            if (p == null || !PkConfig.get().emotes || !PkConfig.get().emotesOthers) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null && mc.player.getUuid().equals(p.player())) return;
            if (PLAYING.size() > 128) PLAYING.clear();
            PLAYING.put(p.player(), new Playing(p.emote(), System.currentTimeMillis()));
        });
    }

    /** The emote a player is playing right now, or null. */
    public static Playing get(UUID id) {
        if (id == null || PLAYING.isEmpty()) return null;
        Playing p = PLAYING.get(id);
        if (p == null) return null;
        if (!Emotes.playing(Emotes.get(p.id()), p.seconds(System.currentTimeMillis()))) { PLAYING.remove(id); return null; }
        return p;
    }

    /** Starts one of your emotes (from the wheel). Returns plain words for a toast, or null when it started. */
    public static String playSelf(String id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PkConfig c = PkConfig.get();
        if (!c.emotes) return "Emotes are off in the PK Menu.";
        if (mc.player == null || Emotes.get(id) == null) return "Join a world to use emotes.";
        if (gg.pk.client.compat.ReplayCompat.inReplay()) return "Emotes are off in replays.";
        selfId = mc.player.getUuid();
        PLAYING.put(selfId, new Playing(id, System.currentTimeMillis()));
        startPos = mc.player.getPos();
        if (c.emotesThirdPerson && mc.options.getPerspective() == Perspective.FIRST_PERSON) {
            before = Perspective.FIRST_PERSON;
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        PkBridge b = PkClient.bridge();
        if (c.emotesShare && b != null && b.hasFeature(EmoteSync.FEATURE)) {
            var entry = mc.getCurrentServerEntry();
            b.send(EmoteSync.play(id, entry != null && !mc.isInSingleplayer() ? entry.address : null));
        }
        return null;
    }

    public static boolean selfPlaying() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && get(mc.player.getUuid()) != null;
    }

    public static void stopSelf() {
        if (selfId != null) PLAYING.remove(selfId);
        restoreCamera();
    }

    private static void restoreCamera() {
        if (before != null) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.options.getPerspective() == Perspective.THIRD_PERSON_BACK) mc.options.setPerspective(before);
            before = null;
        }
        startPos = null;
    }

    /** Every client tick: stop your emote when you move or it ends. */
    public static void tick(MinecraftClient mc) {
        if (mc.player == null) { if (!PLAYING.isEmpty()) PLAYING.clear(); before = null; return; }
        Playing self = selfId == null ? null : PLAYING.get(selfId);
        if (self == null) { if (before != null || startPos != null) restoreCamera(); return; }
        boolean ended = !Emotes.playing(Emotes.get(self.id()), self.seconds(System.currentTimeMillis()));
        boolean moved = startPos != null && mc.player.getPos().squaredDistanceTo(startPos) > 0.04;
        boolean busy = mc.player.isSneaking() || mc.player.handSwinging || mc.player.isUsingItem()
                || mc.player.input.playerInput.jump() || mc.player.hurtTime > 0;
        if (ended || moved || busy || !PkConfig.get().emotes) stopSelf();
    }
}
