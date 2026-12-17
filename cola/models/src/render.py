import os, sys
os.environ['PYOPENGL_PLATFORM'] = 'egl'
import numpy as np, trimesh, pyrender
from PIL import Image
OUT = os.path.join(os.path.dirname(__file__), '..', 'out')

def render(glb, name, yaw_list, center_y, dist, size=640, elev=0.12, look_down=0.0):
    sc = trimesh.load(f'{OUT}/{glb}', force='scene')
    scene = pyrender.Scene.from_trimesh_scene(sc, bg_color=[0.92, 0.94, 0.97, 1], ambient_light=[0.75, 0.75, 0.78])
    r = pyrender.OffscreenRenderer(size, size)
    cam = pyrender.PerspectiveCamera(yfov=np.radians(28))
    tiles = []
    for yaw in yaw_list:
        pose = np.eye(4)
        a = np.radians(yaw); e = elev
        eye = np.array([dist*np.sin(a)*np.cos(e), center_y + dist*np.sin(e), dist*np.cos(a)*np.cos(e)])
        f = (np.array([0, center_y, 0]) - eye); f /= np.linalg.norm(f)
        rt = np.cross(f, [0, 1, 0]); rt /= np.linalg.norm(rt); up = np.cross(rt, f)
        pose[:3, 0], pose[:3, 1], pose[:3, 2], pose[:3, 3] = rt, up, -f, eye
        cn = scene.add(cam, pose=pose)
        lights = [scene.add(pyrender.DirectionalLight(color=[1, 1, 1], intensity=3.8), pose=pose),
                  scene.add(pyrender.PointLight(color=[1, .95, .9], intensity=40), pose=np.r_[np.c_[np.eye(3), eye+np.array([1.2*dist, .8*dist, .3*dist])], [[0, 0, 0, 1]]])]
        col, _ = r.render(scene, flags=pyrender.RenderFlags.RGBA)
        tiles.append(Image.fromarray(col)); scene.remove_node(cn)
        for l in lights: scene.remove_node(l)
    W = sum(t.width for t in tiles)
    sheet = Image.new('RGB', (W, tiles[0].height))
    x = 0
    for t in tiles: sheet.paste(t.convert('RGB'), (x, 0)); x += t.width
    sheet.save(f'{OUT}/preview_{name}.png')

if __name__ == '__main__':
    render('cola_bottle.glb', 'cola_bottle', [0, 90, 180, 270], 0.285, 2.1, elev=0.05, size=900)
    render('mint_candy.glb', 'mint_candy', [0, 60, 150], 0.026, 0.6, elev=0.5, size=700)
    render('mint_roll.glb', 'mint_roll', [0, 90, 200], 0.19, 1.7, elev=0.2, size=800)
