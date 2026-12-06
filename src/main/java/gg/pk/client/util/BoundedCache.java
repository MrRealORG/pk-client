package gg.pk.client.util;

import java.util.HashMap;

/**
 * Tiny bounded cache for render-path lookups (text widths, styled text). A hit costs one HashMap lookup and no
 * allocation; when it grows past its limit it is simply cleared (HUD strings repeat, so it refills at once).
 * Client thread only.
 */
public final class BoundedCache<K, V> {
    private final HashMap<K, V> map;
    private final int limit;

    public BoundedCache(int limit) {
        this.limit = Math.max(1, limit);
        this.map = new HashMap<>(Math.min(this.limit, 256) * 2);
    }

    public V get(K key) { return map.get(key); }

    public void put(K key, V value) {
        if (map.size() >= limit && !map.containsKey(key)) map.clear();
        map.put(key, value);
    }

    public int size() { return map.size(); }

    public void clear() { map.clear(); }
}
