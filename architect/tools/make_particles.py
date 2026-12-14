#!/usr/bin/env python3
"""Paints the Architect's particle and item textures (original art, soft glows drawn 4x and scaled down)."""
import json
import math
import pathlib

from PIL import Image, ImageDraw, ImageFilter

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/architect"
TEX = ROOT / "textures/particle"
DEF = ROOT / "particles"
ITEM_TEX = ROOT / "textures/item"
S, K = 32, 4
W = S * K


def canvas():
    return Image.new("RGBA", (W, W))


def glow(color, r, strength=1.0):
    m = Image.new("L", (W, W))
    ImageDraw.Draw(m).ellipse([W / 2 - r * K * 0.5, W / 2 - r * K * 0.5, W / 2 + r * K * 0.5, W / 2 + r * K * 0.5], fill=int(255 * strength))
    m = m.filter(ImageFilter.GaussianBlur(r * K * 0.3))
    layer = Image.new("RGBA", (W, W), color + (0,))
    layer.putalpha(m)
    return layer


def diamond(size, color, rot=0):
    img = canvas()
    pts = []
    for i in range(4):
        a = rot + i * math.pi / 2
        pts.append((W / 2 + size * K * math.cos(a), W / 2 + size * K * math.sin(a)))
    ImageDraw.Draw(img).polygon(pts, fill=color)
    return img


def star(points, outer, inner, color, rot=0):
    img = canvas()
    pts = []
    for i in range(points * 2):
        r = outer if i % 2 == 0 else inner
        a = rot + i * math.pi / points - math.pi / 2
        pts.append((W / 2 + r * K * math.cos(a), W / 2 + r * K * math.sin(a)))
    ImageDraw.Draw(img).polygon(pts, fill=color)
    return img


def save(name, frames):
    TEX.mkdir(parents=True, exist_ok=True)
    DEF.mkdir(parents=True, exist_ok=True)
    names = []
    for i, frame in enumerate(frames):
        n = f"{name}_{i}" if len(frames) > 1 else name
        frame.resize((S, S), Image.LANCZOS).save(TEX / f"{n}.png", optimize=True)
        names.append(f"architect:{n}")
    (DEF / f"{name}.json").write_text(json.dumps({"textures": names}, indent=2) + "\n")


# blueprint: a drifting cyan diamond mote, like a mote of blue light off the paper
frames = []
for i in range(4):
    img = glow((70, 190, 255), 11, 0.75)
    img.alpha_composite(diamond(6.5, (140, 225, 255, 255), math.pi / 4 + i * 0.2))
    img.alpha_composite(diamond(2.6, (235, 250, 255, 255), math.pi / 4 + i * 0.2))
    frames.append(img)
save("blueprint", frames)

# spark: a construction glint, cyan-white instead of the warm sparks of the other mods
frames = []
for i, spread in enumerate((0.55, 1.0, 0.8, 0.45)):
    img = glow((110, 200, 255), 13 * spread, 0.9)
    img.alpha_composite(star(4, 15 * spread, 2.2, (190, 235, 255, 255), math.pi / 4 * (i % 2)))
    img.alpha_composite(star(4, 7 * spread, 1.5, (255, 255, 255, 255)))
    frames.append(img)
save("spark", frames)

# flash: a quick white-cyan ring for an impact
img = glow((170, 225, 255), 16, 0.6)
d = ImageDraw.Draw(img)
d.ellipse([W / 2 - 13 * K, W / 2 - 13 * K, W / 2 + 13 * K, W / 2 + 13 * K], outline=(220, 245, 255, 255), width=int(2.6 * K))
d.ellipse([W / 2 - 6 * K, W / 2 - 6 * K, W / 2 + 6 * K, W / 2 + 6 * K], fill=(255, 255, 255, 220))
save("flash", [img])

# item icon: a rolled-open blue blueprint sheet with a couple of drawn lines, fully original
ICON = 16
icon = Image.new("RGBA", (ICON, ICON))
d = ImageDraw.Draw(icon)
# cyanotype ground (Prussian blue), faint grid, white drafting ink, title block: the look of a real print
d.rectangle([0, 0, 15, 15], fill=(18, 62, 108, 255))
for g_ in range(0, 16, 4):
    d.line([g_, 0, g_, 15], fill=(60, 120, 176, 255))
    d.line([0, g_, 15, g_], fill=(60, 120, 176, 255))
d.rectangle([1, 1, 14, 14], outline=(220, 238, 252, 255))
d.line([3, 11, 12, 11], fill=(236, 246, 255, 255))
d.line([5, 3, 5, 9], fill=(236, 246, 255, 255))
d.rectangle([9, 3, 12, 6], outline=(236, 246, 255, 255))
d.point([(3, 4), (11, 13)], fill=(255, 255, 255, 255))
ITEM_TEX.mkdir(parents=True, exist_ok=True)
icon.save(ITEM_TEX / "blueprint_cannon.png")

print("ok")
