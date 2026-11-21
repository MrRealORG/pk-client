package gg.pk.client.config;

/** Colour filter presets. Each is a 3x3 colour matrix applied after saturation/contrast/brightness. */
public enum ColorFilter {
    NONE("none", "None", new float[]{1, 0, 0, 0, 1, 0, 0, 0, 1}),
    VIVID("vivid", "Vivid", new float[]{1.12f, -0.06f, -0.06f, -0.06f, 1.12f, -0.06f, -0.06f, -0.06f, 1.12f}),
    WARM("warm", "Warm", new float[]{1.08f, 0, 0, 0, 1.0f, 0, 0, 0, 0.86f}),
    COOL("cool", "Cool", new float[]{0.9f, 0, 0, 0, 1.0f, 0, 0, 0, 1.1f}),
    SEPIA("sepia", "Sepia", new float[]{0.393f, 0.769f, 0.189f, 0.349f, 0.686f, 0.168f, 0.272f, 0.534f, 0.131f}),
    MONO("mono", "Black and white", new float[]{0.299f, 0.587f, 0.114f, 0.299f, 0.587f, 0.114f, 0.299f, 0.587f, 0.114f}),
    NIGHT("night", "Night", new float[]{0.75f, 0, 0, 0, 0.85f, 0, 0, 0, 1.05f}),
    PROTAN("protan", "Red-weak friendly", new float[]{0.567f, 0.433f, 0, 0.558f, 0.442f, 0, 0, 0.242f, 0.758f}),
    DEUTAN("deutan", "Green-weak friendly", new float[]{0.625f, 0.375f, 0, 0.7f, 0.3f, 0, 0, 0.3f, 0.7f});

    public final String id;
    public final String label;
    /** Row-major 3x3 matrix: out.r = m0*r + m1*g + m2*b, etc. */
    public final float[] matrix;

    ColorFilter(String id, String label, float[] matrix) {
        this.id = id;
        this.label = label;
        this.matrix = matrix;
    }

    public static ColorFilter byId(String id) {
        for (ColorFilter f : values()) if (f.id.equals(id)) return f;
        return NONE;
    }

    public static boolean isKnown(String id) {
        for (ColorFilter f : values()) if (f.id.equals(id)) return true;
        return false;
    }

    public ColorFilter next() { return values()[(ordinal() + 1) % values().length]; }
}
