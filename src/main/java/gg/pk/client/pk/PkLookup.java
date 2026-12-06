package gg.pk.client.pk;

import gg.pk.client.bridge.BridgeMessages;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Which Minecraft players are PK players: batches pk.players.lookup (at most one request every 5 s, ≤ 100 UUIDs)
 * and caches every answer, hit or miss, for 10 minutes. Pure Java and single-threaded (call it from the game
 * thread only) so it can be unit-tested with a fake clock. {@link #get} never allocates.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkLookup {
    public static final long BATCH_INTERVAL_MS = 5_000;
    public static final long TTL_MS = 10 * 60_000;
    /** PK players are asked again sooner so a changed PK skin or cosmetic shows up within a few minutes. */
    public static final long HIT_TTL_MS = 2 * 60_000;
    /** After lookup_failed (PK backend down) wait this long before asking again. */
    public static final long FAIL_RETRY_MS = 30_000;
    /** An answer that never comes frees its UUIDs after this. */
    public static final long INFLIGHT_TIMEOUT_MS = 30_000;
    static final int MAX_CACHE = 4_096;

    /** Sends one lookup; returns the request id, or null when it couldn't be sent (launcher offline). */
    public interface Sender { String send(List<String> undashedUuids); }

    private static final class Entry {
        final BridgeMessages.PkPlayer player; // null = not a PK player
        final long at;
        Entry(BridgeMessages.PkPlayer player, long at) { this.player = player; this.at = at; }
    }

    private record Pending(List<UUID> uuids, long sentAt) {}

    private final Sender sender;
    private final Map<UUID, Entry> cache = new HashMap<>();
    private final Set<UUID> wanted = new LinkedHashSet<>();
    private final Set<UUID> inflightUuids = new java.util.HashSet<>();
    private final Map<String, Pending> inflight = new HashMap<>();
    private long lastSend = Long.MIN_VALUE / 4;
    private long retryAfter = Long.MIN_VALUE / 4;
    private int revision;

    public PkLookup(Sender sender) { this.sender = sender; }

    /** The PK player for this UUID, or null (not PK, or not known yet). Stale answers stay until refreshed. */
    public BridgeMessages.PkPlayer get(UUID uuid) {
        Entry e = cache.get(uuid);
        return e == null ? null : e.player;
    }

    /** True once an answer (hit or miss) is cached for this UUID. */
    public boolean known(UUID uuid) { return cache.containsKey(uuid); }

    /** Changes whenever cached answers change. */
    public int revision() { return revision; }

    /** Marks a UUID seen in the world or tab list; it is looked up in the next batch unless cached and fresh. */
    public void want(UUID uuid, long now) {
        if (uuid == null) return;
        Entry e = cache.get(uuid);
        if (e != null && now - e.at < (e.player != null ? HIT_TTL_MS : TTL_MS)) return;
        if (inflightUuids.contains(uuid)) return;
        wanted.add(uuid);
    }

    public int wantedCount() { return wanted.size(); }

    public int inflightCount() { return inflight.size(); }

    /** Sends the next batch when allowed. Returns true when a request went out. */
    public boolean tick(long now) {
        if (!inflight.isEmpty()) {
            Iterator<Map.Entry<String, Pending>> it = inflight.entrySet().iterator();
            while (it.hasNext()) {
                Pending p = it.next().getValue();
                if (now - p.sentAt >= INFLIGHT_TIMEOUT_MS) {
                    it.remove();
                    for (UUID u : p.uuids) { inflightUuids.remove(u); wanted.add(u); }
                }
            }
        }
        if (wanted.isEmpty() || now - lastSend < BATCH_INTERVAL_MS || now < retryAfter) return false;
        List<UUID> batch = new ArrayList<>(Math.min(wanted.size(), BridgeMessages.MAX_LOOKUP_UUIDS));
        List<String> ids = new ArrayList<>(batch.size());
        for (UUID u : wanted) {
            if (batch.size() >= BridgeMessages.MAX_LOOKUP_UUIDS) break;
            batch.add(u);
            ids.add(BridgeMessages.undashed(u));
        }
        String id = sender.send(ids);
        if (id == null) return false; // offline: keep them wanted, try again next tick
        lastSend = now;
        batch.forEach(wanted::remove);
        inflightUuids.addAll(batch);
        inflight.put(id, new Pending(batch, now));
        return true;
    }

    /** Applies a pk.players answer: listed UUIDs are PK players, the other asked ones are cached as misses. */
    public void onPlayers(BridgeMessages.PkPlayers answer, long now) {
        Pending p = answer.id() == null ? null : inflight.remove(answer.id());
        if (p == null) return; // an answer we didn't ask for (or one that timed out): ignore it
        Set<UUID> hits = new java.util.HashSet<>();
        for (BridgeMessages.PkPlayer pl : answer.players()) {
            if (!p.uuids.contains(pl.uuid())) continue; // only what we asked about
            cache.put(pl.uuid(), new Entry(pl, now));
            hits.add(pl.uuid());
        }
        for (UUID u : p.uuids) {
            inflightUuids.remove(u);
            wanted.remove(u);
            if (!hits.contains(u)) cache.put(u, new Entry(null, now));
        }
        prune(now);
        revision++;
    }

    /** lookup_failed / too_many / bad_uuid for a request: its UUIDs go back to the queue after a pause. */
    public void onFailed(String id, long now) {
        Pending p = id == null ? null : inflight.remove(id);
        if (p != null) for (UUID u : p.uuids) { inflightUuids.remove(u); wanted.add(u); }
        retryAfter = now + FAIL_RETRY_MS;
    }

    /** Launcher went away: answers still pending will never come. */
    public void onOffline() {
        for (Pending p : inflight.values()) for (UUID u : p.uuids) wanted.add(u);
        inflight.clear();
        inflightUuids.clear();
    }

    /** Pushes an entry directly (own profile, tests). */
    public void put(BridgeMessages.PkPlayer player, long now) {
        cache.put(player.uuid(), new Entry(player, now));
        revision++;
    }

    public void clear() {
        cache.clear(); wanted.clear(); inflight.clear(); inflightUuids.clear();
        revision++;
    }

    private void prune(long now) {
        if (cache.size() <= MAX_CACHE) return;
        cache.values().removeIf(e -> now - e.at >= TTL_MS);
        if (cache.size() > MAX_CACHE) cache.clear();
    }
}
