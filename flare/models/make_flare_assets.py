"""플레어 관제사 모드의 텍스처와 3D 모델(JSON 상자 모델)을 만듭니다. 바닐라 텍스처/모델은 쓰지 않고 모두 직접 그립니다.
상자 몇 개로만 이루어져 있어서 마인크래프트에서 렉이 걸리지 않습니다. 실행: python3 make_flare_assets.py"""
import json, random, os, copy
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'flare')
random.seed(11)

# 32x32 무늬판: 8x8 칸이 4x4개. 칸 번호 = 재질
MATS = {
    'steel':   ((168, 176, 186), 16, 'v'),
    'dark':    ((58, 62, 70), 8, 'v'),
    'wood':    ((126, 84, 48), 14, 'v'),
    'leather': ((96, 56, 38), 10, 'h'),
    'brass':   ((206, 164, 66), 14, 'h'),
    'bright':  ((230, 236, 244), 10, 'v'),
    'ember':   ((255, 128, 40), 24, 'v'),
    'stone':   ((88, 90, 96), 14, 'n'),
    'cloth':   ((190, 44, 44), 12, 'h'),
    'copper':  ((196, 108, 70), 14, 'h'),
    'coal':    ((34, 32, 36), 8, 'n'),
    'blue':    ((90, 170, 230), 14, 'n'),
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
    img.save(os.path.join(OUT, 'textures', 'item', 'flare.png'))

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
    """세로 무기를 -45도 눕혀 손잡이가 왼쪽 아래에 오게 합니다(바닐라 도구와 같은 자세)."""
    return [box([a[0], a[1] + shift, a[2]], [b[0], b[1] + shift, b[2]], m, -45) for a, b, m in parts]

# 조명탄 발사기: 세로로 세운 뒤 diag()로 눕힙니다. 총구는 오른쪽 위, 손잡이는 왼쪽 아래.
GUN = [
    ([7.0, 0.0, 7.0], [9.0, 5.0, 9.0], 'leather'),        # 손잡이
    ([6.8, 0.0, 6.8], [9.2, 1.0, 9.2], 'dark'),           # 손잡이 밑판
    ([5.4, 4.6, 6.0], [10.6, 9.4, 10.0], 'dark'),         # 본체(약실)
    ([5.8, 5.2, 10.0], [7.0, 7.0, 11.4], 'brass'),        # 방아쇠 울
    ([6.6, 9.0, 6.6], [9.4, 20.0, 9.4], 'steel'),         # 총신
    ([6.2, 12.6, 6.2], [9.8, 14.0, 9.8], 'brass'),        # 총신 띠
    ([6.0, 18.4, 6.0], [10.0, 20.4, 10.0], 'dark'),       # 총구 테
    ([6.8, 19.6, 6.8], [9.2, 21.2, 9.2], 'ember'),        # 불꽃이 나오는 총구
    ([7.4, 9.0, 10.0], [8.6, 10.6, 10.8], 'bright'),      # 가늠쇠
    ([5.6, 6.6, 10.2], [10.4, 7.2, 10.5], 'cloth'),       # 붉은 띠
]
# 조명탄 한 발: 황동 밑판 + 주황 몸통 + 붉은 뚜껑
SHELL = [
    ([5.8, 0.0, 5.8], [10.2, 2.0, 10.2], 'brass'),
    ([6.2, 2.0, 6.2], [9.8, 11.0, 9.8], 'ember'),
    ([6.2, 5.0, 3.6], [9.8, 6.6, 12.4], 'cloth'),         # 띠
    ([5.8, 11.0, 5.8], [10.2, 13.0, 10.2], 'cloth'),      # 뚜껑
    ([7.0, 13.0, 7.0], [9.0, 15.0, 9.0], 'bright'),       # 점화 끝
]
# 관제 호출기: 화면이 달린 손바닥 크기 리모컨 + 안테나
REMOTE = [
    ([3.0, 0.0, 4.5], [13.0, 11.0, 11.5], 'dark'),        # 몸체
    ([4.0, 6.5, 3.6], [12.0, 10.0, 4.6], 'blue'),         # 화면(앞쪽으로 살짝)
    ([4.6, 2.2, 3.4], [6.0, 4.0, 4.4], 'ember'),          # 버튼
    ([7.0, 2.2, 3.4], [8.4, 4.0, 4.4], 'bright'),
    ([10.0, 2.2, 3.4], [11.4, 4.0, 4.4], 'ember'),
    ([7.4, 11.0, 7.4], [8.6, 17.0, 8.6], 'steel'),        # 안테나
    ([7.2, 16.6, 7.2], [8.8, 18.0, 8.8], 'ember'),        # 안테나 끝 등
]
# 자폭 드론(쿼드콥터): 가운데 몸통, 십자 팔, 네 모서리 회전날개, 앞쪽 카메라 렌즈
DRONE = [
    ([5.0, 4.0, 5.0], [11.0, 7.0, 11.0], 'dark'),         # 몸통
    ([5.6, 7.0, 5.6], [10.4, 7.6, 10.4], 'steel'),        # 윗덮개
    ([1.6, 6.2, 7.4], [14.4, 6.9, 8.6], 'dark'),          # 팔 가로
    ([7.4, 6.2, 1.6], [8.6, 6.9, 14.4], 'dark'),          # 팔 세로
    ([0.8, 7.2, 0.8], [4.6, 7.6, 4.6], 'bright'),         # 회전날개 4개
    ([11.4, 7.2, 0.8], [15.2, 7.6, 4.6], 'bright'),
    ([0.8, 7.2, 11.4], [4.6, 7.6, 15.2], 'bright'),
    ([11.4, 7.2, 11.4], [15.2, 7.6, 15.2], 'bright'),
    ([6.6, 3.4, 4.4], [9.4, 5.0, 5.2], 'coal'),           # 카메라 프레임
    ([7.0, 3.8, 3.6], [9.0, 4.6, 4.4], 'blue'),           # 렌즈
    ([1.4, 6.5, 6.6], [2.2, 7.3, 7.2], 'ember'),          # 등(LED)
    ([13.8, 6.5, 8.8], [14.6, 7.3, 9.4], 'ember'),
    ([6.6, 0.0, 6.6], [7.4, 4.0, 7.4], 'stone'),          # 다리
    ([8.6, 0.0, 8.6], [9.4, 4.0, 9.4], 'stone'),
]

HAND = {'translation': [0.8, 3.4, 1.0], 'scale': [0.5, 0.5, 0.5]}
THIRD = {'rotation': [0, -90, 55], 'translation': [0, 4, 0.5], 'scale': [0.85, 0.85, 0.85]}

def display_tool():
    return {
        'thirdperson_righthand': dict(THIRD),
        'thirdperson_lefthand': {'rotation': [0, 90, -55], 'translation': [0, 4, 0.5], 'scale': [0.85, 0.85, 0.85]},
        'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [0.7, 3.0, 1.0], 'scale': [0.42, 0.42, 0.42]},
        'firstperson_lefthand': {'rotation': [0, 90, -25], 'translation': [-0.7, 3.0, 1.0], 'scale': [0.42, 0.42, 0.42]},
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
    # 드론은 던져진 물체(ThrownItemRenderer)와 엔티티 자체로 쓰이므로 땅 위에 떠 있는 크기로 맞춥니다.
    return {
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1.0, 1.0, 1.0]},
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]},
    }

def model(elements, display):
    return {'textures': {'t': 'flare:item/flare', 'particle': 'flare:item/flare'}, 'elements': elements,
            'display': display, 'gui_light': 'front'}

def write(name, m):
    with open(os.path.join(OUT, 'models', 'item', name + '.json'), 'w') as f:
        json.dump(m, f, indent=1)

if __name__ == '__main__':
    os.makedirs(os.path.join(OUT, 'textures', 'item'), exist_ok=True)
    os.makedirs(os.path.join(OUT, 'models', 'item'), exist_ok=True)
    atlas()
    write('flare_gun', model(diag(GUN), display_tool()))
    write('flare_shell', model([box(a, b, m) for a, b, m in SHELL], display_small(0.7)))
    write('drone_caller', model([box(a, b, m) for a, b, m in REMOTE], display_small(0.7)))
    write('drone_core', model([box(a, b, m) for a, b, m in DRONE], display_drone()))
    print('ok')
