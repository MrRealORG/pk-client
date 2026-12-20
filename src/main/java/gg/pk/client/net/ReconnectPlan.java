package gg.pk.client.net;

/**
 * Auto reconnect timing (pure, unit-tested). Tries a few times with a growing wait, then gives up and leaves the
 * Reconnect button for the player. Never reconnects after a kick or ban message that says not to come back.
 */
public final class ReconnectPlan {
    private ReconnectPlan() {}

    public static final int MAX_TRIES = 3;

    /** Seconds before try number {@code attempt} (0-based): base, base*2, base*3. -1 when out of tries. */
    public static int delaySeconds(int base, int attempt) {
        if (attempt < 0 || attempt >= MAX_TRIES) return -1;
        int b = Math.max(3, Math.min(30, base));
        return b * (attempt + 1);
    }

    /** Disconnect reasons we must not auto-retry (bans, whitelist, duplicate login, outdated client, kicked by staff). */
    public static boolean allowedFor(String reason) {
        if (reason == null) return true;
        String r = reason.toLowerCase(java.util.Locale.ROOT);
        String[] stop = {"ban", "whitelist", "white-list", "logged in from another location", "outdated", "kicked",
                "blacklist", "not allowed", "you are not white", "duplicate"};
        for (String s : stop) if (r.contains(s)) return false;
        return true;
    }
}
