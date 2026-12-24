"""공장장 모드의 파티클·아이콘을 만들고, Create의 실제 모델을 가리키는 아이템 모델을 씁니다. 실행: python3 make_assets.py"""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'foreman')
PART = os.path.join(ROOT, 'textures', 'particle')
N = 32


def dust(name, seed):
    rnd = random.Random(seed)
    img = Image.new('RGBA', (N, N))
    lumps = [(rnd.uniform(-6, 6), rnd.uniform(-6, 6), rnd.uniform(5, 9)) for _ in range(6)]
    for y in range(N):
        for x in range(N):
            dx, dy = x - 15.5, y - 15.5
            v = max(max(0.0, 1 - math.hypot(dx - lx, dy - ly) / lr) for lx, ly, lr in lumps)
            v = min(1.0, v * (1.6 - 0.4 * rnd.random()))
            c = int(120 + 60 * v)
            img.putpixel((x, y), (c, int(c * 0.93), int(c * 0.82), int(255 * v)))
    img.save(os.path.join(PART, name + '.png'))


def chip(name, seed):
    """놋쇠 조각."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    pts = [(15.5 + math.cos(t) * rnd.uniform(6, 13), 15.5 + math.sin(t) * rnd.uniform(6, 13))
           for t in [k * math.tau / 5 + rnd.uniform(-0.2, 0.2) for k in range(5)]]
    for y in range(N):
        for x in range(N):
            if all((pts[(k + 1) % 5][0] - pts[k][0]) * (y - pts[k][1]) - (pts[(k + 1) % 5][1] - pts[k][1]) * (x - pts[k][0]) >= 0
                   for k in range(5)):
                s = 1.15 - 0.5 * y / N + rnd.uniform(-0.05, 0.05)
                img.putpixel((x, y), (min(255, int(222 * s)), min(255, int(170 * s)), min(255, int(70 * s)), 255))
    img.save(os.path.join(PART, name + '.png'))


def star_shape(img, cx, cy, r):
    pts = [(cx + math.sin(k * math.pi / 5) * (r if k % 2 == 0 else r * 0.45),
            cy - math.cos(k * math.pi / 5) * (r if k % 2 == 0 else r * 0.45)) for k in range(10)]
    for y in range(img.height):
        for x in range(img.width):
            inside = False
            for i in range(10):
                (x1, y1), (x2, y2) = pts[i], pts[(i + 1) % 10]
                if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
                    inside = not inside
            if inside:
                k = max(0.0, 1 - math.hypot(x - cx, y - cy) / r)
                img.putpixel((x, y), (255, int(200 + 55 * k), int(60 + 180 * k), 255))


def save_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(data, open(path, 'w'))


if __name__ == '__main__':
    os.makedirs(PART, exist_ok=True)
    os.makedirs(os.path.join(ROOT, 'textures', 'mob_effect'), exist_ok=True)
    for i in range(3):
        dust(f'dust_{i}', 11 + i)
        chip(f'chip_{i}', 31 + i)
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    star_shape(img, 15.5, 16.5, 14)
    img.save(os.path.join(PART, 'star.png'))
    icon = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    star_shape(icon, 6, 6, 5.5)
    star_shape(icon, 13, 10, 4)
    for x in range(2, 16):
        for y in (15, 16):
            icon.putpixel((x, y), (150, 150, 160, 255))
    icon.save(os.path.join(ROOT, 'textures', 'mob_effect', 'squashed.png'))
    for n, tex in (('dust', [f'foreman:dust_{i}' for i in range(3)]), ('chip', [f'foreman:chip_{i}' for i in range(3)]),
                   ('star', ['foreman:star'])):
        save_json(os.path.join(ROOT, 'particles', n + '.json'), {'textures': tex})
    for name, parent in (('grip_base', 'create:item/extendo_grip/item'), ('grip_bar', 'create:item/extendo_grip/thin_long'),
                         ('grip_hand', 'create:block/deployer/hand_pointing'), ('belt_start', 'create:block/belt/start'),
                         ('belt_middle', 'create:block/belt/middle'), ('belt_end', 'create:block/belt/end'),
                         ('press_head', 'create:block/mechanical_press/head'), ('ejector_lid', 'create:block/weighted_ejector/top')):
        save_json(os.path.join(ROOT, 'models', 'item', name + '.json'), {'parent': parent})
    print('ok')
