"""지뢰병의 지뢰 모델(Create 기계 모델)·파티클·효과 아이콘을 만듭니다. 실행: python3 make_assets.py"""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'sapper')
TEX = os.path.join(ROOT, 'textures')
# 지뢰는 Create의 실제 기계 모델을 그대로 가져다 코드에서 조립합니다(Mine.java).
MODELS = {
    'piston': 'mechanical_piston/normal/block', 'pole': 'piston_extension_pole', 'millstone': 'millstone/block',
    'saw': 'mechanical_saw/vertical', 'blade': 'mechanical_saw/blade_vertical_active',
    'fan': 'encased_fan/block', 'propeller': 'encased_fan/propeller',
    'pulley': 'rope_pulley/block', 'coil': 'rope_pulley/rope_coil', 'rope': 'rope_pulley/rope',
    'lamp_on': 'rose_quartz_lamp_powered', 'lamp_off': 'rose_quartz_lamp', 'shard': 'cogwheel_shaftless',
}


def mines():
    folder = os.path.join(ROOT, 'models', 'item')
    for old in os.listdir(folder):
        os.remove(os.path.join(folder, old))
    for name, parent in MODELS.items():
        json.dump({'parent': 'create:block/' + parent}, open(os.path.join(folder, name + '.json'), 'w'))
    # 추격 톱날: Create의 반쪽 날 두 개를 한 모델로 묶어 둥근 원판으로(가운데가 모델 중심)
    half = 'create:block/' + MODELS['blade']
    json.dump({'loader': 'forge:composite', 'textures': {'particle': 'create:block/axis_top'}, 'children': {
        'front': {'parent': half, 'transform': {'translation': [0, 0, -0.1875]}},
        'back': {'parent': half, 'transform': {'origin': 'center', 'rotation': {'y': 180}, 'translation': [0, 0, 0.1875]}},
    }}, open(os.path.join(folder, 'disc.json'), 'w'))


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
