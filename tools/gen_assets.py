"""Generates PK Client GUI textures. Run: python3 tools/gen_assets.py <Inter-Bold.ttf> <Inter-SemiBold.ttf> <mark.png>"""
import sys
from PIL import Image, ImageDraw, ImageFont
bold, semi, mark_path = sys.argv[1:4]
OUT = "src/main/resources/assets/pk-client/"
WHITE = (255, 255, 255, 255)
MUTED = (160, 164, 172, 255)

mark = Image.open(mark_path).convert("RGBA")
# mod icon (square)
icon = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
m = mark.resize((224, 256), Image.LANCZOS)
icon.paste(m, (16, 0), m)
icon.save(OUT + "icon.png")
# mark used in menus (64px tall)
m64 = mark.resize((56, 64), Image.LANCZOS)
c = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); c.paste(m64, (4, 0), m64)
c.save(OUT + "textures/gui/mark.png")

# loading-screen wordmark: [mark] PK LAUNCHER · PK Client   (white, transparent bg), 4x scale for crispness
H = 96
fb = ImageFont.truetype(bold, 64)
fs = ImageFont.truetype(semi, 52)
t1, t2 = "PK LAUNCHER", "  \u00b7  PK Client"
w1 = int(fb.getlength(t1)); w2 = int(fs.getlength(t2))
mk = mark.resize((int(H * 224 / 256), H), Image.LANCZOS)
gap = 28
W = mk.width + gap + w1 + w2 + 8
W += (4 - W % 4) % 4
img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
img.paste(mk, (0, 0), mk)
d = ImageDraw.Draw(img)
x = mk.width + gap
d.text((x, H // 2), t1, font=fb, fill=WHITE, anchor="lm")
d.text((x + w1, H // 2), t2, font=fs, fill=MUTED, anchor="lm")
img.save(OUT + "textures/gui/splash_wordmark.png")
print("wordmark", img.size)

# step labels + digits atlas for the splash (fonts are not loaded yet during the first reload)
labels = ["Loading game", "Loading resources", "Almost ready"]
fl = ImageFont.truetype(semi, 40)
LH = 56
LW = max(int(fl.getlength(s)) for s in labels) + 8
LW += (4 - LW % 4) % 4
atlas = Image.new("RGBA", (LW, LH * len(labels)), (0, 0, 0, 0))
d = ImageDraw.Draw(atlas)
widths = []
for i, s in enumerate(labels):
    d.text((0, i * LH + LH // 2), s, font=fl, fill=WHITE, anchor="lm")
    widths.append(int(fl.getlength(s)))
atlas.save(OUT + "textures/gui/splash_labels.png")
print("labels", atlas.size, widths)

glyphs = "0123456789%"
CW = 32
dg = Image.new("RGBA", (CW * len(glyphs), LH), (0, 0, 0, 0))
d = ImageDraw.Draw(dg)
gw = []
for i, g in enumerate(glyphs):
    d.text((i * CW, LH // 2), g, font=fl, fill=WHITE, anchor="lm")
    gw.append(int(fl.getlength(g)))
dg.save(OUT + "textures/gui/splash_digits.png")
print("digits", dg.size, gw)
