"""PK Look: retextures vanilla GUI sprites so every game menu matches PK. Solid colours, 1px borders, no gradients.
Output: src/main/resources/resourcepacks/pk-look/ (a built-in resource pack, on by default)."""
import json, os, shutil
from PIL import Image
ROOT = "src/main/resources/resourcepacks/pk-look"
W = ROOT + "/assets/minecraft/textures/gui/sprites/widget"
G = ROOT + "/assets/minecraft/textures/gui"
shutil.rmtree(ROOT, ignore_errors=True)
os.makedirs(W); os.makedirs(G, exist_ok=True)

def hexc(h, a=255): h = h.lstrip('#'); return (int(h[0:2],16), int(h[2:4],16), int(h[4:6],16), a)
BG, PANEL, RAISED, BORDER, DARK = hexc('1B1D21'), hexc('25282D'), hexc('2F3238'), hexc('3B3E45'), hexc('141619')
ACCENT, ACCENT_HI, WHITE, MUTED = hexc('F2333F'), hexc('FF4D58'), hexc('FFFFFF'), hexc('9CA0A8')
CLEAR = (0,0,0,0)

def box(w, h, fill, border=None, trim=True, top=None, bottom_line=None):
    im = Image.new("RGBA", (w, h), fill)
    px = im.load()
    if border:
        for x in range(w): px[x,0] = border; px[x,h-1] = border
        for y in range(h): px[0,y] = border; px[w-1,y] = border
    if top:
        for x in range(w):
            for y in range(top[1]): px[x,y] = top[0]
    if bottom_line:
        for x in range(w): px[x,h-1] = bottom_line
    if trim:
        for (x,y) in [(0,0),(w-1,0),(0,h-1),(w-1,h-1)]: px[x,y] = CLEAR
    return im

def save(img, name, scaling, folder=W):
    img.save(f"{folder}/{name}.png")
    if scaling: json.dump({"gui": {"scaling": scaling}}, open(f"{folder}/{name}.png.mcmeta", "w"))

ns = lambda w, h, b: {"type": "nine_slice", "width": w, "height": h, "border": b}
# buttons: rounded, see-through dark glass like the PK main menu; hover brightens with a thin white edge
def glass(w, h, fill, edge=None):
    im = Image.new("RGBA", (w, h), fill); px = im.load()
    if edge:
        for x in range(w): px[x,0] = edge; px[x,h-1] = edge
        for y in range(h): px[0,y] = edge; px[w-1,y] = edge
    # 2px rounded corners
    for (cx, cy, dx, dy) in [(0,0,1,1),(w-1,0,-1,1),(0,h-1,1,-1),(w-1,h-1,-1,-1)]:
        px[cx,cy] = CLEAR
        px[cx+dx,cy] = edge or fill if edge else fill
        px[cx,cy+dy] = edge or fill if edge else fill
        if edge: px[cx+dx,cy+dy] = edge
    return im
save(glass(200, 20, (14,15,18,120), (255,255,255,40)), "button", ns(200, 20, 3))
save(glass(200, 20, (60,62,68,170), (255,255,255,120)), "button_highlighted", ns(200, 20, 3))
save(glass(200, 20, (14,15,18,70), (255,255,255,18)), "button_disabled", ns(200, 20, 3))
# sliders
save(glass(200, 20, (14,15,18,120), (255,255,255,40)), "slider", ns(200, 20, 3))
save(glass(200, 20, (14,15,18,150), (255,255,255,120)), "slider_highlighted", ns(200, 20, 3))
hb = {"left": 2, "top": 2, "right": 2, "bottom": 3}
save(box(8, 20, hexc('E6E6E6'), hexc('B9BCC2')), "slider_handle", ns(8, 20, hb))
save(box(8, 20, ACCENT, ACCENT_HI), "slider_handle_highlighted", ns(8, 20, hb))
# text fields
save(box(200, 20, DARK, BORDER, trim=False), "text_field", ns(200, 20, 1))
save(box(200, 20, DARK, ACCENT, trim=False), "text_field_highlighted", ns(200, 20, 1))
# tabs (bottom border 0 in vanilla scaling)
tb = {"left": 2, "top": 2, "right": 2, "bottom": 0}
save(box(130, 24, PANEL, BORDER, trim=False), "tab", ns(130, 24, tb))
save(box(130, 24, RAISED, BORDER, trim=False), "tab_highlighted", ns(130, 24, tb))
save(box(130, 24, RAISED, BORDER, trim=False, top=(ACCENT, 2)), "tab_selected", ns(130, 24, tb))
save(box(130, 24, hexc('383B42'), BORDER, trim=False, top=(ACCENT, 2)), "tab_selected_highlighted", ns(130, 24, tb))
# scroller
save(box(6, 32, hexc('5A5E66'), None), "scroller", ns(6, 32, 1))
save(box(6, 32, DARK, None, trim=False), "scroller_background", ns(6, 32, 1))
# menu backgrounds (tiled, translucent so the blurred world shows through)
Image.new("RGBA", (16, 16), hexc('1B1D21', 205)).save(G + "/menu_background.png")
Image.new("RGBA", (16, 16), hexc('101113', 150)).save(G + "/inworld_menu_background.png")
Image.new("RGBA", (16, 16), hexc('15171A', 170)).save(G + "/menu_list_background.png")
Image.new("RGBA", (16, 16), hexc('101113', 120)).save(G + "/inworld_menu_list_background.png")
Image.new("RGBA", (16, 16), hexc('15171A', 215)).save(G + "/tab_header_background.png")
for name in ["header_separator", "footer_separator", "inworld_header_separator", "inworld_footer_separator"]:
    im = Image.new("RGBA", (32, 2), CLEAR); px = im.load()
    for x in range(32): px[x, 0 if "header" in name else 1] = BORDER
    im.save(G + f"/{name}.png")
json.dump({"pack": {"pack_format": 46, "description": "PK Look: every menu in PK style"}}, open(ROOT + "/pack.mcmeta", "w"), indent=2)
shutil.copy("src/main/resources/assets/pk-client/textures/gui/mark.png", ROOT + "/pack.png")
print("ok")
