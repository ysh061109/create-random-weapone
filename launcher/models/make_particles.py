"""미사일 폭발/표적 파티클 텍스처(32x32, 투명 배경)를 직접 그립니다. 바닐라 텍스처는 쓰지 않습니다."""
import math, os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'launcher')
random.seed(5)
N = 32

def blob(name, inner, outer, hard=0.0, noise=0.25, seed=0):
    """부드러운 덩어리: 가운데 inner 색 -> 가장자리 outer 색, 가장자리는 투명해지는 불규칙한 구름."""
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
    img.save(os.path.join(OUT, 'textures', 'particle', name + '.png'))

def mark():
    """표적 표시: 바깥 고리 + 네 모서리 괄호 + 가운데 십자 + 점. 빨강/노랑."""
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    red, yel = (255, 54, 40, 255), (255, 214, 60, 255)
    c = 15.5
    for y in range(N):
        for x in range(N):
            d = math.hypot(x - c, y - c)
            if 11.5 <= d <= 13.2:
                img.putpixel((x, y), red)
            ax, ay = abs(x - c), abs(y - c)
            if 3.5 <= max(ax, ay) <= 7 and min(ax, ay) <= 0.8:
                img.putpixel((x, y), yel)
            if d <= 1.6:
                img.putpixel((x, y), yel)
            if 14.2 <= max(ax, ay) <= 15.5 and min(ax, ay) >= 8:
                img.putpixel((x, y), yel)   # 모서리 괄호
    img.save(os.path.join(OUT, 'textures', 'particle', 'mark.png'))

def dot():
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    for y in range(N):
        for x in range(N):
            d = math.hypot(x - 15.5, y - 15.5)
            if d < 9:
                k = 1 - d / 9
                img.putpixel((x, y), (255, int(60 + 140 * k), int(40 * k), int(255 * min(1, k * 2))))
    img.save(os.path.join(OUT, 'textures', 'particle', 'dot.png'))

def spark():
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    for y in range(N):
        for x in range(N):
            d = math.hypot((x - 15.5) * 1.0, (y - 15.5) * 2.6)
            if d < 10:
                k = 1 - d / 10
                img.putpixel((x, y), (255, int(200 + 55 * k), int(90 + 140 * k), int(255 * min(1, k * 2.2))))
    img.save(os.path.join(OUT, 'textures', 'particle', 'spark.png'))

if __name__ == '__main__':
    os.makedirs(os.path.join(OUT, 'textures', 'particle'), exist_ok=True)
    os.makedirs(os.path.join(OUT, 'particles'), exist_ok=True)
    import json
    for i in range(3):
        blob(f'fire_{i}', (255, 238, 150), (226, 70, 18), hard=0.1, seed=i)
        blob(f'smoke_{i}', (96, 92, 90), (34, 32, 32), noise=0.35, seed=10 + i)
        blob(f'core_{i}', (255, 255, 240), (255, 220, 120), hard=0.4, noise=0.1, seed=20 + i)
    mark(); dot(); spark()
    sets = {'fire': 3, 'smoke': 3, 'core': 3, 'mark': 1, 'dot': 1, 'spark': 1}
    for n, k in sets.items():
        tex = [f'launcher:{n}_{i}' for i in range(k)] if k > 1 else [f'launcher:{n}']
        json.dump({'textures': tex}, open(os.path.join(OUT, 'particles', n + '.json'), 'w'))
    print('ok')
