"""지뢰병의 지뢰 모델(Create 텍스처만 씀)·파티클·효과 아이콘을 만듭니다. 실행: python3 make_assets.py"""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'sapper')
TEX = os.path.join(ROOT, 'textures')
FACES = ('north', 'south', 'east', 'west', 'up', 'down')
T = {'andesite': 'create:block/andesite_casing', 'brass': 'create:block/brass_casing', 'copper': 'create:block/copper_casing',
     'gold': 'create:block/brass_block', 'steel': 'create:block/andesite_block', 'chain': 'create:block/encased_chain_drive',
     'top': 'create:block/mechanical_saw_top', 'saw': 'create:block/static_saw', 'on': 'create:block/rose_quartz_lamp_powered',
     'off': 'create:block/rose_quartz_lamp_dim'}


def box(a, b, tex, rot=None):
    """면 크기에 맞춰 텍스처를 잘라 붙인 상자."""
    x0, y0, z0 = a
    x1, y1, z1 = b
    uv = {'north': (x0, z0), 'up': None}
    size = {'north': (x1 - x0, y1 - y0), 'south': (x1 - x0, y1 - y0), 'east': (z1 - z0, y1 - y0), 'west': (z1 - z0, y1 - y0),
            'up': (x1 - x0, z1 - z0), 'down': (x1 - x0, z1 - z0)}
    faces = {}
    for f in FACES:
        w, h = (min(16, max(0.5, v)) for v in size[f])
        faces[f] = {'uv': [8 - w / 2, 8 - h / 2, 8 + w / 2, 8 + h / 2], 'texture': '#' + tex}
    e = {'from': list(a), 'to': list(b), 'faces': faces}
    if rot:
        e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': list(rot[2])}
    return e


def octagon(y0, y1, radius, tex):
    """8 ± radius 크기의 팔각 기둥."""
    r, c = radius, radius * 0.6
    return [box((8 - r, y0, 8 - c), (8 + r, y1, 8 + c), tex), box((8 - c, y0 + 0.01, 8 - r), (8 + c, y1 + 0.01, 8 + r), tex),
            box((8 - c * 1.25, y0 + 0.02, 8 - c * 1.25), (8 + c * 1.25, y1 + 0.02, 8 + c * 1.25), tex)]


def model(name, elements):
    used = sorted({f['texture'][1:] for e in elements for f in e['faces'].values()})
    textures = {k: T[k] for k in used}
    textures['particle'] = T[used[0]]
    path = os.path.join(ROOT, 'models', 'item', name + '.json')
    json.dump({'textures': textures, 'elements': elements}, open(path, 'w'))


def mines():
    plate = octagon(0, 2, 7, 'andesite') + [box((x, 1.5, z), (x + 2, 3, z + 2), 'gold') for x in (2.5, 11.5) for z in (2.5, 11.5)]
    model('plate', plate)
    # 도약 지뢰: 구리 통 + 놋쇠 띠와 뚜껑 + 네 개의 발판
    betty = octagon(2, 7, 4, 'copper') + octagon(3, 4, 4.4, 'gold') + octagon(7, 8.5, 3.2, 'brass') + octagon(8.5, 9.5, 1.2, 'gold')
    betty += [box((7.25, 8, z), (8.75, 11, z + 1), 'steel') for z in (4.5, 10.5)]
    betty += [box((x, 8, 7.25), (x + 1, 11, 8.75), 'steel') for x in (4.5, 10.5)]
    model('betty', betty)
    # 톱날 지뢰: 톱날이 누워 들어가 있는 놋쇠 받침
    model('saw_housing', [box((3, 2, 3), (13, 4, 13), 'brass'), box((3.5, 4, 7), (12.5, 4.6, 9), 'top'),
                          box((6, 4, 6), (10, 5.5, 10), 'gold')])
    blade = []
    for z0, z1, v0, v1 in ((0, 8, 8, 16), (8, 16, 16, 8)):
        e = {'from': [0, 8, z0], 'to': [16, 8, z1], 'faces': {'up': {'uv': [0, v0, 16, v1], 'texture': '#saw'},
                                                           'down': {'uv': [0, v1, 16, v0], 'texture': '#saw'}}}
        blade.append(e)
    blade += octagon(7.4, 8.6, 2.4, 'gold') + octagon(8.6, 9.2, 1, 'steel')
    model('saw_blade', blade)
    # 파편 지뢰: +z를 보는 굽은 놋쇠 판, 앞면에 톱니못
    wall = [box((5, 4, 7), (11, 11, 9), 'brass'),
            box((11, 4, 7), (15, 11, 9), 'brass', (22.5, 'y', (11, 8, 8))),
            box((1, 4, 7), (5, 11, 9), 'brass', (-22.5, 'y', (5, 8, 8)))]
    wall += [box((x, y, 9), (x + 1.4, y + 1.4, 9.8), 'steel') for x in (5.7, 7.3, 8.9) for y in (5, 7, 9)]
    wall += [box((x, 0, 7), (x + 1, 4, 9), 'steel') for x in (4, 11)] + [box((5, 11, 7.5), (11, 12, 8.5), 'gold')]
    model('shrapnel', wall)
    # 속박 지뢰: 사슬 드럼 상자와 네 갈고리
    bind = [box((4, 2, 4), (12, 6, 12), 'chain'), box((5, 6, 5), (11, 7, 11), 'andesite')]
    for x, z in ((2, 2), (12, 2), (2, 12), (12, 12)):
        bind += [box((x, 2, z), (x + 2, 6.5, z + 2), 'steel'), box((x + 0.5, 6.5, z + 0.5), (x + 1.5, 8, z + 1.5), 'gold')]
    model('bind', bind)
    model('lamp_on', [box((6.5, 9, 6.5), (9.5, 12, 9.5), 'on')])
    model('lamp_off', [box((6.5, 9, 6.5), (9.5, 12, 9.5), 'off')])
    # 속박 사슬 고리: 네모 고리를 마디마디 이어 만듭니다
    ring = []
    for i in range(6):
        p = 1 + i * 2.4
        big = i % 2 == 0
        h = (7.2, 8.8) if big else (7.6, 8.4)
        ring += [box((p, h[0], 0.5), (p + 2.2, h[1], 2), 'steel'), box((p, h[0], 14), (p + 2.2, h[1], 15.5), 'steel'),
                 box((0.5, h[0], p), (2, h[1], p + 2.2), 'steel'), box((14, h[0], p), (15.5, h[1], p + 2.2), 'steel')]
    model('chain_ring', ring)
    json.dump({'parent': 'create:block/cogwheel_shaftless'}, open(os.path.join(ROOT, 'models', 'item', 'shard.json'), 'w'))


N = 32


def blob(path, seed, inner, outer, alpha=1.0, ragged=0.35):
    rnd = random.Random(seed)
    lumps = [(rnd.uniform(-6, 6), rnd.uniform(-6, 6), rnd.uniform(6, 11)) for _ in range(6)]
    img = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            dx, dy = x - 15.5, y - 15.5
            v = max(max(0.0, 1 - math.hypot(dx - lx, dy - ly) / lr) for lx, ly, lr in lumps)
            v = min(1.0, v * (1.7 - ragged * rnd.random()))
            k = min(1.0, v * 1.2)
            img.putpixel((x, y), tuple(int(outer[i] + (inner[i] - outer[i]) * k) for i in range(3)) + (int(255 * alpha * min(1, v * 1.5)),))
    img.save(path)


def spark(path):
    img = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            dx, dy = abs(x - 15.5), abs(y - 15.5)
            v = max(0.0, 1 - (dx / 3 + dy / 14), 1 - (dy / 3 + dx / 14))
            if v > 0:
                img.putpixel((x, y), (255, int(170 + 85 * v), int(40 + 180 * v), int(255 * min(1, v * 2.2))))
    img.save(path)


def mark(path):
    """내 지뢰 표시: 아래를 가리키는 놋쇠 화살표."""
    img = Image.new('RGBA', (N, N))
    for y in range(6, 27):
        half = 9 if y < 14 else max(0, (26 - y))
        half = 4 if y < 14 else half
        for x in range(16 - half, 16 + half):
            edge = x in (16 - half, 15 + half) or y in (6, 14)
            img.putpixel((x, y), (60, 35, 10, 255) if edge else (255, 200, 70, 255))
    img.save(path)


if __name__ == '__main__':
    for d in ('particle', 'mob_effect'):
        os.makedirs(os.path.join(TEX, d), exist_ok=True)
    os.makedirs(os.path.join(ROOT, 'particles'), exist_ok=True)
    mines()
    P = os.path.join(TEX, 'particle')
    for i in range(3):
        blob(f'{P}/flash_{i}.png', 11 + i, (255, 250, 210), (240, 120, 20))
        blob(f'{P}/smoke_{i}.png', 31 + i, (135, 125, 115), (55, 50, 48), alpha=0.85, ragged=0.6)
    spark(f'{P}/spark.png')
    mark(f'{P}/mark.png')
    blob(os.path.join(TEX, 'mob_effect', 'bound.png'), 51, (230, 235, 240), (90, 95, 105))
    Image.open(os.path.join(TEX, 'mob_effect', 'bound.png')).resize((18, 18), Image.LANCZOS).save(
        os.path.join(TEX, 'mob_effect', 'bound.png'))
    for n in ('flash', 'smoke'):
        json.dump({'textures': [f'sapper:{n}_{i}' for i in range(3)]}, open(os.path.join(ROOT, 'particles', n + '.json'), 'w'))
    for n in ('spark', 'mark'):
        json.dump({'textures': ['sapper:' + n]}, open(os.path.join(ROOT, 'particles', n + '.json'), 'w'))
    print('ok')
