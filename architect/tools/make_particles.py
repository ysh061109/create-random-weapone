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
d.rounded_rectangle([1, 2, 14, 13], 1, fill=(40, 95, 160, 255), outline=(20, 55, 95, 255))
d.rounded_rectangle([2, 3, 13, 12], 1, fill=(55, 120, 195, 255))
for y in (5, 7, 9):
    d.line([3, y, 12, y], fill=(150, 205, 245, 220), width=1)
d.line([5, 3, 5, 12], fill=(150, 205, 245, 150), width=1)
d.rounded_rectangle([0, 1, 2, 14], 1, fill=(25, 60, 100, 255))
d.rounded_rectangle([13, 1, 15, 14], 1, fill=(25, 60, 100, 255))
ITEM_TEX.mkdir(parents=True, exist_ok=True)
icon.save(ITEM_TEX / "blueprint_cannon.png")

print("ok")
