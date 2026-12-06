package gg.pk.legacy.bridge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;

/**
 * The shared PK Client settings object (docs/BRIDGE.md §5.2) for 1.8.9, synced with PK Launcher both ways.
 * Incoming {@code client.settings} are applied and never echoed back; local changes go out as
 * {@code client.settings.set} at most every 250 ms and only when they changed. Game thread only. Pure Java.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class SettingsSync {
    public static final long DEBOUNCE_MS = 250;

    public interface Sender { boolean send(JsonObject settings); }
    public interface Applier { void apply(JsonObject settings); }

    private final Sender sender;
    private Applier applier;
    private JsonObject current;
    private String lastSynced;
    private JsonObject pending;
    private long dueAt;
    private boolean applying;

    public SettingsSync(Sender sender) { this.sender = sender; }

    public void setApplier(Applier a) { applier = a; }

    public JsonObject current() { return Protocol.copy(current); }

    public boolean hasPending() { return pending != null; }

    public boolean applying() { return applying; }

    /** client.settings from the launcher: apply, never send back. */
    public void onRemote(JsonObject settings) {
        if (settings == null) return;
        current = Protocol.copy(settings);
        lastSynced = current.toString();
        pending = null;
        if (applier == null) return;
        applying = true;
        try {
            applier.apply(Protocol.copy(settings));
        } catch (RuntimeException ignored) {
        } finally {
            applying = false;
        }
    }

    /** Whole-object local change. Ignored while applying (no echo). False when over 64 KiB. */
    public boolean publish(JsonObject settings, long now) {
        if (settings == null) return false;
        if (applying) return true;
        if (Protocol.clientSettingsSet(settings) == null) return false;
        current = Protocol.copy(settings);
        String text = current.toString();
        if (text.equals(lastSynced)) { pending = null; return true; }
        pending = current;
        dueAt = now + DEBOUNCE_MS;
        return true;
    }

    private JsonObject base() {
        JsonObject b = current == null ? new JsonObject() : Protocol.copy(current);
        if (!b.has("version")) b.addProperty("version", 1);
        return b;
    }

    private static JsonObject child(JsonObject parent, String key) {
        JsonElement e = parent.get(key);
        JsonObject o = e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
        parent.add(key, o);
        return o;
    }

    /** One module toggled in game. */
    public boolean moduleChanged(String moduleId, boolean enabled, long now) {
        if (moduleId == null || moduleId.isEmpty() || moduleId.length() > 64) return false;
        JsonObject b = base();
        JsonObject m = child(child(b, "modules"), moduleId);
        m.addProperty("enabled", enabled);
        return publish(b, now);
    }

    /** HUD widget positions changed (fractions 0..1). */
    public boolean hudChanged(Map<String, float[]> widgets, Map<String, Boolean> enabled, long now) {
        JsonObject b = base();
        JsonObject hud = child(b, "hud");
        for (Map.Entry<String, float[]> e : widgets.entrySet()) {
            JsonObject w = child(hud, e.getKey());
            float[] v = e.getValue();
            w.addProperty("x", clamp01(v[0]));
            w.addProperty("y", clamp01(v[1]));
            w.addProperty("scale", Math.max(0.5f, Math.min(3f, v[2])));
            Boolean on = enabled.get(e.getKey());
            if (on != null) w.addProperty("enabled", on);
        }
        return publish(b, now);
    }

    private static float clamp01(float f) { return f < 0 ? 0 : f > 1 ? 1 : f; }

    /** Sends a pending change once its 250 ms are up. */
    public boolean tick(long now) {
        if (pending == null || now < dueAt) return false;
        if (!sender.send(pending)) return false;
        lastSynced = pending.toString();
        pending = null;
        return true;
    }
}
