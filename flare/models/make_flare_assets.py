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
        assert angle in (-45, -22.5, 0, 22.5, 45), f'허용되지 않는 회전 각도: {angle}'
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
def hcyl(x0, x1, cy, cz, side, mat):
    """가로(x축) 원통 근사: 정사각 단면 + 45도 돌린 정사각 단면 = 팔각 총신."""
    return (box([x0, cy - side / 2, cz - side / 2], [x1, cy + side / 2, cz + side / 2], mat)
            + box([x0, cy - side / 2, cz - side / 2], [x1, cy + side / 2, cz + side / 2], mat, (45, 'x', [(x0 + x1) / 2, cy, cz])))

def gun_elems():
    """플레어건(Orion 계열 12게이지 / 26.5mm 신호 권총, 측면 실루엣 기준).
    둥근 굵은 총신이 앞(-x)으로 뻗고, 꺾임 힌지·잠금쇠가 있는 붉은 브리치 몸체,
    해머, 방아쇠울, 뒤로 기운 홈 파인 플라스틱 손잡이와 랜야드 고리를 갖춘다."""
    g = []
    CY, CZ = 11.2, 8.0                                                    # 총신 중심 높이·가운데
    g += hcyl(1.0, 10.6, CY, CZ, 3.3, 'cloth')                            # 붉은 케이싱 총신
    g += hcyl(0.5, 1.9, CY, CZ, 3.8, 'ember')                             # 총구 붉은 띠(굵게)
    g += box((0.4, CY - 0.55, CZ - 0.55), (0.9, CY + 0.55, CZ + 0.55), 'coal')   # 총구 구멍
    g += hcyl(4.6, 5.2, CY, CZ, 3.7, 'brass')                             # 총신 밴드
    g += hcyl(7.6, 8.1, CY, CZ, 3.7, 'brass')
    g += box((2.2, CY + 1.6, CZ - 0.12), (8.8, CY + 1.85, CZ + 0.12), 'dark')    # 윗면 가는 리브
    g += box((3.0, 9.0, CZ - 0.9), (9.6, 9.7, CZ + 0.9), 'dark')          # 총신 아래 보강대
    # 꺾임 힌지와 잠금쇠
    g += box((9.4, 8.2, 5.8), (10.8, 10.0, 10.2), 'dark')
    g += box((9.6, 8.5, 5.5), (10.6, 9.7, 5.9), 'brass')                  # 힌지 핀 머리(좌)
    g += box((9.6, 8.5, 10.1), (10.6, 9.7, 10.5), 'brass')                # 힌지 핀 머리(우)
    g += box((11.0, 12.8, 7.2), (13.4, 13.4, 8.8), 'steel')               # 잠금 레버
    # 브리치 몸체(붉은 케이싱) + 윗면 레일
    g += bevel((10.4, 6.2, 5.9), (14.0, 12.8, 10.1), 'cloth', 0.45)
    g += box((10.6, 12.6, 6.4), (13.8, 13.0, 9.6), 'dark')
    g += box((11.0, 10.4, 10.1), (13.0, 11.0, 10.3), 'bright')             # 옆면 흰 안전 표시 띠
    g += box((11.0, 10.4, 5.7), (13.0, 11.0, 5.9), 'bright')
    g += box((11.0, 8.2, 10.1), (13.0, 8.8, 10.3), 'ember')
    g += box((11.0, 8.2, 5.7), (13.0, 8.8, 5.9), 'ember')
    # 해머
    g += box((13.4, 10.2, 7.0), (14.3, 11.6, 9.0), 'dark')
    g += box((14.0, 11.4, 7.3), (14.8, 12.6, 8.7), 'steel', rot=(-22.5, 'z', [14.0, 11.4, 8.0]))
    # 방아쇠울: 바닥 + 앞·뒤 기둥, 방아쇠
    g += box((8.2, 4.4, 6.6), (12.8, 5.1, 9.4), 'dark')
    g += box((8.2, 5.1, 6.6), (8.8, 9.0, 9.4), 'dark')
    g += box((9.8, 5.8, 7.6), (10.3, 8.0, 8.4), 'steel', rot=(22.5, 'z', [10.0, 8.0, 8.0]))
    # 손잡이: 뒤로 기울어진 플라스틱 그립 + 홈 + 밑판 + 랜야드 고리
    R = (22.5, 'z', [12.6, 6.4, 8.0])
    g += bevel((11.4, 0.8, 6.5), (14.0, 6.6, 9.5), 'dark', 0.35) if False else box((11.4, 0.8, 6.6), (14.0, 6.6, 9.4), 'dark', rot=R)
    g += box((11.5, 0.9, 6.45), (13.9, 6.4, 6.6), 'leather', rot=R)
    g += box((11.5, 0.9, 9.4), (13.9, 6.4, 9.55), 'leather', rot=R)
    for k in range(4):
        y = 1.6 + k * 1.1
        g += box((11.3, y, 6.35), (14.1, y + 0.35, 6.5), 'coal', rot=R)
        g += box((11.3, y, 9.5), (14.1, y + 0.35, 9.65), 'coal', rot=R)
    g += box((11.2, 0.3, 6.5), (14.2, 1.1, 9.5), 'rubber', rot=R)
    g += box((11.4, -0.6, 7.7), (12.0, 0.4, 8.3), 'steel', rot=R)        # 랜야드 고리
    # 조준점
    g += box((0.7, CY + 1.65, CZ - 0.2), (1.3, CY + 2.5, CZ + 0.2), 'bright')
    g += box((9.2, 13.0, 6.9), (9.8, 13.5, 7.3), 'bright')
    g += box((9.2, 13.0, 8.7), (9.8, 13.5, 9.1), 'bright')
    # 뒤쪽 약실 뒷면(황동 탄저 + 붉은 표시)
    g += box((14.0, 8.6, 7.2), (14.3, 10.2, 8.8), 'brass')
    return g

# ---------- 조명탄 한 발 ----------
def shell_elems():
    s = []
    s += cyl(8, 8, 2.8, 0.0, 0.5, 'steel')                             # 바닥 테
    s += cyl(8, 8, 2.6, 0.5, 1.6, 'brass')                             # 황동 밑판
    s += cyl(8, 8, 2.4, 1.6, 11.2, 'cloth')                            # 붉은 조명탄 관(실제 플레어 관은 붉은색)
    s += cyl(8, 8, 2.5, 4.8, 6.0, 'copper')                            # 띠 1
    s += cyl(8, 8, 2.5, 8.8, 10.0, 'copper')                           # 띠 2
    s += cyl(8, 8, 2.2, 11.2, 12.6, 'bright')                          # 뚜껑
    s += cyl(8, 8, 1.4, 12.6, 14.8, 'glow')                            # 점화 끝(원뿔 근사)
    s += box((7.2, 14.8, 7.2), (8.8, 15.6, 8.8), 'glow')
    s += cyl(8, 8, 2.55, 6.4, 7.6, 'bright')                           # 흰 라벨 띠
    s += cyl(8, 8, 2.1, 1.6, 2.1, 'dark')                              # 뇌관 받침 홈
    s += box((7.5, 0.0, 7.5), (8.5, 0.15, 8.5), 'ember')              # 뇌관 점
    s += box((6.2, 11.2, 7.7), (9.8, 11.6, 8.3), 'coal')               # 뚜껑 십자 홈
    s += box((7.7, 11.2, 6.2), (8.3, 11.6, 9.8), 'coal')
    for ang in (0, 45, -45):                                       # 관 둘레 세로 리브
        s += box((7.8, 2.0, 5.4), (8.2, 4.6, 5.6), 'ember_dark', (ang, 'y', [8, 3.3, 8]))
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
def prop_elems():
    """프로펠러 한 개(가운데가 회전축). 렌더러가 모터 위치마다 이 모델을 돌려서 그린다."""
    p = []
    p += box((5.7, 7.5, 7.78), (10.3, 7.72, 8.22), 'bright')           # 날개 두 장
    p += box((7.78, 7.52, 5.7), (8.22, 7.7, 10.3), 'steel')            # 십자 날개 (프로펠러 보호용 보강)
    p += cyl(8, 8, 0.5, 7.3, 7.9, 'dark')                              # 허브
    return p

def drone_elems(props=True, body=True):
    """쿼드콥터(X자 프레임): 가운데 허브, 대각선 팔 4개, 팔 끝마다 모터와 프로펠러, 밑에 착륙 다리."""
    d = []
    d += bevel((5.0, 4.0, 5.0), (11.0, 7.0, 11.0), 'dark', 0.6)        # 중앙 허브 몸통
    d += box((5.5, 7.0, 5.5), (10.5, 7.5, 10.5), 'steel')              # 윗판
    d += box((6.5, 7.5, 6.5), (9.5, 7.7, 9.5), 'coal')                 # 윗 환기구
    d += box((6.0, 2.4, 5.6), (10.0, 4.0, 10.4), 'rubber')             # 배터리
    d += box((6.6, 2.8, 3.6), (9.4, 4.8, 5.0), 'steel')                # 카메라 짐벌
    d += box((7.0, 3.0, 3.0), (9.0, 4.6, 3.2), 'coal')                 # 렌즈 틀
    d += box((7.2, 3.2, 3.2), (8.8, 4.4, 3.6), 'glass')                # 렌즈 유리
    for sx, sz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
        cx, cz = 8 + sx * 5.4, 8 + sz * 5.4                            # 모터 자리
        ang = -45 if sx == sz else 45                                  # 팔과 프로펠러의 방향
        mx, mz = 8 + sx * 2.7, 8 + sz * 2.7                            # 팔의 가운데
        d += box((mx - 3.82, 6.2, mz - 0.4), (mx + 3.82, 6.9, mz + 0.4), 'dark', (ang, 'y', [mx, 6.55, mz]))   # 대각선 팔
        d += cyl(cx, cz, 0.9, 6.0, 7.0, 'steel')                       # 모터
        if props:
            d += box((cx - 2.3, 7.5, cz - 0.22), (cx + 2.3, 7.72, cz + 0.22), 'bright', (ang, 'y', [cx, 7.6, cz]))  # 프로펠러
        d += box((cx - 0.5, 3.6, cz - 0.5), (cx + 0.5, 6.0, cz + 0.5), 'dark')                                  # 아래 다리 굵은 부분
        d += box((cx - 0.3, 1.2, cz - 0.3), (cx + 0.3, 3.6, cz + 0.3), 'dark')                                  # 다리 발
        d += box((cx - 0.9, 0.8, cz - 0.9), (cx + 0.9, 1.2, cz + 0.9), 'rubber')                                # 발판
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
        'thirdperson_righthand': {'rotation': [0, -90, 0], 'translation': [0, 3.4, -3.45], 'scale': [0.75, 0.75, 0.75]},
        'thirdperson_lefthand': {'rotation': [0, 90, 0], 'translation': [0, 3.4, -3.45], 'scale': [0.75, 0.75, 0.75]},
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
    write('flare_gun', model(gun_elems(), display_tool()))
    write('flare_shell', model(shell_elems(), display_small(0.7)))
    write('drone_caller', model(remote_elems(), display_small(0.7)))
    write('drone_core', model(drone_elems(), display_drone()))
    write('drone_body', model(drone_elems(props=False), display_drone()))
    write('drone_prop', model(prop_elems(), display_drone()))
