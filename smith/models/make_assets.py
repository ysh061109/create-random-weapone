"""대장장이 모드의 텍스처와 3D 모델(JSON 상자 모델)을 만듭니다. 바닐라 텍스처/모델은 쓰지 않고 모두 직접 그립니다.
상자 몇 개로만 이루어져 있어서 마인크래프트에서 렉이 걸리지 않습니다. 실행: python3 make_assets.py"""
import json, random, os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'smith')
random.seed(7)

# 32x32 무늬판: 8x8 칸이 4x4개. 칸 번호 = 재질
MATS = {
    'steel':   ((168, 176, 186), 16, 'v'),
    'dark':    ((62, 66, 74), 8, 'v'),
    'wood':    ((126, 84, 48), 14, 'v'),
    'leather': ((96, 56, 38), 10, 'h'),
    'brass':   ((206, 164, 66), 14, 'h'),
    'bright':  ((226, 234, 242), 10, 'v'),
    'ember':   ((240, 120, 36), 30, 'v'),
    'stone':   ((88, 90, 96), 14, 'n'),
    'cloth':   ((176, 40, 44), 12, 'h'),
    'copper':  ((196, 108, 70), 14, 'h'),
    'coal':    ((34, 32, 36), 8, 'n'),
    'blue':    ((120, 150, 190), 14, 'v'),
}
ORDER = list(MATS)

def atlas():
    img = Image.new('RGBA', (32, 32))
    for i, name in enumerate(ORDER):
        (r, g, b), var, mode = MATS[name]
        cx, cy = (i % 4) * 8, (i // 4) * 8
        streak = [random.randint(-var, var) for _ in range(8)]
        for y in range(8):
            for x in range(8):
                d = {'v': streak[x], 'h': streak[y], 'n': 0}[mode] + random.randint(-var // 3, var // 3)
                img.putpixel((cx + x, cy + y), (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)), 255))
    img.save(os.path.join(OUT, 'textures', 'item', 'smith.png'))

def uv(mat):
    i = ORDER.index(mat)
    cx, cy = (i % 4) * 4, (i // 4) * 4
    return [cx, cy, cx + 4, cy + 4]

def box(a, b, mat, rot=None):
    face = {'uv': uv(mat), 'texture': '#t'}
    e = {'from': a, 'to': b, 'faces': {s: dict(face) for s in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if rot is not None:
        e['rotation'] = {'angle': rot, 'axis': 'z', 'origin': [8, 8, 8]}
    return e

def diag(parts, shift=-3.0):
    """세로로 세운 무기를 -45도 눕혀서, 바닐라 손잡이 도구와 같은 자세(왼쪽 아래 손잡이, 오른쪽 위 끝)로 만듭니다."""
    out = []
    for a, b, m in parts:
        out.append(box([a[0], a[1] + shift, a[2]], [b[0], b[1] + shift, b[2]], m, -45))
    return out

DISPLAY_TOOL = {
    'thirdperson_righthand': {'rotation': [0, -90, 55], 'translation': [0, 4, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'thirdperson_lefthand': {'rotation': [0, 90, -55], 'translation': [0, 4, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
    'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
    'gui': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
}

DISPLAY_BENCH = {
    'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 3], 'scale': [0.5, 0.5, 0.5]},
    'thirdperson_lefthand': {'rotation': [0, 0, 0], 'translation': [0, 3, 3], 'scale': [0.5, 0.5, 0.5]},
    'firstperson_righthand': {'rotation': [0, 30, 0], 'translation': [1, 2.5, 0], 'scale': [0.55, 0.55, 0.55]},
    'firstperson_lefthand': {'rotation': [0, -30, 0], 'translation': [-1, 2.5, 0], 'scale': [0.55, 0.55, 0.55]},
    'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.7, 0.7, 0.7]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.5, 0.5, 0.5]},
    'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.8, 0.8, 0.8]},
}

# 세로 모델 (손잡이 아래 y=0, 끝 위 y≈22). z는 7.4~8.6 근처에 얇게.
SWORD = [
    ([7.0, 0.0, 7.0], [9.0, 2.0, 9.0], 'brass'),          # 꼭지
    ([7.4, 2.0, 7.4], [8.6, 6.5, 8.6], 'leather'),         # 손잡이
    ([7.4, 3.2, 7.3], [8.6, 3.6, 8.7], 'dark'),
    ([7.4, 4.8, 7.3], [8.6, 5.2, 8.7], 'dark'),
    ([4.6, 6.5, 6.6], [11.4, 8.0, 9.4], 'dark'),           # 날밑
    ([4.0, 6.7, 7.0], [4.6, 7.8, 9.0], 'brass'),
    ([11.4, 6.7, 7.0], [12.0, 7.8, 9.0], 'brass'),
    ([6.6, 8.0, 7.35], [9.4, 18.5, 8.65], 'steel'),         # 칼날
    ([7.5, 8.0, 7.25], [8.5, 19.0, 8.75], 'bright'),        # 날등
    ([7.0, 18.5, 7.45], [9.0, 20.4, 8.55], 'steel'),        # 끝
    ([7.6, 20.4, 7.55], [8.4, 21.6, 8.45], 'bright'),
    ([6.5, 8.6, 7.3], [6.8, 17.0, 8.7], 'ember'),           # 벼려낸 칼날의 열기
    ([9.2, 8.6, 7.3], [9.5, 17.0, 8.7], 'ember'),
]
AXE = [
    ([7.0, 0.0, 7.0], [9.0, 1.6, 9.0], 'dark'),
    ([7.3, 1.6, 7.3], [8.7, 20.0, 8.7], 'wood'),
    ([7.1, 3.0, 7.1], [8.9, 7.0, 8.9], 'leather'),
    ([5.4, 13.0, 6.9], [7.3, 17.0, 9.1], 'dark'),           # 도끼 뒷면
    ([7.3, 11.6, 6.6], [11.2, 18.6, 9.4], 'steel'),         # 도끼 머리
    ([11.2, 11.0, 6.9], [13.0, 19.2, 9.1], 'steel'),
    ([13.0, 10.4, 7.2], [13.9, 19.8, 8.8], 'bright'),       # 날
    ([7.3, 9.6, 6.9], [9.8, 11.6, 9.1], 'steel'),           # 턱
    ([7.1, 18.6, 6.9], [8.9, 19.8, 9.1], 'dark'),
    ([13.0, 10.6, 7.3], [13.4, 19.6, 8.7], 'ember'),
]
SPEAR = [
    ([7.2, 0.0, 7.2], [8.8, 1.4, 8.8], 'brass'),
    ([7.4, 1.4, 7.4], [8.6, 16.0, 8.6], 'wood'),
    ([7.1, 5.0, 7.1], [8.9, 7.4, 8.9], 'leather'),
    ([7.0, 15.4, 7.0], [9.0, 17.0, 9.0], 'brass'),          # 고리
    ([6.4, 17.0, 7.5], [9.6, 18.4, 8.5], 'steel'),
    ([6.9, 18.4, 7.5], [9.1, 20.2, 8.5], 'steel'),
    ([7.4, 20.2, 7.6], [8.6, 21.8, 8.4], 'bright'),
    ([7.8, 17.0, 7.4], [8.2, 21.0, 8.6], 'bright'),
    ([8.4, 12.0, 7.2], [9.4, 14.6, 8.8], 'cloth'),          # 붉은 술
    ([8.8, 10.4, 7.3], [9.6, 12.0, 8.7], 'cloth'),
]
HAMMER = [
    ([7.0, 0.0, 7.0], [9.0, 1.6, 9.0], 'leather'),
    ([7.3, 1.6, 7.3], [8.7, 15.0, 8.7], 'wood'),
    ([7.1, 2.4, 7.1], [8.9, 6.4, 8.9], 'leather'),
    ([4.0, 14.0, 5.6], [12.0, 19.6, 10.4], 'dark'),          # 망치 머리
    ([3.2, 14.4, 6.0], [4.0, 19.2, 10.0], 'steel'),
    ([12.0, 14.4, 6.0], [12.8, 19.2, 10.0], 'steel'),
    ([5.0, 19.6, 6.4], [11.0, 20.4, 9.6], 'dark'),
    ([4.0, 15.6, 5.4], [12.0, 16.4, 10.6], 'brass'),         # 띠
    ([3.0, 14.8, 6.4], [3.3, 18.8, 9.6], 'ember'),
]
BENCH = [
    ([1.0, 0.0, 3.0], [15.0, 7.0, 13.0], 'wood'),            # 나무 상자
    ([1.0, 0.0, 3.0], [15.0, 1.2, 13.0], 'dark'),
    ([1.0, 5.8, 3.0], [15.0, 7.0, 13.0], 'dark'),
    ([0.8, 0.0, 2.8], [2.2, 7.0, 4.2], 'brass'),
    ([13.8, 0.0, 2.8], [15.2, 7.0, 4.2], 'brass'),
    ([0.8, 0.0, 11.8], [2.2, 7.0, 13.2], 'brass'),
    ([13.8, 0.0, 11.8], [15.2, 7.0, 13.2], 'brass'),
    ([4.0, 7.0, 5.0], [12.0, 9.0, 11.0], 'dark'),            # 모루 윗몸
    ([5.5, 9.0, 5.4], [10.5, 10.6, 10.6], 'steel'),
    ([10.5, 9.4, 6.4], [14.5, 10.6, 9.6], 'steel'),          # 모루 뿔
    ([14.5, 9.8, 7.2], [15.8, 10.6, 8.8], 'bright'),
    ([4.0, 9.0, 6.0], [5.5, 10.6, 10.0], 'steel'),
    ([2.0, 7.0, 4.0], [5.0, 7.8, 7.0], 'ember'),             # 달궈진 숯
    ([2.4, 7.8, 4.4], [4.6, 8.2, 6.6], 'coal'),
    ([2.2, 7.0, 8.4], [4.6, 10.4, 9.4], 'wood'),             # 꽂아 둔 망치 자루
    ([1.6, 10.4, 7.8], [5.2, 12.4, 10.0], 'dark'),
]

def model(elements, display):
    return {'textures': {'t': 'smith:item/smith', 'particle': 'smith:item/smith'}, 'elements': elements,
            'display': display, 'gui_light': 'front'}

def write(name, m):
    with open(os.path.join(OUT, 'models', 'item', name + '.json'), 'w') as f:
        json.dump(m, f, indent=1)

if __name__ == '__main__':
    os.makedirs(os.path.join(OUT, 'textures', 'item'), exist_ok=True)
    os.makedirs(os.path.join(OUT, 'models', 'item'), exist_ok=True)
    atlas()
    import copy
    for n, p in (('forged_sword', SWORD), ('forged_axe', AXE), ('forged_spear', SPEAR), ('forged_hammer', HAMMER)):
        d = copy.deepcopy(DISPLAY_TOOL)
        # 1인칭: 바닐라 도구와 같은 손 위치(화면 오른쪽 아래)를 쓰고, 무기 길이에 맞춰 크기만 조절합니다
        # (크기, 위치) — 검·창은 화면 가장자리에서 안쪽으로, 도끼·망치는 잘리지 않게 위로 올렸습니다
        scale, tr = {
            'forged_sword': (0.5, [0.7, 3.4, 1.0]),
            'forged_axe': (0.45, [0.8, 7.0, 1.0]),
            'forged_spear': (0.45, [0.6, 3.2, 1.0]),
            'forged_hammer': (0.45, [0.8, 7.0, 1.0]),
        }.get(n, (0.5, [0.8, 3.6, 1.0]))
        d['firstperson_righthand'].update({'translation': tr, 'scale': [scale] * 3})
        d['firstperson_lefthand'].update({'translation': tr, 'scale': [scale] * 3})
        write(n, model(diag(p), d))
    bench = model([box(a, b, m) for a, b, m in BENCH], DISPLAY_BENCH)
    bench['gui_light'] = 'side'
    write('portable_bench', bench)
    print('ok')
