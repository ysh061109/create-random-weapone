"""Draws every texture of the turret mod and writes the matching models.

Everything here is original art: no vanilla texture or model is used. Running this script rewrites the PNGs under
src/main/resources/assets/turret, the block/item/particle JSON, and the two generated Java geometry files
(EngineerArmorGeometry), so the UV layout in the code always matches the painted texture.

    python3 turret/tools/make_art.py
"""
import os
import random
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
MOD = os.path.join(HERE, '..')
ASSETS = os.path.join(MOD, 'src', 'main', 'resources', 'assets', 'turret')
CLIENT_JAVA = os.path.join(MOD, 'src', 'main', 'java', 'com', 'ysh061109', 'turret', 'client')


def clamp(v):
    return max(0, min(255, int(v)))


def mul(c, k):
    return (clamp(c[0] * k), clamp(c[1] * k), clamp(c[2] * k), 255)


def save(img, *parts):
    path = os.path.join(ASSETS, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def jdump(obj, *parts):
    import json
    path = os.path.join(ASSETS, *parts) if parts[0] != 'data' else os.path.join(MOD, 'src', 'main', 'resources', *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')


# ---------------------------------------------------------------- block textures (32x32)

def noisy(size, base, seed, spread=8):
    rng = random.Random(seed)
    img = Image.new('RGBA', (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            k = 1 + rng.uniform(-spread, spread) / 100.0
            px[x, y] = mul(base, k)
    return img


def bevel_panels(img, cell, light, dark, rivet):
    d = ImageDraw.Draw(img)
    w, h = img.size
    for oy in range(0, h, cell):
        for ox in range(0, w, cell):
            d.line([(ox, oy), (ox + cell - 1, oy)], fill=mul(light, 1.25))
            d.line([(ox, oy), (ox, oy + cell - 1)], fill=mul(light, 1.25))
            d.line([(ox, oy + cell - 1), (ox + cell - 1, oy + cell - 1)], fill=mul(dark, 0.8))
            d.line([(ox + cell - 1, oy), (ox + cell - 1, oy + cell - 1)], fill=mul(dark, 0.8))
            for rx, ry in ((3, 3), (cell - 5, 3), (3, cell - 5), (cell - 5, cell - 5)):
                x, y = ox + rx, oy + ry
                d.rectangle([x, y, x + 1, y + 1], fill=mul(rivet, 1.35))
                d.point((x + 1, y + 2), fill=mul(rivet, 0.5))


def tex_base():
    img = noisy(32, (66, 72, 80), 1)
    bevel_panels(img, 16, (92, 100, 110), (36, 40, 46), (150, 156, 164))
    d = ImageDraw.Draw(img)
    for x in range(0, 32, 4):
        col = (232, 188, 40, 255) if (x // 4) % 2 == 0 else (28, 28, 30, 255)
        d.rectangle([x, 28, x + 3, 31], fill=col)
    return img


def tex_steel(seed, tone=(84, 90, 98)):
    img = noisy(32, tone, seed, 7)
    bevel_panels(img, 16, mul(tone, 1.45), mul(tone, 0.42), (150, 156, 164))
    return img


def tex_panel_x():
    img = tex_steel(21)
    d = ImageDraw.Draw(img)
    d.line([(7, 7), (24, 24)], fill=(34, 36, 40, 255), width=2)  # engraved X
    d.line([(24, 7), (7, 24)], fill=(34, 36, 40, 255), width=2)
    d.rectangle([5, 5, 26, 26], outline=(40, 44, 50, 255))
    for x in range(0, 32, 4):  # hazard edge along the bottom
        col = (222, 178, 40, 255) if (x // 4) % 2 == 0 else (26, 26, 28, 255)
        d.rectangle([x, 29, x + 3, 31], fill=col)
    return img


def tex_vent():
    img = tex_steel(22)
    d = ImageDraw.Draw(img)
    for y in (8, 14, 20):  # three rectangular vents
        d.rectangle([5, y, 26, y + 3], fill=(20, 22, 26, 255), outline=(120, 126, 134, 255))
    return img


def tex_barrel():
    img = noisy(32, (46, 50, 58), 3, 6)
    d = ImageDraw.Draw(img)
    for y in range(4, 32, 7):  # cooling rings
        d.line([(0, y), (31, y)], fill=(118, 126, 136, 255))
        d.line([(0, y + 1), (31, y + 1)], fill=(18, 20, 24, 255))
    return img


def tex_tube():
    img = noisy(32, (60, 62, 68), 8, 5)
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 31, 3], fill=(110, 116, 124, 255))  # rim along the length
    d.ellipse([7, 7, 24, 24], fill=(150, 156, 164, 255))  # ring around the opening
    d.ellipse([10, 10, 21, 21], fill=(26, 26, 30, 255))  # dark bore
    d.ellipse([12, 12, 14, 14], fill=(90, 96, 104, 255))  # highlight on the rim
    return img







# ---------------------------------------------------------------- item icons (32x32, transparent)





def icon_deployer():
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.line([(16, 11), (16, 3)], fill=(150, 156, 164, 255), width=2)
    d.ellipse([13, 1, 19, 7], fill=(230, 80, 60, 255))
    d.rounded_rectangle([3, 10, 28, 27], radius=3, fill=(64, 70, 80, 255), outline=(30, 34, 40, 255))
    d.rounded_rectangle([6, 13, 19, 23], radius=2, fill=(40, 120, 150, 255), outline=(150, 230, 255, 255))
    for y in (15, 18, 21):
        d.line([(8, y), (17, y)], fill=(170, 240, 255, 255))
    d.ellipse([22, 14, 26, 18], fill=(214, 164, 92, 255))
    d.ellipse([22, 20, 26, 24], fill=(214, 164, 92, 255))
    return img


def icon_helmet():
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.pieslice([4, 3, 28, 27], 180, 360, fill=(92, 98, 62, 255), outline=(40, 44, 28, 255))
    d.rectangle([4, 15, 28, 26], fill=(92, 98, 62, 255))
    d.rounded_rectangle([7, 13, 25, 19], radius=2, fill=(56, 150, 196, 255), outline=(20, 50, 70, 255))
    d.rectangle([5, 25, 27, 28], fill=(60, 64, 70, 255))
    d.line([(20, 4), (20, 0)], fill=(150, 156, 164, 255))
    return img


def icon_chest():
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(4, 4), (11, 4), (16, 9), (21, 4), (28, 4), (27, 28), (5, 28)], fill=(92, 98, 62, 255), outline=(40, 44, 28, 255))
    d.rectangle([8, 13, 13, 19], fill=(120, 128, 84, 255), outline=(40, 44, 28, 255))
    d.rectangle([19, 13, 24, 19], fill=(120, 128, 84, 255), outline=(40, 44, 28, 255))
    d.rectangle([5, 23, 27, 25], fill=(60, 64, 70, 255))
    d.rectangle([14, 23, 18, 25], fill=(214, 164, 92, 255))
    return img


def icon_leggings():
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(6, 3), (26, 3), (25, 28), (18, 28), (16, 14), (14, 28), (7, 28)], fill=(92, 98, 62, 255), outline=(40, 44, 28, 255))
    d.rectangle([6, 4, 26, 7], fill=(60, 64, 70, 255))
    d.rectangle([14, 4, 18, 7], fill=(214, 164, 92, 255))
    d.rounded_rectangle([8, 12, 13, 17], radius=1, fill=(120, 128, 84, 255))
    d.rounded_rectangle([19, 12, 24, 17], radius=1, fill=(120, 128, 84, 255))
    return img


def icon_boots():
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(4, 6), (13, 6), (13, 22), (27, 24), (27, 28), (4, 28)], fill=(52, 56, 62, 255), outline=(20, 22, 26, 255))
    d.polygon([(4, 6), (13, 6), (13, 10), (4, 10)], fill=(92, 98, 62, 255))
    d.rectangle([4, 24, 27, 28], fill=(30, 32, 36, 255))
    d.line([(6, 16), (11, 16)], fill=(214, 164, 92, 255), width=2)
    return img


# ---------------------------------------------------------------- UV layout for box models

def uv_dims(dx, dy, dz):
    """Whole texels for the texture layout; the geometry itself keeps its exact size."""
    return tuple(max(1, int(round(v))) for v in (dx, dy, dz))


def unwrap_size(dx, dy, dz):
    dx, dy, dz = uv_dims(dx, dy, dz)
    return (2 * dz + 2 * dx, dz + dy)


def pack(nodes, width, height):
    """Shelf-packs each node's unwrap rectangle; returns the texOffs (u, v) of each node by name."""
    order = sorted(nodes, key=lambda n: -unwrap_size(*n['box'][3:])[1])
    offsets, x, y, row_h = {}, 0, 0, 0
    for n in order:
        w, h = unwrap_size(*n['box'][3:])
        if x + w > width:
            x, y, row_h = 0, y + row_h + 1, 0
        if y + h > height:
            raise SystemExit('texture too small for %s' % n['name'])
        offsets[n['name']] = (x, y)
        x += w + 1
        row_h = max(row_h, h)
    return offsets


def paint_box(img, u, v, box_size, base, rng, seam=True):
    dx, dy, dz = uv_dims(*box_size)
    faces = {
        'top': (u + dz, v, dx, dz, 1.12),
        'bottom': (u + dz + dx, v, dx, dz, 0.55),
        'right': (u, v + dz, dz, dy, 0.82),
        'front': (u + dz, v + dz, dx, dy, 1.0),
        'left': (u + dz + dx, v + dz, dz, dy, 0.82),
        'back': (u + 2 * dz + dx, v + dz, dx, dy, 0.7),
    }
    for fx, fy, fw, fh, k in faces.values():
        for yy in range(fh):
            for xx in range(fw):
                n = 1 + rng.uniform(-0.05, 0.05)
                c = mul(base, k * n)
                img.putpixel((fx + xx, fy + yy), c)
        if seam:
            edge = mul(base, k * 0.55)
            for xx in range(fw):
                img.putpixel((fx + xx, fy), edge)
                img.putpixel((fx + xx, fy + fh - 1), edge)
            for yy in range(fh):
                img.putpixel((fx, fy + yy), edge)
                img.putpixel((fx + fw - 1, fy + yy), edge)


# ---------------------------------------------------------------- armor (64x64): the engineer's outfit

FABRIC = (96, 104, 64, 255)
POCKET = (118, 126, 82, 255)
DARK_FABRIC = (62, 68, 42, 255)
METAL = (84, 90, 98, 255)
RUBBER = (46, 50, 56, 255)
BRASS = (206, 162, 76, 255)
COPPER = (176, 110, 60, 255)
LENS = (58, 156, 200, 255)

# Every node: name, group, parent (top-level part name, or None for the top-level parts), box in the frame of its
# top-level part, colour. Top-level parts only carry a pivot; all cubes are nodes under them.
ARMOR_TOP = {
    'head': (0, 0, 0),
    'hat': (0, 0, 0),
    'body': (0, 0, 0),
    'right_arm': (-5, 2, 0),
    'left_arm': (5, 2, 0),
    'right_leg': (-1.9, 12, 0),
    'left_leg': (1.9, 12, 0),
}
ARMOR_NODES = [
    # head: helmet
    dict(name='helm', group='helmet', parent='head', box=(-4.6, -9.0, -4.6, 9.2, 9.0, 9.2), color=METAL),
    dict(name='visor', group='helmet', parent='head', box=(-4.4, -4.4, -4.95, 8.8, 2.2, 0.6), color=LENS),
    dict(name='antenna', group='helmet', parent='head', box=(2.6, -13.0, -0.5, 0.8, 4.4, 0.8), color=METAL),
    # body: vest, pack and belt
    dict(name='vest', group='vest', parent='body', box=(-4.4, 0.0, -2.5, 8.8, 10.5, 5.0), color=FABRIC),
    dict(name='pocket_l', group='vest', parent='body', box=(-3.9, 3.8, -2.95, 2.4, 2.8, 0.6), color=POCKET),
    dict(name='pocket_r', group='vest', parent='body', box=(1.5, 3.8, -2.95, 2.4, 2.8, 0.6), color=POCKET),
    dict(name='pack', group='vest', parent='body', box=(-3.6, 0.4, 2.4, 7.2, 9.6, 3.0), color=DARK_FABRIC),
    dict(name='tube_l', group='vest', parent='body', box=(-3.0, -1.6, 3.0, 1.6, 2.2, 1.6), color=COPPER),
    dict(name='tube_r', group='vest', parent='body', box=(1.4, -1.6, 3.0, 1.6, 2.2, 1.6), color=COPPER),
    dict(name='belt', group='belt', parent='body', box=(-4.5, 9.6, -2.7, 9.0, 2.4, 5.4), color=RUBBER),
    dict(name='buckle', group='belt', parent='body', box=(-1.0, 9.8, -3.1, 2.0, 2.0, 0.4), color=BRASS),
    # arms
    dict(name='arm_r', group='arm', parent='right_arm', box=(-3.0, -2.0, -2.0, 4.0, 12.0, 4.0), color=FABRIC),
    dict(name='shoulder_r', group='arm', parent='right_arm', box=(-3.6, -3.0, -2.6, 5.2, 3.4, 5.2), color=METAL),
    dict(name='cuff_r', group='arm', parent='right_arm', box=(-2.5, 6.4, -2.5, 5.0, 4.0, 5.0), color=DARK_FABRIC),
    dict(name='arm_l', group='arm', parent='left_arm', box=(-1.0, -2.0, -2.0, 4.0, 12.0, 4.0), color=FABRIC),
    dict(name='shoulder_l', group='arm', parent='left_arm', box=(-1.6, -3.0, -2.6, 5.2, 3.4, 5.2), color=METAL),
    dict(name='cuff_l', group='arm', parent='left_arm', box=(-2.5, 6.4, -2.5, 5.0, 4.0, 5.0), color=DARK_FABRIC),
    # legs
    dict(name='leg_r', group='leg', parent='right_leg', box=(-2.0, 0.0, -2.0, 4.0, 12.0, 4.0), color=FABRIC),
    dict(name='pants_r', group='leg', parent='right_leg', box=(-2.3, 0.0, -2.3, 4.6, 12.0, 4.6), color=DARK_FABRIC),
    dict(name='knee_r', group='leg', parent='right_leg', box=(-2.4, 3.0, -2.9, 4.8, 3.6, 1.2), color=METAL),
    dict(name='boot_r', group='boot', parent='right_leg', box=(-2.4, 8.4, -2.5, 4.8, 3.6, 4.9), color=RUBBER),
    dict(name='leg_l', group='leg', parent='left_leg', box=(-2.0, 0.0, -2.0, 4.0, 12.0, 4.0), color=FABRIC),
    dict(name='pants_l', group='leg', parent='left_leg', box=(-2.3, 0.0, -2.3, 4.6, 12.0, 4.6), color=DARK_FABRIC),
    dict(name='knee_l', group='leg', parent='left_leg', box=(-2.4, 3.0, -2.9, 4.8, 3.6, 1.2), color=METAL),
    dict(name='boot_l', group='boot', parent='left_leg', box=(-2.4, 8.4, -2.5, 4.8, 3.6, 4.9), color=RUBBER),
]
for _n in ARMOR_NODES:
    _n['name'] = _n['name']


ARMOR_SIZE = 128


def tex_armor(seed):
    offsets = pack(ARMOR_NODES, ARMOR_SIZE, ARMOR_SIZE)
    img = Image.new('RGBA', (ARMOR_SIZE, ARMOR_SIZE), (0, 0, 0, 0))
    rng = random.Random(seed)
    for n in ARMOR_NODES:
        u, v = offsets[n['name']]
        paint_box(img, u, v, n['box'][3:], n['color'], rng)
    return img, offsets







# ---------------------------------------------------------------- particle and model writers



def java_float(v):
    s = ('%.4f' % v).rstrip('0').rstrip('.')
    return (s if '.' in s else s + '.0') + 'F'


def write_armor_java(offsets):
    os.makedirs(CLIENT_JAVA, exist_ok=True)
    lines = [
        '// Generated by turret/tools/make_art.py. Do not edit by hand.',
        'package com.ysh061109.turret.client;',
        '',
        'import net.minecraft.client.model.geom.ModelLayerLocation;',
        'import net.minecraft.client.model.geom.builders.LayerDefinition;',
        'import net.minecraft.client.model.geom.builders.PartDefinition;',
        'import net.minecraft.client.model.geom.builders.CubeListBuilder;',
        'import net.minecraft.client.model.geom.builders.MeshDefinition;',
        'import net.minecraft.client.model.geom.PartPose;',
        'import net.minecraft.resources.ResourceLocation;',
        '',
        '/** The engineer outfit: one mesh for every armor slot; the per-slot model decides which pieces show. */',
        'final class EngineerArmorGeometry {',
        '\tstatic final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("turret", "engineer_armor"), "main");',
        '',
        '\tprivate EngineerArmorGeometry() {}',
        '',
        '\t/** Which armor slot shows each piece: {parent part, piece, group}. Groups are switched in EngineerArmorModel. */',
        '\tstatic final String[][] NODES = {',
    ]
    for n in ARMOR_NODES:
        lines.append('\t\t{"%s", "%s", "%s"},' % (n['parent'], n['name'], n['group']))
    lines += [
        '\t};',
        '',
        '\tstatic LayerDefinition create() {',
        '\t\tMeshDefinition mesh = new MeshDefinition();',
        '\t\tPartDefinition root = mesh.getRoot();',
    ]
    tops = {
        'head': (0, 0, 0), 'hat': (0, 0, 0), 'body': (0, 0, 0),
        'right_arm': (-5, 2, 0), 'left_arm': (5, 2, 0),
        'right_leg': (-1.9, 12, 0), 'left_leg': (1.9, 12, 0),
    }
    for top, (px, py, pz) in tops.items():
        pose = 'PartPose.ZERO' if (px, py, pz) == (0, 0, 0) else 'PartPose.offset(%s, %s, %s)' % (
            java_float(px), java_float(py), java_float(pz))
        lines.append('\t\tPartDefinition %s = root.addOrReplaceChild("%s", CubeListBuilder.create(), %s);' % (top, top, pose))
    for n in ARMOR_NODES:
        u, v = offsets[n['name']]
        x, y, z, dx, dy, dz = n['box']
        lines.append('\t\t%s.addOrReplaceChild("%s", CubeListBuilder.create().texOffs(%d, %d).addBox(%s, %s, %s, %s, %s, %s), PartPose.ZERO);' % (
            n['parent'], n['name'], u, v, java_float(x), java_float(y), java_float(z), java_float(dx), java_float(dy), java_float(dz)))
    lines += [
        '\t\treturn LayerDefinition.create(mesh, 128, 128);',
        '\t}',
        '}',
        '',
    ]
    with open(os.path.join(CLIENT_JAVA, 'EngineerArmorGeometry.java'), 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines))




# ---------------------------------------------------------------- JSON

ALL_FACES = ('down', 'up', 'north', 'south', 'west', 'east')


def box_el(name, frm, to, tex, rot=None, faces=None):
    el = {'from': frm, 'to': to, 'faces': {}}
    for f in ALL_FACES:
        t = faces.get(f, tex) if faces else tex
        el['faces'][f] = {'texture': '#' + t}
    if rot:
        el['rotation'] = rot
    return el






def gatling_turret_model():
    """기관포 포탑 (사진 1, 4): 쌍포신 기관포, 양옆 탄상자, 센서, 레이더. 블록 칸 밖으로 튀어나온 부분이 있습니다.
    포구는 +z(남쪽)를 향하며, 모델 좌표는 블록 기준이라 음수나 16을 넘는 값도 허용됩니다."""
    els = [
        box_el('base', [-4, 0, -4], [20, 2, 20], 'base'),
        box_el('hazard_ring', [-2, 2, -2], [18, 3, 18], 'base'),
        box_el('pedestal', [1, 2, 1], [15, 4, 15], 'steel'),
        box_el('gear_ring', [-1, 4, -1], [17, 5.5, 17], 'steel', faces={'up': 'vent'}),
        box_el('body', [2, 5.5, 2], [14, 12, 14], 'steel'),
        box_el('body_top', [3, 12, 3], [13, 13, 13], 'steel', faces={'up': 'vent'}),
        box_el('yoke_l', [0, 5.5, 5], [2, 13, 11], 'steel'),
        box_el('yoke_r', [14, 5.5, 5], [16, 13, 11], 'steel'),
        box_el('ammo_l', [-7, 4, 4], [1, 11, 12], 'panel'),
        box_el('ammo_r', [15, 4, 4], [23, 11, 12], 'panel'),
        box_el('feed_l', [-5, 11, 6], [-1, 12.5, 10], 'vent'),
        box_el('feed_r', [1, 9, 6], [2.5, 11, 10], 'vent'),
        box_el('housing_a', [4, 10, 2], [7.5, 13, 18], 'steel', faces={'up': 'vent'}),
        box_el('housing_b', [8.5, 10, 2], [12, 13, 18], 'steel', faces={'up': 'vent'}),
        box_el('barrel_a', [5, 11, 18], [7, 12.4, 30], 'barrel'),
        box_el('barrel_b', [9, 11, 18], [11, 12.4, 30], 'barrel'),
        box_el('brake_a', [4.6, 10.6, 29.5], [7.4, 13.4, 32], 'tube'),
        box_el('brake_b', [8.6, 10.6, 29.5], [11.4, 13.4, 32], 'tube'),
        box_el('sensor', [5, 13, 4], [9, 16, 8], 'steel'),
        box_el('lens', [5.5, 13.4, 8], [8.5, 15.6, 8.6], 'lens'),
        box_el('radar_stalk', [12, 13, 4], [12.6, 22, 4.6], 'steel'),
        box_el('radar_dish', [9, 21.5, 2.5], [15.5, 23, 7.5], 'steel'),
        box_el('cam_pod', [15, 10, 4], [19, 14, 7], 'steel'),
        box_el('cam_lens', [19, 11, 4.5], [19.4, 13, 6.5], 'lens'),
    ]
    return {
        'textures': {'base': 'turret:block/turret_base', 'steel': 'turret:block/turret_steel',
                     'panel': 'turret:block/turret_panel', 'vent': 'turret:block/turret_vent',
                     'barrel': 'turret:block/turret_barrel', 'tube': 'turret:block/turret_tube',
                     'lens': 'turret:block/turret_lens'},
        'elements': els,
    }


def mlrs_turret_model():
    """MLRS 로켓 포탑 (사진 2, 3): 앞면에 3x6 발사관 18개가 있는 큰 로켓 포드, 위의 센서와 레이더.
    발사관은 +z(남쪽)를 향합니다."""
    els = [
        box_el('base', [-4, 0, -4], [20, 2, 20], 'base'),
        box_el('ring', [-2, 2, -2], [18, 4, 18], 'steel', faces={'up': 'vent'}),
        box_el('pedestal', [0, 4, 0], [16, 7, 16], 'steel'),
        box_el('arm_l', [-2, 7, 2], [1, 15, 14], 'steel'),
        box_el('arm_r', [15, 7, 2], [18, 15, 14], 'steel'),
        box_el('pod', [0, 8, -6], [16, 15, 10], 'steel', faces={'up': 'vent'}),
        box_el('pod_rear', [1, 8, -8], [15, 14, -6], 'steel'),
        box_el('camera', [5, 15, -5], [11, 19, -1], 'steel'),
        box_el('cam_lens', [6, 16, -5.4], [10, 18, -4.9], 'lens'),
        box_el('radar_stalk', [13, 15, -3], [13.6, 25, -2.4], 'steel'),
        box_el('radar_dish', [10, 24, -5], [17, 25.6, -0.5], 'steel'),
        box_el('side_cam', [18, 10, -2], [21, 14, 2], 'steel'),
        box_el('side_lens', [21, 11, -1], [21.4, 13, 1], 'lens'),
        box_el('ammo_box_l', [-5, 6, -4], [-1, 11, 2], 'panel'),
    ]
    for row, y in enumerate((9.5, 12.0, 14.5)):
        for col, x in enumerate((2.2, 4.6, 7.0, 9.4, 11.8, 14.2)):
            els.append(box_el('tube_%d_%d' % (row, col), [x - 0.95, y - 0.95, 10], [x + 0.95, y + 0.95, 12.5], 'tube'))
    return {
        'textures': {'base': 'turret:block/turret_base', 'steel': 'turret:block/turret_steel',
                     'panel': 'turret:block/turret_panel', 'vent': 'turret:block/turret_vent',
                     'tube': 'turret:block/turret_tube', 'lens': 'turret:block/turret_lens'},
        'elements': els,
    }


def facing_blockstate(name):
    # the model's barrel points south; the variant turns it to whichever way the player was facing
    turn = {'south': 0, 'west': 90, 'north': 180, 'east': 270}
    return {'variants': {'facing=%s' % d: ({'model': 'turret:block/%s' % name} if y == 0 else
                                          {'model': 'turret:block/%s' % name, 'y': y})
                         for d, y in turn.items()}}








def tex_lens():
    """Cyan sensor glass with faceted highlights."""
    rng = random.Random(5)
    img = Image.new('RGBA', (32, 32), (120, 200, 240, 255))
    d = ImageDraw.Draw(img)
    for _ in range(26):
        cx, cy = rng.randint(0, 31), rng.randint(0, 31)
        pts = [(cx + rng.randint(-7, 7), cy + rng.randint(-7, 7)) for _ in range(3)]
        shade = rng.choice([(186, 232, 255, 150), (70, 140, 210, 110), (222, 246, 255, 120)])
        d.polygon(pts, fill=shade)
    d.rectangle([0, 0, 31, 0], fill=(214, 244, 255, 255))
    d.rectangle([0, 31, 31, 31], fill=(50, 110, 180, 255))
    return img


def tex_brass():
    """Brass cartridge case with a ring at the base."""
    img = noisy(32, (196, 150, 64), 12, 6)
    d = ImageDraw.Draw(img)
    for y in (4, 26):
        d.line([(0, y), (31, y)], fill=(252, 214, 120, 255))
    d.line([(0, 30), (31, 30)], fill=(120, 84, 30, 255))
    return img


def tex_tip():
    """Red painted rocket nose with a white band."""
    img = noisy(32, (168, 36, 30), 13, 6)
    d = ImageDraw.Draw(img)
    d.rectangle([0, 12, 31, 16], fill=(230, 226, 214, 255))
    return img


def tex_burst():
    """Fireball: white-yellow core, orange, and a ragged edge that fades to nothing."""
    rng = random.Random(21)
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    px = img.load()
    for y in range(32):
        for x in range(32):
            dist = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5 / 16.0
            dist += rng.uniform(-0.08, 0.08)
            if dist >= 1.0:
                continue
            if dist < 0.3:
                col = (255, 250, 214)
            elif dist < 0.6:
                col = (255, 186, 60)
            else:
                col = (232, 92, 28)
            alpha = int(255 * (1.0 - dist) ** 0.9)
            px[x, y] = col + (alpha,)
    return img


def tex_smoke():
    """Soft grey puff with uneven edges."""
    rng = random.Random(22)
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    px = img.load()
    for y in range(32):
        for x in range(32):
            dist = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5 / 16.0 + rng.uniform(-0.12, 0.12)
            if dist >= 1.0:
                continue
            shade = 96 + int(rng.uniform(-10, 10))
            px[x, y] = (shade, shade, shade - 4, int(190 * (1.0 - dist) ** 1.4))
    return img


def tex_spark():
    """A tiny hot dot with a faint glow."""
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.ellipse([3, 3, 12, 12], fill=(255, 170, 60, 150))
    d.ellipse([5, 5, 10, 10], fill=(255, 246, 210, 255))
    return img


# ---------------------------------------------------------------- projectile item models (3D, long axis +x)

def gatling_round_model():
    els = [
        box_el('rim', [1, 6.6, 6.6], [2, 9.4, 9.4], 'steel'),
        box_el('case', [2, 6.8, 6.8], [11, 9.2, 9.2], 'brass'),
        box_el('neck', [11, 7.2, 7.2], [12.5, 8.8, 8.8], 'brass'),
        box_el('bullet', [12.5, 7.4, 7.4], [15, 8.6, 8.6], 'steel'),
    ]
    return {'textures': {'brass': 'turret:block/turret_brass', 'steel': 'turret:block/turret_steel'}, 'elements': els}


def mlrs_rocket_model():
    els = [
        box_el('exhaust', [1, 6.8, 6.8], [2, 9.2, 9.2], 'tube'),
        box_el('body', [2, 6, 6], [12, 10, 10], 'steel'),
        box_el('nose', [12, 6.6, 6.6], [14.5, 9.4, 9.4], 'steel'),
        box_el('tip', [14.5, 7.2, 7.2], [16, 8.8, 8.8], 'tip'),
        box_el('fin_top', [2, 10, 7.4], [4.6, 13, 8.6], 'steel'),
        box_el('fin_bottom', [2, 3, 7.4], [4.6, 6, 8.6], 'steel'),
        box_el('fin_left', [2, 7.4, 3], [4.6, 8.6, 6], 'steel'),
        box_el('fin_right', [2, 7.4, 10], [4.6, 8.6, 13], 'steel'),
    ]
    return {'textures': {'steel': 'turret:block/turret_steel', 'tube': 'turret:block/turret_tube',
                         'tip': 'turret:block/turret_tip'}, 'elements': els}


def generate():
    # 블록 텍스처
    save(tex_base(), 'textures', 'block', 'turret_base.png')
    save(tex_steel(2), 'textures', 'block', 'turret_steel.png')
    save(tex_panel_x(), 'textures', 'block', 'turret_panel.png')
    save(tex_vent(), 'textures', 'block', 'turret_vent.png')
    save(tex_barrel(), 'textures', 'block', 'turret_barrel.png')
    save(tex_tube(), 'textures', 'block', 'turret_tube.png')
    save(tex_lens(), 'textures', 'block', 'turret_lens.png')
    save(tex_brass(), 'textures', 'block', 'turret_brass.png')
    save(tex_tip(), 'textures', 'block', 'turret_tip.png')
    # 아이템 아이콘은 3D 모델이므로 장비 아이콘만 만듭니다
    save(icon_deployer(), 'textures', 'item', 'deployer.png')
    save(icon_helmet(), 'textures', 'item', 'engineer_helmet.png')
    save(icon_chest(), 'textures', 'item', 'engineer_chestplate.png')
    save(icon_leggings(), 'textures', 'item', 'engineer_leggings.png')
    save(icon_boots(), 'textures', 'item', 'engineer_boots.png')
    # 파티클
    save(tex_burst(), 'textures', 'particle', 'burst.png')
    save(tex_smoke(), 'textures', 'particle', 'smoke.png')
    save(tex_spark(), 'textures', 'particle', 'spark.png')
    # 장비 텍스처
    armor_img, armor_offsets = tex_armor(11)
    save(armor_img, 'textures', 'models', 'armor', 'engineer_layer_1.png')
    save(armor_img, 'textures', 'models', 'armor', 'engineer_layer_2.png')
    # 블록 모델과 블록 상태
    jdump(gatling_turret_model(), 'models', 'block', 'gatling_turret.json')
    jdump(mlrs_turret_model(), 'models', 'block', 'mlrs_turret.json')
    jdump(facing_blockstate('gatling_turret'), 'blockstates', 'gatling_turret.json')
    jdump(facing_blockstate('mlrs_turret'), 'blockstates', 'mlrs_turret.json')
    # 탄약: 3D 요소로 된 아이템 모델
    jdump(gatling_round_model(), 'models', 'item', 'gatling_round.json')
    jdump(mlrs_rocket_model(), 'models', 'item', 'mlrs_rocket.json')
    # 블록을 든 모습은 블록 모델을 그대로 씁니다
    for block in ('gatling_turret', 'mlrs_turret'):
        jdump({'parent': 'turret:block/' + block}, 'models', 'item', block + '.json')
    for item in ('engineer_helmet', 'engineer_chestplate', 'engineer_leggings', 'engineer_boots'):
        jdump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'turret:item/' + item}}, 'models', 'item', item + '.json')
    jdump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'turret:item/deployer'}}, 'models', 'item', 'deployer.json')
    # 파티클 목록
    for name in ('burst', 'smoke', 'spark'):
        jdump({'textures': ['turret:' + name]}, 'particles', name + '.json')
    write_armor_java(armor_offsets)
    print('generated; armor nodes', len(ARMOR_NODES))


if __name__ == '__main__':
    generate()
