"""드릴 기사 모드의 톱날 모델(64x64 아틀라스)과 파티클 텍스처를 만듭니다. 바닐라 텍스처/모델은 쓰지 않습니다.
모델은 요소(상자) 110개 이하로 두어 렉을 막습니다. 실행: python3 make_assets.py > log (파이프로 자르지 마세요)
톱날 원판은 z축이 법선입니다."""
import json, math, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'driller')
random.seed(23)
MAX_ELEMENTS = 110

MATS = {
    'steel':   ((178, 186, 198), 14, 'v'),
    'blade':   ((214, 222, 232), 10, 'v'),
    'dark':    ((52, 56, 64), 8, 'n'),
    'orange':  ((232, 120, 30), 10, 'h'),
    'orange2': ((250, 150, 52), 10, 'h'),
    'yellow':  ((246, 200, 36), 8, 'h'),
    'rubber':  ((36, 38, 42), 6, 'n'),
    'coal':    ((24, 24, 28), 6, 'n'),
    'grey':    ((120, 124, 132), 10, 'v'),
    'red':     ((200, 40, 40), 10, 'h'),
    'green':   ((60, 180, 80), 10, 'h'),
    'glass':   ((150, 212, 246), 8, 'glass'),
    'glow':    ((255, 236, 150), 10, 'glow'),
    'brass':   ((214, 172, 74), 12, 'h'),
    'tooth':   ((236, 240, 246), 6, 'n'),
    'rust':    ((150, 70, 40), 12, 'h'),
}
ORDER = list(MATS)


def atlas():
    img = Image.new('RGBA', (64, 64))
    for i, name in enumerate(ORDER):
        (r, g, b), var, mode = MATS[name]
        cx, cy = (i % 4) * 16, (i // 4) * 16
        sc = [random.randint(-var, var) for _ in range(16)]
        sr = [random.randint(-var, var) for _ in range(16)]
        for y in range(16):
            for x in range(16):
                d = random.randint(-var // 2, var // 2)
                if mode == 'v': d = sc[x] + d // 2
                elif mode == 'h': d = sr[y] + d // 2
                col = [r + d, g + d, b + d]
                if mode == 'glass':
                    k = (x + y) / 30.0
                    col = [c + 30 * k for c in col]
                    if abs(x - y) in (1, 2): col = [c + 50 for c in col]
                if mode == 'glow':
                    k = min(1.0, math.hypot(x - 7.5, y - 7.5) / 8.0)
                    tgt = (255, 252, 214)
                    col = [tgt[j] * (1 - k) + col[j] * k for j in range(3)]
                img.putpixel((cx + x, cy + y), tuple(max(0, min(255, int(c))) for c in col) + (255,))
    img.save(os.path.join(ROOT, 'textures', 'item', 'tools.png'))


def uv(mat):
    i = ORDER.index(mat)
    cx, cy = (i % 4) * 4, (i // 4) * 4
    return [cx, cy, cx + 4, cy + 4]


def box(a, b, mat, rot=None):
    face = {'uv': uv(mat), 'texture': '#t'}
    e = {'from': [round(v, 3) for v in a], 'to': [round(v, 3) for v in b],
         'faces': {s: dict(face) for s in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if rot is not None:
        angle, axis, origin = rot
        assert angle in (-45, -22.5, 0, 22.5, 45), f'허용되지 않는 회전 각도: {angle}'
        e['rotation'] = {'angle': angle, 'axis': axis, 'origin': origin}
    return [e]


def zcyl(z0, z1, side, mat, cx=8, cy=8):
    """앞뒤(z축) 팔각 원통."""
    h = side / 2
    return (box([cx - h, cy - h, z0], [cx + h, cy + h, z1], mat)
            + box([cx - h, cy - h, z0], [cx + h, cy + h, z1], mat, (45, 'z', [cx, cy, (z0 + z1) / 2])))


def xcyl(x0, x1, cy, cz, side, mat):
    """가로(x축) 팔각 원통."""
    h = side / 2
    return (box([x0, cy - h, cz - h], [x1, cy + h, cz + h], mat)
            + box([x0, cy - h, cz - h], [x1, cy + h, cz + h], mat, (45, 'x', [(x0 + x1) / 2, cy, cz])))


def blade_disc(cx, cy, r, z0, z1, axis):
    """톱날 원판: 얇은 직사각형 4장을 22.5도씩 돌려 겹친 16각 원판. axis는 원판의 법선입니다."""
    e = []
    L, W = r * 0.93, r * 0.40
    for a in (0, 22.5, 45, -22.5):
        if axis == 'z':
            e += box([cx - L, cy - W, z0], [cx + L, cy + W, z1], 'blade', (a, 'z', [cx, cy, (z0 + z1) / 2]))
        else:
            e += box([z0, cx - W, cy - L], [z1, cx + W, cy + L], 'blade', (a, 'x', [(z0 + z1) / 2, cx, cy]))
    # 톱니: 둘레에 놓은 작은 상자 16개
    for k in range(16):
        t = k * math.tau / 16
        px, py = cx + math.cos(t) * (r + 0.2), cy + math.sin(t) * (r + 0.2)
        s = 0.55
        if axis == 'z':
            e += box([px - s, py - s, z0 - 0.05], [px + s, py + s, z1 + 0.05], 'tooth')
        else:
            e += box([z0 - 0.05, px - s, py - s], [z1 + 0.05, px + s, py + s], 'tooth')
    return e


def saw_blade_elems():
    e = blade_disc(8, 8, 6.4, 7.5, 8.5, 'z')
    e += zcyl(7.3, 8.7, 3.0, 'dark')
    e += zcyl(7.2, 8.8, 1.4, 'steel')
    e += zcyl(7.0, 9.0, 0.7, 'brass')
    # 안쪽 홈(볼트 구멍처럼 보이게)
    for k in range(4):
        t = k * math.tau / 4 + 0.4
        px, py = 8 + math.cos(t) * 3.4, 8 + math.sin(t) * 3.4
        e += box([px - 0.5, py - 0.5, 7.4], [px + 0.5, py + 0.5, 8.6], 'dark')
    return e


def model(elements, display):
    return {'textures': {'t': 'driller:item/tools', 'particle': 'driller:item/tools'}, 'elements': elements,
            'display': display, 'gui_light': 'front'}


def write(name, m):
    n = len(m['elements'])
    print(f'{name}: 요소 {n}개 (면 최대 {n * 6}개){"  <- 한도 초과" if n > MAX_ELEMENTS else ""}')
    with open(os.path.join(ROOT, 'models', 'item', name + '.json'), 'w') as f:
        json.dump(m, f, indent=1)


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
    os.makedirs(os.path.join(ROOT, 'textures', 'item'), exist_ok=True)
    os.makedirs(os.path.join(ROOT, 'models', 'item'), exist_ok=True)
    os.makedirs(PART, exist_ok=True)
    os.makedirs(os.path.join(ROOT, 'particles'), exist_ok=True)
    atlas()
    write('saw_blade', model(saw_blade_elems(), {'gui': {'rotation': [10, 30, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}))
    # Create의 드릴 머리만 따로 그리기 위한 아이템(돌아가는 머리)
    with open(os.path.join(ROOT, 'models', 'item', 'drill_head.json'), 'w') as f:
        json.dump({'parent': 'create:block/mechanical_drill/head'}, f)
    for i in range(3):
        blob(f'smoke_{i}', (96, 92, 90), (34, 32, 32), noise=0.35, seed=10 + i)
        chip(f'dust_{i}', 40 + i)
    spark()
    sets = {'smoke': 3, 'dust': 3, 'spark': 1}
    for n, k in sets.items():
        tex = [f'driller:{n}_{i}' for i in range(k)] if k > 1 else [f'driller:{n}']
        json.dump({'textures': tex}, open(os.path.join(ROOT, 'particles', n + '.json'), 'w'))
    print('ok')
