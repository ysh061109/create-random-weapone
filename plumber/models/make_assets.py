"""배관공 모드의 텍스처(파티클, 물줄기, 용암 덩이)를 만듭니다. 장치는 Create의 실제 모델을 씁니다. 실행: python3 make_assets.py"""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'plumber')
PART = os.path.join(ROOT, 'textures', 'particle')
N = 32


def blob(name, inner, outer, noise, seed):
    rnd = random.Random(seed)
    img = Image.new('RGBA', (N, N))
    lumps = [(rnd.uniform(-5, 5), rnd.uniform(-5, 5), rnd.uniform(5, 9)) for _ in range(5)]
    for y in range(N):
        for x in range(N):
            dx, dy = x - 15.5, y - 15.5
            v = max(0.0, 1 - math.hypot(dx, dy) / 15.0)
            for lx, ly, lr in lumps:
                v = max(v, 0.9 * max(0.0, 1 - math.hypot(dx - lx, dy - ly) / lr))
            v = min(1.0, v * (1 - noise * rnd.random()) * 1.4)
            k = max(0.0, min(1.0, (v - 0.35) / 0.65))
            col = tuple(int(inner[i] * k + outer[i] * (1 - k)) for i in range(3))
            img.putpixel((x, y), col + (int(255 * max(0.0, min(1.0, v * 1.4))),))
    img.save(os.path.join(PART, name + '.png'))


def liquid(name, stops, alpha, seed):
    """이어 붙여도 티가 나지 않는 물결무늬."""
    img = Image.new('RGBA', (16, 16))
    rnd = random.Random(seed)
    for y in range(16):
        for x in range(16):
            v = 0.5 + 0.22 * math.sin((x + 2 * math.sin(y * math.tau / 16)) * math.tau / 8) \
                + 0.22 * math.sin((y * 2 + x) * math.tau / 16) + rnd.uniform(-0.08, 0.08)
            v = max(0.0, min(0.999, v)) * (len(stops) - 1)
            a, b, f = stops[int(v)], stops[int(v) + 1], v % 1
            img.putpixel((x, y), tuple(int(a[i] * (1 - f) + b[i] * f) for i in range(3)) + (alpha,))
    img.save(os.path.join(ROOT, 'textures', 'item', name + '.png'))


def cube(name, texture, translucent):
    faces = {f: {'uv': [0, 0, 16, 16], 'texture': '#a'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}
    model = {'textures': {'a': texture, 'particle': texture},
             'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}
    if translucent:
        model['render_type'] = 'minecraft:translucent'
    json.dump(model, open(os.path.join(ROOT, 'models', 'item', name + '.json'), 'w'))


def soaked_icon():
    """젖음 효과 아이콘: 큰 물방울과 작은 물방울."""
    img = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    for cx, cy, r in ((7.5, 10.5, 5.0), (13.5, 5.0, 2.6)):
        for y in range(18):
            for x in range(18):
                dx, dy = x - cx, y - cy
                top = dy < 0 and abs(dx) <= r * (1 + dy / (r * 1.9)) and dy >= -r * 1.9
                if math.hypot(dx, dy) <= r or top:
                    shade = 1.0 if dx + dy < -1 else 0.75
                    light = (210, 240, 255) if math.hypot(dx + r * 0.4, dy + r * 0.1) < r * 0.3 else None
                    col = light or (int(60 * shade + 20), int(150 * shade + 10), int(240 * shade))
                    img.putpixel((x, y), col + (255,))
    img.save(os.path.join(ROOT, 'textures', 'mob_effect', 'soaked.png'))


if __name__ == '__main__':
    for d in (PART, os.path.join(ROOT, 'textures', 'item'), os.path.join(ROOT, 'models', 'item'), os.path.join(ROOT, 'particles')):
        os.makedirs(d, exist_ok=True)
    for i in range(3):
        blob(f'water_{i}', (215, 240, 255), (50, 120, 220), 0.15, 5 + i)
        blob(f'flame_{i}', (255, 235, 140), (225, 70, 15), 0.3, 25 + i)
        blob(f'steam_{i}', (245, 248, 250), (170, 180, 190), 0.3, 45 + i)
    for n in ('water', 'flame', 'steam'):
        json.dump({'textures': [f'plumber:{n}_{i}' for i in range(3)]}, open(os.path.join(ROOT, 'particles', n + '.json'), 'w'))
    os.makedirs(os.path.join(ROOT, 'textures', 'mob_effect'), exist_ok=True)
    soaked_icon()
    json.dump({'textures': [f'plumber:water_{i}' for i in range(3)]}, open(os.path.join(ROOT, 'particles', 'drip.json'), 'w'))
    liquid('water', [(36, 92, 190), (64, 140, 230), (170, 220, 255)], 185, 1)
    liquid('lava', [(150, 30, 5), (235, 100, 10), (255, 225, 90)], 255, 2)
    cube('water_blob', 'plumber:item/water', True)
    cube('lava_blob', 'plumber:item/lava', False)
    for name, parent in (('blaze_head', 'blaze/active'), ('blaze_rods', 'rods_small')):
        json.dump({'parent': 'create:block/blaze_burner/' + parent}, open(os.path.join(ROOT, 'models', 'item', name + '.json'), 'w'))
    print('ok')
