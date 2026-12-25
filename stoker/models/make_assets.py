"""화부 모드의 파티클·효과 아이콘·화염구 텍스처를 그리고, Create의 실제 모델을 가리키는 아이템 모델을 씁니다.
실행: python3 make_assets.py"""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'stoker')
TEX = os.path.join(ROOT, 'textures')
N = 32


def blob(path, seed, inner, outer, alpha=1.0, ragged=0.35):
    """가운데가 밝은 불꽃·연기 덩어리."""
    rnd = random.Random(seed)
    lumps = [(rnd.uniform(-5, 5), rnd.uniform(-7, 4), rnd.uniform(6, 11)) for _ in range(6)]
    img = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            dx, dy = x - 15.5, y - 15.5
            v = max(max(0.0, 1 - math.hypot(dx - lx, dy - ly) / lr) for lx, ly, lr in lumps)
            v = min(1.0, v * (1.7 - ragged * rnd.random()))
            k = min(1.0, v * 1.2)
            img.putpixel((x, y), tuple(int(outer[i] + (inner[i] - outer[i]) * k) for i in range(3)) + (int(255 * alpha * min(1, v * 1.5)),))
    img.save(path)


def spark(path, seed):
    img = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            dx, dy = abs(x - 15.5), abs(y - 15.5)
            v = max(0.0, 1 - (dx / 3 + dy / 14), 1 - (dy / 3 + dx / 14))
            if v > 0:
                img.putpixel((x, y), (255, int(170 + 85 * v), int(40 + 180 * v), int(255 * min(1, v * 2.2))))
    img.save(path)


def fire_block(path, seed, stops):
    """화염구 상자의 16x16 면: 모드가 직접 그린 불 무늬."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            v = max(0.0, min(1.0, 1 - math.hypot(x - 7.5, y - 7.5) / 11 + rnd.uniform(-0.22, 0.22)))
            i = min(len(stops) - 2, int(v * (len(stops) - 1)))
            t = v * (len(stops) - 1) - i
            img.putpixel((x, y), tuple(int(stops[i][c] + (stops[i + 1][c] - stops[i][c]) * t) for c in range(3)) + (255,))
    img.save(path)


def save_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(data, open(path, 'w'))


def cube(a, b, texture, angle=None):
    e = {'from': [a, a, a], 'to': [b, b, b], 'faces': {f: {'uv': [0, 0, 16, 16], 'texture': texture}
                                                       for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if angle:
        e['rotation'] = {'origin': [8, 8, 8], 'axis': 'y', 'angle': angle}
    return e


PARTS = {'arm_stand': 'mechanical_arm/block', 'arm_cog': 'mechanical_arm/cog', 'arm_base': 'mechanical_arm/base',
         'arm_lower': 'mechanical_arm/lower_body', 'arm_upper': 'mechanical_arm/upper_body',
         'arm_claw': 'mechanical_arm/claw_base_goggles', 'arm_grip_upper': 'mechanical_arm/upper_claw_grip',
         'arm_grip_lower': 'mechanical_arm/lower_claw_grip', 'burner_cage': 'blaze_burner/block',
         'head_idle': 'blaze_burner/blaze/idle', 'head_active': 'blaze_burner/blaze/active',
         'head_super': 'blaze_burner/blaze/super_active', 'goggles': 'blaze_burner/goggles',
         'rods_small': 'blaze_burner/rods_small', 'rods_large': 'blaze_burner/rods_large',
         'super_rods_small': 'blaze_burner/superheated_rods_small', 'super_rods_large': 'blaze_burner/superheated_rods_large'}

if __name__ == '__main__':
    for d in ('particle', 'mob_effect', 'item'):
        os.makedirs(os.path.join(TEX, d), exist_ok=True)
    P = os.path.join(TEX, 'particle')
    for i in range(3):
        blob(f'{P}/flame_{i}.png', 11 + i, (255, 245, 170), (225, 70, 10))
        blob(f'{P}/blue_{i}.png', 21 + i, (225, 255, 255), (20, 90, 235))
        blob(f'{P}/smoke_{i}.png', 31 + i, (120, 112, 108), (55, 50, 50), alpha=0.8, ragged=0.6)
    spark(f'{P}/spark.png', 41)
    blob(os.path.join(TEX, 'mob_effect', 'scorched.png'), 51, (255, 240, 150), (220, 60, 10))
    Image.open(os.path.join(TEX, 'mob_effect', 'scorched.png')).resize((18, 18), Image.LANCZOS).save(
        os.path.join(TEX, 'mob_effect', 'scorched.png'))
    fire_block(f'{TEX}/item/fire_core.png', 61, [(150, 30, 0), (255, 110, 10), (255, 200, 40), (255, 250, 200)])
    fire_block(f'{TEX}/item/blue_core.png', 62, [(10, 30, 140), (30, 110, 240), (90, 210, 255), (235, 255, 255)])
    for n, tex in (('flame', 3), ('blue', 3), ('smoke', 3)):
        save_json(os.path.join(ROOT, 'particles', n + '.json'), {'textures': [f'stoker:{n}_{i}' for i in range(tex)]})
    save_json(os.path.join(ROOT, 'particles', 'spark.json'), {'textures': ['stoker:spark']})
    for name, parent in PARTS.items():
        save_json(os.path.join(ROOT, 'models', 'item', name + '.json'), {'parent': 'create:block/' + parent})
    for name, texture in (('fireball', 'stoker:item/fire_core'), ('blue_fireball', 'stoker:item/blue_core')):
        save_json(os.path.join(ROOT, 'models', 'item', name + '.json'),
                  {'textures': {'f': texture, 'particle': texture},
                   'elements': [cube(4, 12, '#f'), cube(4.6, 11.4, '#f', 45)]})
    print('ok')
