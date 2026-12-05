#!/usr/bin/env python3
"""PK Pixel icon set: every icon is hand-drawn here as a 12x12 ASCII glyph (original PK art, no third-party assets).

Outputs (run from the repo root:  python3 tools/gen_pk_icons.py):
  src/main/resources/assets/pk-client/textures/gui/pk_icons32.png   32x32 tiles, 16 per row (bevelled tile in the
                                                                    category accent + glyph at 2x)
  src/main/resources/assets/pk-client/textures/gui/pk_icons16.png   16x16 glyphs, 16 per row (transparent background)
  src/main/java/gg/pk/client/ui/PkIcons.java                        generated index constants

Rules (docs/CLIENT.md 3.5): 1-px dark outline, few flat tones, no anti-aliasing, no gradients.
Needs Pillow.
"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src/main/resources/assets/pk-client/textures/gui")
JAVA = os.path.join(ROOT, "src/main/java/gg/pk/client/ui/PkIcons.java")

# PK Pixel palette
PAL = {
    "K": (0x12, 0x13, 0x16, 255),   # outline
    "W": (0xFF, 0xFF, 0xFF, 255),
    "L": (0xC9, 0xCA, 0xD3, 255),
    "M": (0x8E, 0x8F, 0x9D, 255),   # muted
    "R": (0xF2, 0x33, 0x3F, 255),   # PK red
    "D": (0xAE, 0x25, 0x2D, 255),   # dark red
    "G": (0xF5, 0xC0, 0x2E, 255),   # gold
    "N": (0x2F, 0xA3, 0x5A, 255),   # green
    "B": (0x35, 0xC3, 0xF3, 255),   # sky blue
    "O": (0xFF, 0x8A, 0x2A, 255),   # orange
    "T": (0x8A, 0x5A, 0x35, 255),   # dirt brown
    "P": (0xFF, 0x5F, 0xA2, 255),   # pink
}

# one bright accent per category (tile colour of the 32x32 icons)
CATEGORY = {
    "all": (0xF2, 0x33, 0x3F),
    "hud": (0x35, 0xC3, 0xF3),
    "combat": (0xF2, 0x33, 0x3F),
    "visual": (0xF5, 0xC0, 0x2E),
    "world": (0x2F, 0xA3, 0x5A),
    "utility": (0xFF, 0x8A, 0x2A),
    "social": (0xFF, 0x5F, 0xA2),
}

G = {}


def glyph(name, cat, art):
    rows = [r.strip() for r in art.strip("\n").split("\n")]
    rows = [(r + "............")[:12] for r in rows]
    rows = (rows + ["............"] * 12)[:12]
    G[name] = (cat, rows)


glyph("fps", "hud", """
............
.KKKKKKKKKK.
.KWWWWWWWWK.
.KWKKKKKKWK.
.KWKNKKKKWK.
.KWKNKNKKWK.
.KWKNKNKNWK.
.KWWWWWWWWK.
.KKKKKKKKKK.
....KWWK....
...KKKKKK...
""")
glyph("cps", "hud", """
....KKKK....
...KWWKWK...
..KWWWKWWK..
..KGGWKWWK..
..KGGWKWWK..
..KKKKKKKK..
..KWWWWWWK..
..KWWWWWWK..
..KWWWWWWK..
...KWWWWK...
....KKKK....
""")
glyph("keystrokes", "hud", """
............
....KKKK....
....KWWK....
....KWWK....
KKKKKKKKKKKK
KWWKKGGKKWWK
KWWKKGGKKWWK
KKKKKKKKKKKK
............
.KKKKKKKKKK.
.KWWWWWWWWK.
.KKKKKKKKKK.
""")
glyph("armor", "hud", """
............
.KKK....KKK.
.KLWK..KWLK.
.KLWWKKWWLK.
..KLWWWWLK..
..KLWWWWLK..
..KLWGGWLK..
..KLWWWWLK..
..KLWWWWLK..
..KLLLLLLK..
..KKKKKKKK..
""")
glyph("potions", "hud", """
....KKKK....
....KLLK....
.....KK.....
....KWWK....
...KWWWWK...
..KWRRRRWK..
..KRRWRRRK..
..KRRRRRRK..
..KRRRRWRK..
...KRRRRK...
....KKKK....
""")
glyph("coords", "hud", """
.....KK.....
....KRRK....
...KRRRRK...
...KRWWRK...
...KRWWRK...
...KRRRRK...
....KRRK....
....KRRK....
.....KK.....
..KKKKKKKK..
.KWWWWWWWWK.
..KKKKKKKK..
""")
glyph("ping", "hud", """
............
.........KK.
........KNNK
........KNNK
.....KK.KNNK
....KNNKKNNK
....KNNKKNNK
.KK.KNNKKNNK
KNNKKNNKKNNK
KNNKKNNKKNNK
KNNKKNNKKNNK
KKKKKKKKKKKK
""")
glyph("clock", "hud", """
...KKKKKK...
..KWWWWWWK..
.KWWWKWWWWK.
KWWWWKWWWWWK
KWWWWKWWWWWK
KWWWWKKKKWWK
KWWWWWWWWWWK
KWWWWWWWWWWK
.KWWWWWWWWK.
..KWWWWWWK..
...KKKKKK...
""")
glyph("reach", "combat", """
..........KK
.........KWK
........KWLK
.......KWLK.
......KWLK..
..K..KWLK...
..KKKWLK....
...KGKK.....
..KGKGK.....
.KGK.KK.....
KGK.........
KK..........
""")
glyph("crosshair", "combat", """
.....KK.....
....KWWK....
....KWWK....
....KWWK....
.KKK.KK.KKK.
KWWWKRRKWWWK
KWWWKRRKWWWK
.KKK.KK.KKK.
....KWWK....
....KWWK....
....KWWK....
.....KK.....
""")
glyph("zoom", "utility", """
..KKKKK.....
.KWWWWWK....
KWBBWWWWK...
KWBWWWWWK...
KWWWWWWWK...
KWWWWWWWK...
.KWWWWWK....
..KKKKKKK...
.......KGK..
........KGK.
.........KGK
..........KK
""")
glyph("freelook", "utility", """
............
............
...KKKKKK...
..KWWWWWWK..
.KWWKKKKWWK.
KWWKBBWBKWWK
KWWKBBBBKWWK
.KWWKKKKWWK.
..KWWWWWWK..
...KKKKKK...
""")
glyph("fullbright", "visual", """
.....KK.....
..K..KK..K..
...K....K...
....KKKK....
...KGGGGK...
KK.KGWGGK.KK
KK.KGGGGK.KK
...KGGGGK...
....KKKK....
...K....K...
..K..KK..K..
.....KK.....
""")
glyph("hitcolor", "combat", """
............
.KKK...KKK..
KRRRK.KRRRK.
KRWRRKRRRRK.
KRRRRRRRRRK.
KRRRRRRRRRK.
.KRRRRRRRK..
..KRRRRRK...
...KRRRK....
....KRK.....
.....K......
""")
glyph("outline", "visual", """
....KKKK....
..KKWWWWKK..
KKWWWWWWWWKK
KLLWWWWWWMMK
KLLLLWWMMMMK
KLLLLLMMMMMK
KLLLLLMMMMMK
KLLLLLMMMMMK
KLLLLLMMMMMK
.KKLLLMMMKK.
...KKLMKK...
.....KK.....
""")
glyph("lowfire", "visual", """
.....K......
....KOK.....
....KOOK....
...KOOOK.K..
..KOOGOOKOK.
..KOGGOOOOK.
.KOOGGGOOOK.
.KOGGWGGOOK.
.KOGWWWGOOK.
.KOGWWWGOK..
..KKKKKKKK..
""")
glyph("clearwater", "visual", """
.....KK.....
....KBBK....
....KBBK....
...KBBBBK...
..KBBBBBBK..
..KBWBBBBK..
.KBWBBBBBBK.
.KBWBBBBBBK.
.KBBBBBBBBK.
..KBBBBBBK..
...KKKKKK...
""")
glyph("itemphysics", "visual", """
............
....KKKK....
...KBWBBK...
..KBWBBBBK..
..KBBBBBBK..
...KBBBBK...
....KBBK....
.....KK.....
............
KKKKKKKKKKKK
KNNNNNNNNNNK
KKKKKKKKKKKK
""")
glyph("togglesprint", "utility", """
............
.KK...KK....
.KWK..KWK...
..KWK..KWK..
...KWK..KWK.
....KWK..KWK
....KWK..KWK
...KWK..KWK.
..KWK..KWK..
.KWK..KWK...
.KK...KK....
""")
glyph("togglesneak", "utility", """
............
..K......K..
.KWK....KWK.
..KWK..KWK..
...KWKKWK...
....KWWK....
.....KK.....
..K......K..
.KWK....KWK.
..KWK..KWK..
...KWKKWK...
....KKKK....
""")
glyph("autogg", "social", """
............
.KKKK..KKKK.
KWWWWKKWWWWK
KWKKKKKWKKKK
KWKWWKKWKWWK
KWKKWKKWKKWK
KWWWWKKWWWWK
.KKKK..KKKK.
............
...KGGGGK...
....KKKK....
""")
glyph("waypoints", "world", """
.K..........
KWKKKKKK....
KWKRRRRRK...
KWKRRRRRRK..
KWKRRRRRK...
KWKKKKKK....
KWK.........
KWK.........
KWK.........
KWK.........
KWK.........
KKK.........
""")
glyph("screenshots", "utility", """
............
....KKKK....
.KKKWWWWKKK.
KWWWWWWWWWWK
KWWWKKKKWWGK
KWWKBBBBKWWK
KWWKBWBBKWWK
KWWKBBBBKWWK
KWWWKKKKWWWK
KWWWWWWWWWWK
.KKKKKKKKKK.
""")
glyph("chat", "social", """
............
.KKKKKKKKKK.
KWWWWWWWWWWK
KWKKKKKKKKWK
KWWWWWWWWWWK
KWKKKKKKWWWK
KWWWWWWWWWWK
.KKKWWKKKKK.
...KWK......
...KK.......
""")
glyph("party", "social", """
............
..KKK..KKK..
.KWWWKKGGGK.
.KWWWKKGGGK.
.KWWWKKGGGK.
..KKK..KKK..
.KKKKKKKKKK.
KWWWWKKGGGGK
KWWWWKKGGGGK
KWWWWKKGGGGK
KKKKKKKKKKKK
""")
glyph("combo", "combat", """
......KKKK..
.....KGGK...
....KGGK....
...KGGK.....
..KGGGGGGK..
..KKKKGGK...
.....KGK....
....KGK.....
...KGK......
...KK.......
""")
glyph("speed", "hud", """
............
...KKKKKK...
..KWWWWWWK..
.KWKWWWWKWK.
KWWWWWWWRWWK
KWKWWWWRWKWK
KWWWWWKWWWWK
KWWWWWWWWWWK
.KKKKKKKKKK.
""")
glyph("compass", "hud", """
...KKKKKK...
..KWWRWWWK..
.KWWWRRWWWK.
KWWWWRRWWWWK
KWWWWRRWWWWK
KWWWWKKWWWWK
KWWWWMMWWWWK
KWWWWMMWWWWK
.KWWWMWWWWK.
..KWWWWWWK..
...KKKKKK...
""")
glyph("memory", "hud", """
............
..K.K.K.K...
.KKKKKKKKK..
KKWWWWWWWKK.
.KWNNNNNWK..
KKWNWWWNWKK.
.KWNWWWNWK..
KKWNNNNNWKK.
.KWWWWWWWK..
.KKKKKKKKK..
..K.K.K.K...
""")
glyph("server", "hud", """
............
KKKKKKKKKKKK
KWWWWWWWNWWK
KKKKKKKKKKKK
KWWWWWWWNWWK
KKKKKKKKKKKK
KWWWWWWWGWWK
KKKKKKKKKKKK
.....KK.....
..KKKKKKKK..
""")
glyph("day", "world", """
............
....KKKK....
...KGGGGK...
..KGGGGGGK..
..KGGWGGGK..
..KGGGGGGK..
...KGGGGK...
....KKKK....
............
KKKKKKKKKKKK
KNNNNNNNNNNK
KKKKKKKKKKKK
""")
glyph("items", "hud", """
........KKKK
........KWWK
.......KWLWK
......KWLKKK
.....KWLK...
....KWLK....
.K.KWLK.....
KGKWLK......
.KGLK.......
.KGGK.......
KGKKGK......
KK...K......
""")
glyph("filter", "visual", """
...KKKKKK...
..KWWWWWWK..
.KWRRWWBBWK.
KWWRRWWBBWWK
KWWWWWWWWWWK
KWGGWWWKKKWK
KWGGWWKWWWKK
.KWWWWKWWWK.
..KWWWWKKK..
...KKKKKK...
""")
glyph("themes", "visual", """
KKKKKKKKKKKK
KBBBBBBBGGBK
KBBBBBBBGGBK
KBBBBBBBBBBK
KBBBKBBBBBBK
KBBKNKBBKBBK
KBKNNNKKNKBK
KKNNNNNNNNKK
KNNNNNNNNNNK
KKKKKKKKKKKK
""")
glyph("keysounds", "utility", """
.....KKKKKK.
.....KWWWWK.
.....KWKKWK.
.....KWK.KWK
.....KWK..K.
.....KWK....
..KKKKWK....
.KWWWWWK....
.KWWWWWK....
..KKKKK.....
""")
glyph("star", "all", """
.....KK.....
....KGGK....
....KGGK....
KKKKKGGKKKKK
KGGGGWGGGGGK
.KGGGGGGGGK.
..KGGGGGGK..
..KGGKKGGK..
.KGGK..KGGK.
.KKK....KKK.
""")
glyph("gear", "utility", """
....KKKK....
.KK.KWWK.KK.
.KWKKWWKKWK.
..KWWWWWWK..
KKKWWKKWWKKK
KWWWK..KWWWK
KWWWK..KWWWK
KKKWWKKWWKKK
..KWWWWWWK..
.KWKKWWKKWK.
.KK.KWWK.KK.
....KKKK....
""")
glyph("grid", "all", """
KKKKK..KKKKK
KWWWK..KWWWK
KWWWK..KWWWK
KWWWK..KWWWK
KKKKK..KKKKK
............
............
KKKKK..KKKKK
KWWWK..KWWWK
KWWWK..KWWWK
KWWWK..KWWWK
KKKKK..KKKKK
""")
glyph("world", "world", """
KKKKKKKKKKKK
KNNNNNNNNNNK
KNNNNNNNNNNK
KNTTNNTNTTNK
KTTTTTTTTTTK
KTTMTTTTMTTK
KTTTTTTTTTTK
KTTTTMTTTTTK
KTTTTTTTTTTK
KKKKKKKKKKKK
""")
glyph("hud", "hud", """
KKKKKKKKKKKK
KWWWWWWWWWWK
KWBBWWWWWGWK
KWWWWWWWWWWK
KWWWWWWWWWWK
KWWWWWWWWWWK
KWWWWWWWWWWK
KWNNWWWWWWWK
KWWWWWWWRRWK
KWWWWWWWWWWK
KKKKKKKKKKKK
""")
glyph("search", "all", """
..KKKKK.....
.KWWWWWK....
KWWWWWWWK...
KWWWWWWWK...
KWWWWWWWK...
KWWWWWWWK...
.KWWWWWK....
..KKKKKKK...
.......KWK..
........KWK.
.........KWK
..........KK
""")
glyph("pk", "all", """
KKKKKKKKKKKK
KWWWWKKWKKWK
KWKKWKKWKWKK
KWKKWKKWWKKK
KWWWWKKWWKKK
KWKKKKKWKWKK
KWKKKKKWKKWK
KKKKKKKKKKKK
""")

# ---- client-polish round (2026-12-05): appended so existing icon indices stay the same
glyph("motionblur", "visual", """
............
..KKKKKK....
.KMMMKWWK...
KLLLLKWWWK..
.KMMMKWWWWK.
KLLLLKWWWWK.
.KMMMKWWWWK.
KLLLLKWWWK..
.KMMMKWWK...
..KKKKKK....
............
""")
glyph("totem", "combat", """
....KKKK....
...KGGGGK...
...KGKGKK...
...KGGGGK...
..KKKGGKKK..
.KGGKGGKGGK.
.KKKGGGGKKK.
...KGNNGK...
...KGGGGK...
...KGKKGK...
...KKKKKK...
""")
glyph("totempop", "combat", """
.K........K.
..K.KKKK.K..
...KGGGGK...
.K.KGKGKK.K.
...KGGGGK...
KKKKKGGKKKKK
.KGGKGGKGGK.
.KKKGGGGKKK.
...KGRRGK...
...KGGGGK...
...KKKKKK...
""")
glyph("lowtotem", "combat", """
....KKKK....
...KGGGGK...
...KGKGKK...
...KGGGGK...
..KKKGGKKK..
.KGGKGGKGGK.
.KKKKKKKKKK.
.KRRRRRRRRK.
.KRRRKWRRRK.
.KRRRRRRRRK.
.KKKKKKKKKK.
""")
glyph("particles", "visual", """
.W.......L..
......W.....
..L.........
.......KKK..
...W..KWWWK.
......KWWWK.
.L....KWWWK.
.......KKK..
..W.........
......L...W.
....W.......
""")

ORDER = list(G.keys())
COLS = 16


def mix(c, t, f):
    return tuple(int(round(c[i] + (t[i] - c[i]) * f)) for i in range(3))


def tile32(img, ox, oy, accent):
    hi = mix(accent, (255, 255, 255), 0.35)
    lo = mix(accent, (0, 0, 0), 0.40)
    k = PAL["K"][:3]
    px = img.load()
    for y in range(32):
        for x in range(32):
            corner = (x in (0, 31) and y in (0, 1, 30, 31)) or (y in (0, 31) and x in (0, 1, 30, 31))
            if corner:
                continue
            edge = x in (0, 31) or y in (0, 31) or (x in (1, 30) and y in (1, 30))
            if edge:
                c = k
            elif y <= 2 or x <= 2:
                c = hi
            elif y >= 29 or x >= 29:
                c = lo
            else:
                c = accent
            px[ox + x, oy + y] = c + (255,)


def draw_glyph(img, ox, oy, rows, scale):
    px = img.load()
    for gy, row in enumerate(rows):
        for gx, ch in enumerate(row):
            if ch == ".":
                continue
            col = PAL[ch]
            for sy in range(scale):
                for sx in range(scale):
                    px[ox + gx * scale + sx, oy + gy * scale + sy] = col


def main():
    n = len(ORDER)
    rows = (n + COLS - 1) // COLS
    a32 = Image.new("RGBA", (COLS * 32, rows * 32), (0, 0, 0, 0))
    a16 = Image.new("RGBA", (COLS * 16, rows * 16), (0, 0, 0, 0))
    for i, name in enumerate(ORDER):
        cat, art = G[name]
        cx, cy = (i % COLS), (i // COLS)
        tile32(a32, cx * 32, cy * 32, CATEGORY[cat])
        draw_glyph(a32, cx * 32 + 4, cy * 32 + 4, art, 2)
        draw_glyph(a16, cx * 16 + 2, cy * 16 + 2, art, 1)
    os.makedirs(TEX, exist_ok=True)
    a32.save(os.path.join(TEX, "pk_icons32.png"))
    a16.save(os.path.join(TEX, "pk_icons16.png"))
    lines = [
        "package gg.pk.client.ui;",
        "",
        "/** GENERATED by tools/gen_pk_icons.py - do not edit. Index into pk_icons32.png / pk_icons16.png (16 per row). */",
        "public final class PkIcons {",
        "    private PkIcons() {}",
        "    public static final int COLUMNS = %d, ROWS = %d, COUNT = %d;" % (COLS, rows, n),
    ]
    for i, name in enumerate(ORDER):
        lines.append("    public static final int %s = %d;" % (name.upper(), i))
    lines.append("    public static final String[] NAMES = {%s};" % ", ".join('"%s"' % x for x in ORDER))
    lines.append("")
    lines.append("    /** Icon index by name, or -1. */")
    lines.append("    public static int byName(String name) {")
    lines.append("        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;")
    lines.append("        return -1;")
    lines.append("    }")
    lines.append("}")
    with open(JAVA, "w") as f:
        f.write("\n".join(lines) + "\n")
    print("icons:", n, "->", os.path.relpath(TEX, ROOT))


if __name__ == "__main__":
    main()
