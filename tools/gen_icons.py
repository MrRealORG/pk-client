"""16x16 pixel icons (white on transparent, tinted in game). Order must match ui/Icons.java."""
from PIL import Image, ImageDraw
W = (255, 255, 255, 255)
icons = []
def new():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); return im, ImageDraw.Draw(im)
# 0 home
im, d = new(); d.polygon([(8,2),(1,8),(3,8),(3,14),(13,14),(13,8),(15,8)], fill=W); d.rectangle([7,10,9,14], fill=(0,0,0,0)); icons.append(im)
# 1 mods (puzzle/box)
im, d = new(); d.rectangle([2,4,13,14], fill=W); d.rectangle([4,6,11,12], fill=(0,0,0,0)); d.rectangle([6,1,9,4], fill=W); icons.append(im)
# 2 shaders (sun)
im, d = new(); d.ellipse([4,4,11,11], fill=W)
for x,y in [(7,0),(7,13),(0,7),(13,7)]: d.rectangle([x,y,x+1,y+2] if y in (0,13) else [x,y,x+2,y+1], fill=W)
for x,y in [(2,2),(12,2),(2,12),(12,12)]: d.rectangle([x,y,x+1,y+1], fill=W)
icons.append(im)
# 3 packs (stacked squares)
im, d = new(); d.rectangle([5,1,14,10], outline=W); d.rectangle([1,5,10,14], fill=W); icons.append(im)
# 4 skins (person)
im, d = new(); d.rectangle([5,1,10,6], fill=W); d.rectangle([3,8,12,11], fill=W); d.rectangle([5,12,7,15], fill=W); d.rectangle([8,12,10,15], fill=W); icons.append(im)
# 5 accounts (two heads)
im, d = new(); d.rectangle([2,3,6,7], fill=W); d.rectangle([1,9,7,13], fill=W); d.rectangle([9,3,13,7], fill=W); d.rectangle([8,9,14,13], fill=W); icons.append(im)
# 6 visuals (eye)
im, d = new(); d.ellipse([1,4,14,11], fill=W); d.ellipse([5,5,10,10], fill=(0,0,0,0)); d.rectangle([7,7,8,8], fill=W); icons.append(im)
# 7 performance (bolt)
im, d = new(); d.polygon([(9,1),(3,9),(7,9),(6,15),(13,6),(9,6),(11,1)], fill=W); icons.append(im)
# 8 hud (window with blocks)
im, d = new(); d.rectangle([1,2,14,13], outline=W); d.rectangle([3,4,6,6], fill=W); d.rectangle([9,10,12,11], fill=W); icons.append(im)
# 9 pvp (sword)
im, d = new()
for i in range(9): d.rectangle([5+i,1+i- 0,6+i,2+i], fill=W) if False else None
d.line([(13,2),(5,10)], fill=W, width=2); d.line([(3,8),(8,13)], fill=W, width=2); d.rectangle([1,13,3,15], fill=W); icons.append(im)
# 10 voice (mic)
im, d = new(); d.rounded_rectangle([5,1,10,9], radius=2, fill=W); d.arc([2,4,13,12], 0, 180, fill=W, width=1); d.rectangle([7,12,8,14], fill=W); d.rectangle([5,14,10,14], fill=W); icons.append(im)
# 11 friends (chat bubbles)
im, d = new(); d.rectangle([1,2,10,8], fill=W); d.rectangle([2,9,3,10], fill=W); d.rectangle([6,7,14,12], outline=W); d.rectangle([12,13,13,14], fill=W); icons.append(im)
# 12 settings (gear)
im, d = new(); d.ellipse([3,3,12,12], fill=W); d.ellipse([6,6,9,9], fill=(0,0,0,0))
for b in ([7,0,8,3],[7,12,8,15],[0,7,3,8],[12,7,15,8],[2,2,4,4],[11,11,13,13],[11,2,13,4],[2,11,4,13]): d.rectangle(b, fill=W)
d.ellipse([6,6,9,9], fill=(0,0,0,0)); icons.append(im)
# 13 search
im, d = new(); d.ellipse([1,1,10,10], outline=W, width=2); d.line([(9,9),(14,14)], fill=W, width=2); icons.append(im)
# 14 play
im, d = new(); d.polygon([(4,2),(13,8),(4,14)], fill=W); icons.append(im)
# 15 server
im, d = new(); d.rectangle([2,2,13,6], fill=W); d.rectangle([2,9,13,13], fill=W); d.rectangle([4,4,5,4], fill=(0,0,0,0)); d.rectangle([4,11,5,11], fill=(0,0,0,0)); icons.append(im)
# 16 coin
im, d = new(); d.ellipse([1,1,14,14], fill=W); d.ellipse([3,3,12,12], fill=(0,0,0,0)); d.rectangle([6,5,7,10], fill=W); d.rectangle([8,5,9,5], fill=W); d.rectangle([10,6,10,7], fill=W); d.rectangle([8,8,9,8], fill=W); icons.append(im)
# 17 power (quit)
im, d = new(); d.arc([2,3,13,14], 300, 240, fill=W, width=2); d.rectangle([7,1,8,7], fill=W); icons.append(im)
sheet = Image.new("RGBA", (16*32, 16), (0,0,0,0))
for i, ic in enumerate(icons): sheet.paste(ic, (i*16, 0), ic)
sheet.save("src/main/resources/assets/pk-client/textures/gui/icons.png")
sheet.crop((0,0,16*len(icons),16)).resize((16*len(icons)*8, 128), Image.NEAREST).save("/tmp/icons_preview.png")
print(sheet.size)
