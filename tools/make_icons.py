#!/usr/bin/env python3
"""Draws the enchant roulette symbols (original pixel art, one per enchantment level). Needs Pillow."""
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


def cannon(img, x, y):
    """Potato cannon pointing right; (x, y) is the top left, 17 x 12."""
    def draw(d):
        d.rectangle([x + 3, y + 1, x + 13, y + 6], fill=COPPER)
        d.line([x + 3, y + 2, x + 13, y + 2], fill=COPPER_L)
        d.line([x + 3, y + 6, x + 13, y + 6], fill=COPPER_D)
        d.rectangle([x + 14, y, x + 16, y + 7], fill=COPPER_L)  # muzzle
        d.line([x + 16, y + 1, x + 16, y + 6], fill=COPPER_D)
        d.rectangle([x, y + 2, x + 3, y + 7], fill=WOOD)  # stock
        d.polygon([(x + 6, y + 7), (x + 9, y + 7), (x + 8, y + 11), (x + 5, y + 11)], fill=WOOD_D)  # grip
        d.rectangle([x + 7, y, x + 9, y + 7], fill=COPPER_D)  # band
    part(img, draw)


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


def power(level):
    """The shot hits harder: a bigger, hotter blast and more rising chevrons."""
    img = Image.new("RGBA", (32, 32))
    color = LEVEL[level - 1]
    burst(img, 23, 12, 5 + level, 3 + level // 2, color + (255,))
    burst(img, 23, 12, 3 + level * 0.7, 2, (255, 250, 210, 255))
    cannon(img, 0, 15)
    potato(img, 23, 12, 3 + (level >= 3) + (level >= 5))
    d = ImageDraw.Draw(img)
    for i in range(level):  # strength meter: one bar per level, each taller than the last
        x, h = 1 + i * 3, 4 + i * 2
        d.rectangle([x - 1, 13 - h - 1, x + 2, 14], fill=OUTLINE)
        d.rectangle([x, 13 - h, x + 1, 13], fill=color + (255,))
    if level == 5:  # crown for the maximum
        part(img, lambda d: d.polygon([(18, 6), (18, 1), (21, 3), (23, 0), (25, 3), (28, 1), (28, 6)],
                                      fill=(255, 205, 60, 255)))
    return img


def potato_recovery(level):
    """The potato flies back into the cannon."""
    img = Image.new("RGBA", (32, 32))
    cannon(img, 1, 18)
    d = ImageDraw.Draw(img)
    box = [8, 4, 30, 26]
    d.arc(box, 215, 30, fill=OUTLINE, width=4)
    d.arc(box, 218, 27, fill=(60, 200, 90, 255), width=2)
    part(img, lambda d: d.polygon([(7, 8), (14, 7), (12, 15)], fill=(110, 240, 130, 255)))  # arrow head
    for x, y in [(24, 8), (27, 18), (16, 4)][:level]:
        potato(img, x, y, 4)
    return img


def punch(level):
    img = Image.new("RGBA", (32, 32))
    cannon(img, 0, 18)
    burst(img, 21, 13, 9, 4, LEVEL[level - 1] + (255,), 7)
    potato(img, 20, 13, 4)
    for i in range(level):  # knockback arrows
        y = 8 + i * 9 if level > 1 else 13
        part(img, lambda d: d.polygon([(25, y - 1), (27, y - 1), (27, y - 4), (31, y), (27, y + 4), (27, y + 1),
                                       (25, y + 1)], fill=(255, 255, 255, 255)))
    return img


def flame(level):
    img = Image.new("RGBA", (32, 32))
    part(img, lambda d: d.polygon([(13, 19), (11, 10), (17, 13), (18, 3), (23, 9), (28, 5), (29, 15), (26, 21),
                                   (18, 22)], fill=(255, 110, 30, 255)))
    d = ImageDraw.Draw(img)
    d.polygon([(17, 18), (17, 12), (21, 14), (23, 9), (26, 15), (24, 20), (19, 20)], fill=(255, 220, 60, 255))
    cannon(img, 0, 19)
    potato(img, 21, 16, 5)
    return img


def looting(level):
    img = Image.new("RGBA", (32, 32))
    cannon(img, 0, 5)
    for i, (x, y) in enumerate([(22, 20), (10, 25), (27, 8)][:level]):
        part(img, lambda d: d.polygon([(x, y - 6), (x + 4, y - 2), (x + 4, y + 2), (x, y + 6), (x - 4, y + 2),
                                       (x - 4, y - 2)], fill=(40, 200, 90, 255)))
        ImageDraw.Draw(img).line([(x - 2, y - 2), (x, y - 4)], fill=(200, 255, 210, 255))
    potato(img, 23, 9 if level < 3 else 13, 3)
    return img


def multishot(level):
    img = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(img)
    for end in ((26, 5), (27, 16), (25, 26)):
        d.line([(17, 16), end], fill=OUTLINE, width=3)
        d.line([(17, 16), end], fill=(255, 150, 40, 255), width=1)
    cannon(img, 0, 12)
    for x, y in ((26, 5), (27, 16), (25, 26)):
        potato(img, x, y, 4)
    return img


OUT.mkdir(parents=True, exist_ok=True)
sheet = []
for name, make, levels in (("power", power, 5), ("punch", punch, 2), ("flame", flame, 1), ("looting", looting, 3),
                           ("potato_recovery", potato_recovery, 3), ("multishot", multishot, 1)):
    for level in range(1, levels + 1):
        img = make(level)
        if levels > 1:
            numeral(img, level)
        img.save(OUT / f"{name}_{level}.png")
        sheet.append(img)

preview = Image.new("RGBA", (5 * 200, 3 * 200), (248, 241, 220, 255))
for i, img in enumerate(sheet):
    preview.alpha_composite(img.resize((192, 192), Image.NEAREST), ((i % 5) * 200 + 4, (i // 5) * 200 + 4))
preview.save("/tmp/icons.png")
