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
  "firstperson_righthand": {"rotation": [-15, 15, 12], "translation": [3.5, -2.5, -2], "scale": [0.5, 0.5, 0.5]},
  "firstperson_lefthand": {"rotation": [-15, -15, -12], "translation": [-3.5, -2.5, -2], "scale": [0.5, 0.5, 0.5]},
  "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 2], "scale": [0.8, 0.8, 0.8]},
  "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 2], "scale": [0.8, 0.8, 0.8]}})
H = 205.0
B = bottle(nt=36, ny=84)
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
candy_m = {'mint_candy': lathe(candy_profile(), 36)}
cm = {'mint_candy': (candy_m['mint_candy'][0] - [0, 4.5, 0], candy_m['mint_candy'][1], candy_m['mint_candy'][2])}
cm = center({'mint_candy': (cm['mint_candy'][0] + [0, 0, 0], cm['mint_candy'][1], cm['mint_candy'][2])}, k*1.6, 0.0)
model_json('mint_candy', write('mint_candy', cm, None), HELD)
R = roll(nt=36, q=0.35)
rm = center({n: (v - [0, 29.0, 0] + [0, 30.0, 0], uv, f) for n, (v, uv, f) in R.items()}, k*0.9, 60.0)
model_json('mint_roll', write('mint_roll', rm, None), dict(HELD, **{
  "firstperson_righthand": {"rotation": [0, 0, 20], "translation": [1.5, 2, 0], "scale": [0.9, 0.9, 0.9]},
  "firstperson_lefthand": {"rotation": [0, 0, -20], "translation": [-1.5, 2, 0], "scale": [0.9, 0.9, 0.9]}}))

# 입자 그림 (16×16)
def blob(color, path, soft):
    S = 32; im = Image.new('RGBA', (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.ellipse([3, 3, S-4, S-4], fill=color + (235,))
    d.ellipse([8, 7, 14, 13], fill=(255, 255, 255, 200))  # 반짝이는 점
    if soft: d.ellipse([3, 3, S-4, S-4], outline=(255, 255, 255, 255), width=2)
    im.filter(ImageFilter.GaussianBlur(0.6)).resize((16, 16), Image.LANCZOS).save(path)
blob((250, 250, 245), f'{PT}/foam.png', True)
blob((70, 30, 12), f'{PT}/drop.png', False)
for n in ('foam', 'drop'):
    open(os.path.join(RES, 'particles', f'{n}.json'), 'w').write(json.dumps({"textures": [f"cola:{n}"]}))
print('ok', os.listdir(MD))
