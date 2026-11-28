package gg.pk.client.pk;

import com.google.gson.JsonObject;
import gg.pk.client.bridge.BridgeMessages;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The shared PK Client settings object (docs/BRIDGE.md §5.2), synced with PK Launcher both ways.
 * Incoming {@code client.settings} go to every registered applier and are never echoed back; local changes
 * ({@link #publish}, {@link #moduleChanged}) go out as {@code client.settings.set} at most every 250 ms and only
 * when they really changed. Game thread only. Pure Java (the sender is injected), unit-tested.
 *
 * <p>Menu / module code: call {@link #moduleChanged} when a module toggles, register an applier with
 * {@link #addApplier} to receive launcher changes.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkSettingsSync {
    public static final long DEBOUNCE_MS = 250;

    private final Predicate<JsonObject> sender;
    private final List<Consumer<JsonObject>> appliers = new CopyOnWriteArrayList<>();
    private JsonObject current;
    private String lastSynced;   // text of the object both sides agree on
    private JsonObject pending;
    private long dueAt;
    private boolean applying;
    private int revision;

    /** {@code sender} sends client.settings.set and returns false when the launcher can't take it now. */
    public PkSettingsSync(Predicate<JsonObject> sender) { this.sender = sender; }

    /** Latest settings object (copy), or null before the launcher sent one and nothing was published. */
    public JsonObject current() { return current == null ? null : current.deepCopy(); }

    public int revision() { return revision; }

    public boolean hasPending() { return pending != null; }

    /** Receives every launcher change (and the first object after connecting). Called on the game thread. */
    public void addApplier(Consumer<JsonObject> applier) { appliers.add(applier); }

    public void removeApplier(Consumer<JsonObject> applier) { appliers.remove(applier); }

    /** client.settings from the launcher: apply locally, never send it back. */
    public void onRemote(JsonObject settings) {
        if (settings == null) return;
        current = settings.deepCopy();
        lastSynced = current.toString();
        pending = null;
        revision++;
        applying = true;
        try {
            for (Consumer<JsonObject> a : appliers) {
                try {
                    a.accept(settings.deepCopy());
                } catch (RuntimeException e) {
                    org.slf4j.LoggerFactory.getLogger("PK Client").warn("PK settings applier failed", e);
                }
            }
        } finally {
            applying = false;
        }
    }

    /**
     * Local change of the whole object. Ignored while an incoming object is being applied (no echo) and when nothing
     * changed. Returns false when the object is too big (over 64 KiB).
     */
    public boolean publish(JsonObject settings, long now) {
        if (settings == null) return false;
        if (applying) return true;
        if (BridgeMessages.clientSettingsSet(settings) == null) return false;
        String text = settings.toString();
        current = settings.deepCopy();
        revision++;
        if (text.equals(lastSynced)) { pending = null; return true; }
        pending = current;
        dueAt = now + DEBOUNCE_MS;
        return true;
    }

    /** One module toggled / changed in game: merges it into the shared object and publishes it. */
    public boolean moduleChanged(String moduleId, boolean enabled, JsonObject moduleSettings, long now) {
        if (moduleId == null || moduleId.isBlank() || moduleId.length() > 64) return false;
        JsonObject base = current == null ? new JsonObject() : current.deepCopy();
        if (!base.has("version")) base.addProperty("version", 1);
        JsonObject modules = base.has("modules") && base.get("modules").isJsonObject() ? base.getAsJsonObject("modules") : new JsonObject();
        JsonObject m = modules.has(moduleId) && modules.get(moduleId).isJsonObject() ? modules.getAsJsonObject(moduleId) : new JsonObject();
        m.addProperty("enabled", enabled);
        if (moduleSettings != null) m.add("settings", moduleSettings.deepCopy());
        modules.add(moduleId, m);
        base.add("modules", modules);
        return publish(base, now);
    }

    /** Sends a pending change once its 250 ms are up. Returns true when it went out. */
    public boolean tick(long now) {
        if (pending == null || now < dueAt) return false;
        if (!sender.test(pending)) return false; // offline: keep it, try again on the next tick
        lastSynced = pending.toString();
        pending = null;
        return true;
    }

    /** True when an incoming object is being applied (local publishes are ignored then). */
    public boolean applying() { return applying; }
}
