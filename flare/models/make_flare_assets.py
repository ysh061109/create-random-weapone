"""플레어 관제사 모드의 텍스처(64x64 아틀라스)와 상자 모델을 만듭니다. 바닐라 텍스처/모델은 쓰지 않습니다.
모델당 요소(상자) 수는 약 120개 이하로 두고, 보이지 않는 면을 줄여 렉을 막습니다.
실행: python3 make_flare_assets.py  (출력: 모델별 요소 수와 면 수)"""
import json, math, os, random
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'flare')
random.seed(7)
MAX_ELEMENTS = 120

# 16개 재질 = 64x64 아틀라스의 4x4 칸(칸마다 16px). 칸 번호 순서대로 uv가 정해집니다.
MATS = {
    'steel':      ((172, 180, 192), 14, 'v'),
    'dark':       ((58, 62, 70), 8, 'n'),
    'leather':    ((100, 60, 42), 10, 'h'),
    'brass':      ((214, 172, 74), 12, 'h'),
    'bright':     ((238, 242, 248), 6, 'n'),
    'ember':      ((255, 132, 42), 18, 'h'),
    'stone':      ((94, 96, 102), 10, 'n'),
    'cloth':      ((196, 48, 48), 10, 'h'),
    'copper':     ((192, 114, 76), 12, 'v'),
    'coal':       ((30, 30, 34), 6, 'n'),
    'blue':       ((72, 164, 238), 10, 'grid'),
    'rubber':     ((40, 42, 46), 6, 'n'),
    'glass':      ((150, 212, 246), 8, 'glass'),
    'glow':       ((255, 206, 92), 10, 'glow'),
    'ember_dark': ((170, 72, 32), 10, 'h'),
    'grid':       ((44, 48, 56), 4, 'grid'),
}
ORDER = list(MATS)

def atlas():
    img = Image.new('RGBA', (64, 64))
    for i, name in enumerate(ORDER):
        (r, g, b), var, mode = MATS[name]
        cx, cy = (i % 4) * 16, (i // 4) * 16
        streak_c = [random.randint(-var, var) for _ in range(16)]
        streak_r = [random.randint(-var, var) for _ in range(16)]
        for y in range(16):
            for x in range(16):
                d = random.randint(-var // 2, var // 2)
                if mode == 'v':
                    d = streak_c[x] + d // 2
                elif mode == 'h':
                    d = streak_r[y] + d // 2
                col = [r + d, g + d, b + d]
                if mode == 'grid' and (x % 4 == 0 or y % 4 == 0):
                    col = [c + 40 for c in col]
                if mode == 'glass':
                    k = (x + y) / 30.0
                    col = [c + 30 * k for c in col]
                    if abs(x - y) in (1, 2):
                        col = [c + 50 for c in col]
                if mode == 'glow':
                    k = min(1.0, math.hypot(x - 7.5, y - 7.5) / 8.0)
                    tgt = (255, 250, 200)
                    col = [tgt[j] * (1 - k) + col[j] * k for j in range(3)]
                img.putpixel((cx + x, cy + y), tuple(max(0, min(255, int(c))) for c in col) + (255,))
    img.save(os.path.join(OUT, 'textures', 'item', 'flare.png'))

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
        e['rotation'] = {'angle': angle, 'axis': axis, 'origin': origin}
    return [e]

def bevel(a, b, mat, c=0.5):
    """모서리를 깎은 상자: 서로 직교하는 상자 3개로 깎인 모서리 느낌을 냅니다."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    return (box([x0, y0 + c, z0 + c], [x1, y1 - c, z1 - c], mat)
            + box([x0 + c, y0, z0 + c], [x1 - c, y1, z1 - c], mat)
            + box([x0 + c, y0 + c, z0], [x1 - c, y1 - c, z1], mat))

def cyl(cx, cz, r, y0, y1, mat):
    """세로 원기둥 근사: 정사각형 + 45도 돌린 정사각형 = 팔각형 단면, 상자 2개."""
    s = r * 1.7
    mid = (y0 + y1) / 2
    return (box([cx - s / 2, y0, cz - s / 2], [cx + s / 2, y1, cz + s / 2], mat)
            + box([cx - s / 2, y0, cz - s / 2], [cx + s / 2, y1, cz + s / 2], mat, (45, 'y', [cx, mid, cz])))

def tilt(elems, shift):
    """총 모양 요소를 눕힙니다(z축 -45도, 중심 8,8,8). 요소 자체에는 회전이 없어야 합니다."""
    out = []
    for e in elems:
        e = json.loads(json.dumps(e))
        e['from'][1] += shift
        e['to'][1] += shift
        e['rotation'] = {'angle': -45, 'axis': 'z', 'origin': [8, 8, 8]}
        out.append(e)
    return out

# ---------- 조명탄 발사기 (세로로 세운 뒤 눕힘) ----------
def gun_elems():
    g = []
    g += bevel((7.0, 0.0, 6.5), (9.0, 5.6, 9.5), 'leather', 0.4)      # 손잡이
    g += box((6.6, 0.0, 6.1), (9.4, 0.8, 9.9), 'dark')                 # 손잡이 밑판
    g += bevel((5.2, 4.6, 5.4), (10.8, 9.6, 10.6), 'dark', 0.6)        # 약실 본체
    g += box((4.9, 5.6, 6.2), (5.25, 8.6, 9.8), 'steel')               # 왼쪽 옆판
    g += box((10.75, 5.6, 6.2), (11.1, 8.6, 9.8), 'steel')             # 오른쪽 옆판
    g += box((10.8, 7.0, 6.4), (11.15, 7.6, 9.6), 'cloth')             # 붉은 띠
    for z in (6.0, 7.0, 8.0, 9.0, 10.0):                               # 슬라이드 홈 돌기
        g += box((6.4, 9.6, z), (9.6, 9.9, z + 0.5), 'steel')
    for y in (1.4, 2.6, 3.8):                                          # 손잡이 미끄럼 방지 홈
        g += box((6.9, y, 6.1), (9.1, y + 0.3, 6.5), 'leather')
    g += box((7.7, 3.6, 10.4), (8.3, 5.4, 10.9), 'steel')              # 방아쇠
    g += box((5.8, 4.0, 10.6), (10.2, 4.4, 11.4), 'brass')             # 방아쇠울 바닥
    g += box((5.8, 4.0, 10.6), (6.2, 5.6, 11.0), 'brass')
    g += box((9.8, 4.0, 10.6), (10.2, 5.6, 11.0), 'brass')
    g += bevel((6.3, 9.6, 6.3), (9.7, 18.4, 9.7), 'steel', 0.35)       # 총신
    g += bevel((6.0, 12.6, 6.0), (10.0, 13.6, 10.0), 'brass', 0.3)     # 총신 띠
    g += bevel((6.0, 15.8, 6.0), (10.0, 16.6, 10.0), 'brass', 0.3)
    g += bevel((5.9, 18.4, 5.9), (10.1, 19.4, 10.1), 'dark', 0.4)      # 총구 테
    g += box((6.8, 19.4, 6.8), (9.2, 19.9, 9.2), 'glow')               # 점화된 총구
    g += box((7.5, 9.6, 5.5), (8.5, 10.4, 6.3), 'bright')              # 조준 뒤쇠
    g += bevel((10.4, 4.2, 7.0), (12.0, 8.0, 9.0), 'copper', 0.3)     # 조명탄 탄창
    g += box((10.9, 4.6, 7.4), (11.5, 7.6, 8.6), 'ember')              # 탄창 속 조명탄 색
    return g

# ---------- 조명탄 한 발 ----------
def shell_elems():
    s = []
    s += cyl(8, 8, 2.8, 0.0, 0.5, 'steel')                             # 바닥 테
    s += cyl(8, 8, 2.6, 0.5, 1.6, 'brass')                             # 황동 밑판
    s += cyl(8, 8, 2.4, 1.6, 11.2, 'ember')                            # 몸통
    s += cyl(8, 8, 2.5, 4.8, 6.0, 'cloth')                             # 띠 1
    s += cyl(8, 8, 2.5, 8.8, 10.0, 'cloth')                            # 띠 2
    s += cyl(8, 8, 2.2, 11.2, 12.6, 'bright')                          # 뚜껑
    s += cyl(8, 8, 1.4, 12.6, 14.8, 'glow')                            # 점화 끝(원뿔 근사)
    s += box((7.2, 14.8, 7.2), (8.8, 15.6, 8.8), 'glow')
    return s

# ---------- 관제 호출기 (화면이 앞을 향함, -z가 앞) ----------
def remote_elems():
    r = []
    r += bevel((2.8, 0.0, 4.4), (13.2, 11.0, 11.8), 'dark', 0.7)       # 몸체
    r += box((3.4, 6.0, 3.2), (12.6, 10.4, 4.5), 'coal')               # 화면 테두리
    r += box((4.0, 6.6, 2.9), (12.0, 9.8, 3.3), 'blue')                # 화면
    r += box((4.0, 6.6, 2.8), (12.0, 9.8, 2.9), 'grid')                # 화면 격자
    r += box((4.8, 8.2, 2.6), (11.2, 8.6, 2.9), 'glow')                # 신호 막대
    r += box((4.8, 7.0, 2.6), (9.0, 7.3, 2.9), 'bright')
    for i, m in enumerate(('ember', 'bright', 'ember', 'bright')):     # 버튼 4개
        x0 = 4.2 + i * 2.2
        r += bevel((x0, 2.0, 3.0), (x0 + 1.6, 3.6, 4.4), m, 0.3)
    for y in (0.6, 1.2, 1.8):                                          # 스피커 격자
        r += box((5.0, y, 3.4), (11.0, y + 0.3, 4.4), 'coal')
    r += cyl(11.2, 8.0, 0.7, 11.0, 17.0, 'steel')                      # 안테나
    r += cyl(11.2, 8.0, 1.0, 16.6, 18.0, 'ember_dark')                 # 안테나 끝 등
    return r

# ---------- 자폭 드론 (쿼드콥터) ----------
def drone_elems():
    d = []
    d += bevel((5.0, 4.0, 5.0), (11.0, 7.0, 11.0), 'dark', 0.6)        # 몸통
    d += box((5.5, 7.0, 5.5), (10.5, 7.5, 10.5), 'steel')              # 윗판
    d += box((6.5, 7.5, 6.5), (9.5, 7.7, 9.5), 'coal')                 # 윗 환기구
    d += box((6.0, 2.4, 5.6), (10.0, 4.0, 10.4), 'rubber')             # 배터리
    d += box((6.6, 2.8, 3.6), (9.4, 4.8, 5.0), 'steel')                # 카메라 짐벌
    d += box((7.0, 3.0, 3.0), (9.0, 4.6, 3.2), 'coal')                 # 렌즈 틀
    d += box((7.2, 3.2, 3.2), (8.8, 4.4, 3.6), 'glass')                # 렌즈 유리
    d += box((1.4, 6.2, 7.3), (14.6, 6.9, 8.7), 'dark')                # 팔 가로
    d += box((7.3, 6.2, 1.4), (8.7, 6.9, 14.6), 'dark')                # 팔 세로
    d += box((1.4, 6.9, 7.5), (14.6, 7.0, 8.5), 'steel')               # 팔 줄무늬
    d += box((7.5, 6.9, 1.4), (8.5, 7.0, 14.6), 'steel')
    corners = [(2.6, 2.6), (13.4, 2.6), (2.6, 13.4), (13.4, 13.4)]
    for cx, cz in corners:
        d += cyl(cx, cz, 0.9, 6.0, 7.0, 'steel')                       # 모터
        d += box((cx - 2.2, 7.5, cz - 0.22), (cx + 2.2, 7.7, cz + 0.22), 'bright')   # 날개
        d += box((cx - 0.22, 7.5, cz - 2.2), (cx + 0.22, 7.7, cz + 2.2), 'bright')
        d += box((cx - 2.7, 7.5, cz - 2.7), (cx + 2.7, 8.0, cz - 2.35), 'stone')    # 보호 틀
        d += box((cx - 2.7, 7.5, cz + 2.35), (cx + 2.7, 8.0, cz + 2.7), 'stone')
        d += box((cx - 2.7, 7.5, cz - 2.35), (cx - 2.35, 8.0, cz + 2.35), 'stone')
        d += box((cx + 2.35, 7.5, cz - 2.35), (cx + 2.7, 8.0, cz + 2.35), 'stone')
    d += box((3.0, 0.8, 4.8), (13.0, 1.2, 5.2), 'dark')                # 착륙 스키드
    d += box((3.0, 0.8, 10.8), (13.0, 1.2, 11.2), 'dark')
    for x, z in ((4.8, 5.0), (11.2, 5.0), (4.8, 11.0), (11.2, 11.0)):  # 다리
        d += box((x - 0.2, 1.2, z - 0.2), (x + 0.2, 3.8, z + 0.2), 'dark')
    d += box((1.2, 6.4, 7.0), (1.8, 6.9, 9.0), 'ember')                # 앞 LED(화면 쪽 = -z)
    d += box((14.2, 6.4, 7.0), (14.8, 6.9, 9.0), 'ember')
    d += box((7.0, 6.4, 14.2), (9.0, 6.9, 14.8), 'blue')               # 뒤 LED
    d += box((7.0, 6.4, 1.2), (9.0, 6.9, 1.8), 'blue')
    d += cyl(8, 8, 0.5, 7.5, 10.5, 'steel')                            # 안테나
    d += cyl(8, 8, 0.6, 10.5, 11.2, 'ember')
    return d

HAND = {'translation': [0.9, 2.6, 1.0], 'scale': [0.33, 0.33, 0.33]}

def display_tool():
    return {
        'thirdperson_righthand': {'rotation': [0, -90, 55], 'translation': [0, 4, 0.5], 'scale': [0.85, 0.85, 0.85]},
        'thirdperson_lefthand': {'rotation': [0, 90, -55], 'translation': [0, 4, 0.5], 'scale': [0.85, 0.85, 0.85]},
        'firstperson_righthand': {'rotation': [0, -90, 25], **HAND},
        'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [-0.9, 2.6, 1.0], 'scale': [0.33, 0.33, 0.33]},
        'gui': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    }

def display_small(scale=0.6):
    return {
        'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 1], 'scale': [scale, scale, scale]},
        'thirdperson_lefthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 1], 'scale': [scale, scale, scale]},
        'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [0.9, 2.6, 1.0], 'scale': [0.3, 0.3, 0.3]},
        'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [-0.9, 2.6, 1.0], 'scale': [0.3, 0.3, 0.3]},
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [scale + 0.2, scale + 0.2, scale + 0.2]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [scale, scale, scale]},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.8, 0.8, 0.8]},
    }

def display_drone():
    return {
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1.0, 1.0, 1.0]},
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]},
    }

def model(elements, display):
    return {'textures': {'t': 'flare:item/flare', 'particle': 'flare:item/flare'}, 'elements': elements,
            'display': display, 'gui_light': 'front'}

def write(name, m):
    n = len(m['elements'])
    faces = n * 6
    print(f'{name}: 요소 {n}개 (면 최대 {faces}개){"  <- 한도 초과" if n > MAX_ELEMENTS else ""}')
    with open(os.path.join(OUT, 'models', 'item', name + '.json'), 'w') as f:
        json.dump(m, f, indent=1)

if __name__ == '__main__':
    os.makedirs(os.path.join(OUT, 'textures', 'item'), exist_ok=True)
    os.makedirs(os.path.join(OUT, 'models', 'item'), exist_ok=True)
    atlas()
    write('flare_gun', model(tilt(gun_elems(), -3.0), display_tool()))
    write('flare_shell', model(shell_elems(), display_small(0.7)))
    write('drone_caller', model(remote_elems(), display_small(0.7)))
    write('drone_core', model(drone_elems(), display_drone()))
