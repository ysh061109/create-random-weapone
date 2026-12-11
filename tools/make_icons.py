#!/usr/bin/env python3
"""Draws the effect layers of the enchant roulette symbols (original art, one per enchantment level).

The potato cannon itself is not drawn here: the game renders Create's own item between the two layers,
<name>_<level>_bg.png behind it and <name>_<level>.png in front. The muzzle points to the upper right.
Everything is painted four times larger and scaled down, for smooth edges. Needs Pillow."""
import math
import pathlib
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/randomweapon/textures/gui/enchant"
SIZE, K = 64, 4
W = SIZE * K
MUZZLE = (44, 20)
INK = (30, 12, 20, 255)
WHITE = (255, 255, 255, 255)
# one colour set per level: (glow, body, light)
TIERS = [((40, 110, 255), (70, 160, 255), (205, 235, 255)),
         ((20, 170, 90), (50, 215, 110), (210, 255, 215)),
         ((255, 150, 0), (255, 190, 30), (255, 246, 180)),
         ((255, 60, 0), (255, 105, 25), (255, 220, 150)),
         ((200, 0, 190), (245, 45, 170), (255, 205, 245))]


def p(*points):
    return [(x * K, y * K) for x, y in points]


def blank():
    return Image.new("RGBA", (W, W))


def glow(img, cx, cy, r, color, strength=1.0):
    """Soft round light."""
    mask = Image.new("L", (W, W))
    ImageDraw.Draw(mask).ellipse([(cx - r * 0.6) * K, (cy - r * 0.6) * K, (cx + r * 0.6) * K, (cy + r * 0.6) * K],
                                 fill=int(255 * min(1, strength)))
    mask = mask.filter(ImageFilter.GaussianBlur(r * K * 0.36))
    layer = Image.new("RGBA", (W, W), color + (0,))
    layer.putalpha(mask)
    img.alpha_composite(layer)


def shape(img, points, top, bottom=None, outline=1.6, halo=None):
    """Polygon with a dark rim, a vertical gradient and, if wanted, a glow around it."""
    mask = Image.new("L", (W, W))
    ImageDraw.Draw(mask).polygon(p(*points), fill=255)
    if halo:
        aura = mask.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(3 * K))
        layer = Image.new("RGBA", (W, W), halo + (0,))
        layer.putalpha(aura)
        img.alpha_composite(layer)
    if outline:
        rim = mask.filter(ImageFilter.MaxFilter(int(outline * K) * 2 + 1))
        img.paste(Image.new("RGBA", (W, W), INK), (0, 0), rim)
    ys = [y for _, y in points]
    lo, hi = min(ys) * K, max(ys) * K
    ramp = Image.new("RGBA", (W, W))
    d = ImageDraw.Draw(ramp)
    bottom = bottom or top
    for y in range(W):
        f = min(1, max(0, (y - lo) / max(1, hi - lo)))
        d.line([(0, y), (W, y)], fill=tuple(int(a + (b - a) * f) for a, b in zip(top[:3], bottom[:3])) + (255,))
    ramp.putalpha(mask)
    img.alpha_composite(ramp)


def star(cx, cy, outer, inner, n=4, turn=0.0):
    out = []
    for i in range(n * 2):
        r = outer if i % 2 == 0 else inner
        a = math.pi * i / n + turn
        out.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return out


def sparkle(img, cx, cy, r, color):
    glow(img, cx, cy, r, color, 0.8)
    shape(img, star(cx, cy, r, r * 0.22), WHITE, outline=0)


def bolt(img, start, end, color, width, seed):
    rng = random.Random(seed)
    pts = [start]
    for i in range(1, 5):
        f = i / 5
        jitter = rng.uniform(1.5, 3.5) * (1 if i % 2 else -1)
        dx, dy = end[0] - start[0], end[1] - start[1]
        length = math.hypot(dx, dy)
        pts.append((start[0] + dx * f - dy / length * jitter, start[1] + dy * f + dx / length * jitter))
    pts.append(end)
    d = ImageDraw.Draw(img)
    d.line(p(*pts), fill=INK, width=int((width + 1.6) * K), joint="curve")
    d.line(p(*pts), fill=color + (255,), width=int(width * K), joint="curve")
    d.line(p(*pts), fill=WHITE, width=max(1, int(width * K * 0.4)), joint="curve")


def badge(img, level):
    """Gem shaped plate with the level as a Roman numeral."""
    _, body, light = TIERS[level - 1]
    cx, cy = 50, 52
    shape(img, [(cx - 13, cy), (cx - 8, cy - 9), (cx + 8, cy - 9), (cx + 13, cy), (cx + 8, cy + 9),
                (cx - 8, cy + 9)], light, body, outline=2)
    glyphs = {"I": 3, "V": 9}
    text = ["I", "II", "III", "IV", "V"][level - 1]
    x = cx - (sum(glyphs[c] for c in text) + 2 * (len(text) - 1)) / 2
    d = ImageDraw.Draw(img)
    for c in text:
        if c == "I":
            d.rectangle(p((x, cy - 5.5), (x + 3, cy + 5.5)), fill=INK)
        else:
            d.polygon(p((x - 0.5, cy - 5.5), (x + 2.8, cy - 5.5), (x + 4.5, cy + 1), (x + 6.2, cy - 5.5),
                        (x + 9.5, cy - 5.5), (x + 6, cy + 5.5), (x + 3, cy + 5.5)), fill=INK)
        x += glyphs[c] + 2


def power(level):
    """A charged muzzle: the blast, its lightning and the strength arrows grow with the level."""
    back, front = blank(), blank()
    halo, body, light = TIERS[level - 1]
    mx, my = MUZZLE
    glow(back, mx, my, 17 + level * 3, halo, 1.0)
    glow(back, 22, 44, 14 + level * 2, halo, 0.35 + level * 0.1)
    rays = 7 + level
    shape(back, star(mx, my, 13 + level * 1.8, 5 + level * 0.6, rays, 0.2), light, body, outline=1.4)
    shape(back, star(mx, my, 8 + level, 4 + level * 0.5, rays, 0.55), WHITE, light, outline=0)
    glow(front, mx + 3, my - 3, 6 + level, light[:3], 0.75)
    shape(front, star(mx + 3, my - 3, 5 + level * 1.1, 1.6, 4, 0.0), WHITE, light, outline=0)
    for i, end in enumerate([(62, 36), (26, 5), (60, 4), (63, 22)][:level - 1]):
        bolt(front, MUZZLE, end, body, 1.4 + level * 0.12, 11 + i)
    # one arrow of strength per level, climbing up the left side
    for i in range(level):
        y = 52 - i * 10.5
        shape(front, [(9, y - 8), (17, y), (12.5, y), (12.5, y + 4), (5.5, y + 4), (5.5, y), (1, y)],
              light, body, outline=1.3, halo=halo)
    for i in range(level):
        x, y = [(56, 36), (30, 8), (22, 22), (59, 9), (36, 58)][i]
        sparkle(front, x, y, 4 + level * 0.4, halo)
    if level == 5:
        shape(front, [(24, 15), (23, 2), (30, 8), (34, 0.5), (38, 8), (45, 2), (44, 15)],
              (255, 245, 150), (255, 170, 20), outline=1.6, halo=(255, 190, 40))
        for x in (28, 34, 40):
            shape(front, star(x, 11.5, 2.2, 2.2, 4), (255, 70, 120), outline=0.6)
    return back, front


def arc_arrow(img, cx, cy, r, start, sweep, color, light, width):
    """Curved arrow, clockwise from the start angle."""
    steps = 40
    angles = [math.radians(start + sweep * i / steps) for i in range(steps + 1)]
    outer = [(cx + (r + width / 2) * math.cos(a), cy + (r + width / 2) * math.sin(a)) for a in angles]
    inner = [(cx + (r - width / 2) * math.cos(a), cy + (r - width / 2) * math.sin(a)) for a in reversed(angles)]
    a = angles[-1]
    tip = a + math.radians(30)
    head = [(cx + (r + width * 1.35) * math.cos(a), cy + (r + width * 1.35) * math.sin(a)),
            (cx + r * math.cos(tip), cy + r * math.sin(tip)),
            (cx + (r - width * 1.35) * math.cos(a), cy + (r - width * 1.35) * math.sin(a))]
    shape(img, outer + head + inner, light, color, outline=1.4)


def potato_recovery(level):
    """The ammo cycles back: a ring of arrows around the cannon."""
    back, front = blank(), blank()
    halo, body, light = TIERS[level - 1]
    glow(back, 32, 32, 28 + level * 2, halo, 0.55 + level * 0.12)
    arc_arrow(back, 32, 32, 24, 195, 125, body, light, 5 + level * 0.6)
    arc_arrow(back, 32, 32, 24, 15, 125, body, light, 5 + level * 0.6)
    for i in range(level * 2):
        x, y = [(12, 14), (53, 36), (30, 5), (22, 57), (58, 14), (6, 42)][i]
        sparkle(front, x, y, 4.5, halo)
    return back, front


def punch(level):
    """Shock waves leaving the muzzle."""
    back, front = blank(), blank()
    halo, body, light = TIERS[level - 1]
    mx, my = MUZZLE
    glow(back, mx, my, 22 + level * 3, halo, 0.9)
    for i in range(level + 1):
        r = 9 + i * 6
        outer = [(mx + r * math.cos(math.radians(a)), my + r * math.sin(math.radians(a))) for a in range(-105, 20, 6)]
        inner = [(mx + (r - 3) * math.cos(math.radians(a)), my + (r - 3) * math.sin(math.radians(a)))
                 for a in range(11, -100, -6)]
        shape(front, outer + inner, WHITE, body, outline=1.2, halo=halo)
    shape(back, star(mx, my, 15, 6, 8, 0.1), light, body, outline=1.4)
    return back, front


def tongue(img, x, y, w, h, top, bottom, outline):
    shape(img, [(x, y - h), (x + w * 0.35, y - h * 0.55), (x + w * 0.5, y - h * 0.2), (x + w * 0.35, y),
                (x, y + h * 0.1), (x - w * 0.35, y), (x - w * 0.5, y - h * 0.25), (x - w * 0.2, y - h * 0.5),
                (x - w * 0.12, y - h * 0.3)], top, bottom, outline=outline)


def flame(level):
    back, front = blank(), blank()
    glow(back, 42, 22, 28, (255, 70, 0), 1.0)
    for x, y, w, h in ((44, 36, 28, 34), (30, 28, 14, 20), (56, 34, 14, 22)):
        tongue(back, x, y, w, h, (255, 190, 40), (230, 45, 0), 1.6)
    tongue(back, 44, 33, 15, 21, (255, 255, 200), (255, 170, 20), 0)
    for x, y in ((14, 52), (24, 60), (7, 40)):
        tongue(front, x, y, 8, 12, (255, 220, 70), (240, 70, 0), 1.2)
    for x, y in ((20, 14), (58, 46), (33, 4)):
        sparkle(front, x, y, 4.5, (255, 140, 0))
    return back, front


def gem(img, x, y, s):
    shape(img, [(x, y - s * 1.35), (x + s, y - s * 0.6), (x + s, y + s * 0.6), (x, y + s * 1.35), (x - s, y + s * 0.6),
                (x - s, y - s * 0.6)], (150, 255, 180), (0, 140, 60), halo=(40, 230, 110))
    shape(img, [(x, y - s * 0.85), (x + s * 0.5, y - s * 0.35), (x - s * 0.1, y + s * 0.2), (x - s * 0.55, y - s * 0.3)],
          (235, 255, 240), outline=0)


def multishot(level):
    """Three beams fanning out of the muzzle."""
    back, front = blank(), blank()
    mx, my = MUZZLE
    glow(back, mx, my, 24, (200, 0, 190), 1.0)
    ends = ((40, 3), (61, 5), (62, 25))
    for ex, ey in ends:
        dx, dy = ex - mx, ey - my
        n = math.hypot(dx, dy)
        sx, sy = -dy / n * 3.4, dx / n * 3.4
        shape(back, [(mx, my), (ex + sx, ey + sy), (ex - sx, ey - sy)], (255, 225, 250), (245, 45, 170),
              outline=1.4, halo=(220, 0, 200))
    for ex, ey in ends:
        sparkle(front, ex - 1, ey + 1, 6.5, (255, 60, 200))
    sparkle(front, mx, my, 8, (255, 190, 40))
    return back, front


OUT.mkdir(parents=True, exist_ok=True)
for old in OUT.glob("*.png"):
    old.unlink()
sheet = []
for name, make, levels in (("power", power, 5), ("punch", punch, 2), ("flame", flame, 1), 
                           ("potato_recovery", potato_recovery, 3), ("multishot", multishot, 1)):
    for level in range(1, levels + 1):
        back, front = make(level)
        if levels > 1:
            badge(front, level)
        back, front = (img.resize((SIZE, SIZE), Image.LANCZOS) for img in (back, front))
        back.save(OUT / f"{name}_{level}_bg.png", optimize=True)
        front.save(OUT / f"{name}_{level}.png", optimize=True)
        both = back.copy()
        both.alpha_composite(front)
        sheet.append(both)

preview = Image.new("RGBA", (5 * 200, 3 * 200), (248, 241, 220, 255))
for i, img in enumerate(sheet):
    preview.alpha_composite(img.resize((192, 192), Image.LANCZOS), ((i % 5) * 200 + 4, (i // 5) * 200 + 4))
preview.save("/tmp/icons.png")

# the jackpot ticket's item texture: a golden ticket with three red marks, one per reel
ticket = Image.new("RGBA", (16, 16))
d = ImageDraw.Draw(ticket)
d.rectangle([0, 3, 15, 12], fill=INK)
d.rectangle([1, 4, 14, 11], fill=(255, 196, 40, 255))
d.line([2, 5, 13, 5], fill=(255, 240, 160, 255))
d.line([2, 10, 13, 10], fill=(184, 116, 20, 255))
for x in (3, 7, 11):
    d.rectangle([x, 7, x + 1, 8], fill=(200, 20, 40, 255))
for x in (0, 15):  # the punched notches
    d.rectangle([x, 7, x, 8], fill=(0, 0, 0, 0))
ticket.save(OUT.parent.parent / "item/jackpot_ticket.png", optimize=True)


def logo():
    """The mod list picture: a little slot machine showing three kinds of ammo (all original art)."""
    img = Image.new("RGBA", (1024, 1024), (30, 8, 36, 255))
    d = ImageDraw.Draw(img)
    for i in range(24):  # rays
        a, b = i * math.tau / 24, i * math.tau / 24 + math.tau / 48
        d.polygon([(512, 560), (512 + 900 * math.cos(a), 560 + 900 * math.sin(a)),
                   (512 + 900 * math.cos(b), 560 + 900 * math.sin(b))], fill=(74, 20, 86, 255))
    d.rounded_rectangle([70, 270, 900, 850], 70, fill=(255, 205, 70, 255), outline=INK, width=18)
    d.rounded_rectangle([108, 308, 862, 812], 46, fill=(142, 24, 48, 255), outline=INK, width=10)
    d.rounded_rectangle([170, 90, 800, 300], 50, fill=(74, 10, 90, 255), outline=(255, 205, 70, 255), width=22)
    for x in range(220, 781, 80):
        for y in (118, 272):
            d.ellipse([x - 17, y - 17, x + 17, y + 17], fill=(255, 246, 176, 255))
    for x in (278, 485, 692):  # sevens-like stars on the sign
        points = []
        for k in range(10):
            r, a = (68 if k % 2 == 0 else 30), -math.pi / 2 + k * math.pi / 5
            points.append((x + r * math.cos(a), 198 + r * math.sin(a)))
        d.polygon(points, fill=(255, 200, 40, 255), outline=INK, width=8)
    for x in (140, 383, 626):
        d.rounded_rectangle([x, 380, x + 204, 720], 24, fill=(255, 250, 232, 255), outline=INK, width=12)
    # carrot
    d.polygon([(190, 520), (290, 520), (262, 650), (236, 678), (214, 640)], fill=(240, 130, 30, 255), outline=INK, width=10)
    for dx in (-45, 0, 45):
        d.polygon([(240, 528), (240 + dx - 18, 440), (240 + dx + 18, 432)], fill=(60, 170, 60, 255), outline=INK, width=8)
    # golden apple
    d.ellipse([418, 480, 552, 640], fill=(255, 200, 40, 255), outline=INK, width=10)
    d.rectangle([477, 440, 495, 500], fill=(120, 70, 20, 255))
    d.ellipse([445, 508, 482, 548], fill=(255, 246, 180, 255))
    # cabbage
    d.ellipse([652, 478, 806, 640], fill=(70, 170, 70, 255), outline=INK, width=10)
    d.ellipse([686, 505, 782, 610], fill=(150, 220, 110, 255), outline=(40, 120, 50, 255), width=8)
    d.arc([700, 520, 760, 590], 200, 20, fill=(40, 120, 50, 255), width=9)
    # lever
    d.rectangle([932, 330, 960, 640], fill=(210, 210, 220, 255), outline=INK, width=6)
    d.rounded_rectangle([890, 590, 975, 680], 16, fill=(255, 205, 70, 255), outline=INK, width=10)
    d.ellipse([885, 230, 1008, 353], fill=(220, 30, 50, 255), outline=INK, width=12)
    d.ellipse([910, 250, 945, 285], fill=(255, 200, 200, 255))
    for x, y, r in ((190, 900, 52), (330, 940, 40), (700, 925, 56), (840, 890, 36)):  # coins
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 200, 40, 255), outline=INK, width=10)
        d.rectangle([x - 8, y - r + 20, x + 8, y + r - 20], fill=(255, 240, 160, 255))
    img.resize((256, 256), Image.LANCZOS).save(OUT.parents[4] / "randomweapon_logo.png", optimize=True)


logo()
