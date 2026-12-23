"""드릴 기사 모드의 파티클 텍스처를 만듭니다. 장치 모양은 모두 Create의 실제 모델을 그대로 씁니다
(models/item/drill_head.json, saw_blade.json 은 Create의 드릴 머리·톱날 모델을 가리킵니다). 실행: python3 make_assets.py"""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'driller')
random.seed(23)

# --- 파티클 -------------------------------------------------------------------------------------
N = 32
PART = os.path.join(ROOT, 'textures', 'particle')


def blob(name, inner, outer, hard=0.0, noise=0.25, seed=0):
    rnd = random.Random(seed)
    img = Image.new('RGBA', (N, N))
    lumps = [(rnd.uniform(-5, 5), rnd.uniform(-5, 5), rnd.uniform(5, 9)) for _ in range(5)]
    for y in range(N):
        for x in range(N):
            dx, dy = x - 15.5, y - 15.5
            v = max(0.0, 1 - math.hypot(dx, dy) / 15.0)
            for lx, ly, lr in lumps:
                v = max(v, 0.9 * max(0.0, 1 - math.hypot(dx - lx, dy - ly) / lr))
            v *= 1 - noise * rnd.random()
            v = min(1.0, v * (1.3 + hard))
            k = max(0.0, min(1.0, (v - 0.35) / 0.65))
            col = [inner[i] * k + outer[i] * (1 - k) for i in range(3)]
            a = max(0.0, min(1.0, v * 1.4))
            img.putpixel((x, y), tuple(int(c) for c in col) + (int(255 * a),))
    img.save(os.path.join(PART, name + '.png'))


def spark():
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    for y in range(N):
        for x in range(N):
            d = math.hypot((x - 15.5) * 1.0, (y - 15.5) * 2.6)
            if d < 10:
                k = 1 - d / 10
                img.putpixel((x, y), (255, int(200 + 55 * k), int(90 + 140 * k), int(255 * min(1, k * 2.2))))
    img.save(os.path.join(PART, 'spark.png'))


def chip(name, seed):
    """부서진 조각: 모서리가 각진 작은 파편."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    pts = [(15.5 + math.cos(t) * rnd.uniform(5, 11), 15.5 + math.sin(t) * rnd.uniform(5, 11))
           for t in [k * math.tau / 6 + rnd.uniform(-0.2, 0.2) for k in range(6)]]
    base = rnd.choice([(150, 120, 90), (120, 110, 100), (170, 140, 100)])
    for y in range(N):
        for x in range(N):
            inside = True
            for k in range(6):
                (x1, y1), (x2, y2) = pts[k], pts[(k + 1) % 6]
                if (x2 - x1) * (y - y1) - (y2 - y1) * (x - x1) < 0:
                    inside = False
                    break
            if inside:
                d = rnd.randint(-18, 18)
                shade = 1.0 - 0.3 * (y / N)
                img.putpixel((x, y), tuple(max(0, min(255, int((c + d) * shade))) for c in base) + (255,))
    img.save(os.path.join(PART, name + '.png'))


if __name__ == '__main__':
    os.makedirs(PART, exist_ok=True)
    os.makedirs(os.path.join(ROOT, 'particles'), exist_ok=True)
    for i in range(3):
        blob(f'smoke_{i}', (96, 92, 90), (34, 32, 32), noise=0.35, seed=10 + i)
        chip(f'dust_{i}', 40 + i)
    spark()
    sets = {'smoke': 3, 'dust': 3, 'spark': 1}
    for n, k in sets.items():
        tex = [f'driller:{n}_{i}' for i in range(k)] if k > 1 else [f'driller:{n}']
        json.dump({'textures': tex}, open(os.path.join(ROOT, 'particles', n + '.json'), 'w'))
    print('ok')
