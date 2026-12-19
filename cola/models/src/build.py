import os, sys, math
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import trimesh
from trimesh.visual import TextureVisuals
from trimesh.visual.material import PBRMaterial
sys.path.insert(0, os.path.dirname(__file__))
from lathe import *

OUT = os.path.join(os.path.dirname(__file__), '..', 'out')
TEX = os.path.join(OUT, 'textures'); os.makedirs(TEX, exist_ok=True)
FONT = '/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc'
rng = np.random.default_rng(7)

# ---------------------------------------------------------------- 텍스처
def tex_label():
    W, H = 1024, 256
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle([0, 0, W, H], fill=(196, 18, 30, 255))
    f = ImageFont.truetype(FONT, 104, index=0)
    for cx, word in ((256, '콜라'), (768, 'COLA')):
        w = d.textlength(word, font=f)
        d.text((cx-w/2+4, 30+5), word, font=f, fill=(90, 0, 8, 255))
        d.text((cx-w/2, 30), word, font=f, fill=(255, 255, 255, 255))
    pts = [(x, 196+14*math.sin(2*math.pi*4*x/W)) for x in range(0, W+1, 4)]
    d.line(pts, fill=(255, 255, 255, 255), width=24, joint='curve')
    d.rectangle([0, 0, W, 9], fill=(255, 255, 255, 255)); d.rectangle([0, H-9, W, H], fill=(255, 255, 255, 255))
    im.save(f'{TEX}/cola_label.png')

def tex_cap():
    im = Image.new('RGBA', (256, 256), (186, 16, 26, 255)); d = ImageDraw.Draw(im)
    for y in range(256):
        g = int(30*math.sin(y/256*math.pi))
        d.line([(0, y), (256, y)], fill=(186+g//2, 16+g//3, 26+g//3, 255))
    d.ellipse([64, 64, 192, 192], outline=(255, 235, 235, 255), width=5)
    f = ImageFont.truetype(FONT, 46, index=0); w = d.textlength('콜라', font=f)
    d.text((128-w/2, 100), '콜라', font=f, fill=(255, 255, 255, 255))
    im.save(f'{TEX}/cola_cap.png')

def tex_liquid():
    a = np.zeros((256, 256, 4), np.uint8); a[..., :3] = (40, 16, 6); a[..., 3] = 255
    n = rng.random((256, 256))
    for _ in range(140):  # 작은 기포 빛
        x, y, r = rng.integers(0, 256), rng.integers(0, 256), rng.integers(1, 3)
        yy, xx = np.ogrid[:256, :256]; m = (xx-x)**2+(yy-y)**2 <= r*r; a[m, :3] = (110, 60, 28)
    Image.fromarray(a).filter(ImageFilter.GaussianBlur(0.8)).save(f'{TEX}/cola_liquid.png')

def tex_glass():
    a = np.zeros((64, 256, 4), np.uint8); a[..., :3] = (170, 220, 196); a[..., 3] = 34
    Image.fromarray(a).save(f'{TEX}/cola_glass.png')

def tex_candy():
    S = 256; a = np.zeros((S, S, 4), np.uint8); a[..., 3] = 255
    base = np.array([246, 246, 238]); a[..., :3] = base
    noise = rng.normal(0, 2.2, (S, S, 1)); a[..., :3] = np.clip(a[..., :3]+noise, 0, 255)
    im = Image.fromarray(a); d = ImageDraw.Draw(im)
    d.ellipse([86, 86, 170, 170], outline=(215, 225, 235, 255), width=3)  # 윗면 은은한 동그라미 자국
    im.save(f'{TEX}/mint_candy.png')

def tex_wrapper():
    """둘레 방향 512 × 길이 방향 640. 세로로 긴 포장지라 글씨는 둘레 한가운데에 가로로."""
    W, H = 512, 640
    im = Image.new('RGBA', (W, H), (96, 40, 150, 255)); d = ImageDraw.Draw(im)
    for y in range(H):
        t = y/H; d.line([(0, y), (W, y)], fill=(int(78+34*t), int(30+30*t), int(128+40*t), 255))
    for k, y0 in enumerate((250, 470)):  # 물결 띠 두 줄 (둘레에 정수 번 이어짐)
        pts = [(x, y0+16*math.sin(2*math.pi*2*x/W)) for x in range(0, W+1, 3)]
        d.line(pts, fill=(255, 255, 255, 255), width=18, joint='curve')
    f = ImageFont.truetype(FONT, 84, index=0)
    for cx, word, y in ((128, '민트', 330), (384, 'MINT', 330)):
        w = d.textlength(word, font=f)
        d.text((cx-w/2+3, y+4), word, font=f, fill=(40, 12, 72, 255)); d.text((cx-w/2, y), word, font=f, fill=(255, 255, 255, 255))
    d.rectangle([0, 0, W, 14], fill=(255, 255, 255, 255)); d.rectangle([0, H-14, W, H], fill=(255, 255, 255, 255))
    im.save(f'{TEX}/mint_wrapper.png')

def tex_foil():
    S = 128; a = np.zeros((S, S, 4), np.uint8); a[..., 3] = 255
    g = (200+rng.normal(0, 14, (S, S))).clip(120, 255)
    for i in range(3): a[..., i] = g
    Image.fromarray(a).filter(ImageFilter.GaussianBlur(0.6)).save(f'{TEX}/mint_foil.png')

# ---------------------------------------------------------------- 콜라병
def bottle(nt=128, ny=320, flutes=True):
    outer = [(6.0, 0.0), (5.2, 8), (3.0, 16), (1.0, 21), (0.0, 24.2), (0.5, 26.6), (3, 29.2), (8, 30.9),
             (20, 31.3), (35, 31.0), (50, 29.5), (62, 27.0), (72, 24.6), (85, 23.2), (98, 24.8),
             (112, 28.2), (125, 30.7), (134, 30.9), (146, 28.4), (158, 21.6), (168, 15.8), (177, 12.6),
             (186, 11.7), (193, 12.0), (197, 13.0), (199.5, 14.3), (202.5, 14.5), (204, 13.4), (204.4, 11.0)]
    prof = smooth_profile([(y, r) for y, r in outer], ny)
    fa = 1.0 if flutes else 0.0  # 게임용은 홈을 빼서 면 수를 줄인다
    flute = lambda T, Y: 1 + fa*(0.030*np.cos(16*T)*np.clip(1-abs(Y-40)/44, 0, 1)**1.5 \
                          + 0.012*np.cos(16*T+2.0*Y/60)*np.clip(1-abs(Y-120)/20, 0, 1))
    glass_out = lathe(prof, nt, flute)
    # 안쪽 유리면(두께 2.6mm), 입구는 열린 채
    inner_prof = prof.copy(); inner_prof[:, 1] = np.maximum(inner_prof[:, 1]-2.6, 0)
    inner_prof[:, 0] = np.where(inner_prof[:, 0] > 5.5, inner_prof[:, 0], inner_prof[:, 0]+2.4)
    keep = inner_prof[:, 0] <= 203.5
    glass_in = lathe(inner_prof[keep], nt, flute, flip=True)
    # 콜라: 안쪽 유리 바로 안, 목 아래 178mm까지
    liq_prof = inner_prof[(inner_prof[:, 0] <= 178)].copy(); liq_prof[:, 1] = np.maximum(liq_prof[:, 1]-0.35, 0)
    liq_prof[:, 0] += 0.2
    liquid = lathe(liq_prof, nt, flute)
    top = disc(liq_prof[-1, 0], liq_prof[-1, 1]*1.0, nt, up=True)
    liquid = merge([liquid, top])
    # 라벨 띠: 유리 위에 0.18mm 띄워 감싼다 (y 52~112)
    lab = prof[(prof[:, 0] >= 52) & (prof[:, 0] <= 112)].copy()
    lab_v = (lab[:, 0]-52)/60
    lab_p = lab.copy(); lab_p[:, 1] += 0.2
    label = lathe(lab_p, nt, lambda T, Y: flute(T, Y), uv_v=lab_v)
    # 병뚜껑 (왕관 모양): 윗면 + 주름진 치마
    cap_p = np.array([(208.0, 0), (208.0, 11.6), (207.4, 13.4), (205.6, 14.6), (203.0, 15.0), (200.6, 15.9), (200.0, 16.3)])
    cap_p = smooth_profile(cap_p.tolist(), 18)
    pleat = lambda T, Y: 1 + 0.045*np.abs(np.cos(10.5*T))**1.2*np.clip((207-Y)/6, 0, 1)
    cap = lathe(cap_p, nt*2, pleat)
    cap_in = lathe(np.c_[cap_p[:, 0]-0.5, np.maximum(cap_p[:, 1]-0.6, 0)], nt*2, pleat, flip=True)
    cap = merge([cap, cap_in])
    # 병 바닥 마감(볼록한 바닥 점)
    return {'cola_glass': merge([glass_out, glass_in]), 'cola_liquid': liquid, 'cola_label': label, 'cola_cap': cap}

# ---------------------------------------------------------------- 멘토스풍 민트 사탕
def candy_profile(h=9.0, r=9.6, n=64):
    """납작한 알약 모양: 윗면은 살짝 볼록, 모서리는 둥글다. [y, r]"""
    pts = [(0.0, 0.0), (0.0, r*0.55), (0.25, r*0.82), (1.1, r*0.96), (2.4, r*1.0), (h/2, r*1.0),
           (h-2.4, r*1.0), (h-1.1, r*0.96), (h-0.25, r*0.82), (h, r*0.55), (h+0.35, 0.0)]
    return smooth_profile(pts, n)

def candy(nt=96):
    return {'mint_candy': lathe(candy_profile(), nt)}

def roll(nt=64, n_open=3, q=1.0):
    """사탕 한 줄을 포장지에 싼 롤: 열린 쪽 끝에 사탕 세 알이 보인다. 단위 mm."""
    parts = {}
    L = 82.0; R = 10.6
    # 포장지 몸통: 얇은 원통(바깥 + 안쪽), 열린 쪽(y=L)에서 약간 말려 있다
    prof = smooth_profile([(0, 0), (0.0, R*0.6), (1.2, R*1.01), (3, R), (L*0.5, R), (L-8, R), (L-3.0, R*1.015), (L, R*1.06), (L+0.4, R*1.04)], int(90*q))
    wr = lambda T, Y: 1 + 0.012*np.cos(9*T)*np.clip((Y-3)/20, 0, 1)
    wrap_out = lathe(prof, nt, wr)
    wrap_in = lathe(np.c_[prof[:, 0], np.maximum(prof[:, 1]-0.35, 0)], nt, wr, flip=True)
    parts['mint_wrapper'] = merge([wrap_out, wrap_in])
    # 닫힌 끝: 호일 비틀림 + 주름 (물결 모양 꼬리)
    tail = smooth_profile([(0, 0), (-0.5, R*0.5), (-1.5, R*0.9), (-5, R*0.55), (-9, R*0.34), (-13, R*0.30), (-17, R*0.45), (-21, R*0.22), (-23, 0.0)], int(80*q))
    crimp = lambda T, Y: 1 + 0.18*np.abs(np.cos(7*T))*np.clip(-Y/4, 0, 1)
    tail_m = lathe(tail[::-1].copy(), nt, crimp)
    parts['mint_foil'] = tail_m
    # 열린 쪽의 사탕 n_open 알 (겹쳐 쌓임)
    cand = []
    ch = 9.0
    for k in range(n_open):
        v, uv, f = lathe(candy_profile(ch, R*0.9, max(10, int(48*q))), max(12, int(80*q)))
        v = v + np.array([0, L - 16 + k*(ch+0.25), 0])
        cand.append((v, uv, f))
    parts['mint_candy'] = merge(cand)
    return parts

# ---------------------------------------------------------------- 내보내기
def to_glb(meshes, mats, path, scale):
    sc = trimesh.Scene()
    for name, (V, UV, F) in meshes.items():
        m = trimesh.Trimesh(vertices=V*scale, faces=F, vertex_normals=normals(V, F), process=False)
        t = Image.open(f'{TEX}/{mats[name]["tex"]}.png').convert('RGBA')
        pbr = PBRMaterial(baseColorTexture=t, metallicFactor=mats[name].get('metal', 0), roughnessFactor=mats[name].get('rough', .5),
                          alphaMode='BLEND' if mats[name].get('blend') else 'OPAQUE', doubleSided=True)
        m.visual = TextureVisuals(uv=UV, material=pbr)
        sc.add_geometry(m, node_name=name)
    sc.export(path)

MATS_BOTTLE = {'cola_glass': dict(tex='cola_glass', blend=True, rough=.04), 'cola_liquid': dict(tex='cola_liquid', rough=.12),
               'cola_label': dict(tex='cola_label', rough=.35), 'cola_cap': dict(tex='cola_cap', metal=.5, rough=.35)}
MATS_CANDY = {'mint_candy': dict(tex='mint_candy', rough=.25), 'mint_wrapper': dict(tex='mint_wrapper', rough=.4),
              'mint_foil': dict(tex='mint_foil', metal=.35, rough=.35)}

def write_mtl(path, mats, extra=None):
    out = []
    for m, a in mats.items():
        out += [f"newmtl {m}", "Ka 1 1 1", "Kd 1 1 1", f"map_Kd textures/{a['tex']}.png"]
        if a.get('blend'): out += ["d 0.2", "Tr 0.8"]
        out.append("")
    open(path, 'w').write("\n".join(out))

if __name__ == '__main__':
    tex_label(); tex_cap(); tex_liquid(); tex_glass(); tex_candy(); tex_wrapper(); tex_foil()
    b = bottle()
    write_obj(f'{OUT}/cola_bottle.obj', 'cola_bottle', b, scale=1/205.0*0.75)
    write_mtl(f'{OUT}/cola_bottle.mtl', MATS_BOTTLE)
    to_glb(b, MATS_BOTTLE, f'{OUT}/cola_bottle.glb', 1/205.0*0.75)
    c = candy()
    write_obj(f'{OUT}/mint_candy.obj', 'mint_candy', c, scale=1/205.0*0.75*1.6)
    write_mtl(f'{OUT}/mint_candy.mtl', MATS_CANDY)
    to_glb(c, MATS_CANDY, f'{OUT}/mint_candy.glb', 1/205.0*0.75*1.6)
    r = roll()
    write_obj(f'{OUT}/mint_roll.obj', 'mint_roll', r, scale=1/205.0*0.75*1.6)
    to_glb(r, MATS_CANDY, f'{OUT}/mint_roll.glb', 1/205.0*0.75*1.6)
    for n, m in (('cola_bottle', b), ('mint_candy', c), ('mint_roll', r)):
        print(n, {k: len(v[0]) for k, v in m.items()})
