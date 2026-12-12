#!/usr/bin/env python3
"""Paints the particle textures of the wrench puzzle (original art, soft glows drawn 4x and scaled down)."""
import json
import math
import pathlib

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/wrenchpuzzle"
TEX = ROOT / "textures/particle"
DEF = ROOT / "particles"
S, K = 32, 4
W = S * K


def canvas():
    return Image.new("RGBA", (W, W))


def blur(img, r):
    return img.filter(ImageFilter.GaussianBlur(r * K))


def glow(color, r, strength=1.0):
    m = Image.new("L", (W, W))
    ImageDraw.Draw(m).ellipse([W / 2 - r * K * 0.5, W / 2 - r * K * 0.5, W / 2 + r * K * 0.5, W / 2 + r * K * 0.5], fill=int(255 * strength))
    m = m.filter(ImageFilter.GaussianBlur(r * K * 0.3))
    layer = Image.new("RGBA", (W, W), color + (0,))
    layer.putalpha(m)
    return layer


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
        names.append(f"wrenchpuzzle:{n}")
    (DEF / f"{name}.json").write_text(json.dumps({"textures": names}, indent=2) + "\n")


# spark: a four pointed glint that twinkles through four frames
frames = []
for i, spread in enumerate((0.55, 1.0, 0.8, 0.45)):
    img = glow((255, 190, 60), 13 * spread, 0.9)
    img.alpha_composite(star(4, 15 * spread, 2.2, (255, 244, 190, 255), math.pi / 4 * (i % 2)))
    img.alpha_composite(star(4, 7 * spread, 1.5, (255, 255, 255, 255)))
    frames.append(img)
save("spark", frames)

# gear: a small brass cog
img = canvas()
d = ImageDraw.Draw(img)
cx = W / 2
for i in range(8):
    a = i * math.pi / 4
    x, y = cx + math.cos(a) * 11 * K, cx + math.sin(a) * 11 * K
    d.polygon([(x + math.cos(a + 1.57) * 3.2 * K - math.cos(a) * 2 * K, y + math.sin(a + 1.57) * 3.2 * K - math.sin(a) * 2 * K),
               (x - math.cos(a + 1.57) * 3.2 * K - math.cos(a) * 2 * K, y - math.sin(a + 1.57) * 3.2 * K - math.sin(a) * 2 * K),
               (x - math.cos(a + 1.57) * 2.4 * K + math.cos(a) * 3 * K, y - math.sin(a + 1.57) * 2.4 * K + math.sin(a) * 3 * K),
               (x + math.cos(a + 1.57) * 2.4 * K + math.cos(a) * 3 * K, y + math.sin(a + 1.57) * 2.4 * K + math.sin(a) * 3 * K)],
             fill=(58, 34, 12, 255))
d.ellipse([cx - 11 * K, cx - 11 * K, cx + 11 * K, cx + 11 * K], fill=(58, 34, 12, 255))
d.ellipse([cx - 9.5 * K, cx - 9.5 * K, cx + 9.5 * K, cx + 9.5 * K], fill=(224, 168, 56, 255))
d.ellipse([cx - 7 * K, cx - 9 * K, cx + 5 * K, cx - 1 * K], fill=(255, 224, 130, 255))
d.ellipse([cx - 4 * K, cx - 4 * K, cx + 4 * K, cx + 4 * K], fill=(58, 34, 12, 255))
d.ellipse([cx - 2.6 * K, cx - 2.6 * K, cx + 2.6 * K, cx + 2.6 * K], fill=(0, 0, 0, 0))
save("gear", [img])

# smoke: a soft puff with a lighter heart
img = canvas()
for dx, dy, r in ((-4, 2, 9), (4, 3, 8), (0, -3, 10), (-2, 5, 7), (5, -2, 7)):
    layer = glow((90, 88, 96), r * 1.9, 0.95)
    img.alpha_composite(ImageChops.offset(layer, int(dx * K), int(dy * K)))
img.alpha_composite(glow((170, 168, 176), 13, 0.6))
save("smoke", [img])

# warn: a ring with an exclamation mark, to flash in the air
img = glow((255, 50, 40), 15, 0.55)
d = ImageDraw.Draw(img)
d.ellipse([W / 2 - 13 * K, W / 2 - 13 * K, W / 2 + 13 * K, W / 2 + 13 * K], outline=(255, 70, 50, 255), width=int(2.6 * K))
d.ellipse([W / 2 - 10.4 * K, W / 2 - 10.4 * K, W / 2 + 10.4 * K, W / 2 + 10.4 * K], outline=(255, 190, 170, 255), width=int(0.9 * K))
d.rounded_rectangle([W / 2 - 1.8 * K, W / 2 - 7 * K, W / 2 + 1.8 * K, W / 2 + 2 * K], 1.5 * K, fill=(255, 245, 230, 255))
d.ellipse([W / 2 - 2 * K, W / 2 + 4 * K, W / 2 + 2 * K, W / 2 + 8 * K], fill=(255, 245, 230, 255))
save("warn", [img])

# star: white five pointed star, tinted by the game
img = glow((255, 255, 255), 14, 0.5)
img.alpha_composite(star(5, 14, 6, (255, 255, 255, 255)))
img.alpha_composite(star(5, 8.5, 3.6, (255, 255, 255, 255), math.pi / 5))
save("star", [img])
print("ok")
