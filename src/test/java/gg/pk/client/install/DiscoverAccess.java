package gg.pk.client.install;

/** Test access to package-private helpers. */
public final class DiscoverAccess {
    public static String facets(Discover.Kind k, String v) { return Discover.facets(k, v); }
    public static boolean safeName(String n, String f) { return Discover.safeName(n, f); }
    public static java.util.List<Discover.Hit> parse(String json) {
        return Discover.parseHits(com.google.gson.JsonParser.parseString(json).getAsJsonObject());
    }
}
