"""게임에 넣을 모델(OBJ)과 텍스처를 모드 리소스 폴더로 내보냅니다. 유리면은 게임에서 불투명해 보이므로 뺍니다."""
import os, sys, json
sys.path.insert(0, os.path.dirname(__file__))
from build import *
from PIL import Image, ImageDraw, ImageFilter

RES = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'cola')
MD = os.path.join(RES, 'models', 'item'); TX = os.path.join(RES, 'textures', 'item'); PT = os.path.join(RES, 'textures', 'particle')
for d in (MD, TX, PT): os.makedirs(d, exist_ok=True)
tex_label(); tex_cap(); tex_liquid(); tex_candy(); tex_wrapper(); tex_foil()
for n in ('cola_label', 'cola_cap', 'cola_liquid', 'mint_candy', 'mint_wrapper', 'mint_foil'):
    Image.open(f'{TEX}/{n}.png').save(f'{TX}/{n}.png')

def center(meshes, scale, size_mm_height):
    """원점이 블록 한가운데(0.5, 0.5, 0.5)가 되도록 옮기고 크기를 맞춘다."""
    out = {}
    cy = size_mm_height/2
    for k, (V, UV, F) in meshes.items():
        W = V.copy(); W[:, 1] -= cy
        W *= scale; W += [0.5, 0.5, 0.5]
        out[k] = (W, UV, F)
    return out

def write(name, meshes, mats):
    write_obj(f'{MD}/{name}.obj', name, meshes, 1.0)
    # 마지막 'mtllib' 이름과 재질 파일 이름 맞추기
    t = open(f'{MD}/{name}.obj').read().replace(f"mtllib {name}.mtl", f"mtllib {name}.mtl")
    open(f'{MD}/{name}.obj', 'w').write(t)
    out = []
    for m in meshes:
        out += [f'newmtl {m}', 'Ka 1 1 1', 'Kd 1 1 1', f'map_Kd #{m}', '']
    open(f'{MD}/{name}.mtl', 'w').write("\n".join(out))
    textures = {m: f'cola:item/{m}' for m in meshes}
    textures['particle'] = f'cola:item/{list(meshes)[0]}'
    return textures

def model_json(name, textures, display, overrides=None):
    j = {"loader": "forge:obj", "model": f"cola:models/item/{name}.obj", "flip_v": True, "automatic_culling": False,
         "textures": textures, "display": display}
    if overrides: j["overrides"] = overrides
    open(f'{MD}/{name}.json', 'w').write(json.dumps(j, indent=2))

HELD = {
  "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1.5], "scale": [0.55, 0.55, 0.55]},
  "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1.5], "scale": [0.55, 0.55, 0.55]},
  "firstperson_righthand": {"rotation": [0, 0, 8], "translation": [1.5, 2.5, 0], "scale": [0.8, 0.8, 0.8]},
  "firstperson_lefthand": {"rotation": [0, 0, -8], "translation": [-1.5, 2.5, 0], "scale": [0.8, 0.8, 0.8]},
  "gui": {"rotation": [20, -35, 0], "translation": [0, 0, 0], "scale": [0.95, 0.95, 0.95]},
  "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
  "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.9, 0.9, 0.9]},
}

BOTTLE = dict(HELD, **{
  "firstperson_righthand": {"rotation": [0, 0, 10], "translation": [-1.5, 7, -1], "scale": [0.6, 0.6, 0.6]},
  "firstperson_lefthand": {"rotation": [0, 0, -10], "translation": [1.5, 7, -1], "scale": [0.6, 0.6, 0.6]},
  "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 2], "scale": [0.8, 0.8, 0.8]},
  "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 2], "scale": [0.8, 0.8, 0.8]}})
H = 205.0
B = bottle(nt=14, ny=34, flutes=False)  # 게임 모델: 면 수를 크게 줄임
B.pop('cola_glass')
sc = 0.75/H
full = center(B, sc, H)
tex = write('cola_bottle', full, None)
open_ = {k: v for k, v in full.items() if k != 'cola_cap'}
tex_open = write('cola_bottle_open', open_, None)
model_json('cola_bottle_open', tex_open, BOTTLE)
model_json('cola_bottle', tex, BOTTLE, [{"predicate": {"cola:open": 1}, "model": "cola:item/cola_bottle_open"}])
# 뚜껑만 (날아가는 연출용)
cap = {'cola_cap': B['cola_cap']}
ccap = {'cola_cap': (B['cola_cap'][0] - [0, 204, 0], B['cola_cap'][1], B['cola_cap'][2])}
ccap = center({'cola_cap': (B['cola_cap'][0] - [0, 205, 0] + [0, H/2, 0], B['cola_cap'][1], B['cola_cap'][2])}, 0.75/H*1.4, H)
model_json('cola_cap', write('cola_cap', ccap, None), HELD)
# 민트 사탕 낱알과 롤
k = 0.75/H*1.6
candy_m = {'mint_candy': lathe(candy_profile(n=16), 16)}
cm = {'mint_candy': (candy_m['mint_candy'][0] - [0, 4.5, 0], candy_m['mint_candy'][1], candy_m['mint_candy'][2])}
cm = center({'mint_candy': (cm['mint_candy'][0] + [0, 0, 0], cm['mint_candy'][1], cm['mint_candy'][2])}, k*1.6, 0.0)
model_json('mint_candy', write('mint_candy', cm, None), HELD)
R = roll(nt=10, q=0.2)
rm = center({n: (v - [0, 29.0, 0] + [0, 30.0, 0], uv, f) for n, (v, uv, f) in R.items()}, k*0.9, 60.0)
model_json('mint_roll', write('mint_roll', rm, None), dict(HELD, **{
  "firstperson_righthand": {"rotation": [0, 0, 20], "translation": [1.5, 2, 0], "scale": [0.9, 0.9, 0.9]},
  "firstperson_lefthand": {"rotation": [0, 0, -20], "translation": [-1.5, 2, 0], "scale": [0.9, 0.9, 0.9]}}))

# 입자 그림: 실제 콜라 간헐천처럼 크림색의 조밀한 거품 덩어리와 갈색 방울
import numpy as np
def puff(seed, path):
    """흔든 콜라의 거품 덩어리: 빛을 많이 산란하는 크림색~연갈색 거품, 안쪽에 기포 고리가 보인다."""
    r = np.random.default_rng(seed); S = 32
    yy, xx = np.mgrid[0:S, 0:S]; cx = cy = (S-1)/2
    dist = np.hypot(xx-cx, yy-cy)/(S/2)
    field = np.zeros((S, S))
    for _ in range(8):
        a = r.uniform(0, 6.283); rad = r.uniform(0, .36)
        bx, by = cx+np.cos(a)*rad*S/2, cy+np.sin(a)*rad*S/2
        field = np.maximum(field, 1 - np.hypot(xx-bx, yy-by)/(r.uniform(.30, .46)*S/2))
    alpha = np.clip(field*2.4, 0, 1) * np.clip(1.15-dist, 0, 1)
    top = np.clip(0.5 - (yy-cy)/S*1.2, 0, 1)[..., None]          # 위쪽이 밝다
    rgb = np.array([236, 214, 178])*top + np.array([150, 104, 66])*(1-top)
    for _ in range(10):                                            # 기포 고리(밝은 테두리 + 어두운 속)
        bx, by = r.uniform(9, 23, 2); rr = r.uniform(2.0, 3.6)
        d = np.hypot(xx-bx, yy-by)
        ring = np.abs(d-rr) < 0.9
        rgb[ring] = [255, 246, 232]
        rgb[d < rr-1.2] = rgb[d < rr-1.2]*0.78
    rgb += r.normal(0, 3, (S, S, 1))
    im = np.dstack([np.clip(rgb, 0, 255), alpha*240]).astype(np.uint8)
    Image.fromarray(im, 'RGBA').filter(ImageFilter.GaussianBlur(.5)).resize((16, 16), Image.LANCZOS).save(path)

def droplet(seed, path):
    """콜라 줄기 방울: 거의 검은 갈색의 젖은 액체, 위쪽에 빛 반사가 하나 있다."""
    S = 32; im = Image.new('RGBA', (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.ellipse([5, 5, S-5, S-5], fill=(52, 28, 14, 255))       # 테두리: 살짝 밝은 갈색
    d.ellipse([8, 8, S-8, S-8], fill=(12, 6, 3, 255))         # 속: 거의 검정
    d.ellipse([9, 7, 15, 13], fill=(246, 236, 222, 245))      # 주 하이라이트
    d.ellipse([18, 19, 21, 22], fill=(120, 74, 44, 200))      # 보조 반사
    im.filter(ImageFilter.GaussianBlur(.6)).resize((16, 16), Image.LANCZOS).save(path)
for i in range(4): puff(i*17+3, f'{PT}/foam_{i}.png')
for i in range(2): droplet(i, f'{PT}/drop_{i}.png')
for f in ('foam.png', 'drop.png'):
    if os.path.exists(os.path.join(PT, f)): os.remove(os.path.join(PT, f))
open(os.path.join(RES, 'particles', 'foam.json'), 'w').write(json.dumps({"textures": [f"cola:foam_{i}" for i in range(4)]}))
open(os.path.join(RES, 'particles', 'drop.json'), 'w').write(json.dumps({"textures": [f"cola:drop_{i}" for i in range(2)]}))
print('ok', os.listdir(MD))
