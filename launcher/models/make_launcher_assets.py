"""미사일 런처 모드의 텍스처(64x64 아틀라스)와 상자 모델을 만듭니다. 바닐라 텍스처/모델은 쓰지 않습니다.
모델당 요소(상자) 수는 약 110개 이하로 두어 렉을 막습니다. 실행: python3 make_launcher_assets.py > log (파이프로 자르지 마세요)"""
import json, math, os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'launcher')
random.seed(11)
MAX_ELEMENTS = 110

MATS = {
    'steel':      ((172, 180, 192), 14, 'v'),
    'dark':       ((52, 56, 64), 8, 'n'),
    'olive':      ((84, 98, 58), 10, 'h'),
    'olive_light':((112, 126, 80), 10, 'h'),
    'rubber':     ((36, 38, 42), 6, 'n'),
    'brass':      ((214, 172, 74), 12, 'h'),
    'white':      ((232, 236, 240), 6, 'n'),
    'ember':      ((255, 132, 42), 18, 'h'),
    'red':        ((200, 40, 40), 10, 'h'),
    'coal':       ((26, 26, 30), 6, 'n'),
    'blue':       ((72, 164, 238), 10, 'grid'),
    'glass':      ((150, 212, 246), 8, 'glass'),
    'glow':       ((255, 206, 92), 10, 'glow'),
    'yellow':     ((246, 200, 36), 8, 'h'),
    'green':      ((60, 150, 70), 10, 'h'),
    'grey':       ((120, 124, 132), 10, 'v'),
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
                if mode == 'grid' and (x % 4 == 0 or y % 4 == 0): col = [c + 40 for c in col]
                if mode == 'glass':
                    k = (x + y) / 30.0
                    col = [c + 30 * k for c in col]
                    if abs(x - y) in (1, 2): col = [c + 50 for c in col]
                if mode == 'glow':
                    k = min(1.0, math.hypot(x - 7.5, y - 7.5) / 8.0)
                    tgt = (255, 250, 200)
                    col = [tgt[j] * (1 - k) + col[j] * k for j in range(3)]
                img.putpixel((cx + x, cy + y), tuple(max(0, min(255, int(c))) for c in col) + (255,))
    img.save(os.path.join(OUT, 'textures', 'item', 'launcher.png'))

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

def hcyl(x0, x1, cy, cz, side, mat):
    """가로(x축) 팔각 원통."""
    h = side / 2
    return (box([x0, cy - h, cz - h], [x1, cy + h, cz + h], mat)
            + box([x0, cy - h, cz - h], [x1, cy + h, cz + h], mat, (45, 'x', [(x0 + x1) / 2, cy, cz])))

def zcyl(z0, z1, side, mat, cx=8, cy=8):
    """앞뒤(z축) 팔각 원통."""
    h = side / 2
    return (box([cx - h, cy - h, z0], [cx + h, cy + h, z1], mat)
            + box([cx - h, cy - h, z0], [cx + h, cy + h, z1], mat, (45, 'z', [cx, cy, (z0 + z1) / 2])))

def launcher_elems():
    e = []
    cy, cz = 9.0, 8.0
    e += hcyl(1.0, 15.0, cy, cz, 4.4, 'olive')            # 발사관
    e += hcyl(0.0, 1.4, cy, cz, 5.0, 'dark')              # 포구 보강 링
    e += hcyl(0.2, 0.9, cy, cz, 3.2, 'coal')              # 포구 안쪽 그림자
    for x, m in ((2.0, 'yellow'), (3.1, 'coal'), (4.2, 'yellow')):
        e += hcyl(x, x + 0.8, cy, cz, 4.7, m)             # 경고 줄무늬
    e += hcyl(7.6, 8.0, cy, cz, 4.8, 'steel')             # 보강 링
    e += hcyl(11.6, 12.0, cy, cz, 4.8, 'steel')
    e += hcyl(14.4, 16.2, cy, cz, 5.6, 'dark')            # 후방 배기 나팔
    e += hcyl(15.2, 16.4, cy, cz, 3.8, 'coal')
    e += box([15.7, 6.2, 5.4], [16.1, 11.8, 10.6], 'rubber')   # 어깨 받침
    # 조준경
    e += box([5.0, 11.2, 7.2], [10.0, 12.0, 8.8], 'dark')      # 레일
    e += hcyl(4.4, 10.6, 12.9, cz, 1.8, 'dark')
    e += hcyl(3.8, 4.5, 12.9, cz, 2.2, 'steel')
    e += box([3.7, 12.1, 7.1], [3.9, 13.7, 8.9], 'glass')
    e += box([6.0, 11.9, 7.4], [6.6, 12.2, 8.6], 'steel') + box([9.0, 11.9, 7.4], [9.6, 12.2, 8.6], 'steel')
    e += box([7.6, 13.8, 7.6], [8.8, 14.0, 8.4], 'red')        # 조준경 위 표시등
    e += box([10.8, 12.0, 7.6], [11.8, 12.6, 8.4], 'green')    # 잠금 표시등
    # 전방 손잡이 + 배터리
    e += box([5.2, 3.6, 7.3], [7.4, 7.0, 8.7], 'rubber')
    e += box([5.0, 3.2, 7.0], [7.6, 3.8, 9.0], 'dark')
    e += box([9.0, 4.4, 6.6], [13.0, 6.8, 9.4], 'olive_light')
    e += box([9.4, 4.8, 9.4], [12.6, 6.4, 9.6], 'blue')         # 배터리 상태창
    e += box([9.0, 4.4, 6.5], [13.0, 4.8, 9.5], 'dark')
    # 뒤쪽 권총 손잡이와 방아쇠울
    e += box([12.8, 3.2, 7.2], [14.4, 7.0, 8.8], 'rubber', (22.5, 'z', [13.6, 7.0, 8.0]))
    e += box([11.0, 4.8, 7.7], [12.8, 5.2, 8.3], 'dark')
    e += box([11.0, 5.2, 7.7], [11.4, 6.8, 8.3], 'dark')
    e += box([11.8, 5.6, 7.8], [12.2, 6.8, 8.2], 'red')         # 방아쇠
    # 측면 장비
    e += box([8.4, 8.6, 5.6], [11.0, 9.4, 6.0], 'steel')
    e += box([2.4, 7.0, 5.6], [4.0, 8.4, 5.9], 'grey')
    e += box([2.4, 7.0, 10.1], [4.0, 8.4, 10.4], 'grey')
    e += box([12.4, 9.0, 10.2], [14.0, 10.0, 10.5], 'yellow')
    return e

def missile_elems(scale=1.0, nuke=False):
    """z축을 따라 놓인 미사일(코끝 +z). 중심은 (8,8,8). 회전은 허용 각도만 씁니다."""
    e = []
    body = 'olive' if nuke else 'white'
    s = 3.4 * scale
    if nuke:
        s = 5.4
    z_body0, z_body1 = (2.5, 11.0) if nuke else (3.0, 11.5)
    e += zcyl(z_body0, z_body1, s, body)
    # 코 (오지브): 점점 가늘어지는 단
    nose = ((11.5, 12.6, 0.82, body), (12.6, 13.6, 0.62, 'red'), (13.6, 14.6, 0.40, 'red'),
            (14.6, 15.3, 0.22, 'dark'), (15.3, 15.8, 0.10, 'coal'))
    if nuke:
        nose = ((11.0, 12.4, 0.86, 'olive'), (12.4, 13.6, 0.66, 'yellow'), (13.6, 14.8, 0.42, 'coal'),
                (14.8, 15.5, 0.22, 'dark'), (15.5, 16.0, 0.10, 'coal'))
    for a, b, k, m in nose:
        e += zcyl(a, b, s * k, m)
    # 줄무늬
    if nuke:
        for z, m in ((4.0, 'yellow'), (4.9, 'coal'), (5.8, 'yellow'), (6.7, 'coal')):
            e += zcyl(z, z + 0.9, s + 0.5, m)
        e += zcyl(8.2, 9.6, s + 0.4, 'red')
        # 방사능 표시: 노란 원판 + 검은 점
        e += box([5.9, 10.6, 8.15], [10.1, 11.0, 9.0], 'coal') if False else []
        e += box([7.2, 10.4, 7.0], [8.8, 10.9, 7.6], 'yellow')
    else:
        e += zcyl(5.2, 5.9, s + 0.4, 'red')
        e += zcyl(8.8, 9.3, s + 0.4, 'yellow')
        e += zcyl(10.0, 10.6, s + 0.4, 'coal')
    # 패널 이음매
    e += zcyl(z_body0 + 2.6, z_body0 + 2.9, s + 0.2, 'grey')
    # 꼬리 날개: 서로 직교하는 두 판을 45도 돌려 X자 꼬리
    fin_h = 4.6 if nuke else 3.6
    zr0, zr1 = (0.2, 4.2) if nuke else (0.4, 4.6)
    fm = 'dark' if nuke else 'steel'
    e += box([7.7, 8 - fin_h, zr0], [8.3, 8 + fin_h, zr1], fm, (45, 'z', [8, 8, 2]))
    e += box([8 - fin_h, 7.7, zr0], [8 + fin_h, 8.3, zr1], fm, (45, 'z', [8, 8, 2]))
    # 카나드 (앞쪽 작은 날개)
    c = 2.6 if nuke else 2.2
    e += box([7.8, 8 - c, 9.6], [8.2, 8 + c, 10.8], fm, (45, 'z', [8, 8, 10]))
    e += box([8 - c, 7.8, 9.6], [8 + c, 8.2, 10.8], fm, (45, 'z', [8, 8, 10]))
    # 노즐과 불꽃 코어
    nz = 3.2 if nuke else 2.6
    e += zcyl(0.4 if not nuke else 0.8, z_body0 + 0.4, nz, 'dark')
    e += zcyl(0.0, 0.6, nz * 0.7, 'glow')
    e += zcyl(0.0, 0.2, nz * 0.45, 'ember')
    return e

def display_launcher():
    sc = 0.6
    hand = {'rotation': [0, -90, 25], 'translation': [-1.0, 3.0, 5.5], 'scale': [0.42, 0.42, 0.42]}
    return {
        'thirdperson_righthand': {'rotation': [0, -90, 0], 'translation': [0, 1.8, 0.6], 'scale': [sc] * 3},
        'thirdperson_lefthand': {'rotation': [0, 90, 0], 'translation': [0, 1.8, 0.6], 'scale': [sc] * 3},
        'firstperson_righthand': hand,
        'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [1.0, 3.0, 5.5], 'scale': [0.42] * 3},
        'gui': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5] * 3},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    }

def display_missile(held=0.6):
    return {
        'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 1], 'scale': [held] * 3},
        'thirdperson_lefthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 1], 'scale': [held] * 3},
        'firstperson_righthand': {'rotation': [20, -20, 0], 'translation': [1.0, 3.0, 2.0], 'scale': [0.5] * 3},
        'firstperson_lefthand': {'rotation': [20, 20, 0], 'translation': [-1.0, 3.0, 2.0], 'scale': [0.5] * 3},
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [1.0] * 3},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1.0] * 3},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.9] * 3},
    }

def model(elements, display):
    return {'textures': {'t': 'launcher:item/launcher', 'particle': 'launcher:item/launcher'}, 'elements': elements,
            'display': display, 'gui_light': 'front'}

def write(name, m):
    n = len(m['elements'])
    print(f'{name}: 요소 {n}개 (면 최대 {n * 6}개){"  <- 한도 초과" if n > MAX_ELEMENTS else ""}')
    with open(os.path.join(OUT, 'models', 'item', name + '.json'), 'w') as f:
        json.dump(m, f, indent=1)

if __name__ == '__main__':
    os.makedirs(os.path.join(OUT, 'textures', 'item'), exist_ok=True)
    os.makedirs(os.path.join(OUT, 'models', 'item'), exist_ok=True)
    atlas()
    write('missile_launcher', model(launcher_elems(), display_launcher()))
    write('missile', model(missile_elems(), display_missile()))
    write('nuke_missile', model(missile_elems(nuke=True), display_missile()))
