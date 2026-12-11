#!/usr/bin/env python3
"""Draws the effect layers of the enchant roulette symbols (original pixel art, one per enchantment level).

The potato cannon itself is not drawn here: the game renders Create's own item between the two layers,
<name>_<level>_bg.png behind it and <name>_<level>.png in front. Needs Pillow."""
import math
import pathlib

from PIL import Image, ImageDraw

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/randomweapon/textures/gui/enchant"
OUTLINE = (38, 22, 14, 255)
COPPER, COPPER_L, COPPER_D = (212, 118, 70, 255), (248, 170, 112, 255), (146, 72, 44, 255)
WOOD, WOOD_D = (150, 100, 52, 255), (100, 64, 32, 255)
POTATO, POTATO_L, POTATO_D = (214, 170, 84, 255), (244, 214, 130, 255), (150, 108, 46, 255)
# one colour per level: the higher, the hotter
LEVEL = [(120, 190, 255), (90, 220, 120), (255, 205, 60), (255, 120, 40), (235, 60, 200)]
ROMAN = {1: "I", 2: "II", 3: "III", 4: "IV", 5: "V"}
GLYPH = {"I": ["111", "010", "010", "010", "111"], "V": ["10001", "10001", "01010", "01010", "00100"]}


def outline(layer):
    """Dark one pixel rim, so the drawing reads on the light reel."""
    a = layer.getchannel("A")
    out = Image.new("RGBA", layer.size)
    for y in range(32):
        for x in range(32):
            if a.getpixel((x, y)) == 0 and any(
                    0 <= x + dx < 32 and 0 <= y + dy < 32 and a.getpixel((x + dx, y + dy)) > 0
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out.putpixel((x, y), OUTLINE)
    out.alpha_composite(layer)
    return out


def part(img, draw):
    layer = Image.new("RGBA", (32, 32))
    draw(ImageDraw.Draw(layer))
    img.alpha_composite(outline(layer))


def potato(img, cx, cy, r=4):
    def draw(d):
        d.ellipse([cx - r, cy - r + 1, cx + r, cy + r - 1], fill=POTATO)
        d.point([(cx - r // 2, cy - r // 2), (cx - r // 2 + 1, cy - r // 2)], fill=POTATO_L)
        d.point([(cx + r // 2, cy), (cx - 1, cy + r // 2)], fill=POTATO_D)
    part(img, draw)


def burst(img, cx, cy, outer, inner, color, points=9):
    d = ImageDraw.Draw(img)
    pts = []
    for i in range(points * 2):
        r = outer if i % 2 == 0 else inner
        a = math.pi * i / points
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    d.polygon(pts, fill=color)


def numeral(img, level):
    text = ROMAN[level]
    width = sum(len(GLYPH[c][0]) + 1 for c in text) - 1
    x, y = 30 - width, 25
    d = ImageDraw.Draw(img)
    d.rectangle([x - 2, y - 2, x + width + 1, y + 6], fill=OUTLINE)
    d.rectangle([x - 1, y - 1, x + width, y + 5], fill=LEVEL[level - 1] + (255,))
    for c in text:
        for row, bits in enumerate(GLYPH[c]):
            for col, bit in enumerate(bits):
                if bit == "1":
                    d.point((x + col, y + row), fill=(20, 10, 6, 255))
        x += len(GLYPH[c][0]) + 1


def layers():
    return Image.new("RGBA", (32, 32)), Image.new("RGBA", (32, 32))


def power(level):
    """The shot hits harder: a bigger, hotter blast and a taller strength meter."""
    back, front = layers()
    color = LEVEL[level - 1]
    burst(back, 23, 9, 5 + level, 3 + level // 2, color + (255,))
    burst(back, 23, 9, 3 + level * 0.7, 2, (255, 250, 210, 255))
    potato(front, 24, 9, 3 + (level >= 3) + (level >= 5))
    d = ImageDraw.Draw(front)
    for i in range(level):  # strength meter: one bar per level, each taller than the last
        x, h = 1 + i * 3, 3 + i * 2
        d.rectangle([x - 1, 11 - h - 1, x + 2, 12], fill=OUTLINE)
        d.rectangle([x, 11 - h, x + 1, 11], fill=color + (255,))
    if level == 5:  # crown for the maximum
        part(front, lambda d: d.polygon([(19, 4), (19, 0), (22, 2), (24, 0), (26, 2), (29, 0), (29, 4)],
                                        fill=(255, 205, 60, 255)))
    return back, front


def potato_recovery(level):
    """The potato flies back into the cannon."""
    back, front = layers()
    d = ImageDraw.Draw(back)
    box = [6, 2, 30, 26]
    d.arc(box, 215, 40, fill=OUTLINE, width=4)
    d.arc(box, 218, 37, fill=(60, 200, 90, 255), width=2)
    part(front, lambda d: d.polygon([(5, 7), (12, 5), (11, 13)], fill=(110, 240, 130, 255)))  # arrow head
    for x, y in [(25, 6), (27, 17), (17, 3)][:level]:
        potato(front, x, y, 4)
    return back, front


def punch(level):
    back, front = layers()
    burst(back, 21, 10, 9, 4, LEVEL[level - 1] + (255,), 7)
    potato(front, 21, 10, 4)
    for i in range(level):  # knockback arrows
        y = 5 + i * 10 if level > 1 else 10
        part(front, lambda d: d.polygon([(25, y - 1), (27, y - 1), (27, y - 4), (31, y), (27, y + 4), (27, y + 1),
                                         (25, y + 1)], fill=(255, 255, 255, 255)))
    return back, front


def flame(level):
    back, front = layers()
    part(back, lambda d: d.polygon([(13, 17), (11, 8), (17, 11), (18, 1), (23, 7), (28, 3), (29, 13), (26, 19),
                                    (18, 20)], fill=(255, 110, 30, 255)))
    ImageDraw.Draw(back).polygon([(17, 16), (17, 10), (21, 12), (23, 7), (26, 13), (24, 18), (19, 18)],
                                 fill=(255, 220, 60, 255))
    potato(front, 23, 11, 5)
    return back, front


def looting(level):
    back, front = layers()
    for x, y in [(24, 18), (7, 25), (26, 6)][:level]:
        part(front, lambda d: d.polygon([(x, y - 6), (x + 4, y - 2), (x + 4, y + 2), (x, y + 6), (x - 4, y + 2),
                                         (x - 4, y - 2)], fill=(40, 200, 90, 255)))
        ImageDraw.Draw(front).line([(x - 2, y - 2), (x, y - 4)], fill=(200, 255, 210, 255))
    return back, front


def multishot(level):
    back, front = layers()
    d = ImageDraw.Draw(back)
    for end in ((26, 5), (27, 16), (25, 26)):
        d.line([(14, 18), end], fill=OUTLINE, width=3)
        d.line([(14, 18), end], fill=(255, 150, 40, 255), width=1)
    for x, y in ((26, 5), (27, 16), (25, 26)):
        potato(front, x, y, 4)
    return back, front


OUT.mkdir(parents=True, exist_ok=True)
sheet = []
for name, make, levels in (("power", power, 5), ("punch", punch, 2), ("flame", flame, 1), ("looting", looting, 3),
                           ("potato_recovery", potato_recovery, 3), ("multishot", multishot, 1)):
    for level in range(1, levels + 1):
        back, front = make(level)
        if levels > 1:
            numeral(front, level)
        back.save(OUT / f"{name}_{level}_bg.png")
        front.save(OUT / f"{name}_{level}.png")
        both = back.copy()
        both.alpha_composite(front)
        sheet.append(both)

preview = Image.new("RGBA", (5 * 200, 3 * 200), (248, 241, 220, 255))
for i, img in enumerate(sheet):
    preview.alpha_composite(img.resize((192, 192), Image.NEAREST), ((i % 5) * 200 + 4, (i // 5) * 200 + 4))
preview.save("/tmp/icons.png")
