"""Draws the conductor's textures and writes the JSON. Run from the conductor folder: python3 tools/make_art.py"""
import json
import os
import random

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'conductor')


def save(img, *parts):
    path = os.path.join(ASSETS, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def jdump(obj, *parts):
    path = os.path.join(ASSETS, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')


def armor_layer():
    """64x32 helmet layer. Vanilla armor maps the head to the top-left 32x16 area:
    top (8,0), bottom (16,0), right (0,8), front (8,8), left (16,8), back (24,8), each 8x8 or 8x8 at the same offsets."""
    rng = random.Random(3)
    img = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cloth = (34, 34, 38, 255)
    dark = (22, 22, 26, 255)
    band = (150, 28, 28, 255)
    gold = (226, 186, 60, 255)
    # top, bottom, right, front, left, back: all black cloth with a little wear
    for (x, y) in [(8, 0), (16, 0), (0, 8), (8, 8), (16, 8), (24, 8)]:
        d.rectangle([x, y, x + 7, y + 7], fill=cloth)
        for _ in range(6):
            px, py = x + rng.randint(0, 7), y + rng.randint(0, 7)
            d.point((px, py), fill=dark)
    # front: a red band across the cap and a gold badge
    d.rectangle([8, 11, 15, 12], fill=band)
    d.rectangle([11, 9, 12, 10], fill=gold)
    # peak: the brim sits on the front lower edge
    d.rectangle([8, 15, 15, 15], fill=dark)
    return img


def hat_icon():
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([5, 10, 26, 22], radius=3, fill=(34, 34, 38, 255), outline=(16, 16, 18, 255))
    d.rectangle([3, 20, 28, 24], fill=(22, 22, 26, 255))
    d.rectangle([5, 16, 26, 18], fill=(150, 28, 28, 255))
    d.rectangle([13, 12, 18, 15], fill=(226, 186, 60, 255))
    return img


def controller_icon():
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([5, 14, 26, 27], radius=3, fill=(52, 56, 62, 255), outline=(16, 16, 18, 255))
    d.rectangle([7, 16, 24, 19], fill=(60, 150, 200, 255))
    d.line([(16, 14), (24, 4)], fill=(200, 205, 212, 255), width=3)
    d.ellipse([21, 2, 27, 8], fill=(226, 186, 60, 255))
    d.rectangle([9, 22, 12, 24], fill=(200, 40, 30, 255))
    d.rectangle([19, 22, 22, 24], fill=(40, 200, 80, 255))
    return img


def generate():
    save(armor_layer(), 'textures', 'models', 'armor', 'conductor_layer_1.png')
    save(hat_icon(), 'textures', 'item', 'conductor_hat.png')
    save(controller_icon(), 'textures', 'item', 'train_controller.png')
    jdump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'conductor:item/conductor_hat'}},
          'models', 'item', 'conductor_hat.json')
    jdump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'conductor:item/train_controller'}},
          'models', 'item', 'train_controller.json')
    print('generated conductor assets')


if __name__ == '__main__':
    generate()
